begin;

create extension if not exists pgtap with schema extensions;

select plan(19);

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

create temporary table months as
select private.current_month('00000000-0000-0000-0000-00000000000a') as this_month,
  (private.current_month('00000000-0000-0000-0000-00000000000a') - interval '1 month')::date as last_month;
grant select on months to authenticated;

create function pg_temp.income(month date) returns bigint
language sql
as $$ select private.month_income('00000000-0000-0000-0000-00000000000a', month) $$;

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');

create temporary table salary as select public.create_income_source('  Salary ', 320000) as id;
select is((select name from public.income_sources where id = (select id from salary)), 'Salary', 'a source keeps its trimmed name');
select is(pg_temp.income((select this_month from months)), 320000::bigint, 'a new source counts from the current month');
select is(pg_temp.income((select last_month from months)), null, 'a new source does not count before the current month');

-- The salary has been paid for three months already.
reset role;
update public.income_usual_amounts set from_month = (select this_month from months) - interval '3 months';
-- And a later month got its own usual amount while another start day made that month the current one.
insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents)
values ('00000000-0000-0000-0000-00000000000a', (select id from salary), (select this_month from months) + interval '1 month', 330000);
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');

select public.update_income_source((select id from salary), 'Salary', 350000);
select is(pg_temp.income((select this_month from months)), 350000::bigint, 'a raise counts from the current month');
select is(pg_temp.income((select last_month from months)), 320000::bigint, 'a raise leaves earlier months as they were');
select is(
  pg_temp.income(((select this_month from months) + interval '1 month')::date), 350000::bigint,
  'a raise also replaces a usual amount saved for a later month');

select public.set_month_income((select id from salary), (select last_month from months), 100000);
select is(pg_temp.income((select last_month from months)), 100000::bigint, 'one month''s own amount wins over the usual');
select is(pg_temp.income((select this_month from months)), 350000::bigint, 'one month''s own amount leaves other months alone');
select public.clear_month_income((select id from salary), (select last_month from months));
select is(pg_temp.income((select last_month from months)), 320000::bigint, 'clearing a month''s own amount brings back the usual');
select lives_ok(
  format('select public.clear_month_income(%L, %L)', (select id from salary), (select last_month from months)),
  'clearing a month that has no own amount succeeds');

select public.create_income_source('Side gig', 50000);
select is(pg_temp.income((select this_month from months)), 400000::bigint, 'the month''s income is every source together');

select public.delete_income_source((select id from salary));
select is(pg_temp.income((select this_month from months)), 50000::bigint, 'a deleted source no longer counts from the current month');
select is(pg_temp.income((select last_month from months)), 320000::bigint, 'a deleted source still counts in earlier months');

select is(
  pg_temp.refusal($$ select public.create_income_source('   ', -5) $$),
  '{"code": "invalid", "errors": [{"code": "required", "field": "name", "params": {}}, {"code": "negative", "field": "usual_cents", "params": {}}]}'::jsonb,
  'every problem with a source comes back at once');
select is(
  pg_temp.refusal($$ select public.create_income_source('Lottery', 10000001) $$) -> 'errors' -> 0,
  '{"code": "too_large", "field": "usual_cents", "params": {"max_cents": 10000000}}'::jsonb,
  'an income over the most allowed is refused');

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000b');
select is((select count(*)::int from public.income_sources), 0, 'a user cannot read another user''s sources');
select is(
  pg_temp.refusal(format('select public.set_month_income(%L, %L, 1)', (select id from salary), (select last_month from months))) ->> 'code',
  'not_found', 'another user''s source cannot be changed');

select set_config('role', 'anon', true);
select throws_ok($$ select public.create_income_source('Salary', 1) $$, '42501', null, 'a signed-out caller cannot add a source');

reset role;
select hasnt_table('public', 'incomes', 'the old one-number-a-month incomes are gone');

select * from finish();
rollback;
