begin;

create extension if not exists pgtap with schema extensions;

select plan(27);

create function pg_temp.refusal(statement text) returns jsonb
language plpgsql
as $$
begin
  execute statement;
  return null;
exception when sqlstate 'PGRST' then
  return jsonb_build_object('code', sqlerrm::jsonb ->> 'code', 'errors', (sqlerrm::jsonb ->> 'details')::jsonb);
end;
$$;

create function pg_temp.sign_in_as(user_id uuid, session_id uuid) returns void
language sql
as $$
  select set_config('role', 'authenticated', true),
    set_config('request.jwt.claims', jsonb_build_object('sub', user_id, 'session_id', session_id, 'role', 'authenticated')::text, true);
$$;

insert into auth.users (id, email) values
  ('00000000-0000-0000-0000-00000000000a', 'first@example.com'),
  ('00000000-0000-0000-0000-00000000000b', 'second@example.com'),
  ('00000000-0000-0000-0000-00000000000c', 'third@example.com');

insert into auth.sessions (id, user_id) values
  ('00000000-0000-0000-0000-0000000005a1', '00000000-0000-0000-0000-00000000000a'),
  ('00000000-0000-0000-0000-0000000005b1', '00000000-0000-0000-0000-00000000000b'),
  ('00000000-0000-0000-0000-0000000005c1', '00000000-0000-0000-0000-00000000000c');

-- Every user starts with the built-in Other.
select is(
  (select count(*)::int from public.expense_types where user_id = '00000000-0000-0000-0000-00000000000a' and is_builtin),
  1, 'a new user has exactly one built-in type');
select is(
  (select name || ':' || colour from public.expense_types where user_id = '00000000-0000-0000-0000-00000000000a' and is_builtin),
  'Other:neutral', 'the built-in type is a grey Other');
select throws_ok(
  $$ insert into public.expense_types (user_id, name, is_builtin) values ('00000000-0000-0000-0000-00000000000a', 'Second', true) $$,
  '23505', null, 'a user cannot have two built-in types');
select throws_ok(
  $$ insert into public.expense_types (user_id, name, colour) values ('00000000-0000-0000-0000-00000000000a', 'Beer', 'gold') $$,
  '23514', null, 'a colour outside the palette is not stored');

-- Who is signed in.
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000005a1');
select is(private.signed_in_user(), '00000000-0000-0000-0000-00000000000a'::uuid, 'a token with a live session is the signed-in user');
select is((select count(*)::int from public.expense_types), 1, 'a signed-in user reads their own types');

select set_config('request.jwt.claims', '{"role": "authenticated"}', true);
select is(pg_temp.refusal('select private.signed_in_user()') ->> 'code', 'not_signed_in', 'a request without a user is not signed in');

reset role;
delete from auth.sessions where id = '00000000-0000-0000-0000-0000000005a1';
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000005a1');
select is(pg_temp.refusal('select private.signed_in_user()') ->> 'code', 'session_ended', 'a token whose session was ended is refused at once');
select is((select count(*)::int from public.expense_types), 0, 'a token whose session was ended reads nothing');

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-0000000005b1');
select is(private.signed_in_user(), '00000000-0000-0000-0000-00000000000b'::uuid, 'ending one user''s session leaves other users signed in');
select throws_ok($$ select private.disable_user('third@example.com') $$, '42501', null, 'a signed-in user cannot disable anyone');

-- Disabling a user.
reset role;
select private.disable_user('Third@Example.com');
select is((select count(*)::int from auth.sessions where user_id = '00000000-0000-0000-0000-00000000000c'), 0, 'disabling ends every session of the user');
select ok((select banned_until > now() + interval '50 years' from auth.users where id = '00000000-0000-0000-0000-00000000000c'), 'disabling blocks signing in again');

insert into auth.sessions (id, user_id) values ('00000000-0000-0000-0000-0000000005c2', '00000000-0000-0000-0000-00000000000c');
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-0000000005c2');
select is(pg_temp.refusal('select private.signed_in_user()') ->> 'code', 'session_ended', 'a disabled user is refused even with a live session');

reset role;
select private.enable_user('third@example.com');
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-0000000005c2');
select is(private.signed_in_user(), '00000000-0000-0000-0000-00000000000c'::uuid, 'an enabled user is signed in again');
reset role;
select is((select banned_until from auth.users where id = '00000000-0000-0000-0000-00000000000c'), null, 'enabling lifts the sign-in block');

-- Time zones.
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-0000000005b1');
select public.set_time_zone('Pacific/Kiritimati');
select is(
  pg_temp.refusal($$ select public.set_time_zone('Mars/Olympus') $$),
  '{"code": "invalid", "errors": [{"code": "unknown_time_zone", "field": "time_zone", "params": {}}]}'::jsonb,
  'an unknown time zone is refused');
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-0000000005c2');
select public.set_time_zone('Pacific/Pago_Pago');
reset role;
select ok(
  private.today_for('00000000-0000-0000-0000-00000000000b') - private.today_for('00000000-0000-0000-0000-00000000000c') between 1 and 2,
  'today is the date in the user''s own time zone');
select is(private.today_for('00000000-0000-0000-0000-00000000000a'), current_date, 'a user without a time zone uses UTC');

-- Months named after the month they end in.
select is(private.month_of('2026-12-24', 1), '2026-12-01'::date, 'with start day 1 a day is in its calendar month');
select is(private.month_of('2026-11-25', 25), '2026-12-01'::date, 'with start day 25, 25 November is in December');
select is(private.month_of('2026-12-24', 25), '2026-12-01'::date, 'with start day 25, 24 December is still in December');
select is(private.month_of('2026-12-28', 25), '2027-01-01'::date, 'with start day 25, 28 December is in January of the next year');
select is(
  (select first_day || ' ' || last_day from private.month_bounds('2026-12-01', 25)),
  '2026-11-25 2026-12-24', 'December from start day 25 runs from 25 November to 24 December');
select is(
  (select first_day || ' ' || last_day from private.month_bounds('2027-02-01', 1)),
  '2027-02-01 2027-02-28', 'February from start day 1 is the calendar month');
select is(private.due_in_month('2027-03-01', 25, 30), '2027-02-28'::date, 'a day 30 bill in a month starting on the 25th falls on 28 February');
select is(private.due_in_month('2026-12-01', 25, 5), '2026-12-05'::date, 'a day 5 bill falls in the month''s second calendar month');

select * from finish();
rollback;
