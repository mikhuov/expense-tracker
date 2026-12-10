begin;

create extension if not exists pgtap with schema extensions;

select plan(8);

insert into auth.users (id, email) values
  ('00000000-0000-0000-0000-00000000000a', 'first@example.com'),
  ('00000000-0000-0000-0000-00000000000b', 'second@example.com');

-- Each test user has a live session whose id matches the user's.
insert into auth.sessions (id, user_id) select id, id from auth.users where id::text like '00000000-0000-0000-0000-%';

select is(
  (select count(*)::int from public.profiles
    where id in ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-00000000000b')),
  2,
  'signing up creates one profile per user'
);

select is(
  (select count(*)::int from pg_tables where schemaname = 'public' and not rowsecurity),
  0,
  'every public table has row-level security on'
);

set local role anon;

select throws_ok(
  $$ select count(*) from public.profiles $$,
  '42501',
  null,
  'a signed-out caller cannot read profiles'
);

set local role authenticated;
set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000a", "session_id": "00000000-0000-0000-0000-00000000000a", "role": "authenticated"}';

select is((select count(*)::int from public.profiles), 1, 'a user sees exactly one profile');

select is(
  (select id from public.profiles),
  '00000000-0000-0000-0000-00000000000a'::uuid,
  'and it is their own'
);

select throws_ok(
  $$ update public.profiles set display_name = 'changed' $$,
  '42501',
  null,
  'a user cannot update a profile directly'
);

select throws_ok(
  $$ insert into public.profiles (id) values ('00000000-0000-0000-0000-00000000000c') $$,
  '42501',
  null,
  'a user cannot insert a profile directly'
);

select throws_ok(
  $$ delete from public.profiles $$,
  '42501',
  null,
  'a user cannot delete a profile directly'
);

select * from finish();

rollback;
