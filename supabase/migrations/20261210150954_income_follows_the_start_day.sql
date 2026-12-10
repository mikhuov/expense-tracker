-- Usual amounts count from the month they were set in, and a deleted source ends from the month it was deleted in.
-- A new start day can rename the current month, leaving such a month still to come: the source would vanish from
-- the current month. Whatever was set in a month that has not begun now counts from the current month.
create or replace function private.move_income_to_current_month(owner_id uuid, this_month date)
returns void
language plpgsql
set search_path = ''
as $$
begin
  insert into public.income_usual_amounts (user_id, source_id, from_month, amount_cents)
  select distinct on (u.source_id) owner_id, u.source_id, this_month, u.amount_cents
  from public.income_usual_amounts u
  where u.user_id = owner_id and u.from_month > this_month
  order by u.source_id, u.from_month desc
  on conflict (source_id, from_month) do update set amount_cents = excluded.amount_cents;

  delete from public.income_usual_amounts u where u.user_id = owner_id and u.from_month > this_month;

  update public.income_sources s set ended_from = this_month
  where s.user_id = owner_id and s.ended_from > this_month;
end;
$$;

revoke execute on function private.move_income_to_current_month(uuid, date) from public, anon, authenticated;

create or replace function public.set_month_start_day(day integer)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
begin
  if day is null then
    perform private.refuse('invalid', jsonb_build_array(private.field_error('day', 'required')));
  end if;
  if day not between 1 and 28 then
    perform private.refuse('invalid', jsonb_build_array(private.field_error('day', 'out_of_range', jsonb_build_object('min', 1, 'max', 28))));
  end if;
  update public.profiles p set month_start_day = day, updated_at = now() where p.id = owner_id;
  perform private.move_income_to_current_month(owner_id, private.current_month(owner_id));
end;
$$;
