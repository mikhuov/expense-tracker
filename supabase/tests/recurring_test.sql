begin;

create extension if not exists pgtap with schema extensions;

select plan(35);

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
  ('00000000-0000-0000-0000-0000000000a1', '00000000-0000-0000-0000-00000000000a', 'Home'),
  ('00000000-0000-0000-0000-0000000000b1', '00000000-0000-0000-0000-00000000000b', 'Theirs');

-- When the first copy falls, on 10 December 2026 with the month starting on the 1st.
select is(private.first_due(1, 20, null, '2026-12-10'), '2026-12-20'::date, 'a day later this month is the first copy');
select is(private.first_due(1, 10, null, '2026-12-10'), '2026-12-10'::date, 'today is the first copy');
select is(
  pg_temp.refusal($$ select private.first_due(1, 5, null, '2026-12-10') $$),
  '{"code": "invalid", "errors": [{"code": "already_due", "field": "day", "params": {"month": "2026-12-01", "due_on": "2026-12-05"}}]}'::jsonb,
  'a day that has passed asks whether this month gets a copy');
select is(private.first_due(1, 5, true, '2026-12-10'), '2026-12-05'::date, 'a passed day this month is copied when asked');
select is(private.first_due(1, 5, false, '2026-12-10'), '2027-01-05'::date, 'a passed day otherwise starts next month');
select is(private.first_due(25, 30, false, '2026-12-10'), '2026-12-30'::date, 'with start day 25, January''s day 30 falls on 30 December');

-- The hourly job.
create temporary table rent as select gen_random_uuid() as id;
insert into public.recurring_expenses (id, user_id, name, type_id, amount_cents, day, first_month, next_due)
values ((select id from rent), '00000000-0000-0000-0000-00000000000a', 'Rent', '00000000-0000-0000-0000-0000000000a1', 90000, 15, '2026-10-01', '2026-10-15');

select private.make_due_copies((select id from rent), '2026-11-20');
select is(
  (select string_agg(spent_on || ' ' || amount_cents || ' ' || note, ', ' order by spent_on) from public.expenses where recurring_id = (select id from rent)),
  '2026-10-15 90000 Rent, 2026-11-15 90000 Rent', 'months the job missed each get one copy');
select is((select next_due from public.recurring_expenses where id = (select id from rent)), '2026-12-15'::date, 'the next copy is due next month');

delete from public.expenses where recurring_id = (select id from rent) and spent_on = '2026-11-15';
select private.make_due_copies((select id from rent), '2026-11-30');
select is((select count(*)::int from public.expenses where recurring_id = (select id from rent)), 1, 'a copy the user deleted is not made again');

update public.profiles set month_start_day = 25 where id = '00000000-0000-0000-0000-00000000000a';
create temporary table phone as select gen_random_uuid() as id;
insert into public.recurring_expenses (id, user_id, name, type_id, amount_cents, day, first_month, last_month, next_due)
values ((select id from phone), '00000000-0000-0000-0000-00000000000a', 'Phone', '00000000-0000-0000-0000-0000000000a1', 2000, 30, '2027-02-01', '2027-03-01', '2027-01-30');
select private.make_due_copies((select id from phone), '2027-05-01');
select is(
  (select string_agg(spent_on::text, ', ' order by spent_on) from public.expenses where recurring_id = (select id from phone)),
  '2027-01-30, 2027-02-28', 'copies stop after the last month, February and day 30 included');
update public.profiles set month_start_day = 1 where id = '00000000-0000-0000-0000-00000000000a';

create temporary table gym as select gen_random_uuid() as id;
insert into public.recurring_expenses (id, user_id, name, type_id, amount_cents, day, first_month, next_due, deleted_at)
values ((select id from gym), '00000000-0000-0000-0000-00000000000a', 'Gym', '00000000-0000-0000-0000-0000000000a1', 3000, 1, '2026-01-01', '2026-01-01', now());
update public.recurring_expenses set next_due = private.today_for(user_id) where id = (select id from rent);
select private.add_due_recurring_expenses();
select is((select count(*)::int from public.expenses where recurring_id = (select id from gym)), 0, 'a deleted item makes no copies');
select is(
  (select count(*)::int from public.expenses where recurring_id = (select id from rent) and spent_on = private.today_for(user_id)), 1,
  'the job makes the copies due today');
select is(
  (select count(*)::int from cron.job where jobname = 'add-due-recurring-expenses' and schedule = '5 * * * *'), 1,
  'the job runs five minutes past every hour');

-- Changing an item, on 10 December 2026.
create temporary table loan as select gen_random_uuid() as id;
insert into public.recurring_expenses (id, user_id, name, type_id, amount_cents, day, first_month, last_month, next_due)
values ((select id from loan), '00000000-0000-0000-0000-00000000000a', 'Loan', '00000000-0000-0000-0000-0000000000a1', 10000, 5, '2026-06-01', '2026-08-01', '2026-09-05');
insert into public.expenses (user_id, type_id, spent_on, amount_cents, note, recurring_id)
select '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a1', month::date + 4, 10000, 'Loan', (select id from loan)
from generate_series('2026-06-01'::date, '2026-08-01', interval '1 month') as month;
select is(
  pg_temp.refusal(format('select private.change_recurring(%L, %L, %L, 10000, %L, 5, %L, null, %L)',
    '00000000-0000-0000-0000-00000000000a', (select id from loan), 'Loan', '00000000-0000-0000-0000-0000000000a1', '2027-03-01', '2026-12-10')) -> 'errors' -> 0 ->> 'code',
  'already_due', 'extending an ended item asks about this month, as for a new item');
select private.change_recurring('00000000-0000-0000-0000-00000000000a', (select id from loan), 'Loan', 10000, '00000000-0000-0000-0000-0000000000a1', 5, '2027-03-01', false, '2026-12-10');
select is(
  (select string_agg(spent_on::text, ', ' order by spent_on) from public.expenses where recurring_id = (select id from loan)),
  '2026-06-05, 2026-07-05, 2026-08-05', 'extending an ended item does not fill in the months in between');
select is((select next_due from public.recurring_expenses where id = (select id from loan)), '2027-01-05'::date, 'an extended item continues next month');

create temporary table paper as select gen_random_uuid() as id;
insert into public.recurring_expenses (id, user_id, name, type_id, amount_cents, day, first_month, last_month, next_due)
values ((select id from paper), '00000000-0000-0000-0000-00000000000a', 'Paper', '00000000-0000-0000-0000-0000000000a1', 500, 20, '2026-12-01', '2026-12-01', '2026-12-20');
select is(
  pg_temp.refusal(format('select private.change_recurring(%L, %L, %L, 500, %L, 5, %L, false, %L)',
    '00000000-0000-0000-0000-00000000000a', (select id from paper), 'Paper', '00000000-0000-0000-0000-0000000000a1', '2026-12-01', '2026-12-10')) -> 'errors',
  '[{"code": "before_first", "field": "last_month", "params": {}}]'::jsonb,
  'moving the day cannot push the first copy past an unchanged last month');

-- Creating, changing and deleting.
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');
create temporary table internet as
select public.create_recurring('Internet', 3990, '00000000-0000-0000-0000-0000000000a1',
  extract(day from private.today_for('00000000-0000-0000-0000-00000000000a'))::int, null, null) as id;
select is(
  (select count(*)::int from public.expenses
   where recurring_id = (select id from internet) and spent_on = private.today_for(user_id) and amount_cents = 3990 and note = 'Internet'),
  1, 'an item due today is copied at once');
select is(
  (select next_due from public.recurring_expenses where id = (select id from internet)),
  (private.today_for('00000000-0000-0000-0000-00000000000a') + interval '1 month')::date, 'and its next copy is next month');

select public.update_recurring((select id from internet), 'Internet', 4490, '00000000-0000-0000-0000-0000000000a1', 1, null, null);
select is(
  (select next_due from public.recurring_expenses where id = (select id from internet)),
  (private.current_month('00000000-0000-0000-0000-00000000000a') + interval '1 month')::date,
  'moving the day after this month''s copy was made starts next month');
select is(
  (select amount_cents from public.expenses where recurring_id = (select id from internet)), 3990,
  'changing an item leaves the copies already made');

select is(
  pg_temp.refusal($$ select public.create_recurring(' ', 0, '00000000-0000-0000-0000-0000000000b1', 32, null, null) $$),
  '{"code": "invalid", "errors": [{"code": "required", "field": "name", "params": {}}, {"code": "not_positive", "field": "amount_cents", "params": {}}, {"code": "not_found", "field": "type_id", "params": {}}, {"code": "out_of_range", "field": "day", "params": {"max": 31, "min": 1}}]}'::jsonb,
  'every problem with an item comes back at once');
select is(
  pg_temp.refusal(format('select public.create_recurring(%L, 100, %L, 1, %L, null)', 'Paper', '00000000-0000-0000-0000-0000000000a1',
    private.current_month('00000000-0000-0000-0000-00000000000a') - interval '1 month')) -> 'errors',
  '[{"code": "before_first", "field": "last_month", "params": {}}]'::jsonb,
  'the last month cannot come before the first copy');
select is(
  pg_temp.refusal(format('select public.update_recurring(%L, %L, 4490, %L, 1, %L, null)', (select id from internet), 'Internet',
    '00000000-0000-0000-0000-0000000000a1', private.current_month('00000000-0000-0000-0000-00000000000a') - interval '1 month')) -> 'errors',
  '[{"code": "before_first", "field": "last_month", "params": {}}]'::jsonb,
  'the last month cannot come before the month of the first copy made');
select lives_ok(
  format('select public.update_recurring(%L, %L, 4490, %L, 1, %L, null)', (select id from internet), 'Internet',
    '00000000-0000-0000-0000-0000000000a1', private.current_month('00000000-0000-0000-0000-00000000000a')),
  'the month whose copy was already made can be the last');
select throws_ok(
  format('select private.make_due_copies(%L, %L)', (select id from internet), '2099-01-01'),
  '42501', null, 'a user cannot make copies ahead of time');
select throws_ok(
  format('select private.change_recurring(%L, %L, %L, 1, %L, 1, null, null, %L)', '00000000-0000-0000-0000-00000000000a',
    (select id from internet), 'Internet', '00000000-0000-0000-0000-0000000000a1', '2099-01-01'),
  '42501', null, 'a user cannot change an item as of another day');
reset role;
select private.make_due_copies((select id from internet), (private.current_month('00000000-0000-0000-0000-00000000000a') + interval '3 months')::date);
select is((select count(*)::int from public.expenses where recurring_id = (select id from internet)), 1, 'no copies come after the last month');
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');

select public.delete_recurring((select id from internet));
select is((select deleted_at is not null from public.recurring_expenses where id = (select id from internet)), true, 'a deleted item stops');
select is((select count(*)::int from public.expenses where recurring_id = (select id from internet)), 1, 'a deleted item keeps its copies');
select is(pg_temp.refusal(format('select public.delete_recurring(%L)', (select id from internet))) ->> 'code', 'not_found', 'a deleted item is gone');

create temporary table snacks as select public.create_type('Snacks', 'green', false) as id;
create temporary table chips as
select public.create_recurring('Chips', 500, (select id from snacks), 28, null, false) as id;
select public.delete_type((select id from snacks));
select is(
  (select t.is_builtin from public.recurring_expenses r join public.expense_types t on t.id = r.type_id where r.id = (select id from chips)),
  true, 'an item whose type is deleted moves to Other');

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000b');
select is((select count(*)::int from public.recurring_expenses), 0, 'a user cannot read another user''s items');
select is(
  pg_temp.refusal(format('select public.update_recurring(%L, %L, 1, %L, 1, null, null)', (select id from chips), 'Mine', '00000000-0000-0000-0000-0000000000b1')) ->> 'code',
  'not_found', 'another user''s item cannot be changed');

select set_config('role', 'anon', true);
select throws_ok(
  $$ select public.create_recurring('Rent', 1, '00000000-0000-0000-0000-0000000000a1', 1, null, null) $$,
  '42501', null, 'a signed-out caller cannot add an item');

select * from finish();
rollback;
