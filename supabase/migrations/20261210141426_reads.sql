-- The usual amount of each income source still running in a month, without any one-month amounts.
create function private.usual_income_lines(owner_id uuid, month date)
returns table (source_id uuid, name text, usual_cents integer, created_at timestamptz)
language sql
stable
set search_path = ''
as $$
  select s.id, s.name, usual.amount_cents, s.created_at
  from public.income_sources s
  join lateral (
    select u.amount_cents
    from public.income_usual_amounts u
    where u.source_id = s.id and u.from_month <= usual_income_lines.month
    order by u.from_month desc
    limit 1
  ) usual on true
  where s.user_id = owner_id and (s.ended_from is null or usual_income_lines.month < s.ended_from);
$$;

-- Most used first; the built-in Other always last.
create function public.get_types()
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  return coalesce((
    select jsonb_agg(jsonb_build_object(
      'type_id', t.id, 'name', t.name, 'colour', t.colour, 'is_indulgence', t.is_indulgence,
      'is_builtin', t.is_builtin, 'expense_count', used.count
    ) order by t.is_builtin, used.count desc, t.name)
    from public.expense_types t
    cross join lateral (select count(*) from public.expenses e where e.type_id = t.id) used
    where t.user_id = owner_id
  ), '[]'::jsonb);
end;
$$;

create function public.get_expense(expense_id uuid)
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  expense jsonb;
begin
  select jsonb_build_object(
    'id', e.id, 'type_id', e.type_id, 'spent_on', e.spent_on, 'amount_cents', e.amount_cents,
    'note', e.note, 'is_recurring', e.recurring_id is not null
  )
  into expense
  from public.expenses e
  where e.id = expense_id and e.user_id = owner_id;
  if expense is null then
    perform private.refuse('not_found');
  end if;
  return expense;
end;
$$;

create function public.get_income_sources()
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  return (
    select jsonb_build_object(
      'usual_total_cents', coalesce(sum(l.usual_cents), 0),
      'sources', coalesce(jsonb_agg(jsonb_build_object(
        'source_id', l.source_id, 'name', l.name, 'usual_cents', l.usual_cents
      ) order by l.created_at, l.name), '[]'::jsonb)
    )
    from private.usual_income_lines(owner_id, private.current_month(owner_id)) l
  );
end;
$$;

-- The items still running, and what is free each month once they are paid from the usual income.
create function public.get_recurring()
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  this_month date := private.current_month(owner_id);
  usual_income bigint;
  recurring_total bigint;
  items jsonb;
begin
  select coalesce(sum(l.usual_cents), 0) into usual_income from private.usual_income_lines(owner_id, this_month) l;
  select
    coalesce(sum(r.amount_cents), 0),
    coalesce(jsonb_agg(jsonb_build_object(
      'recurring_id', r.id, 'name', r.name, 'amount_cents', r.amount_cents, 'type_id', r.type_id,
      'colour', t.colour, 'day', r.day, 'last_month', r.last_month
    ) order by r.created_at, r.name), '[]'::jsonb)
  into recurring_total, items
  from public.recurring_expenses r
  join public.expense_types t on t.id = r.type_id
  where r.user_id = owner_id and r.deleted_at is null and (r.last_month is null or r.last_month >= this_month);
  return jsonb_build_object(
    'usual_income_cents', usual_income,
    'total_cents', recurring_total,
    'free_cents', usual_income - recurring_total,
    'items', items
  );
end;
$$;

create function public.get_settings()
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  return (
    select jsonb_build_object(
      'locale', p.locale,
      'month_start_day', p.month_start_day,
      'time_zone', p.time_zone,
      'usual_income_cents', (
        select coalesce(sum(l.usual_cents), 0) from private.usual_income_lines(owner_id, private.current_month(owner_id)) l
      ),
      'type_count', (select count(*) from public.expense_types t where t.user_id = owner_id)
    )
    from public.profiles p
    where p.id = owner_id
  );
end;
$$;

revoke execute on function private.usual_income_lines(uuid, date) from public, anon;
grant execute on function private.usual_income_lines(uuid, date) to authenticated;
revoke execute on function
  public.get_types(),
  public.get_expense(uuid),
  public.get_income_sources(),
  public.get_recurring(),
  public.get_settings()
from public, anon;
grant execute on function
  public.get_types(),
  public.get_expense(uuid),
  public.get_income_sources(),
  public.get_recurring(),
  public.get_settings()
to authenticated;
