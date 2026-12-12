begin;

create extension if not exists pgtap with schema extensions;

select plan(4);

select is(
  (select coalesce(string_agg(tablename, ', '), '') from pg_catalog.pg_tables where schemaname = 'public' and not rowsecurity),
  '', 'every public table has row-level security');

select is(
  (select coalesce(string_agg(distinct grantee || ' ' || privilege_type || ' ' || table_name, ', '), '')
   from information_schema.role_table_grants
   where table_schema = 'public'
     and grantee in ('anon', 'authenticated')
     and privilege_type in ('INSERT', 'UPDATE', 'DELETE', 'TRUNCATE')),
  '', 'the app cannot write any table directly; writes go through functions');

select is(
  (select coalesce(string_agg(p.proname, ', '), '')
   from pg_catalog.pg_proc p
   join pg_catalog.pg_namespace n on n.oid = p.pronamespace
   where n.nspname in ('public', 'private') and has_function_privilege('anon', p.oid, 'execute')),
  '', 'a signed-out caller cannot run any function');

select is(
  (select coalesce(string_agg(p.proname, ', '), '')
   from pg_catalog.pg_proc p
   join pg_catalog.pg_namespace n on n.oid = p.pronamespace
   where n.nspname in ('public', 'private')
     and p.prosecdef
     and not exists (select 1 from unnest(coalesce(p.proconfig, '{}')) setting where setting like 'search_path=%')),
  '', 'every function that runs with its owner''s rights fixes its search path');

select * from finish();
rollback;
