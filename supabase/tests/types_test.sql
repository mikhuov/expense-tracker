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

insert into public.expense_types (id, user_id, name, colour) values
  ('00000000-0000-0000-0000-0000000000b1', '00000000-0000-0000-0000-00000000000b', 'Theirs', 'blue');

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');

create temporary table beer as select public.create_type('  Beer ', 'yellow', true) as id;
select is(
  (select name || ':' || colour || ':' || is_indulgence from public.expense_types where id = (select id from beer)),
  'Beer:yellow:true', 'a new type keeps its trimmed name, its colour and whether it is an indulgence');

select is(
  pg_temp.refusal($$ select public.create_type('beer', 'orange', false) $$),
  '{"code": "invalid", "errors": [{"code": "taken", "field": "name", "params": {}}]}'::jsonb,
  'a name that differs only in capitals is taken');
select is(
  pg_temp.refusal($$ select public.create_type('   ', 'gold', false) $$),
  '{"code": "invalid", "errors": [{"code": "required", "field": "name", "params": {}}, {"code": "unknown_colour", "field": "colour", "params": {}}]}'::jsonb,
  'every problem with a new type comes back at once');
select is(
  pg_temp.refusal(format('select public.create_type(%L, %L, false)', repeat('a', 41), 'green')),
  '{"code": "invalid", "errors": [{"code": "too_long", "field": "name", "params": {"max": 40}}]}'::jsonb,
  'a name longer than 40 characters is refused');
select is(
  pg_temp.refusal($$ select public.create_type('1234', 'green', false) $$) -> 'errors' -> 0 ->> 'code',
  'no_letters', 'a name without a letter is refused');

select public.update_type((select id from beer), 'Craft beer', 'pink', false);
select is(
  (select name || ':' || colour || ':' || is_indulgence from public.expense_types where id = (select id from beer)),
  'Craft beer:pink:false', 'a type can be renamed, recoloured and unmarked');
select lives_ok(
  format('select public.update_type(%L, %L, %L, false)', (select id from beer), 'CRAFT BEER', 'pink'),
  'a type can change the capitals of its own name');

create temporary table other as select id from public.expense_types where is_builtin;
select is(
  pg_temp.refusal(format('select public.update_type(%L, %L, %L, false)', (select id from other), 'Misc', 'neutral')),
  '{"code": "invalid", "errors": [{"code": "builtin_type", "field": "name", "params": {}}]}'::jsonb,
  'Other cannot be renamed');
select public.update_type((select id from other), 'Other', 'violet', true);
select is(
  (select colour || ':' || is_indulgence from public.expense_types where id = (select id from other)),
  'violet:true', 'Other can be recoloured and marked');

reset role;
insert into public.expenses (user_id, type_id, spent_on, amount_cents)
select '00000000-0000-0000-0000-00000000000a', (select id from beer), '2026-12-01'::date + n, 500 from generate_series(0, 2) n;
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');

select public.delete_type((select id from beer));
select is((select count(*)::int from public.expense_types where id = (select id from beer)), 0, 'a deleted type is gone');
select is(
  (select count(*)::int from public.expenses where type_id = (select id from other)), 3,
  'the expenses of a deleted type move to Other');
select is(pg_temp.refusal(format('select public.delete_type(%L)', (select id from other))) ->> 'code', 'builtin_type', 'Other cannot be deleted');

select is(
  pg_temp.refusal($$ select public.update_type('00000000-0000-0000-0000-0000000000b1', 'Mine', 'blue', false) $$) ->> 'code',
  'not_found', 'another user''s type cannot be changed');
select is(
  pg_temp.refusal($$ select public.delete_type('00000000-0000-0000-0000-0000000000b1') $$) ->> 'code',
  'not_found', 'another user''s type cannot be deleted');
reset role;
select is((select name from public.expense_types where id = '00000000-0000-0000-0000-0000000000b1'), 'Theirs', 'another user''s type is untouched');

select set_config('role', 'anon', true);
select throws_ok($$ select public.create_type('Snacks', 'green', false) $$, '42501', null, 'a signed-out caller cannot create a type');

reset role;
delete from auth.sessions where id = '00000000-0000-0000-0000-00000000000a';
select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');
select is(pg_temp.refusal($$ select public.create_type('Snacks', 'green', false) $$) ->> 'code', 'session_ended', 'an ended session cannot create a type');

reset role;
select throws_ok(
  $$ insert into public.expense_types (user_id, name) values ('00000000-0000-0000-0000-00000000000b', 'THEIRS') $$,
  '23505', null, 'the database itself keeps names unique regardless of capitals');

select * from finish();
rollback;
