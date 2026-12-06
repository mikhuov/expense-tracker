create table public.insights (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users (id) on delete cascade,
  day date not null,
  locale text not null check (locale in ('en', 'fi')),
  finding jsonb not null,
  text text not null check (char_length(text) between 1 and 280),
  source text not null check (source in ('model', 'template')),
  created_at timestamptz not null default now(),
  unique (user_id, day, locale)
);

alter table public.insights enable row level security;

create policy "A user reads their own insights"
  on public.insights
  for select
  to authenticated
  using ((select auth.uid()) = user_id);

revoke all on public.insights from anon, authenticated;
grant select on public.insights to authenticated;
grant select, insert on public.insights to service_role;

-- Placeholder: returns one fixed finding until expenses live in the database.
-- The real version compares the caller's spending with their own history.
create function public.get_findings()
returns jsonb
language sql
stable
set search_path = ''
as $$
  select jsonb_build_array(
    jsonb_build_object(
      'kind', 'type_above_usual',
      'type', 'Food',
      'this_month_cents', 41260,
      'usual_cents', 31000
    )
  );
$$;

revoke execute on function public.get_findings() from public, anon;
grant execute on function public.get_findings() to authenticated;
