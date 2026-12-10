-- Income is a set of sources. Each has a usual amount that holds from a month on, and any month can have its own amount.
-- Changes take effect from the user's current month, so earlier months keep the income they had.
create table public.income_sources (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users (id) on delete cascade,
  name text not null check (char_length(name) between 1 and 40 and name = btrim(name) and name ~ '[[:alpha:]]'),
  ended_from date check (ended_from = date_trunc('month', ended_from)),
  created_at timestamptz not null default now(),
  unique (user_id, id)
);

create table public.income_usual_amounts (
  user_id uuid not null,
  source_id uuid not null,
  from_month date not null check (from_month = date_trunc('month', from_month)),
  amount_cents integer not null check (amount_cents between 0 and 10000000),
  primary key (source_id, from_month),
  foreign key (user_id, source_id) references public.income_sources (user_id, id) on delete cascade
);

create table public.income_month_amounts (
  user_id uuid not null,
  source_id uuid not null,
  month date not null check (month = date_trunc('month', month)),
  amount_cents integer not null check (amount_cents between 0 and 10000000),
  primary key (source_id, month),
  foreign key (user_id, source_id) references public.income_sources (user_id, id) on delete cascade
);

create index income_sources_user on public.income_sources (user_id);
create index income_usual_amounts_user on public.income_usual_amounts (user_id);
create index income_month_amounts_user on public.income_month_amounts (user_id);

alter table public.income_sources enable row level security;
alter table public.income_usual_amounts enable row level security;
alter table public.income_month_amounts enable row level security;

create policy "A user reads their own income sources" on public.income_sources
  for select to authenticated using ((select private.signed_in_user_or_null()) = user_id);
create policy "A user reads their own usual incomes" on public.income_usual_amounts
  for select to authenticated using ((select private.signed_in_user_or_null()) = user_id);
create policy "A user reads their own month incomes" on public.income_month_amounts
  for select to authenticated using ((select private.signed_in_user_or_null()) = user_id);

revoke all on public.income_sources, public.income_usual_amounts, public.income_month_amounts from anon, authenticated;
grant select on public.income_sources, public.income_usual_amounts, public.income_month_amounts to authenticated;

create function private.current_month(owner_id uuid)
returns date
language sql
stable
set search_path = ''
as $$
  select private.month_of(private.today_for(owner_id), p.month_start_day) from public.profiles p where p.id = owner_id;
$$;

-- Null when no source applies to the month, which is not the same as an income of zero.
create function private.month_income(owner_id uuid, month date)
returns bigint
language sql
stable
set search_path = ''
as $$
  select sum(coalesce(own.amount_cents, usual.amount_cents))
  from public.income_sources s
  left join public.income_month_amounts own on own.source_id = s.id and own.month = month_income.month
  left join lateral (
    select u.amount_cents
    from public.income_usual_amounts u
    where u.source_id = s.id and u.from_month <= month_income.month
    order by u.from_month desc
    limit 1
  ) usual on true
  where s.user_id = owner_id
    and (s.ended_from is null or month_income.month < s.ended_from)
    and coalesce(own.amount_cents, usual.amount_cents) is not null;
$$;

create function private.name_errors(name text)
returns jsonb
language sql
immutable
set search_path = ''
as $$
  select case
    when name = '' then jsonb_build_array(private.field_error('name', 'required'))
    when char_length(name) > 40 then jsonb_build_array(private.field_error('name', 'too_long', jsonb_build_object('max', 40)))
    when name !~ '[[:alpha:]]' then jsonb_build_array(private.field_error('name', 'no_letters'))
    else '[]'::jsonb
  end;
$$;

create or replace function private.type_errors(user_id uuid, type_id uuid, name text, colour text)
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  errors jsonb := private.name_errors(name);
begin
  if jsonb_array_length(errors) = 0 and exists (
    select 1 from public.expense_types t
    where t.user_id = type_errors.user_id and lower(t.name) = lower(type_errors.name) and t.id is distinct from type_id
  ) then
    errors := errors || private.field_error('name', 'taken');
  end if;
  if colour is null or colour not in ('orange', 'violet', 'green', 'blue', 'yellow', 'pink', 'neutral') then
    errors := errors || private.field_error('colour', 'unknown_colour');
  end if;
  return errors;
end;
$$;

create function private.income_amount_errors(field text, amount_cents bigint)
returns jsonb
language sql
immutable
set search_path = ''
as $$
  select case
    when amount_cents is null then jsonb_build_array(private.field_error(field, 'required'))
    when amount_cents < 0 then jsonb_build_array(private.field_error(field, 'negative'))
    when amount_cents > 10000000 then
      jsonb_build_array(private.field_error(field, 'too_large', jsonb_build_object('max_cents', 10000000)))
    else '[]'::jsonb
  end;
$$;

-- Locks and returns the caller's source while it still counts, or refuses not_found.
create function private.own_source(owner_id uuid, source_id uuid)
returns public.income_sources
language plpgsql
set search_path = ''
as $$
declare
  source public.income_sources;
begin
  select * into source from public.income_sources s
  where s.id = own_source.source_id and s.user_id = owner_id and s.ended_from is null
  for update;
  if not found then
    perform private.refuse('not_found');
  end if;
  return source;
end;
$$;

create function public.create_income_source(name text, usual_cents bigint)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  clean_name text := btrim(coalesce(name, ''));
  errors jsonb := private.name_errors(clean_name) || private.income_amount_errors('usual_cents', usual_cents);
  new_id uuid;
begin
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  insert into public.income_sources (user_id, name) values (owner_id, clean_name) returning id into new_id;
  insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents)
  values (owner_id, new_id, private.current_month(owner_id), usual_cents);
  return new_id;
end;
$$;

create function public.update_income_source(source_id uuid, name text, usual_cents bigint)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  clean_name text := btrim(coalesce(name, ''));
  errors jsonb;
begin
  perform private.own_source(owner_id, source_id);
  errors := private.name_errors(clean_name) || private.income_amount_errors('usual_cents', usual_cents);
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  update public.income_sources s set name = clean_name where s.id = source_id;
  insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents)
  values (owner_id, update_income_source.source_id, private.current_month(owner_id), usual_cents)
  on conflict on constraint income_usual_amounts_pkey do update set amount_cents = excluded.amount_cents;
end;
$$;

-- A deleted source stops counting from the current month and still counts in the months before.
create function public.delete_income_source(source_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  perform private.own_source(owner_id, source_id);
  update public.income_sources s set ended_from = private.current_month(owner_id) where s.id = source_id;
end;
$$;

create function public.set_month_income(source_id uuid, month date, amount_cents bigint)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  first_of_month date := date_trunc('month', month)::date;
  errors jsonb := private.income_amount_errors('amount_cents', amount_cents);
begin
  perform private.own_source(owner_id, source_id);
  if month is null then
    errors := private.field_error('month', 'required') || errors;
  end if;
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  insert into public.income_month_amounts (user_id, source_id, month, amount_cents)
  values (owner_id, set_month_income.source_id, first_of_month, set_month_income.amount_cents)
  on conflict on constraint income_month_amounts_pkey do update set amount_cents = excluded.amount_cents;
end;
$$;

create function public.clear_month_income(source_id uuid, month date)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  perform private.own_source(owner_id, source_id);
  delete from public.income_month_amounts m
  where m.source_id = clear_month_income.source_id and m.month = date_trunc('month', clear_month_income.month)::date;
end;
$$;

revoke execute on function
  private.current_month(uuid),
  private.month_income(uuid, date),
  private.name_errors(text),
  private.income_amount_errors(text, bigint),
  private.own_source(uuid, uuid)
from public, anon;
grant execute on function
  private.current_month(uuid),
  private.month_income(uuid, date),
  private.name_errors(text),
  private.income_amount_errors(text, bigint),
  private.own_source(uuid, uuid)
to authenticated;
revoke execute on function
  public.create_income_source(text, bigint),
  public.update_income_source(uuid, text, bigint),
  public.delete_income_source(uuid),
  public.set_month_income(uuid, date, bigint),
  public.clear_month_income(uuid, date)
from public, anon;
grant execute on function
  public.create_income_source(text, bigint),
  public.update_income_source(uuid, text, bigint),
  public.delete_income_source(uuid),
  public.set_month_income(uuid, date, bigint),
  public.clear_month_income(uuid, date)
to authenticated;

create or replace function public.get_money_state(as_of date default current_date)
returns text
language sql
stable
set search_path = ''
as $$
  with bounds as (
    select (date_trunc('month', as_of) - interval '1 month')::date as month
  ),
  spent as (
    select date_trunc('month', e.spent_on)::date as month, sum(e.amount_cents) as spent_cents
    from public.expenses e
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

drop table public.incomes;
