begin;

create extension if not exists pgtap with schema extensions;

select plan(31);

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

insert into auth.users (id, email) values
  ('00000000-0000-0000-0000-00000000000a', 'first@example.com'),
  ('00000000-0000-0000-0000-00000000000b', 'second@example.com'),
  ('00000000-0000-0000-0000-00000000000c', 'third@example.com');
insert into auth.sessions (id, user_id) select id, id from auth.users where id::text like '00000000-0000-0000-0000-%';
update public.profiles set month_start_day = 25, time_zone = 'Europe/Helsinki' where id = '00000000-0000-0000-0000-00000000000a';

-- Made-up figures in the shape of the design draft's December, a month that starts on the 25th.
insert into public.expense_types (id, user_id, name, colour, is_indulgence) values
  ('00000000-0000-0000-0000-0000000000a1', '00000000-0000-0000-0000-00000000000a', 'Home', 'orange', false),
  ('00000000-0000-0000-0000-0000000000a2', '00000000-0000-0000-0000-00000000000a', 'Food', 'green', false),
  ('00000000-0000-0000-0000-0000000000a3', '00000000-0000-0000-0000-00000000000a', 'Beer', 'yellow', true),
  ('00000000-0000-0000-0000-0000000000a4', '00000000-0000-0000-0000-00000000000a', 'Sport', 'blue', false),
  ('00000000-0000-0000-0000-0000000000a5', '00000000-0000-0000-0000-00000000000a', 'Phone', 'violet', false),
  ('00000000-0000-0000-0000-0000000000b1', '00000000-0000-0000-0000-00000000000b', 'Theirs', 'pink', false);

insert into public.income_sources (id, user_id, name, ended_from, created_at) values
  ('00000000-0000-0000-0000-0000000001a1', '00000000-0000-0000-0000-00000000000a', 'Salary', null, '2026-06-01'),
  ('00000000-0000-0000-0000-0000000001a2', '00000000-0000-0000-0000-00000000000a', 'Side job', null, '2026-06-02'),
  ('00000000-0000-0000-0000-0000000001a3', '00000000-0000-0000-0000-00000000000a', 'Old job', '2026-10-01', '2026-01-01');
insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents) values
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001a1', '2026-06-01', 290000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001a2', '2026-06-01', 30000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001a3', '2026-01-01', 100000);
insert into public.income_month_amounts (user_id, source_id, month, amount_cents) values
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001a2', '2026-11-01', 45000);

insert into public.recurring_expenses (id, user_id, name, type_id, amount_cents, day, first_month, last_month, next_due, deleted_at, created_at) values
  ('00000000-0000-0000-0000-0000000002a1', '00000000-0000-0000-0000-00000000000a', 'Rent', '00000000-0000-0000-0000-0000000000a1', 95000, 1, '2026-06-01', null, '2027-01-01', null, '2026-06-01'),
  ('00000000-0000-0000-0000-0000000002a2', '00000000-0000-0000-0000-00000000000a', 'Electricity', '00000000-0000-0000-0000-0000000000a1', 8500, 15, '2026-06-01', null, '2026-12-15', null, '2026-06-02'),
  ('00000000-0000-0000-0000-0000000002a3', '00000000-0000-0000-0000-00000000000a', 'Phone', '00000000-0000-0000-0000-0000000000a5', 2500, 5, '2026-06-01', null, '2026-12-05', null, '2026-06-03'),
  ('00000000-0000-0000-0000-0000000002a4', '00000000-0000-0000-0000-00000000000a', 'Gym', '00000000-0000-0000-0000-0000000000a4', 9000, 1, '2026-06-01', null, '2027-01-01', null, '2026-06-04'),
  ('00000000-0000-0000-0000-0000000002a5', '00000000-0000-0000-0000-00000000000a', 'Streaming', '00000000-0000-0000-0000-0000000000a1', 1500, 2, '2026-06-01', null, '2026-12-02', now(), '2026-06-05'),
  ('00000000-0000-0000-0000-0000000002a6', '00000000-0000-0000-0000-00000000000a', 'Old loan', '00000000-0000-0000-0000-0000000000a1', 20000, 10, '2026-06-01', '2026-11-01', '2026-12-10', null, '2026-06-06');

insert into public.expenses (user_id, type_id, spent_on, amount_cents, note, recurring_id, created_at) values
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a1', '2026-12-01', 95000, 'Rent', '00000000-0000-0000-0000-0000000002a1', '2026-12-01 00:05'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a4', '2026-12-01', 9000, 'Gym', '00000000-0000-0000-0000-0000000002a4', '2026-12-01 00:05'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-11-25', 4200, 'Groceries', null, '2026-11-25 18:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-11-26', 1200, null, null, '2026-11-26 12:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a3', '2026-11-27', 4800, null, null, '2026-11-27 22:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-11-28', 8600, 'Groceries', null, '2026-11-28 10:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-11-29', 3100, null, null, '2026-11-29 12:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a3', '2026-11-29', 4000, null, null, '2026-11-29 23:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-11-30', 1800, null, null, '2026-11-30 12:00'),
  ('00000000-0000-0000-0000-00000000000a', (select id from public.expense_types where user_id = '00000000-0000-0000-0000-00000000000a' and is_builtin), '2026-11-30', 27870, 'Train tickets', null, '2026-11-30 15:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-12-02', 6430, 'Groceries', null, '2026-12-02 17:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-12-03', 1250, 'Lunch', null, '2026-12-03 11:30'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a3', '2026-12-03', 800, null, null, '2026-12-03 17:30'),
  -- Outside December: the last day of November and the first day of January.
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-11-24', 50000, 'Flights', null, '2026-11-24 09:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-11-20', 400000, 'Sofa', null, '2026-11-20 09:00'),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-12-25', 30000, null, null, '2026-12-25 09:00'),
  ('00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-0000000000b1', '2026-12-01', 999900, null, null, '2026-12-01 09:00');

create temporary table december as
select private.month_view('00000000-0000-0000-0000-00000000000a', '2026-12-01', '2026-12-03') as m;

select is(
  (select m ->> 'month' || ' ' || (m ->> 'first_day') || ' ' || (m ->> 'last_day') || ' ' || (m ->> 'previous_month') || ' ' || (m ->> 'next_month') || ' ' || (m ->> 'is_current') from december),
  '2026-12-01 2026-11-25 2026-12-24 2026-11-01 2027-01-01 true', 'December runs from 25 November to 24 December');
select is((select (m -> 'income' ->> 'total_cents')::int from december), 320000, 'income is every source still running');
select is(
  (select m -> 'income' -> 'lines' from december),
  '[{"name": "Salary", "source_id": "00000000-0000-0000-0000-0000000001a1", "is_changed": false, "usual_cents": 290000, "amount_cents": 290000},
    {"name": "Side job", "source_id": "00000000-0000-0000-0000-0000000001a2", "is_changed": false, "usual_cents": 30000, "amount_cents": 30000}]'::jsonb,
  'each income source is a line');
select is((select (m -> 'recurring' ->> 'total_cents')::int from december), 115000, 'recurring is the copies made and the ones still due');
select is(
  (select jsonb_agg(line ->> 'name' || ' ' || (line ->> 'due_on') || ' ' || (line ->> 'is_paid')) from december, jsonb_array_elements(m -> 'recurring' -> 'lines') line),
  '["Gym 2026-12-01 true", "Rent 2026-12-01 true", "Phone 2026-12-05 false", "Electricity 2026-12-15 false"]'::jsonb,
  'recurring lines in date order; deleted and ended items are not due');
select is(
  (select line ->> 'colour' from december, jsonb_array_elements(m -> 'recurring' -> 'lines') line where line ->> 'name' = 'Phone'),
  'violet', 'a recurring line has its type''s colour');
select ok(
  (select (line ->> 'expense_id') is not null from december, jsonb_array_elements(m -> 'recurring' -> 'lines') line where line ->> 'name' = 'Rent'),
  'a copy made links to its expense');
select is((select (m ->> 'other_cents')::int from december), 64050, 'other is every expense that is not a recurring copy');
select is((select (m ->> 'spent_cents')::int from december), 179050, 'spent is recurring and other together');
select is((select (m ->> 'left_cents')::int from december), 140950, 'left is income less spent');
select is((select (m ->> 'spent_share')::numeric from december), 0.5595, 'the share of income spent');
select is((select (m ->> 'days_left')::int from december), 21, 'on 3 December, 21 days are left');
select is((select (m ->> 'daily_cents')::int from december), 6700, 'about 67 euros a day, in whole euros');
select is(
  (select jsonb_agg(t ->> 'name' || ' ' || (t ->> 'spent_cents') || ' ' || (t ->> 'share_of_largest')) from december, jsonb_array_elements(m -> 'by_type') t),
  '["Home 103500 1.0000", "Other 27870 0.2693", "Food 26580 0.2568", "Beer 9600 0.0928", "Sport 9000 0.0870", "Phone 2500 0.0242"]'::jsonb,
  'types by what they cost this month, recurring still due included');
select is((select jsonb_array_length(m -> 'days') from december), 30, 'every day of the month is listed');
select is(
  (select m -> 'days' -> 0 from december),
  '{"day": "2026-11-25", "weekday": 3, "due_cents": 0, "spent_cents": 4200}'::jsonb, 'the first day is a Wednesday');
select is(
  (select jsonb_agg(d ->> 'day' || ' ' || (d ->> 'spent_cents') || ' ' || (d ->> 'due_cents')) from december, jsonb_array_elements(m -> 'days') d
   where d ->> 'day' in ('2026-12-01', '2026-12-05', '2026-12-15')),
  '["2026-12-01 104000 0", "2026-12-05 0 2500", "2026-12-15 0 8500"]'::jsonb, 'days show what was spent and what is still due');
select is((select jsonb_array_length(m -> 'expenses') from december), 13, 'every expense of the month is listed');
select is(
  (select jsonb_agg(e ->> 'spent_on' || ' ' || (e ->> 'amount_cents') || ' ' || coalesce(e ->> 'note', '-') || ' ' || (e ->> 'is_recurring'))
   from (select e from december, jsonb_array_elements(m -> 'expenses') e limit 3) first),
  '["2026-12-03 800 - false", "2026-12-03 1250 Lunch false", "2026-12-02 6430 Groceries false"]'::jsonb, 'newest expenses first');
select is((select m -> 'setup' from december), '{"has_income": true, "has_expense": true, "has_recurring": true}'::jsonb, 'nothing left to set up');

create temporary table january as
select private.month_view('00000000-0000-0000-0000-00000000000a', '2027-01-01', '2026-12-03') as m;
select is(
  (select (m ->> 'is_current') || ' ' || coalesce(m ->> 'days_left', '-') || ' ' || coalesce(m ->> 'daily_cents', '-') from january),
  'false - -', 'days left and a daily amount belong to the current month only');
select is(
  (select jsonb_agg(line ->> 'name' || ' ' || (line ->> 'due_on')) from january, jsonb_array_elements(m -> 'recurring' -> 'lines') line),
  '["Gym 2027-01-01", "Rent 2027-01-01", "Phone 2027-01-05", "Electricity 2027-01-15"]'::jsonb, 'a coming month shows every recurring item as due');
select is((select (m ->> 'other_cents')::int from january), 30000, 'a coming month counts what is already entered for it');

create temporary table november as
select private.month_view('00000000-0000-0000-0000-00000000000a', '2026-11-01', '2026-12-03') as m;
select is((select (m ->> 'left_cents')::int from november), -115000, 'an overspent month is negative');
select is(
  (select line ->> 'amount_cents' || ' ' || (line ->> 'usual_cents') || ' ' || (line ->> 'is_changed') from november, jsonb_array_elements(m -> 'income' -> 'lines') line where line ->> 'name' = 'Side job'),
  '45000 30000 true', 'a month''s own income amount is marked as changed');
select is((select jsonb_array_length(m -> 'recurring' -> 'lines') from november), 0, 'a past month shows only copies that were made');

create temporary table empty as
select private.month_view('00000000-0000-0000-0000-00000000000c', '2026-12-01', '2026-12-03') as m;
select is(
  (select jsonb_build_object('income', m -> 'income', 'recurring', m -> 'recurring', 'left', m -> 'left_cents', 'share', m -> 'spent_share', 'types', m -> 'by_type', 'expenses', m -> 'expenses', 'setup', m -> 'setup') from empty),
  '{"income": {"lines": [], "total_cents": 0}, "recurring": {"lines": [], "total_cents": 0}, "left": 0, "share": null, "types": [], "expenses": [], "setup": {"has_income": false, "has_expense": false, "has_recurring": false}}'::jsonb,
  'a new user''s month is empty');

set local role authenticated;
set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000b", "session_id": "00000000-0000-0000-0000-00000000000b", "role": "authenticated"}';
select is((public.get_month('2026-12-01') ->> 'other_cents')::int, 999900, 'a user sees only their own expenses');
select is(public.get_month() ->> 'month', private.current_month('00000000-0000-0000-0000-00000000000b')::text, 'without a month, the current month');
select is(
  pg_temp.refusal($$ select public.get_month('infinity') $$),
  '{"code": "invalid", "errors": [{"code": "not_a_date", "field": "month", "params": {}}]}'::jsonb,
  'a month without an end is refused');

set local role anon;
select throws_ok($$ select public.get_month() $$, '42501', null, 'a signed-out caller cannot read a month');

select * from finish();
rollback;
