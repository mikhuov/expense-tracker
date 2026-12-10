-- A recurring item makes one expense, its copy, in each of the user's months, on its day of the month.
-- next_due is the date of the next copy. Moving it past each copy made is what keeps a copy the user
-- deleted from coming back.
create table public.recurring_expenses (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users (id) on delete cascade,
  name text not null check (char_length(name) between 1 and 40 and name = btrim(name) and name ~ '[[:alpha:]]'),
  type_id uuid not null,
  amount_cents integer not null check (amount_cents between 1 and 10000000),
  day smallint not null check (day between 1 and 31),
  first_month date not null check (first_month = date_trunc('month', first_month)),
  last_month date check (last_month = date_trunc('month', last_month)),
  next_due date not null,
  deleted_at timestamptz,
  created_at timestamptz not null default now(),
  unique (user_id, id),
  foreign key (user_id, type_id) references public.expense_types (user_id, id)
);

create index recurring_expenses_due on public.recurring_expenses (next_due) where deleted_at is null;
create index recurring_expenses_user on public.recurring_expenses (user_id);

alter table public.expenses add column recurring_id uuid;
alter table public.expenses add foreign key (user_id, recurring_id) references public.recurring_expenses (user_id, id);
create index expenses_recurring on public.expenses (recurring_id) where recurring_id is not null;

alter table public.recurring_expenses enable row level security;
create policy "A user reads their own recurring expenses" on public.recurring_expenses
  for select to authenticated using ((select private.signed_in_user_or_null()) = user_id);
revoke all on public.recurring_expenses from anon, authenticated;
grant select on public.recurring_expenses to authenticated;

create function private.expense_amount_errors(amount_cents bigint)
returns jsonb
language sql
immutable
set search_path = ''
as $$
  select case
    when amount_cents is null then jsonb_build_array(private.field_error('amount_cents', 'required'))
    when amount_cents < 1 then jsonb_build_array(private.field_error('amount_cents', 'not_positive'))
    when amount_cents > 10000000 then
      jsonb_build_array(private.field_error('amount_cents', 'too_large', jsonb_build_object('max_cents', 10000000)))
    else '[]'::jsonb
  end;
$$;

create function private.own_type_errors(owner_id uuid, type_id uuid)
returns jsonb
language sql
stable
set search_path = ''
as $$
  select case
    when type_id is null then jsonb_build_array(private.field_error('type_id', 'required'))
    when not exists (select 1 from public.expense_types t where t.id = own_type_errors.type_id and t.user_id = owner_id) then
      jsonb_build_array(private.field_error('type_id', 'not_found'))
    else '[]'::jsonb
  end;
$$;

create or replace function private.expense_errors(owner_id uuid, amount_cents bigint, type_id uuid, spent_on date, note text)
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  errors jsonb := private.expense_amount_errors(amount_cents) || private.own_type_errors(owner_id, type_id);
begin
  -- The date is the one the user picked; only a day beyond the user's tomorrow cannot have happened yet.
  if spent_on is null then
    errors := errors || private.field_error('spent_on', 'required');
  elsif spent_on > private.today_for(owner_id) + 1 then
    errors := errors || private.field_error('spent_on', 'in_future');
  end if;
  if char_length(note) > 200 then
    errors := errors || private.field_error('note', 'too_long', jsonb_build_object('max', 200));
  end if;
  return errors;
end;
$$;

create function private.recurring_errors(owner_id uuid, name text, amount_cents bigint, type_id uuid, day integer)
returns jsonb
language sql
stable
set search_path = ''
as $$
  select private.name_errors(name)
    || private.expense_amount_errors(amount_cents)
    || private.own_type_errors(owner_id, type_id)
    || case
      when day is null then jsonb_build_array(private.field_error('day', 'required'))
      when day not between 1 and 31 then
        jsonb_build_array(private.field_error('day', 'out_of_range', jsonb_build_object('min', 1, 'max', 31)))
      else '[]'::jsonb
    end;
$$;

-- The date of a new item's first copy. A day still to come this month, or today, is this month's copy. A day
-- that has passed is this month's only if the user says so, so without an answer the user is asked.
create function private.first_due(start_day integer, day integer, include_this_month boolean, today date)
returns date
language plpgsql
immutable
set search_path = ''
as $$
declare
  this_month date := private.month_of(today, start_day);
  due_on date := private.due_in_month(this_month, start_day, day);
begin
  if due_on >= today or include_this_month then
    return due_on;
  end if;
  if include_this_month is null then
    perform private.refuse('invalid', jsonb_build_array(
      private.field_error('day', 'already_due', jsonb_build_object('due_on', due_on, 'month', this_month))));
  end if;
  return private.due_in_month((this_month + interval '1 month')::date, start_day, day);
end;
$$;

create function private.next_due_after(due_on date, start_day integer, day integer)
returns date
language sql
immutable
set search_path = ''
as $$
  select private.due_in_month((private.month_of(due_on, start_day) + interval '1 month')::date, start_day, day);
$$;

-- Makes every copy due by today, one per month, also for months the hourly job missed, and stops after the last month.
create function private.make_due_copies(recurring_id uuid, today date)
returns void
language plpgsql
set search_path = ''
as $$
declare
  item public.recurring_expenses;
  start_day integer;
begin
  select * into item from public.recurring_expenses r
  where r.id = make_due_copies.recurring_id and r.deleted_at is null
  for update;
  if not found then
    return;
  end if;
  select p.month_start_day into start_day from public.profiles p where p.id = item.user_id;
  while item.next_due <= today
    and (item.last_month is null or private.month_of(item.next_due, start_day) <= item.last_month) loop
    insert into public.expenses (user_id, type_id, spent_on, amount_cents, note, recurring_id)
    values (item.user_id, item.type_id, item.next_due, item.amount_cents, item.name, item.id);
    item.next_due := private.next_due_after(item.next_due, start_day, item.day);
  end loop;
  update public.recurring_expenses r set next_due = item.next_due where r.id = item.id;
end;
$$;

-- Runs every hour, so each user's copies appear within the hour after their own midnight.
create function private.add_due_recurring_expenses()
returns void
language plpgsql
set search_path = ''
as $$
declare
  item record;
begin
  -- No time zone is more than a day ahead of the server, so this narrows the items before each user's own date decides.
  for item in
    select r.id, r.user_id from public.recurring_expenses r where r.deleted_at is null and r.next_due <= current_date + 1
  loop
    perform private.make_due_copies(item.id, private.today_for(item.user_id));
  end loop;
end;
$$;

create function public.create_recurring(
  name text, amount_cents bigint, type_id uuid, day integer, last_month date, include_this_month boolean
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  clean_name text := btrim(coalesce(name, ''));
  final_month date := date_trunc('month', last_month)::date;
  today date := private.today_for(owner_id);
  errors jsonb := private.recurring_errors(owner_id, clean_name, amount_cents, type_id, day);
  start_day integer;
  first_due date;
  new_id uuid;
begin
  select p.month_start_day into start_day from public.profiles p where p.id = owner_id;
  if final_month < private.month_of(today, start_day) then
    errors := errors || private.field_error('last_month', 'before_first');
  end if;
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  first_due := private.first_due(start_day, day, include_this_month, today);
  if final_month < private.month_of(first_due, start_day) then
    perform private.refuse('invalid', jsonb_build_array(private.field_error('last_month', 'before_first')));
  end if;
  insert into public.recurring_expenses (user_id, name, type_id, amount_cents, day, first_month, last_month, next_due)
  values (
    owner_id, clean_name, create_recurring.type_id, create_recurring.amount_cents, create_recurring.day,
    private.month_of(first_due, start_day), final_month, first_due
  )
  returning id into new_id;
  perform private.make_due_copies(new_id, today);
  return new_id;
end;
$$;

-- Changes apply to copies still to come. Moving the day works like a new item for this month, unless this month's
-- copy was already made.
create function public.update_recurring(
  recurring_id uuid, name text, amount_cents bigint, type_id uuid, day integer, last_month date, include_this_month boolean
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  clean_name text := btrim(coalesce(name, ''));
  final_month date := date_trunc('month', last_month)::date;
  today date := private.today_for(owner_id);
  start_day integer;
  item public.recurring_expenses;
  errors jsonb;
  new_next_due date;
  new_first_month date;
begin
  perform 1 from public.recurring_expenses r
  where r.id = update_recurring.recurring_id and r.user_id = owner_id and r.deleted_at is null
  for update;
  if not found then
    perform private.refuse('not_found');
  end if;
  errors := private.recurring_errors(owner_id, clean_name, amount_cents, type_id, day);
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;

  perform private.make_due_copies(update_recurring.recurring_id, today);
  select * into item from public.recurring_expenses r where r.id = update_recurring.recurring_id;
  select p.month_start_day into start_day from public.profiles p where p.id = owner_id;
  new_next_due := item.next_due;
  new_first_month := item.first_month;

  if day <> item.day and private.month_of(item.next_due, start_day) > private.month_of(today, start_day) then
    new_next_due := private.due_in_month(private.month_of(item.next_due, start_day), start_day, day);
  elsif day <> item.day then
    new_next_due := private.first_due(start_day, day, include_this_month, today);
    if private.month_of(item.next_due, start_day) = item.first_month then
      new_first_month := private.month_of(new_next_due, start_day);
    end if;
  end if;

  if final_month is distinct from item.last_month and final_month < new_first_month then
    perform private.refuse('invalid', jsonb_build_array(private.field_error('last_month', 'before_first')));
  end if;

  update public.recurring_expenses r
  set name = clean_name,
    type_id = update_recurring.type_id,
    amount_cents = update_recurring.amount_cents,
    day = update_recurring.day,
    first_month = new_first_month,
    last_month = final_month,
    next_due = new_next_due
  where r.id = item.id;
  perform private.make_due_copies(item.id, today);
end;
$$;

-- A deleted item makes no more copies; the copies already made stay.
create function public.delete_recurring(recurring_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  update public.recurring_expenses r
  set deleted_at = now()
  where r.id = delete_recurring.recurring_id and r.user_id = owner_id and r.deleted_at is null;
  if not found then
    perform private.refuse('not_found');
  end if;
end;
$$;

-- A deleted type's expenses and recurring items move to the built-in Other, so no spending disappears from the totals.
create or replace function public.delete_type(type_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  current public.expense_types;
  other_id uuid;
begin
  select * into current from public.expense_types t where t.id = type_id and t.user_id = owner_id for update;
  if not found then
    perform private.refuse('not_found');
  end if;
  if current.is_builtin then
    perform private.refuse('builtin_type');
  end if;
  select t.id into other_id from public.expense_types t where t.user_id = owner_id and t.is_builtin;
  update public.expenses e set type_id = other_id where e.user_id = owner_id and e.type_id = delete_type.type_id;
  update public.recurring_expenses r set type_id = other_id where r.user_id = owner_id and r.type_id = delete_type.type_id;
  delete from public.expense_types t where t.id = type_id;
end;
$$;

revoke execute on function
  private.expense_amount_errors(bigint),
  private.own_type_errors(uuid, uuid),
  private.recurring_errors(uuid, text, bigint, uuid, integer),
  private.first_due(integer, integer, boolean, date),
  private.next_due_after(date, integer, integer),
  private.make_due_copies(uuid, date),
  private.add_due_recurring_expenses()
from public, anon;
grant execute on function
  private.expense_amount_errors(bigint),
  private.own_type_errors(uuid, uuid),
  private.recurring_errors(uuid, text, bigint, uuid, integer),
  private.first_due(integer, integer, boolean, date),
  private.next_due_after(date, integer, integer)
to authenticated;
revoke execute on function
  public.create_recurring(text, bigint, uuid, integer, date, boolean),
  public.update_recurring(uuid, text, bigint, uuid, integer, date, boolean),
  public.delete_recurring(uuid)
from public, anon;
grant execute on function
  public.create_recurring(text, bigint, uuid, integer, date, boolean),
  public.update_recurring(uuid, text, bigint, uuid, integer, date, boolean),
  public.delete_recurring(uuid)
to authenticated;

create extension if not exists pg_cron;
select cron.schedule('add-due-recurring-expenses', '5 * * * *', 'select private.add_due_recurring_expenses()');
