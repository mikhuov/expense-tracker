begin;

create extension if not exists pgtap with schema extensions;

select plan(31);

insert into auth.users (id, email) values
  ('00000000-0000-0000-0000-00000000000a', 'first@example.com'),
  ('00000000-0000-0000-0000-00000000000b', 'second@example.com'),
  ('00000000-0000-0000-0000-00000000000c', 'third@example.com'),
  ('00000000-0000-0000-0000-00000000000d', 'fourth@example.com'),
  ('00000000-0000-0000-0000-00000000000e', 'fifth@example.com'),
  ('00000000-0000-0000-0000-00000000000f', 'sixth@example.com');

-- Each test user has a live session whose id matches the user's.
insert into auth.sessions (id, user_id) select id, id from auth.users where id::text like '00000000-0000-0000-0000-%';

insert into public.expense_types (id, user_id, name, is_indulgence) values
  ('00000000-0000-0000-0000-0000000000a1', '00000000-0000-0000-0000-00000000000a', 'Groceries', false),
  ('00000000-0000-0000-0000-0000000000a2', '00000000-0000-0000-0000-00000000000a', 'Records', true),
  ('00000000-0000-0000-0000-0000000000b1', '00000000-0000-0000-0000-00000000000b', 'Groceries', false),
  ('00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-00000000000c', 'Coffee', true),
  ('00000000-0000-0000-0000-0000000001d1', '00000000-0000-0000-0000-00000000000d', 'Everything', false),
  ('00000000-0000-0000-0000-0000000001e1', '00000000-0000-0000-0000-00000000000e', 'Everything', false),
  ('00000000-0000-0000-0000-0000000001f1', '00000000-0000-0000-0000-00000000000f', 'Everything', false);

-- First user, Groceries: 300 € a month for eighteen months, bought on the 1st, then 450 € in November 2026.
insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a1', month::date, 30000
from generate_series('2025-05-01'::date, '2026-10-01', interval '1 month') as month;

insert into public.expenses (user_id, type_id, spent_on, amount_cents) values
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a1', '2026-11-01', 45000);

-- First user, Records: 10 € on the 5th, 15th and 25th from May to July, then rising, with one November purchase.
insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', (month + day * interval '1 day')::date, 1000
from generate_series('2026-05-01'::date, '2026-07-01', interval '1 month') as month, unnest(array[4, 14, 24]) as day;

insert into public.expenses (user_id, type_id, spent_on, amount_cents) values
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-08-05', 2000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-08-15', 1500),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-08-25', 1500),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-09-05', 2000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-09-15', 2000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-09-25', 2000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-10-05', 3000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-10-15', 2000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-10-25', 2000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-11-28', 9000);

-- Every user's income is one salary source.
insert into public.income_sources (id, user_id, name)
select id, id, 'Salary' from auth.users where id::text like '00000000-0000-0000-0000-%';

insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents) values
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-00000000000a', '2026-04-01', 200000);

-- Second user: a single large month that must never show up for the first user.
insert into public.expenses (user_id, type_id, spent_on, amount_cents) values
  ('00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-0000000000b1', '2026-11-10', 999900);

-- Third user, Coffee: every day for six months, then only on Fridays in November 2026.
insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-0000000000c1', day::date, 300
from generate_series('2026-05-01'::date, '2026-10-31', interval '1 day') as day;

insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-0000000000c1', day::date, 300
from generate_series('2026-11-06'::date, '2026-11-27', interval '7 days') as day, generate_series(1, 2);

insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents) values
  ('00000000-0000-0000-0000-00000000000c', '00000000-0000-0000-0000-00000000000c', '2026-11-01', 1000);

-- Three users, each tipping into "tight" in November 2026 through exactly one rule, with 2000 € income a month.
-- Fourth: left over alternates 1100 and 1000 €, then falls to 400 €, under half of the usual 1050 €.
-- Fifth: 500 € spent every month; income drops to 1600 €, under 85 % of the usual.
-- Sixth: left over slides 1500, 1300, 1100, 900 €, three falls that took more than a quarter off.
insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents)
select user_id, user_id, '2026-04-01', 200000
from unnest(array['00000000-0000-0000-0000-00000000000d', '00000000-0000-0000-0000-00000000000e', '00000000-0000-0000-0000-00000000000f']::uuid[]) as user_id;

insert into public.income_month_amounts (user_id, source_id, month, amount_cents) values
  ('00000000-0000-0000-0000-00000000000e', '00000000-0000-0000-0000-00000000000e', '2026-11-01', 160000);

insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000d', '00000000-0000-0000-0000-0000000001d1', month::date,
  case when month = '2026-11-01' then 160000 when extract(month from month)::int % 2 = 0 then 90000 else 100000 end
from generate_series('2026-04-01'::date, '2026-11-01', interval '1 month') as month;

insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000e', '00000000-0000-0000-0000-0000000001e1', month::date, 50000
from generate_series('2026-04-01'::date, '2026-11-01', interval '1 month') as month;

insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000f', '00000000-0000-0000-0000-0000000001f1', month::date,
  case month when '2026-09-01' then 70000 when '2026-10-01' then 90000 when '2026-11-01' then 110000 else 50000 end
from generate_series('2026-04-01'::date, '2026-11-01', interval '1 month') as month;

select throws_ok(
  $$ insert into public.expense_types (user_id, name) values ('00000000-0000-0000-0000-00000000000a', '0') $$,
  '23514', null, 'a type name needs at least one letter'
);

create function pg_temp.finding(kind text, type text) returns jsonb language sql as $$
  select f from jsonb_array_elements(public.get_findings('2026-12-07')) f
  where f->>'kind' = kind and f->>'type' is not distinct from type
$$;

set local role anon;

select throws_ok($$ select public.get_findings() $$, '42501', null, 'a signed-out caller cannot ask for findings');
select throws_ok($$ select public.get_money_state() $$, '42501', null, 'a signed-out caller cannot ask for the money state');
select throws_ok($$ select count(*) from public.expenses $$, '42501', null, 'a signed-out caller cannot read expenses');

set local role authenticated;
set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000a", "session_id": "00000000-0000-0000-0000-00000000000a", "role": "authenticated"}';

select throws_ok(
  $$ insert into public.expense_types (user_id, name) values ('00000000-0000-0000-0000-00000000000a', 'Mine') $$,
  '42501', null, 'a user cannot create an expense type directly'
);

select throws_ok(
  $$ insert into public.income_sources (user_id, name) values ('00000000-0000-0000-0000-00000000000a', 'Bonus') $$,
  '42501', null, 'a user cannot record an income directly'
);

set local role authenticated;
set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000a", "session_id": "00000000-0000-0000-0000-00000000000a", "role": "authenticated"}';

select is((select count(*)::int from public.expenses where amount_cents = 999900), 0, 'a user cannot read another user''s expenses');

select throws_ok(
  $$ insert into public.expenses (user_id, type_id, spent_on, amount_cents)
     values ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a1', '2026-11-02', 100) $$,
  '42501', null, 'a user cannot write an expense directly'
);

select is(
  pg_temp.finding('record_high', 'Groceries')->'facts',
  '{"amount_cents": 45000, "previous_cents": 30000, "months": 19}'::jsonb,
  'a month above every earlier month is a record high'
);

select is(pg_temp.finding('above_usual', 'Groceries'), null, 'a record high is not also reported as above usual');

select is(
  pg_temp.finding('above_usual', 'Records')->'facts',
  '{"amount_cents": 9000, "usual_cents": 4000, "difference_cents": 5000}'::jsonb,
  'a month above the six before it, with too little history for a record, is above usual'
);

select is(
  pg_temp.finding('rising_streak', 'Records')->'facts',
  '{"months": 4, "amount_cents": 9000}'::jsonb,
  'four rises in a row are a streak'
);

select is(
  pg_temp.finding('dry_run', 'Records')->'facts',
  '{"days": 27, "usual_days": 9}'::jsonb,
  'an indulgence type left alone far longer than usual is a dry run'
);

select is(pg_temp.finding('dry_run', 'Groceries'), null, 'a dry run is only reported for an indulgence type');

select is((pg_temp.finding('record_high', 'Groceries')->>'is_indulgence')::boolean, false, 'a finding says when its type is not an indulgence');

select is(
  public.get_findings('2026-12-07')->0->>'key',
  '2026-11:record_high:00000000-0000-0000-0000-0000000000a1',
  'the most notable finding comes first and has a stable key'
);

select is(public.get_findings('2025-05-20'), '[]'::jsonb, 'there are no findings before a complete month exists');

select is(public.get_money_state('2026-12-07'), 'fine', 'income well above spending is fine');

select is(public.get_money_state('2020-01-01'), 'fine', 'a month without an income is fine');

set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000d", "session_id": "00000000-0000-0000-0000-00000000000d", "role": "authenticated"}';

select is(public.get_money_state('2026-11-07'), 'fine', 'a month like the six before it is fine');

select is(public.get_money_state('2026-12-07'), 'tight', 'left-over money under half of the usual is tight');

set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000e", "session_id": "00000000-0000-0000-0000-00000000000e", "role": "authenticated"}';

select is(public.get_money_state('2026-12-07'), 'tight', 'an income well below the usual is tight');

set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000f", "session_id": "00000000-0000-0000-0000-00000000000f", "role": "authenticated"}';

select is(public.get_money_state('2026-12-07'), 'tight', 'left-over money falling three months running is tight');

set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000c", "session_id": "00000000-0000-0000-0000-00000000000c", "role": "authenticated"}';

select is(
  pg_temp.finding('weekday_habit', 'Coffee')->'facts',
  '{"weekday": 5, "percent": 100, "amount_cents": 2400}'::jsonb,
  'spending gathered on one weekday is a weekday habit'
);

select is(
  pg_temp.finding('no_spend_days', null)->'facts',
  '{"days": 26, "usual_days": 0}'::jsonb,
  'many more days without spending than usual are reported'
);

select is(
  pg_temp.finding('below_usual', 'Coffee')->'facts',
  '{"amount_cents": 2400, "usual_cents": 9300, "difference_cents": 6900}'::jsonb,
  'a month below the six before it is below usual'
);

select is(public.get_money_state('2026-12-07'), 'tight', 'spending more than the month''s income is tight');

-- Seventh user's month starts on the 25th, so an expense on 26 November counts in December.
reset role;
insert into auth.users (id, email) values ('00000000-0000-0000-0000-000000000007', 'seventh@example.com');
insert into auth.sessions (id, user_id) values ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-000000000007');
update public.profiles set month_start_day = 25 where id = '00000000-0000-0000-0000-000000000007';
insert into public.expense_types (id, user_id, name) values
  ('00000000-0000-0000-0000-0000000007a1', '00000000-0000-0000-0000-000000000007', 'Books');
insert into public.expenses (user_id, type_id, spent_on, amount_cents) values
  ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-0000000007a1', '2026-08-26', 1000),
  ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-0000000007a1', '2026-09-26', 2000),
  ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-0000000007a1', '2026-10-26', 3000),
  ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-0000000007a1', '2026-11-26', 4000);
insert into public.income_sources (id, user_id, name) values
  ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-000000000007', 'Salary');
insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents) values
  ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-000000000007', '2026-06-01', 3000);

set local role authenticated;
set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-000000000007", "session_id": "00000000-0000-0000-0000-000000000007", "role": "authenticated"}';

select is(
  (select f ->> 'key' || ' ' || (f -> 'facts' ->> 'amount_cents') from jsonb_array_elements(public.get_findings('2027-01-03')) f where f ->> 'kind' = 'rising_streak'),
  '2026-12:rising_streak:00000000-0000-0000-0000-0000000007a1 4000',
  'findings follow the user''s month: with start day 25, 26 November is in December');
select is(public.get_money_state('2027-01-03'), 'tight', 'the money state follows the user''s month');
set local statement_timeout = '2s';
select is(public.get_findings('infinity'), '[]'::jsonb, 'a date without an end has no findings');
select is(public.get_money_state('-infinity'), 'fine', 'a date without an end has no money state');

select * from finish();
