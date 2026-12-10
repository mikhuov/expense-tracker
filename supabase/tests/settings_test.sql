begin;

create extension if not exists pgtap with schema extensions;

select plan(10);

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

insert into auth.users (id, email) values ('00000000-0000-0000-0000-00000000000a', 'first@example.com');
insert into auth.sessions (id, user_id) values ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-00000000000a');

set local role authenticated;
set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000a", "session_id": "00000000-0000-0000-0000-00000000000a", "role": "authenticated"}';

select public.set_month_start_day(25);
select is((select month_start_day from public.profiles)::int, 25, 'the month can start on the 25th');
select is(
  private.current_month('00000000-0000-0000-0000-00000000000a'),
  private.month_of(private.today_for('00000000-0000-0000-0000-00000000000a'), 25),
  'the current month follows the start day');
select is(
  pg_temp.refusal($$ select public.set_month_start_day(29) $$),
  '{"code": "invalid", "errors": [{"code": "out_of_range", "field": "day", "params": {"max": 28, "min": 1}}]}'::jsonb,
  'a start day past the 28th is refused, since not every month has it');
select is(pg_temp.refusal($$ select public.set_month_start_day(0) $$) -> 'errors' -> 0 ->> 'code', 'out_of_range', 'a start day of 0 is refused');
select is(pg_temp.refusal($$ select public.set_month_start_day(null) $$) -> 'errors' -> 0 ->> 'code', 'required', 'a start day is required');

-- A new start day can rename the current month: amounts set "this month" under the old day may now sit in a
-- month that has not begun. The helper is tested with fixed months; the real call depends on today's date.
reset role;
insert into public.income_sources (id, user_id, name, ended_from) values
  ('00000000-0000-0000-0000-0000000001b1', '00000000-0000-0000-0000-00000000000a', 'New job', null),
  ('00000000-0000-0000-0000-0000000001b2', '00000000-0000-0000-0000-00000000000a', 'Salary', null),
  ('00000000-0000-0000-0000-0000000001b3', '00000000-0000-0000-0000-00000000000a', 'Old gig', '2027-01-01');
insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents) values
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001b1', '2027-01-01', 300000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001b2', '2026-06-01', 290000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001b2', '2027-01-01', 310000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001b3', '2026-06-01', 50000);
select private.move_income_to_current_month('00000000-0000-0000-0000-00000000000a', '2026-12-01');

select results_eq(
  $$ select from_month, amount_cents from public.income_usual_amounts where source_id = '00000000-0000-0000-0000-0000000001b1' $$,
  $$ values ('2026-12-01'::date, 300000::integer) $$,
  'a usual amount set in a month that has not begun counts from the current month');
select results_eq(
  $$ select from_month, amount_cents from public.income_usual_amounts where source_id = '00000000-0000-0000-0000-0000000001b2' order by from_month $$,
  $$ values ('2026-06-01'::date, 290000::integer), ('2026-12-01'::date, 310000::integer) $$,
  'a raise set in a month that has not begun counts from the current month, earlier months keep theirs');
select is(
  (select ended_from from public.income_sources where id = '00000000-0000-0000-0000-0000000001b3'),
  '2026-12-01'::date,
  'a source ended from a month that has not begun ends from the current month');

insert into auth.users (id, email) values ('00000000-0000-0000-0000-00000000000b', 'second@example.com');
insert into auth.sessions (id, user_id) values ('00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-00000000000b');
set local role authenticated;
set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000b", "session_id": "00000000-0000-0000-0000-00000000000b", "role": "authenticated"}';
create temporary table today_b as select private.today_for('00000000-0000-0000-0000-00000000000b') as today;
-- A start day on or before today makes the current month the next calendar month; the 1st brings it back.
select public.set_month_start_day(greatest(2, least(28, extract(day from (select today from today_b))::int)));
select public.create_income_source('Salary', 300000);
select public.set_month_start_day(1);
select case
  when extract(day from (select today from today_b)) >= 2 then
    is(public.get_income_sources() -> 'usual_total_cents', '300000'::jsonb, 'a source added just before the start day moved back still counts this month')
  else skip('on the 1st no start day moves the current month', 1)
end;

set local role anon;
select throws_ok($$ select public.set_month_start_day(1) $$, '42501', null, 'a signed-out caller cannot change the start day');

select * from finish();
rollback;
