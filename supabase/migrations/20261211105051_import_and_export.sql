create function private.as_date(value text)
returns date
language plpgsql
immutable
set search_path = ''
as $$
begin
  if value !~ '^\d{4}-\d{2}-\d{2}$' then
    return null;
  end if;
  return value::date;
exception when datetime_field_overflow or invalid_datetime_format then
  return null;
end;
$$;

create function private.with_field(errors jsonb, field text)
returns jsonb
language sql
immutable
set search_path = ''
as $$
  select coalesce(jsonb_agg(e || jsonb_build_object('field', field)), '[]'::jsonb) from jsonb_array_elements(errors) e;
$$;

create function private.check_import_size(rows jsonb)
returns void
language plpgsql
set search_path = ''
as $$
begin
  if rows is null or jsonb_typeof(rows) <> 'array' then
    perform private.refuse('invalid', jsonb_build_array(private.field_error('rows', 'required')));
  elsif jsonb_array_length(rows) > 10000 then
    perform private.refuse('invalid', jsonb_build_array(private.field_error('rows', 'too_many', jsonb_build_object('max', 10000))));
  end if;
end;
$$;

create function private.import_plan(owner_id uuid, rows jsonb)
returns table (
  line integer,
  kind text,
  day date,
  month date,
  name text,
  amount_cents bigint,
  note text,
  errors jsonb,
  type_id uuid,
  source_id uuid,
  is_duplicate boolean,
  total_cents bigint
)
language sql
stable
set search_path = ''
as $$
  with given as (
    select
      case when (r.item ->> 'row') ~ '^\d{1,9}$' then (r.item ->> 'row')::integer else r.n::integer end as line,
      lower(btrim(coalesce(r.item ->> 'kind', ''))) as kind,
      btrim(coalesce(r.item ->> 'date', '')) as date_text,
      private.as_date(btrim(r.item ->> 'date')) as day,
      btrim(coalesce(r.item ->> 'type', '')) as name,
      case when (r.item ->> 'amount_cents') ~ '^-?\d{1,18}$' then (r.item ->> 'amount_cents')::bigint end as amount_cents,
      nullif(btrim(r.item ->> 'note'), '') as note
    from jsonb_array_elements(import_plan.rows) with ordinality as r(item, n)
  ),
  owner as (
    select p.month_start_day as start_day, private.today_for(p.id) as today
    from public.profiles p
    where p.id = import_plan.owner_id
  ),
  checked as (
    select g.line, g.kind, g.day, g.name, g.amount_cents, g.note,
      private.month_of(g.day, o.start_day) as month,
      case when g.kind in ('expense', 'income') then '[]'::jsonb
        else jsonb_build_array(private.field_error('kind', 'unknown_kind')) end
      || case
        when g.date_text = '' then jsonb_build_array(private.field_error('date', 'required'))
        when g.day is null then jsonb_build_array(private.field_error('date', 'not_a_date'))
        when g.kind = 'expense' and g.day > o.today + 1 then jsonb_build_array(private.field_error('date', 'in_future'))
        else '[]'::jsonb end
      || private.with_field(private.name_errors(g.name), 'type')
      || private.with_field(
        case when g.kind = 'income' then private.income_amount_errors('amount', g.amount_cents)
          else private.expense_amount_errors(g.amount_cents) end,
        'amount')
      || case when g.kind = 'expense' and char_length(g.note) > 200
        then jsonb_build_array(private.field_error('note', 'too_long', jsonb_build_object('max', 200)))
        else '[]'::jsonb end
      as errors
    from given g cross join owner o
  ),
  totals as (
    select c.*,
      sum(c.amount_cents) filter (where c.kind = 'income' and c.errors = '[]'::jsonb)
        over (partition by lower(c.name), c.month) as total_cents
    from checked c
  ),
  resolved as (
    select t.line, t.kind, t.day, t.month, t.name, t.amount_cents, t.note, t.total_cents,
      t.errors || case when t.kind = 'income' and t.total_cents > 10000000
        then jsonb_build_array(private.field_error('amount', 'too_large', jsonb_build_object('max_cents', 10000000)))
        else '[]'::jsonb end as errors,
      case when t.kind = 'expense' then (
        select et.id from public.expense_types et
        where et.user_id = import_plan.owner_id
          and (lower(et.name) = lower(t.name) or (et.is_builtin and lower(t.name) in ('other', 'muu')))
        order by lower(et.name) = lower(t.name) desc, et.is_builtin desc
        limit 1
      ) end as type_id,
      case when t.kind = 'income' then (
        select s.id from public.income_sources s
        where s.user_id = import_plan.owner_id and lower(s.name) = lower(t.name)
          and (s.ended_from is null or t.month < s.ended_from)
        order by exists (
            select 1 from private.month_income_lines(import_plan.owner_id, t.month) l where l.source_id = s.id
          ) desc,
          (s.ended_from is null) desc, s.created_at
        limit 1
      ) end as source_id
    from totals t
  )
  select r.line, r.kind, r.day, r.month, r.name, r.amount_cents, r.note, r.errors, r.type_id, r.source_id,
    r.errors = '[]'::jsonb and case
      when r.kind = 'expense' then exists (
        select 1 from public.expenses e
        where e.user_id = import_plan.owner_id
          and e.type_id = r.type_id and e.spent_on = r.day and e.amount_cents = r.amount_cents
      )
      else coalesce((
        select sum(l.amount_cents) from private.month_income_lines(import_plan.owner_id, r.month) l
        where lower(l.name) = lower(r.name)
      ) = r.total_cents, false)
    end,
    r.total_cents
  from resolved r
  order by r.line;
$$;

create function private.import_summary(lines jsonb)
returns jsonb
language sql
immutable
set search_path = ''
as $$
  select jsonb_build_object(
    'ready', count(*) filter (where p.errors = '[]'::jsonb and not p.is_duplicate),
    'duplicates', count(*) filter (where p.errors = '[]'::jsonb and p.is_duplicate),
    'problems', coalesce((
      select jsonb_agg(e || jsonb_build_object('row', q.line) order by q.line)
      from jsonb_to_recordset(lines) as q(line integer, errors jsonb), jsonb_array_elements(q.errors) e
    ), '[]'::jsonb)
  )
  from jsonb_to_recordset(lines) as p(errors jsonb, is_duplicate boolean);
$$;

create function public.preview_import(rows jsonb)
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  perform private.check_import_size(rows);
  return private.import_summary((
    select coalesce(jsonb_agg(to_jsonb(p)), '[]'::jsonb) from private.import_plan(owner_id, rows) p
  ));
end;
$$;

create function public.run_import(rows jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  lines jsonb;
begin
  perform private.check_import_size(rows);
  perform pg_advisory_xact_lock(hashtextextended(owner_id::text, 0));
  select coalesce(jsonb_agg(to_jsonb(p)), '[]'::jsonb) into lines from private.import_plan(owner_id, rows) p;

  with new_types as (
    select distinct on (lower(p.name)) p.name, p.line
    from jsonb_to_recordset(lines) as p(line integer, kind text, name text, errors jsonb, type_id uuid)
    where p.kind = 'expense' and p.errors = '[]'::jsonb and p.type_id is null
    order by lower(p.name), p.line
  ),
  numbered as (
    select n.name, (row_number() over (order by n.line) - 1)::integer as k from new_types n
  ),
  palette as (
    select c.colour, c.n::integer as n
    from unnest(array['orange', 'violet', 'green', 'blue', 'yellow', 'pink', 'neutral']) with ordinality as c(colour, n)
  ),
  unused as (
    select pa.colour, (row_number() over (order by pa.n) - 1)::integer as k
    from palette pa
    where pa.colour not in (select t.colour from public.expense_types t where t.user_id = owner_id)
  )
  insert into public.expense_types (user_id, name, colour)
  select owner_id, nu.name, coalesce(
    (select u.colour from unused u where u.k = nu.k),
    (select pa.colour from palette pa where pa.n = (nu.k - (select count(*) from unused)) % 7 + 1)
  )
  from numbered nu;

  insert into public.income_sources (user_id, name)
  select distinct on (lower(p.name)) owner_id, p.name
  from jsonb_to_recordset(lines) as p(line integer, kind text, name text, errors jsonb, source_id uuid)
  where p.kind = 'income' and p.errors = '[]'::jsonb and p.source_id is null
  order by lower(p.name), p.line;

  insert into public.expenses (user_id, type_id, spent_on, amount_cents, note)
  select owner_id,
    coalesce(p.type_id, (select t.id from public.expense_types t where t.user_id = owner_id and lower(t.name) = lower(p.name))),
    p.day, p.amount_cents, p.note
  from jsonb_to_recordset(lines)
    as p(kind text, day date, name text, amount_cents bigint, note text, errors jsonb, type_id uuid, is_duplicate boolean)
  where p.kind = 'expense' and p.errors = '[]'::jsonb and not p.is_duplicate;

  insert into public.income_month_amounts (user_id, source_id, month, amount_cents)
  select distinct on (lower(p.name), p.month) owner_id,
    coalesce(p.source_id, (
      select s.id from public.income_sources s
      where s.user_id = owner_id and lower(s.name) = lower(p.name) and s.ended_from is null
      order by s.created_at desc
      limit 1
    )),
    p.month, p.total_cents
  from jsonb_to_recordset(lines)
    as p(line integer, kind text, month date, name text, errors jsonb, source_id uuid, is_duplicate boolean, total_cents bigint)
  where p.kind = 'income' and p.errors = '[]'::jsonb and not p.is_duplicate
  order by lower(p.name), p.month, p.line
  on conflict on constraint income_month_amounts_pkey do update set amount_cents = excluded.amount_cents;

  return private.import_summary(lines);
end;
$$;

create function public.get_export()
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  start_day integer;
  first_month date;
  last_month date;
begin
  select p.month_start_day into start_day from public.profiles p where p.id = owner_id;
  select least(
      (select min(private.month_of(e.spent_on, start_day)) from public.expenses e where e.user_id = owner_id),
      (select min(m.month) from public.income_month_amounts m where m.user_id = owner_id),
      (select min(u.from_month) from public.income_usual_amounts u where u.user_id = owner_id)
    ),
    greatest(
      private.current_month(owner_id),
      (select max(private.month_of(e.spent_on, start_day)) from public.expenses e where e.user_id = owner_id),
      (select max(m.month) from public.income_month_amounts m where m.user_id = owner_id)
    )
  into first_month, last_month;
  return jsonb_build_object(
    'expenses', (
      select coalesce(jsonb_agg(jsonb_build_object(
        'date', e.spent_on, 'type', t.name, 'amount_cents', e.amount_cents, 'note', e.note
      ) order by e.spent_on, e.created_at), '[]'::jsonb)
      from public.expenses e
      join public.expense_types t on t.id = e.type_id
      where e.user_id = owner_id
    ),
    'incomes', (
      select coalesce(jsonb_agg(jsonb_build_object(
        'date', b.first_day, 'type', l.name, 'amount_cents', l.amount_cents
      ) order by m.month, l.created_at, l.name), '[]'::jsonb)
      from generate_series(first_month, last_month, interval '1 month') as m(month)
      cross join lateral private.month_bounds(m.month::date, start_day) b
      cross join lateral private.month_income_lines(owner_id, m.month::date) l
    )
  );
end;
$$;

create or replace function public.get_income_sources()
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  this_month date := private.current_month(owner_id);
begin
  return (
    select jsonb_build_object(
      'usual_total_cents', coalesce(sum(usual.amount_cents), 0),
      'sources', coalesce(jsonb_agg(jsonb_build_object(
        'source_id', s.id, 'name', s.name, 'usual_cents', usual.amount_cents
      ) order by s.created_at, s.name), '[]'::jsonb)
    )
    from public.income_sources s
    left join lateral (
      select u.amount_cents
      from public.income_usual_amounts u
      where u.source_id = s.id and u.from_month <= this_month
      order by u.from_month desc
      limit 1
    ) usual on true
    where s.user_id = owner_id and s.ended_from is null
  );
end;
$$;

revoke execute on function
  private.as_date(text),
  private.with_field(jsonb, text),
  private.check_import_size(jsonb),
  private.import_plan(uuid, jsonb),
  private.import_summary(jsonb)
from public, anon;
grant execute on function
  private.as_date(text),
  private.with_field(jsonb, text),
  private.check_import_size(jsonb),
  private.import_plan(uuid, jsonb),
  private.import_summary(jsonb)
to authenticated;
revoke execute on function public.preview_import(jsonb), public.run_import(jsonb), public.get_export() from public, anon;
grant execute on function public.preview_import(jsonb), public.run_import(jsonb), public.get_export() to authenticated;
