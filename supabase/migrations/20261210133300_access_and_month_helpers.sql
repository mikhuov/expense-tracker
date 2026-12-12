-- Helpers the app never calls directly live in `private`, a schema the API does not expose.
create schema private;
revoke all on schema private from public;
grant usage on schema private to authenticated;

alter table public.profiles
  add column disabled_at timestamptz,
  add column time_zone text not null default 'UTC';

-- A refusal reaches the app as HTTP 400 with {code, details}; details carries the field errors as JSON text.
create function private.refuse(code text, errors jsonb default '[]'::jsonb)
returns void
language plpgsql
set search_path = ''
as $$
begin
  raise sqlstate 'PGRST' using
    message = json_build_object('code', code, 'message', code, 'details', errors::text, 'hint', null)::text,
    detail = json_build_object('status', 400, 'headers', json_build_object())::text;
end;
$$;

create function private.field_error(field text, code text, params jsonb default '{}'::jsonb)
returns jsonb
language sql
immutable
set search_path = ''
as $$
  select jsonb_build_object('field', field, 'code', code, 'params', params);
$$;

-- A token stays valid until it expires, even after its session was ended or its account disabled,
-- so every request also checks that the session still exists and the account is not disabled.
create function private.signed_in_user_or_null()
returns uuid
language sql
stable
security definer
set search_path = ''
as $$
  select p.id
  from public.profiles p
  join auth.sessions s on s.user_id = p.id
  where p.id = auth.uid()
    and s.id = nullif(auth.jwt() ->> 'session_id', '')::uuid
    and p.disabled_at is null;
$$;

-- No token at all is "not signed in", which the app may retry; only a token the backend has ended
-- is "session ended", which signs the app out.
create function private.signed_in_user()
returns uuid
language plpgsql
stable
set search_path = ''
as $$
declare
  user_id uuid := private.signed_in_user_or_null();
begin
  if user_id is not null then
    return user_id;
  end if;
  if auth.uid() is null then
    perform private.refuse('not_signed_in');
  end if;
  perform private.refuse('session_ended');
  return null;
end;
$$;

create function private.disable_user(email text)
returns void
language plpgsql
set search_path = ''
as $$
declare
  target uuid;
begin
  select u.id into target from auth.users u where lower(u.email) = lower(disable_user.email);
  if target is null then
    raise exception 'No user has the email %', email;
  end if;
  update public.profiles set disabled_at = now(), updated_at = now() where id = target;
  update auth.users set banned_until = now() + interval '100 years' where id = target;
  delete from auth.sessions where user_id = target;
end;
$$;

create function private.enable_user(email text)
returns void
language plpgsql
set search_path = ''
as $$
declare
  target uuid;
begin
  select u.id into target from auth.users u where lower(u.email) = lower(enable_user.email);
  if target is null then
    raise exception 'No user has the email %', email;
  end if;
  update public.profiles set disabled_at = null, updated_at = now() where id = target;
  update auth.users set banned_until = null where id = target;
end;
$$;

create function private.today_for(user_id uuid)
returns date
language sql
stable
set search_path = ''
as $$
  select (now() at time zone p.time_zone)::date from public.profiles p where p.id = user_id;
$$;

create function public.set_time_zone(time_zone text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  user_id uuid := private.signed_in_user();
begin
  if not exists (select 1 from pg_catalog.pg_timezone_names z where z.name = set_time_zone.time_zone) then
    perform private.refuse('invalid', jsonb_build_array(private.field_error('time_zone', 'unknown_time_zone')));
  end if;
  update public.profiles p set time_zone = set_time_zone.time_zone, updated_at = now() where p.id = user_id;
end;
$$;

-- A month is named after the calendar month it ends in: with start day 25, 25 Nov – 24 Dec is December.
create function private.month_of(day date, start_day integer)
returns date
language sql
immutable
set search_path = ''
as $$
  select case
    when start_day > 1 and extract(day from day) >= start_day then (date_trunc('month', day) + interval '1 month')::date
    else date_trunc('month', day)::date
  end;
$$;

create function private.month_bounds(month date, start_day integer, out first_day date, out last_day date)
language sql
immutable
set search_path = ''
as $$
  select
    case when start_day = 1 then month else (month - interval '1 month' + (start_day - 1) * interval '1 day')::date end,
    case when start_day = 1 then (month + interval '1 month' - interval '1 day')::date else month + (start_day - 2) end;
$$;

-- The date a monthly day falls on in one of the user's months; a day the calendar month lacks moves to its last day.
create function private.due_in_month(month date, start_day integer, day integer)
returns date
language sql
immutable
set search_path = ''
as $$
  with calendar as (
    select case when start_day > 1 and day >= start_day then (month - interval '1 month')::date else month end as first_of
  )
  select first_of + least(day, extract(day from first_of + interval '1 month' - interval '1 day')::integer) - 1
  from calendar;
$$;

revoke execute on all functions in schema private from public, anon;
grant execute on all functions in schema private to authenticated;
revoke execute on function private.disable_user(text), private.enable_user(text) from authenticated;
revoke execute on function public.set_time_zone(text) from public, anon;
grant execute on function public.set_time_zone(text) to authenticated;

-- Rows are read only through a live, enabled session.
alter policy "A user reads their own profile" on public.profiles using ((select private.signed_in_user_or_null()) = id);
alter policy "A user reads their own insights" on public.insights using ((select private.signed_in_user_or_null()) = user_id);
alter policy "A user reads their own expense types" on public.expense_types using ((select private.signed_in_user_or_null()) = user_id);
alter policy "A user reads their own expenses" on public.expenses using ((select private.signed_in_user_or_null()) = user_id);
alter policy "A user reads their own incomes" on public.incomes using ((select private.signed_in_user_or_null()) = user_id);

-- Type colours and the built-in Other, which receives the expenses of deleted types.
alter table public.expense_types
  add column colour text not null default 'neutral'
    check (colour in ('orange', 'violet', 'green', 'blue', 'yellow', 'pink', 'neutral')),
  add column is_builtin boolean not null default false;

create unique index expense_types_one_builtin on public.expense_types (user_id) where is_builtin;

update public.expense_types t
set is_builtin = true
where t.id in (
  select distinct on (o.user_id) o.id from public.expense_types o where lower(o.name) = 'other' order by o.user_id, o.created_at
);

insert into public.expense_types (user_id, name, colour, is_builtin)
select p.id, 'Other', 'neutral', true
from public.profiles p
where not exists (select 1 from public.expense_types t where t.user_id = p.id and t.is_builtin);

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.profiles (id) values (new.id);
  insert into public.expense_types (user_id, name, colour, is_builtin) values (new.id, 'Other', 'neutral', true);
  return new;
end;
$$;
