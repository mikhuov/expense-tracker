begin;

create extension if not exists pgtap with schema extensions;

select plan(6);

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

set local role anon;
select throws_ok($$ select public.set_month_start_day(1) $$, '42501', null, 'a signed-out caller cannot change the start day');

select * from finish();
rollback;
