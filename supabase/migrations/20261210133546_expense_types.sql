-- Names are unique regardless of capitals: "Beer" and "beer" would be the same type to the user.
alter table public.expense_types drop constraint expense_types_user_id_name_key;
create unique index expense_types_user_name on public.expense_types (user_id, lower(name));

create function private.type_errors(user_id uuid, type_id uuid, name text, colour text)
returns jsonb
language plpgsql
stable
set search_path = ''
as $$
declare
  errors jsonb := '[]'::jsonb;
begin
  if name = '' then
    errors := errors || private.field_error('name', 'required');
  elsif char_length(name) > 40 then
    errors := errors || private.field_error('name', 'too_long', jsonb_build_object('max', 40));
  elsif name !~ '[[:alpha:]]' then
    errors := errors || private.field_error('name', 'no_letters');
  elsif exists (
    select 1 from public.expense_types t
    where t.user_id = type_errors.user_id and lower(t.name) = lower(type_errors.name) and t.id is distinct from type_id
  ) then
    errors := errors || private.field_error('name', 'taken');
  end if;
  if colour is null or colour not in ('orange', 'violet', 'green', 'blue', 'yellow', 'pink', 'neutral') then
    errors := errors || private.field_error('colour', 'unknown_colour');
  end if;
  return errors;
end;
$$;

create function public.create_type(name text, colour text, is_indulgence boolean)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  clean_name text := btrim(coalesce(name, ''));
  errors jsonb := private.type_errors(owner_id, null, clean_name, colour);
  new_id uuid;
begin
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  insert into public.expense_types (user_id, name, colour, is_indulgence)
  values (owner_id, clean_name, colour, coalesce(is_indulgence, false))
  returning id into new_id;
  return new_id;
exception when unique_violation then
  perform private.refuse('invalid', jsonb_build_array(private.field_error('name', 'taken')));
  return null;
end;
$$;

create function public.update_type(type_id uuid, name text, colour text, is_indulgence boolean)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  owner_id uuid := private.signed_in_user();
  clean_name text := btrim(coalesce(name, ''));
  current public.expense_types;
  errors jsonb;
begin
  select * into current from public.expense_types t where t.id = type_id and t.user_id = owner_id for update;
  if not found then
    perform private.refuse('not_found');
  end if;
  if current.is_builtin and clean_name <> current.name then
    perform private.refuse('invalid', jsonb_build_array(private.field_error('name', 'builtin_type')));
  end if;
  errors := private.type_errors(owner_id, type_id, clean_name, colour);
  if jsonb_array_length(errors) > 0 then
    perform private.refuse('invalid', errors);
  end if;
  update public.expense_types t
  set name = clean_name, colour = update_type.colour, is_indulgence = coalesce(update_type.is_indulgence, false)
  where t.id = type_id;
exception when unique_violation then
  perform private.refuse('invalid', jsonb_build_array(private.field_error('name', 'taken')));
end;
$$;

-- A deleted type's expenses move to the built-in Other, so no spending disappears from the totals.
create function public.delete_type(type_id uuid)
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
  delete from public.expense_types t where t.id = type_id;
end;
$$;

revoke execute on function private.type_errors(uuid, uuid, text, text) from public, anon;
grant execute on function private.type_errors(uuid, uuid, text, text) to authenticated;
revoke execute on function
  public.create_type(text, text, boolean),
  public.update_type(uuid, text, text, boolean),
  public.delete_type(uuid)
from public, anon;
grant execute on function
  public.create_type(text, text, boolean),
  public.update_type(uuid, text, text, boolean),
  public.delete_type(uuid)
to authenticated;
