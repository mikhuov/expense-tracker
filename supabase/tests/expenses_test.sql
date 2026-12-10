begin;

create extension if not exists pgtap with schema extensions;

select plan(18);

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

create function pg_temp.sign_in_as(user_id uuid) returns void
language sql
as $$
  select set_config('role', 'authenticated', true),
    set_config('request.jwt.claims', jsonb_build_object('sub', user_id, 'session_id', user_id, 'role', 'authenticated')::text, true);
$$;

insert into auth.users (id, email) values
  ('00000000-0000-0000-0000-00000000000a', 'first@example.com'),
  ('00000000-0000-0000-0000-00000000000b', 'second@example.com');
insert into auth.sessions (id, user_id) select id, id from auth.users where id::text like '00000000-0000-0000-0000-%';

insert into public.expense_types (id, user_id, name) values
  ('00000000-0000-0000-0000-0000000000a1', '00000000-0000-0000-0000-00000000000a', 'Food'),
  ('00000000-0000-0000-0000-0000000000b1', '00000000-0000-0000-0000-00000000000b', 'Theirs');
insert into public.expenses (id, user_id, type_id, spent_on, amount_cents) values
  ('00000000-0000-0000-0000-000000000eb1', '00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-0000000000b1', '2026-12-01', 4200);

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');

select public.add_expense('00000000-0000-0000-0000-000000000e01', 846, '00000000-0000-0000-0000-0000000000a1', '2026-12-09', '  Lunch  ');
select is(
  (select amount_cents || ' ' || spent_on || ' ' || note from public.expenses where id = '00000000-0000-0000-0000-000000000e01'),
  '846 2026-12-09 Lunch', 'an expense is stored on the date it was given, with its note trimmed');

select public.add_expense('00000000-0000-0000-0000-000000000e01', 846, '00000000-0000-0000-0000-0000000000a1', '2026-12-09', 'Lunch');
select is((select count(*)::int from public.expenses where id = '00000000-0000-0000-0000-000000000e01'), 1, 'sending the same expense again stores it once');

select public.add_expense('00000000-0000-0000-0000-000000000e02', 100, '00000000-0000-0000-0000-0000000000a1', current_date + 1, '   ');
select is(
  (select note from public.expenses where id = '00000000-0000-0000-0000-000000000e02'), null,
  'a blank note is no note, and tomorrow is allowed for a user ahead of the server');

select is(
  pg_temp.refusal($$ select public.add_expense('00000000-0000-0000-0000-000000000e03', 25000000, '00000000-0000-0000-0000-0000000000a1', '2031-01-01', null) $$),
  '{"code": "invalid", "errors": [{"code": "too_large", "field": "amount_cents", "params": {"max_cents": 10000000}}, {"code": "in_future", "field": "spent_on", "params": {}}]}'::jsonb,
  'every problem with an expense comes back at once');
select is(
  pg_temp.refusal(format('select public.add_expense(%L, 100, %L, %L, null)', '00000000-0000-0000-0000-000000000e03', '00000000-0000-0000-0000-0000000000a1', current_date + 2)) -> 'errors' -> 0 ->> 'code',
  'in_future', 'the day after tomorrow is in the future');
select is(
  pg_temp.refusal($$ select public.add_expense('00000000-0000-0000-0000-000000000e03', 0, '00000000-0000-0000-0000-0000000000a1', '2026-12-01', null) $$) -> 'errors' -> 0 ->> 'code',
  'not_positive', 'an amount of zero is refused');
select is(
  pg_temp.refusal($$ select public.add_expense('00000000-0000-0000-0000-000000000e03', 10000001, '00000000-0000-0000-0000-0000000000a1', '2026-12-01', null) $$) -> 'errors' -> 0 -> 'params',
  '{"max_cents": 10000000}'::jsonb, 'one cent over the most is refused with the most allowed');
select is(
  pg_temp.refusal($$ select public.add_expense('00000000-0000-0000-0000-000000000e03', 100, '00000000-0000-0000-0000-0000000000a1', '-infinity', null) $$),
  '{"code": "invalid", "errors": [{"code": "not_a_date", "field": "spent_on", "params": {}}]}'::jsonb,
  'a date without an end is not a date');
select lives_ok(
  $$ select public.add_expense('00000000-0000-0000-0000-000000000e04', 10000000, '00000000-0000-0000-0000-0000000000a1', '2026-12-01', null) $$,
  'the most allowed is accepted');
select is(
  pg_temp.refusal(format('select public.add_expense(%L, 100, %L, %L, %L)', '00000000-0000-0000-0000-000000000e03', '00000000-0000-0000-0000-0000000000a1', '2026-12-01', repeat('n', 201))),
  '{"code": "invalid", "errors": [{"code": "too_long", "field": "note", "params": {"max": 200}}]}'::jsonb,
  'a note longer than 200 characters is refused');
select is(
  pg_temp.refusal($$ select public.add_expense('00000000-0000-0000-0000-000000000e03', null, '00000000-0000-0000-0000-0000000000b1', null, null) $$),
  '{"code": "invalid", "errors": [{"code": "required", "field": "amount_cents", "params": {}}, {"code": "not_found", "field": "type_id", "params": {}}, {"code": "required", "field": "spent_on", "params": {}}]}'::jsonb,
  'a missing amount and date are required, and another user''s type does not exist');

select public.update_expense('00000000-0000-0000-0000-000000000e01', 1235, '00000000-0000-0000-0000-0000000000a1', '2026-12-08', null);
select is(
  (select amount_cents || ' ' || spent_on || ' ' || coalesce(note, '-') from public.expenses where id = '00000000-0000-0000-0000-000000000e01'),
  '1235 2026-12-08 -', 'an expense can be changed');
select is(
  pg_temp.refusal($$ select public.update_expense('00000000-0000-0000-0000-000000000eb1', 1, '00000000-0000-0000-0000-0000000000a1', '2026-12-01', null) $$) ->> 'code',
  'not_found', 'another user''s expense cannot be changed');

select public.delete_expense('00000000-0000-0000-0000-000000000e01');
select lives_ok($$ select public.delete_expense('00000000-0000-0000-0000-000000000e01') $$, 'deleting an expense that is already gone succeeds');
select is((select count(*)::int from public.expenses where id = '00000000-0000-0000-0000-000000000e01'), 0, 'a deleted expense is gone');
select public.delete_expense('00000000-0000-0000-0000-000000000eb1');
select public.add_expense('00000000-0000-0000-0000-000000000eb1', 1, '00000000-0000-0000-0000-0000000000a1', '2026-12-01', null);
reset role;
select is(
  (select user_id || ' ' || amount_cents from public.expenses where id = '00000000-0000-0000-0000-000000000eb1'),
  '00000000-0000-0000-0000-00000000000b 4200', 'another user''s expense is neither deleted nor overwritten');

select set_config('role', 'anon', true);
select throws_ok(
  $$ select public.add_expense('00000000-0000-0000-0000-000000000e05', 100, '00000000-0000-0000-0000-0000000000a1', '2026-12-01', null) $$,
  '42501', null, 'a signed-out caller cannot add an expense');

reset role;
update public.profiles set time_zone = 'Pacific/Kiritimati' where id = '00000000-0000-0000-0000-00000000000a';
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');
select lives_ok(
  format('select public.add_expense(%L, 100, %L, %L, null)', '00000000-0000-0000-0000-000000000e06', '00000000-0000-0000-0000-0000000000a1', private.today_for('00000000-0000-0000-0000-00000000000a') + 1),
  'tomorrow is counted from the user''s own today');

select * from finish();
rollback;
