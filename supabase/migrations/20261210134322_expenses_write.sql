create function private.expense_errors(owner_id uuid, amount_cents bigint, type_id uuid, spent_on date, note text)
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  errors jsonb := '[]'::jsonb;
begin
  if amount_cents is null then
    errors := errors || private.field_error('amount_cents', 'required');
  elsif amount_cents < 1 then
    errors := errors || private.field_error('amount_cents', 'not_positive');
  elsif amount_cents > 10000000 then
    errors := errors || private.field_error('amount_cents', 'too_large', jsonb_build_object('max_cents', 10000000));
  end if;
  if type_id is null then
    errors := errors || private.field_error('type_id', 'required');
  elsif not exists (select 1 from public.expense_types t where t.id = expense_errors.type_id and t.user_id = owner_id) then
    errors := errors || private.field_error('type_id', 'not_found');
  end if;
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

-- The app makes the id, so an add it sends again after a lost answer stores nothing new.
create function public.add_expense(expense_id uuid, amount_cents bigint, type_id uuid, spent_on date, note text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  clean_note text := nullif(btrim(note), '');
  errors jsonb;
begin
  if exists (select 1 from public.expenses e where e.id = expense_id) then
    return;
  end if;
  errors := private.expense_errors(owner_id, amount_cents, type_id, spent_on, clean_note);
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  insert into public.expenses (id, user_id, type_id, spent_on, amount_cents, note)
  values (expense_id, owner_id, add_expense.type_id, add_expense.spent_on, add_expense.amount_cents, clean_note)
  on conflict (id) do nothing;
end;
$$;

create function public.update_expense(expense_id uuid, amount_cents bigint, type_id uuid, spent_on date, note text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  clean_note text := nullif(btrim(note), '');
  errors jsonb;
begin
  perform 1 from public.expenses e where e.id = expense_id and e.user_id = owner_id for update;
  if not found then
    perform private.refuse('not_found');
  end if;
  errors := private.expense_errors(owner_id, amount_cents, type_id, spent_on, clean_note);
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  update public.expenses e
  set type_id = update_expense.type_id,
    spent_on = update_expense.spent_on,
    amount_cents = update_expense.amount_cents,
    note = clean_note
  where e.id = expense_id;
end;
$$;

-- Deleting succeeds when the expense is already gone, so a delete sent again after a lost answer is not an error.
create function public.delete_expense(expense_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  delete from public.expenses e where e.id = expense_id and e.user_id = owner_id;
end;
$$;

revoke execute on function private.expense_errors(uuid, bigint, uuid, date, text) from public, anon;
grant execute on function private.expense_errors(uuid, bigint, uuid, date, text) to authenticated;
revoke execute on function
  public.add_expense(uuid, bigint, uuid, date, text),
  public.update_expense(uuid, bigint, uuid, date, text),
  public.delete_expense(uuid)
from public, anon;
grant execute on function
  public.add_expense(uuid, bigint, uuid, date, text),
  public.update_expense(uuid, bigint, uuid, date, text),
  public.delete_expense(uuid)
to authenticated;
