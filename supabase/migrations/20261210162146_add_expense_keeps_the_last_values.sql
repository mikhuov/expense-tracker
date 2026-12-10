-- The app makes the id, so an add sent again after a lost answer updates the row the first one may have stored.
create or replace function public.add_expense(expense_id uuid, amount_cents bigint, type_id uuid, spent_on date, note text)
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
  errors := private.expense_errors(owner_id, amount_cents, type_id, spent_on, clean_note);
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  insert into public.expenses as e (id, user_id, type_id, spent_on, amount_cents, note)
  values (expense_id, owner_id, add_expense.type_id, add_expense.spent_on, add_expense.amount_cents, clean_note)
  on conflict (id) do update
  set type_id = excluded.type_id,
    spent_on = excluded.spent_on,
    amount_cents = excluded.amount_cents,
    note = excluded.note
  where e.user_id = owner_id;
end;
$$;
