-- A made-up month for local development only: `npx supabase db reset` loads it, `db push` never does.
-- Sign in as demo@example.com with the password demo-pass-1.
-- Everything after the user goes through the app's own database functions, so it follows the real rules.

-- A freshly reset local database has no users. Anywhere that has some, such as a hosted project, refuse rather
-- than add an account whose password is written in the repository.
do $$
begin
  if exists (select 1 from auth.users) then
    raise exception 'seed.sql is only for a freshly reset local database';
  end if;
end;
$$;

insert into auth.users (
  instance_id, id, aud, role, email, encrypted_password, email_confirmed_at,
  raw_app_meta_data, raw_user_meta_data, created_at, updated_at,
  confirmation_token, recovery_token, email_change_token_new, email_change
) values (
  '00000000-0000-0000-0000-000000000000', 'd0000000-0000-0000-0000-000000000001', 'authenticated', 'authenticated',
  'demo@example.com', extensions.crypt('demo-pass-1', extensions.gen_salt('bf')), now(),
  '{"provider": "email", "providers": ["email"]}', '{}', now(), now(),
  '', '', '', ''
);

insert into auth.identities (id, user_id, provider_id, identity_data, provider, last_sign_in_at, created_at, updated_at)
values (
  gen_random_uuid(), 'd0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000001',
  '{"sub": "d0000000-0000-0000-0000-000000000001", "email": "demo@example.com", "email_verified": true}',
  'email', now(), now(), now()
);

-- The functions accept only a live session, so the seed holds one while it writes and ends it after.
insert into auth.sessions (id, user_id)
values ('d0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000001');

do $$
declare
  demo uuid := 'd0000000-0000-0000-0000-000000000001';
  home uuid;
  food uuid;
  beer uuid;
  sport uuid;
  phone uuid;
  other uuid;
  today date;
begin
  perform set_config(
    'request.jwt.claims',
    jsonb_build_object('sub', demo, 'session_id', demo, 'role', 'authenticated')::text,
    true
  );

  perform public.set_month_start_day(25);
  perform public.set_time_zone('Europe/Helsinki');
  today := private.today_for(demo);

  home := public.create_type('Home', 'orange', false);
  food := public.create_type('Food', 'green', false);
  beer := public.create_type('Beer', 'yellow', true);
  sport := public.create_type('Sport', 'blue', false);
  phone := public.create_type('Phone', 'violet', false);
  select t.id into other from public.expense_types t where t.user_id = demo and t.is_builtin;

  perform public.create_income_source('Salary', 290000);
  perform public.create_income_source('Side job', 30000);

  perform public.create_recurring('Rent', 95000, home, 1, null, true);
  perform public.create_recurring('Gym', 9000, sport, 1, null, true);
  perform public.create_recurring('Phone', 2500, phone, 5, null, true);
  perform public.create_recurring('Electricity', 8500, home, 15, null, true);

  perform public.add_expense(gen_random_uuid(), 4200, food, today - 8, 'Groceries');
  perform public.add_expense(gen_random_uuid(), 1200, food, today - 7, null);
  perform public.add_expense(gen_random_uuid(), 4800, beer, today - 6, null);
  perform public.add_expense(gen_random_uuid(), 8600, food, today - 5, 'Groceries');
  perform public.add_expense(gen_random_uuid(), 3100, food, today - 4, null);
  perform public.add_expense(gen_random_uuid(), 4000, beer, today - 4, null);
  perform public.add_expense(gen_random_uuid(), 1800, food, today - 3, null);
  perform public.add_expense(gen_random_uuid(), 27870, other, today - 3, 'Train tickets');
  perform public.add_expense(gen_random_uuid(), 6430, food, today - 1, 'Groceries');
  perform public.add_expense(gen_random_uuid(), 1250, food, today, 'Lunch');
  perform public.add_expense(gen_random_uuid(), 800, beer, today, null);
end;
$$;

delete from auth.sessions where id = 'd0000000-0000-0000-0000-000000000001';
