-- The day of the calendar month the user's month starts on, e.g. the day their salary arrives.
-- It stops at 28 so that every calendar month has the day.
create function public.set_month_start_day(day integer)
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
end;
$$;

revoke execute on function public.set_month_start_day(integer) from public, anon;
grant execute on function public.set_month_start_day(integer) to authenticated;
