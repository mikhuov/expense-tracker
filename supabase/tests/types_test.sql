begin;

create extension if not exists pgtap with schema extensions;

select plan(4);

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

insert into public.expense_types (id, user_id, name, colour) values
  ('00000000-0000-0000-0000-0000000000b1', '00000000-0000-0000-0000-00000000000b', 'Theirs', 'blue');

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');

create temporary table beer as select public.create_type('Beer', 'yellow', true) as id;
create temporary table other as select id from public.expense_types where is_builtin;

reset role;
insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000a', (select id from beer), '2026-12-01'::date + n, 500 from generate_series(0, 2) n;
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');

select public.delete_type((select id from beer));
select is(
  (select count(*)::int from public.expenses where type_id = (select id from other)), 3,
  'the expenses of a deleted type move to Other');

select is(
  pg_temp.refusal($$ select public.update_type('00000000-0000-0000-0000-0000000000b1', 'Mine', 'blue', false) $$) ->> 'code',
  'not_found', 'another user''s type cannot be changed');
select is(
  pg_temp.refusal($$ select public.delete_type('00000000-0000-0000-0000-0000000000b1') $$) ->> 'code',
  'not_found', 'another user''s type cannot be deleted');
reset role;
delete from auth.sessions where id = '00000000-0000-0000-0000-00000000000a';
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');
select is(pg_temp.refusal($$ select public.create_type('Snacks', 'green', false) $$) ->> 'code', 'session_ended', 'an ended session cannot create a type');

select * from finish();
rollback;
