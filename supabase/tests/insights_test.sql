begin;

create extension if not exists pgtap with schema extensions;

select plan(2);

insert into auth.users (id, email) values
  ('00000000-0000-0000-0000-00000000000a', 'first@example.com'),
  ('00000000-0000-0000-0000-00000000000b', 'second@example.com');

insert into auth.sessions (id, user_id) select id, id from auth.users where id::text like '00000000-0000-0000-0000-%';

insert into public.insights (user_id, day, locale, finding, text, source) values
  ('00000000-0000-0000-0000-00000000000a', '2026-12-01', 'en', '{}', 'First user quip', 'template'),
  ('00000000-0000-0000-0000-00000000000b', '2026-12-01', 'en', '{}', 'Second user quip', 'model');

select throws_ok(
  $$ insert into public.insights (user_id, day, locale, finding, text, source)
     values ('00000000-0000-0000-0000-00000000000a', '2026-12-01', 'en', '{}', 'Again', 'template') $$,
  '23505',
  null,
  'one quip per user, day and language'
);

set local role authenticated;
set local request.jwt.claims to '{"sub": "00000000-0000-0000-0000-00000000000a", "session_id": "00000000-0000-0000-0000-00000000000a", "role": "authenticated"}';

select is((select count(*)::int from public.insights), 1, 'a user sees only their own insights');

select * from finish();

rollback;
