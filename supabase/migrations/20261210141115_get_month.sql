-- One line per income source that counts in the month: its own amount for the month, or else its usual one.
create function private.month_income_lines(owner_id uuid, month date)
returns table (source_id uuid, name text, amount_cents integer, usual_cents integer, is_changed boolean, created_at timestamptz)
language sql
stable
set search_path = ''
as $$
  select s.id, s.name, coalesce(own.amount_cents, usual.amount_cents), usual.amount_cents, own.amount_cents is not null, s.created_at
  from public.income_sources s
  left join public.income_month_amounts own on own.source_id = s.id and own.month = month_income_lines.month
  left join lateral (
    select u.amount_cents
    from public.income_usual_amounts u
    where u.source_id = s.id and u.from_month <= month_income_lines.month
    order by u.from_month desc
    limit 1
  ) usual on true
  where s.user_id = owner_id
    and (s.ended_from is null or month_income_lines.month < s.ended_from)
    and coalesce(own.amount_cents, usual.amount_cents) is not null;
$$;

create or replace function private.month_income(owner_id uuid, month date)
returns bigint
language sql
stable
set search_path = ''
as $$
  select sum(l.amount_cents) from private.month_income_lines(owner_id, month) l;
$$;

-- Everything the month screens show, ready to display. shown_month is the first day of a month's name.
-- Recurring counts the copies made and, from the current month on, the ones still due; spent is recurring and the rest.
create function private.month_view(owner_id uuid, shown_month date, today date)
returns jsonb
language sql
stable
set search_path = ''
as $$
  with settings as (
    select p.month_start_day as start_day, private.month_of(today, p.month_start_day) as current_month
    from public.profiles p
    where p.id = owner_id
  ),
  bounds as (
    select b.first_day, b.last_day from settings s, private.month_bounds(shown_month, s.start_day) b
  ),
  income_lines as (
    select * from private.month_income_lines(owner_id, shown_month)
  ),
  month_expenses as (
    select e.* from public.expenses e, bounds b
    where e.user_id = owner_id and e.spent_on between b.first_day and b.last_day
  ),
  paid as (
    select r.id as recurring_id, e.id as expense_id, r.name, e.type_id, e.spent_on as due_on, e.amount_cents, true as is_paid
    from month_expenses e
    join public.recurring_expenses r on r.id = e.recurring_id
  ),
  due as (
    select r.id as recurring_id, null::uuid as expense_id, r.name, r.type_id,
      case
        when private.month_of(r.next_due, s.start_day) = shown_month then r.next_due
        else private.due_in_month(shown_month, s.start_day, r.day)
      end as due_on,
      r.amount_cents, false as is_paid
    from public.recurring_expenses r, settings s
    where r.user_id = owner_id
      and r.deleted_at is null
      and shown_month >= s.current_month
      and private.month_of(r.next_due, s.start_day) <= shown_month
      and (r.last_month is null or shown_month <= r.last_month)
  ),
  recurring_lines as (
    select l.*, t.colour
    from (select * from paid union all select * from due) l
    join public.expense_types t on t.id = l.type_id
  ),
  totals as (
    select
      (select coalesce(sum(l.amount_cents), 0) from income_lines l) as income_cents,
      (select coalesce(sum(l.amount_cents), 0) from recurring_lines l) as recurring_cents,
      (select coalesce(sum(e.amount_cents), 0) from month_expenses e where e.recurring_id is null) as other_cents
  ),
  type_spending as (
    select x.type_id, sum(x.amount_cents) as spent_cents
    from (
      select e.type_id, e.amount_cents from month_expenses e
      union all
      select d.type_id, d.amount_cents from due d
    ) x
    group by x.type_id
  ),
  by_type as (
    select ts.type_id, t.name, t.colour, t.is_builtin, ts.spent_cents,
      round(ts.spent_cents::numeric / max(ts.spent_cents) over (), 4) as share_of_largest
    from type_spending ts
    join public.expense_types t on t.id = ts.type_id
  ),
  days as (
    select series.day::date as day,
      extract(isodow from series.day)::integer as weekday,
      (select coalesce(sum(e.amount_cents), 0) from month_expenses e where e.spent_on = series.day::date) as spent_cents,
      (select coalesce(sum(d.amount_cents), 0) from due d where d.due_on = series.day::date) as due_cents
    from bounds b, generate_series(b.first_day, b.last_day, interval '1 day') as series (day)
  )
  select jsonb_build_object(
    'month', shown_month,
    'first_day', b.first_day,
    'last_day', b.last_day,
    'previous_month', (shown_month - interval '1 month')::date,
    'next_month', (shown_month + interval '1 month')::date,
    'is_current', shown_month = s.current_month,
    'income', jsonb_build_object(
      'total_cents', t.income_cents,
      'lines', coalesce((
        select jsonb_agg(jsonb_build_object(
          'source_id', l.source_id, 'name', l.name, 'amount_cents', l.amount_cents,
          'usual_cents', l.usual_cents, 'is_changed', l.is_changed
        ) order by l.created_at, l.name)
        from income_lines l
      ), '[]'::jsonb)
    ),
    'recurring', jsonb_build_object(
      'total_cents', t.recurring_cents,
      'lines', coalesce((
        select jsonb_agg(jsonb_build_object(
          'recurring_id', l.recurring_id, 'expense_id', l.expense_id, 'name', l.name, 'colour', l.colour,
          'due_on', l.due_on, 'amount_cents', l.amount_cents, 'is_paid', l.is_paid
        ) order by l.due_on, l.name)
        from recurring_lines l
      ), '[]'::jsonb)
    ),
    'other_cents', t.other_cents,
    'spent_cents', t.recurring_cents + t.other_cents,
    'left_cents', t.income_cents - t.recurring_cents - t.other_cents,
    'spent_share', case when t.income_cents > 0 then round((t.recurring_cents + t.other_cents)::numeric / t.income_cents, 4) end,
    'days_left', case when shown_month = s.current_month then b.last_day - today end,
    -- Whole euros a day for the days after today, only while there is money left.
    'daily_cents', case
      when shown_month = s.current_month and b.last_day > today and t.income_cents - t.recurring_cents - t.other_cents > 0
      then (t.income_cents - t.recurring_cents - t.other_cents) / (b.last_day - today) / 100 * 100
    end,
    'by_type', coalesce((
      select jsonb_agg(jsonb_build_object(
        'type_id', bt.type_id, 'name', bt.name, 'colour', bt.colour, 'is_builtin', bt.is_builtin,
        'spent_cents', bt.spent_cents, 'share_of_largest', bt.share_of_largest
      ) order by bt.spent_cents desc, bt.name)
      from by_type bt
      where bt.spent_cents > 0
    ), '[]'::jsonb),
    'days', (
      select jsonb_agg(jsonb_build_object(
        'day', d.day, 'weekday', d.weekday, 'spent_cents', d.spent_cents, 'due_cents', d.due_cents
      ) order by d.day)
      from days d
    ),
    'expenses', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', e.id, 'type_id', e.type_id, 'spent_on', e.spent_on, 'amount_cents', e.amount_cents,
        'note', e.note, 'is_recurring', e.recurring_id is not null
      ) order by e.spent_on desc, e.created_at desc, e.id desc)
      from month_expenses e
    ), '[]'::jsonb),
    'setup', jsonb_build_object(
      'has_income', exists (select 1 from public.income_sources i where i.user_id = owner_id and i.ended_from is null),
      'has_recurring', exists (select 1 from public.recurring_expenses r where r.user_id = owner_id and r.deleted_at is null),
      'has_expense', exists (select 1 from public.expenses e where e.user_id = owner_id and e.recurring_id is null)
    )
  )
  from settings s, bounds b, totals t;
$$;

create function public.get_month(month date default null)
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  shown_month date := coalesce(date_trunc('month', month)::date, private.current_month(owner_id));
begin
  return private.month_view(owner_id, shown_month, private.today_for(owner_id));
end;
$$;

revoke execute on function private.month_income_lines(uuid, date), private.month_view(uuid, date, date) from public, anon;
grant execute on function private.month_income_lines(uuid, date), private.month_view(uuid, date, date) to authenticated;
revoke execute on function public.get_month(date) from public, anon;
grant execute on function public.get_month(date) to authenticated;
