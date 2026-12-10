-- Findings and the money state follow the user's own months and date. Without a date they use the user's today.
-- Findings describe the user's last complete month, so a figure never changes after it is said.
create or replace function public.get_findings(as_of date default null)
returns jsonb
language sql
stable
set search_path = ''
as $$
  with settings as (
    select p.month_start_day as start_day, coalesce(as_of, private.today_for(p.id)) as today
    from public.profiles p
    where p.id = (select auth.uid())
  ),
  bounds as (
    select
      s.start_day,
      (private.month_of(s.today, s.start_day) - interval '1 month')::date as month,
      (private.month_of(s.today, s.start_day) - interval '7 months')::date as window_start,
      (select mb.first_day from private.month_bounds(private.month_of(s.today, s.start_day), s.start_day) mb) as current_first_day
    from settings s
  ),
  own_expenses as (
    select e.type_id, e.spent_on, e.amount_cents, private.month_of(e.spent_on, b.start_day) as month
    from public.expenses e, bounds b
    where e.user_id = (select auth.uid()) and e.spent_on < b.current_first_day
  ),
  types as (
    select t.id as type_id, t.name, t.is_indulgence, min(e.month) as first_month
    from public.expense_types t
    join own_expenses e on e.type_id = t.id
    where t.user_id = (select auth.uid())
    group by t.id
  ),
  grid as (
    select t.type_id, series::date as month
    from types t, bounds b, generate_series(t.first_month, b.month, interval '1 month') as series
  ),
  totals as (
    select g.type_id, g.month, coalesce(sum(e.amount_cents), 0)::bigint as total_cents, count(e.amount_cents) as purchases
    from grid g
    left join own_expenses e on e.type_id = g.type_id and e.month = g.month
    group by g.type_id, g.month
  ),
  latest as (
    select t.type_id, t.total_cents, t.purchases from totals t, bounds b where t.month = b.month
  ),
  history as (
    select
      t.type_id,
      count(*) as months_before,
      max(t.total_cents) as record_high,
      min(t.total_cents) as record_low,
      count(*) filter (where t.month >= b.window_start) as recent_months,
      max(t.total_cents) filter (where t.month >= b.window_start) as recent_high,
      min(t.total_cents) filter (where t.month >= b.window_start) as recent_low,
      percentile_cont(0.5) within group (order by t.total_cents) filter (where t.month >= b.window_start) as usual_cents
    from totals t, bounds b
    where t.month < b.month
    group by t.type_id
  ),
  steps as (
    select type_id, month, total_cents > lag(total_cents) over (partition by type_id order by month) as rose
    from totals
  ),
  streaks as (
    select s.type_id, count(*) as months_rising
    from steps s
    where s.month > (
      select max(x.month) from steps x where x.type_id = s.type_id and x.rose is not true
    )
    group by s.type_id
  ),
  weekday_totals as (
    select e.type_id, extract(isodow from e.spent_on)::int as weekday, sum(e.amount_cents) as weekday_cents,
      count(distinct e.spent_on) as weekday_days
    from own_expenses e, bounds b
    where e.month = b.month
    group by e.type_id, weekday
  ),
  top_weekdays as (
    select distinct on (type_id) type_id, weekday, weekday_cents, weekday_days
    from weekday_totals
    order by type_id, weekday_cents desc, weekday
  ),
  gap_edges as (
    select distinct e.type_id, e.month, e.spent_on as day
    from own_expenses e, bounds b
    where e.month >= b.window_start
    union all
    select g.type_id, g.month, mb.first_day - 1
    from grid g, bounds b, private.month_bounds(g.month, b.start_day) mb
    where g.month >= b.window_start
    union all
    select g.type_id, g.month, mb.last_day + 1
    from grid g, bounds b, private.month_bounds(g.month, b.start_day) mb
    where g.month >= b.window_start
  ),
  gaps as (
    select type_id, month, day - lag(day) over (partition by type_id, month order by day) - 1 as gap_days
    from gap_edges
  ),
  longest_gaps as (
    select type_id, month, max(gap_days) as longest_days from gaps group by type_id, month
  ),
  usual_gaps as (
    select l.type_id, count(*) as months, percentile_cont(0.5) within group (order by l.longest_days) as usual_days
    from longest_gaps l, bounds b
    where l.month < b.month
    group by l.type_id
  ),
  recent_months as (
    select series::date as month
    from bounds b, generate_series(b.window_start, b.month, interval '1 month') as series
    where (select min(first_month) from types) <= b.window_start
  ),
  quiet_days as (
    select
      m.month,
      (mb.last_day - mb.first_day + 1)
        - (select count(distinct e.spent_on) from own_expenses e where e.month = m.month)::int as days
    from recent_months m, bounds b, private.month_bounds(m.month, b.start_day) mb
  ),
  usual_quiet as (
    select percentile_cont(0.5) within group (order by q.days) as usual_days
    from quiet_days q, bounds b
    where q.month < b.month
  ),
  findings as (
    select 90 as priority, 'record_high' as kind, l.type_id,
      jsonb_build_object('amount_cents', l.total_cents, 'previous_cents', h.record_high, 'months', h.months_before + 1) as facts
    from latest l join history h using (type_id)
    where h.months_before >= 12 and l.total_cents > h.record_high

    union all
    select 85, 'record_low', l.type_id,
      jsonb_build_object('amount_cents', l.total_cents, 'previous_cents', h.record_low, 'months', h.months_before + 1)
    from latest l join history h using (type_id)
    where h.months_before >= 12 and l.total_cents < h.record_low

    union all
    select 80, 'dry_run', l.type_id,
      jsonb_build_object('days', g.longest_days, 'usual_days', round(u.usual_days)::int)
    from latest l
    join types t using (type_id)
    join longest_gaps g on g.type_id = l.type_id and g.month = (select month from bounds)
    join usual_gaps u on u.type_id = l.type_id
    where t.is_indulgence and u.months = 6 and g.longest_days >= round(u.usual_days) + 3

    union all
    select 75, 'no_spend_days', null,
      jsonb_build_object('days', q.days, 'usual_days', round(u.usual_days)::int)
    from quiet_days q, usual_quiet u, bounds b
    where q.month = b.month and q.days >= 2 and q.days >= round(u.usual_days) + 2

    union all
    select 70, 'rising_streak', l.type_id,
      jsonb_build_object('months', s.months_rising, 'amount_cents', l.total_cents)
    from latest l join streaks s using (type_id)
    where s.months_rising >= 3 and l.total_cents >= 2000

    union all
    select 60, 'above_usual', l.type_id,
      jsonb_build_object('amount_cents', l.total_cents, 'usual_cents', round(h.usual_cents)::bigint, 'difference_cents', (l.total_cents - round(h.usual_cents))::bigint)
    from latest l join history h using (type_id)
    where h.recent_months = 6
      and l.total_cents > h.recent_high
      and l.total_cents >= h.usual_cents * 1.15
      and l.total_cents - h.usual_cents >= 2000
      and not (h.months_before >= 12 and l.total_cents > h.record_high)

    union all
    select 55, 'below_usual', l.type_id,
      jsonb_build_object('amount_cents', l.total_cents, 'usual_cents', round(h.usual_cents)::bigint, 'difference_cents', (round(h.usual_cents) - l.total_cents)::bigint)
    from latest l join history h using (type_id)
    where h.recent_months = 6
      and l.total_cents < h.recent_low
      and l.total_cents <= h.usual_cents * 0.85
      and h.usual_cents - l.total_cents >= 2000
      and not (h.months_before >= 12 and l.total_cents < h.record_low)

    union all
    select 40, 'weekday_habit', l.type_id,
      jsonb_build_object('weekday', w.weekday, 'percent', round(100.0 * w.weekday_cents / l.total_cents)::int, 'amount_cents', w.weekday_cents)
    from latest l join top_weekdays w using (type_id)
    where l.purchases >= 8 and w.weekday_days >= 3 and w.weekday_cents >= l.total_cents * 0.35
  )
  select coalesce(
    jsonb_agg(
      jsonb_build_object(
        'key', to_char(b.month, 'YYYY-MM') || ':' || f.kind || ':' || coalesce(f.type_id::text, 'all'),
        'kind', f.kind,
        'type', t.name,
        'is_indulgence', coalesce(t.is_indulgence, false),
        'facts', f.facts
      )
      order by f.priority desc, t.name
    ),
    '[]'::jsonb
  )
  from findings f
  cross join bounds b
  left join types t using (type_id);
$$;

create or replace function public.get_money_state(as_of date default null)
returns text
language sql
stable
set search_path = ''
as $$
  with settings as (
    select p.month_start_day as start_day, coalesce(as_of, private.today_for(p.id)) as today
    from public.profiles p
    where p.id = (select auth.uid())
  ),
  bounds as (
    select s.start_day, (private.month_of(s.today, s.start_day) - interval '1 month')::date as month
    from settings s
  ),
  spent as (
    select private.month_of(e.spent_on, b.start_day) as month, sum(e.amount_cents) as spent_cents
    from public.expenses e, bounds b
    where e.user_id = (select auth.uid())
    group by 1
  ),
  incomes as (
    select series.month::date as month, private.month_income((select auth.uid()), series.month::date) as income_cents
    from bounds b, generate_series(b.month - interval '6 months', b.month, interval '1 month') as series (month)
  ),
  months as (
    select i.month, i.income_cents, i.income_cents - coalesce(s.spent_cents, 0) as left_cents
    from incomes i
    left join spent s using (month)
    where i.income_cents is not null
  ),
  latest as (
    select m.* from months m, bounds b where m.month = b.month
  ),
  usual as (
    select
      count(*) as months,
      percentile_cont(0.5) within group (order by m.left_cents) as left_cents,
      percentile_cont(0.5) within group (order by m.income_cents) as income_cents
    from months m, bounds b
    where m.month < b.month and m.month >= b.month - interval '6 months'
  ),
  falling as (
    select
      count(*) filter (where steps.fell) = 3 as three_months,
      min(steps.left_cents) filter (where steps.month = b.month - interval '3 months') as start_cents
    from (
      select m.month, m.left_cents, m.left_cents < lag(m.left_cents) over (order by m.month) as fell
      from months m, bounds b
      where m.month <= b.month and m.month >= b.month - interval '3 months'
    ) steps, bounds b
  )
  select case
    when not exists (select 1 from latest) then 'fine'
    when (select left_cents from latest) < 0 then 'tight'
    when (select three_months and start_cents > 0 from falling)
      and (select left_cents from latest) < (select start_cents from falling) * 0.75 then 'tight'
    when (select months from usual) = 6
      and (select left_cents from usual) > 0
      and (select left_cents from latest) < (select left_cents from usual) * 0.5 then 'tight'
    when (select months from usual) = 6
      and (select income_cents from latest) < (select income_cents from usual) * 0.85 then 'tight'
    else 'fine'
  end;
$$;

-- The user's own date, for whoever needs today as the user sees it, such as the quip function.
create or replace function public.get_settings()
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
      'today', private.today_for(owner_id),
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
