-- '-infinity' is a valid Postgres date, but no expense happened on it, and month arithmetic on it never ends.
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
  elsif not isfinite(spent_on) then
    errors := errors || private.field_error('spent_on', 'not_a_date');
  elsif spent_on > private.today_for(owner_id) + 1 then
    errors := errors || private.field_error('spent_on', 'in_future');
  end if;
  if char_length(note) > 200 then
    errors := errors || private.field_error('note', 'too_long', jsonb_build_object('max', 200));
  end if;
  return errors;
end;
$$;

-- A change of start day can make an earlier month the current one, so a usual amount may already exist for a
-- later month. The new amount replaces it, or it would take over again from that month.
create or replace function public.update_income_source(source_id uuid, name text, usual_cents bigint)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  clean_name text := btrim(coalesce(name, ''));
  this_month date := private.current_month(owner_id);
  errors jsonb;
begin
  perform private.own_source(owner_id, source_id);
  errors := private.name_errors(clean_name) || private.income_amount_errors('usual_cents', usual_cents);
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  update public.income_sources s set name = clean_name where s.id = source_id;
  delete from public.income_usual_amounts u where u.source_id = update_income_source.source_id and u.from_month > this_month;
  insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents)
  values (owner_id, update_income_source.source_id, this_month, usual_cents)
  on conflict on constraint income_usual_amounts_pkey do update set amount_cents = excluded.amount_cents;
end;
$$;

-- Changes apply to copies still to come. When this month's copy is not made yet, moving the day or restarting an
-- item that had ended works like a new item: a passed day asks whether this month gets a copy, and the months
-- between an end and a restart get none.
create function private.change_recurring(
  owner_id uuid, recurring_id uuid, name text, amount_cents bigint, type_id uuid, day integer, last_month date,
  include_this_month boolean, today date
)
returns void
language plpgsql
set search_path = ''
as $$
declare
  clean_name text := btrim(coalesce(name, ''));
  final_month date := date_trunc('month', last_month)::date;
  errors jsonb;
  item public.recurring_expenses;
  start_day integer;
  next_month_of_item date;
  restarts boolean;
  new_next_due date;
  new_first_month date;
begin
  perform 1 from public.recurring_expenses r
  where r.id = change_recurring.recurring_id and r.user_id = owner_id and r.deleted_at is null
  for update;
  if not found then
    perform private.refuse('not_found');
  end if;
  errors := private.recurring_errors(owner_id, clean_name, amount_cents, type_id, day);
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;

  perform private.make_due_copies(change_recurring.recurring_id, today);
  select * into item from public.recurring_expenses r where r.id = change_recurring.recurring_id;
  select p.month_start_day into start_day from public.profiles p where p.id = owner_id;
  next_month_of_item := private.month_of(item.next_due, start_day);
  restarts := next_month_of_item > item.last_month and (final_month is null or final_month > item.last_month);
  new_next_due := item.next_due;
  new_first_month := item.first_month;

  if (day <> item.day or restarts) and next_month_of_item <= private.month_of(today, start_day) then
    new_next_due := private.first_due(start_day, day, include_this_month, today);
    if next_month_of_item = item.first_month then
      new_first_month := private.month_of(new_next_due, start_day);
    end if;
  elsif day <> item.day then
    new_next_due := private.due_in_month(next_month_of_item, start_day, day);
  end if;

  if (final_month is distinct from item.last_month or new_first_month is distinct from item.first_month)
    and final_month < new_first_month then
    perform private.refuse('invalid', jsonb_build_array(private.field_error('last_month', 'before_first')));
  end if;

  update public.recurring_expenses r
  set name = clean_name,
    type_id = change_recurring.type_id,
    amount_cents = change_recurring.amount_cents,
    day = change_recurring.day,
    first_month = new_first_month,
    last_month = final_month,
    next_due = new_next_due
  where r.id = item.id;
  perform private.make_due_copies(item.id, today);
end;
$$;

create or replace function public.update_recurring(
  recurring_id uuid, name text, amount_cents bigint, type_id uuid, day integer, last_month date, include_this_month boolean
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  perform private.change_recurring(
    owner_id, recurring_id, name, amount_cents, type_id, day, last_month, include_this_month, private.today_for(owner_id)
  );
end;
$$;

revoke execute on function
  private.change_recurring(uuid, uuid, text, bigint, uuid, integer, date, boolean, date)
from public, anon, authenticated;
