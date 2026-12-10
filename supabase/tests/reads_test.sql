begin;

create extension if not exists pgtap with schema extensions;

select plan(13);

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
  ('00000000-0000-0000-0000-00000000000b', 'second@example.com');
insert into auth.sessions (id, user_id) select id, id from auth.users where id::text like '00000000-0000-0000-0000-%';
update public.profiles set month_start_day = 25, time_zone = 'Europe/Helsinki' where id = '00000000-0000-0000-0000-00000000000a';

insert into public.expense_types (id, user_id, name, colour, is_indulgence) values
  ('00000000-0000-0000-0000-0000000000a1', '00000000-0000-0000-0000-00000000000a', 'Home', 'orange', false),
  ('00000000-0000-0000-0000-0000000000a2', '00000000-0000-0000-0000-00000000000a', 'Food', 'green', false),
  ('00000000-0000-0000-0000-0000000000a3', '00000000-0000-0000-0000-00000000000a', 'Beer', 'yellow', true),
  ('00000000-0000-0000-0000-0000000000b1', '00000000-0000-0000-0000-00000000000b', 'Theirs', 'pink', false);

insert into public.expenses (id, user_id, type_id, spent_on, amount_cents, note) values
  ('00000000-0000-0000-0000-000000000ea1', '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-12-01', 1250, 'Lunch'),
  (gen_random_uuid(), '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-12-02', 800, null),
  (gen_random_uuid(), '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a2', '2026-12-03', 900, null),
  (gen_random_uuid(), '00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000000a3', '2026-12-03', 800, null),
  ('00000000-0000-0000-0000-000000000eb1', '00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-0000000000b1', '2026-12-01', 4200, null);
insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000a', t.id, '2026-11-01'::date + n, 100
from public.expense_types t, generate_series(1, 5) n
where t.user_id = '00000000-0000-0000-0000-00000000000a' and t.is_builtin;

insert into public.income_sources (id, user_id, name, ended_from, created_at) values
  ('00000000-0000-0000-0000-0000000001a1', '00000000-0000-0000-0000-00000000000a', 'Salary', null, '2026-06-01'),
  ('00000000-0000-0000-0000-0000000001a2', '00000000-0000-0000-0000-00000000000a', 'Side job', null, '2026-06-02'),
  ('00000000-0000-0000-0000-0000000001a3', '00000000-0000-0000-0000-00000000000a', 'Old job', '2026-10-01', '2026-01-01');
insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents) values
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001a1', '2026-06-01', 280000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001a1', '2026-09-01', 290000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001a2', '2026-06-01', 30000),
  ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-0000000001a3', '2026-01-01', 100000);

insert into public.recurring_expenses (id, user_id, name, type_id, amount_cents, day, first_month, last_month, next_due, deleted_at, created_at) values
  ('00000000-0000-0000-0000-0000000002a1', '00000000-0000-0000-0000-00000000000a', 'Rent', '00000000-0000-0000-0000-0000000000a1', 95000, 1, '2026-06-01', null, '2099-01-01', null, '2026-06-01'),
  ('00000000-0000-0000-0000-0000000002a2', '00000000-0000-0000-0000-00000000000a', 'Electricity', '00000000-0000-0000-0000-0000000000a1', 8500, 15, '2026-06-01', '2099-12-01', '2099-01-15', null, '2026-06-02'),
  ('00000000-0000-0000-0000-0000000002a3', '00000000-0000-0000-0000-00000000000a', 'Streaming', '00000000-0000-0000-0000-0000000000a1', 1500, 2, '2026-06-01', null, '2099-01-02', now(), '2026-06-03'),
  ('00000000-0000-0000-0000-0000000002a4', '00000000-0000-0000-0000-00000000000a', 'Old loan', '00000000-0000-0000-0000-0000000000a1', 20000, 10, '2026-06-01', '2026-07-01', '2026-07-10', null, '2026-06-04');

set local role authenticated;
set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000a", "session_id": "00000000-0000-0000-0000-00000000000a", "role": "authenticated"}';

select is(
  (select jsonb_agg(t ->> 'name' || ' ' || (t ->> 'expense_count')) from jsonb_array_elements(public.get_types()) t),
  '["Food 3", "Beer 1", "Home 0", "Other 5"]'::jsonb, 'types most used first, Other last');
select is(
  (select t - 'type_id' from jsonb_array_elements(public.get_types()) t where t ->> 'name' = 'Beer'),
  '{"name": "Beer", "colour": "yellow", "is_builtin": false, "expense_count": 1, "is_indulgence": true}'::jsonb, 'a type has its colour and whether it is an indulgence');

select is(
  public.get_expense('00000000-0000-0000-0000-000000000ea1'),
  '{"id": "00000000-0000-0000-0000-000000000ea1", "note": "Lunch", "type_id": "00000000-0000-0000-0000-0000000000a2", "spent_on": "2026-12-01", "amount_cents": 1250, "is_recurring": false}'::jsonb,
  'one expense');
select is(pg_temp.refusal($$ select public.get_expense('00000000-0000-0000-0000-000000000eb1') $$) ->> 'code', 'not_found', 'another user''s expense is not found');
select is(pg_temp.refusal($$ select public.get_expense(gen_random_uuid()) $$) ->> 'code', 'not_found', 'a deleted expense is not found');

select is(
  public.get_income_sources(),
  '{"usual_total_cents": 320000, "sources": [
    {"name": "Salary", "source_id": "00000000-0000-0000-0000-0000000001a1", "usual_cents": 290000},
    {"name": "Side job", "source_id": "00000000-0000-0000-0000-0000000001a2", "usual_cents": 30000}]}'::jsonb,
  'sources still running with their latest usual amounts');

select is(
  public.get_recurring() - 'items',
  '{"usual_income_cents": 320000, "total_cents": 103500, "free_cents": 216500}'::jsonb, 'free each month is the usual income less recurring');
select is(
  (select jsonb_agg(i ->> 'name' || ' ' || (i ->> 'day') || ' ' || coalesce(i ->> 'last_month', '-')) from jsonb_array_elements(public.get_recurring() -> 'items') i),
  '["Rent 1 -", "Electricity 15 2099-12-01"]'::jsonb, 'deleted and ended items are not listed');
select is(
  (select i - 'recurring_id' - 'type_id' from jsonb_array_elements(public.get_recurring() -> 'items') i where i ->> 'name' = 'Rent'),
  '{"day": 1, "name": "Rent", "colour": "orange", "last_month": null, "amount_cents": 95000}'::jsonb, 'an item has its type''s colour');

select is(
  public.get_settings() - 'today',
  '{"locale": "en", "time_zone": "Europe/Helsinki", "type_count": 4, "month_start_day": 25, "usual_income_cents": 320000}'::jsonb,
  'the settings screen''s values');
select is(public.get_settings() ->> 'today', private.today_for('00000000-0000-0000-0000-00000000000a')::text, 'today is the date in the user''s time zone');

reset role;
delete from auth.sessions where user_id = '00000000-0000-0000-0000-00000000000a';
set local role authenticated;
select is(pg_temp.refusal($$ select public.get_types() $$) ->> 'code', 'session_ended', 'an ended session reads nothing');

set local role anon;
select throws_ok($$ select public.get_settings() $$, '42501', null, 'a signed-out caller cannot read settings');

select * from finish();
rollback;
