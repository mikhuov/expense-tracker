begin;

create extension if not exists pgtap with schema extensions;

select plan(9);

create function pg_temp.sign_in_as(user_id uuid) returns void
language sql
as $$
  select set_config('role', 'authenticated', true),
    set_config('request.jwt.claims', jsonb_build_object('sub', user_id, 'session_id', user_id, 'role', 'authenticated')::text, true);
$$;

create function pg_temp.stored() returns bigint[]
language sql
as $$
  select array[
    (select count(*) from public.expenses),
    (select count(*) from public.expense_types),
    (select count(*) from public.income_sources),
    (select count(*) from public.income_month_amounts)
  ];
$$;

create function pg_temp.month_totals() returns jsonb
language sql
as $$
  select jsonb_agg(jsonb_build_array(v -> 'income' -> 'total_cents', v -> 'spent_cents', v -> 'left_cents') order by m)
  from generate_series('2025-11-01'::date, private.current_month(private.signed_in_user()), interval '1 month') m
  cross join lateral public.get_month(m::date) v;
$$;

insert into auth.users (id, email) values
  ('00000000-0000-0000-0000-00000000000a', 'first@example.com'),
  ('00000000-0000-0000-0000-00000000000b', 'second@example.com'),
  ('00000000-0000-0000-0000-00000000000c', 'third@example.com');
insert into auth.sessions (id, user_id) select id, id from auth.users where id::text like '00000000-0000-0000-0000-%';
update public.profiles set month_start_day = 25 where id::text like '00000000-0000-0000-0000-%';

select set_config('test.rows', $$[
  {"row": 2, "kind": "expense", "date": "2025-11-26", "type": "Food", "amount_cents": 1250, "note": "Lunch"},
  {"row": 3, "kind": "expense", "date": "2025-11-27", "type": "Muu", "amount_cents": 800, "note": null},
  {"row": 4, "kind": "income", "date": "2025-11-26", "type": "Salary", "amount_cents": 300000, "note": null},
  {"row": 5, "kind": "income", "date": "2025-12-01", "type": "Salary", "amount_cents": 5000, "note": null},
  {"row": 6, "kind": "expense", "date": "2025-13-01", "type": "Food", "amount_cents": 100, "note": null},
  {"row": 7, "kind": "expense", "date": "2025-11-28", "type": "Food", "amount_cents": 0, "note": null},
  {"row": 8, "kind": "gift", "date": "2025-11-28", "type": "Food", "amount_cents": 100, "note": null}
]$$, true);

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000a');
select set_config('test.before', pg_temp.stored()::text, true);
select set_config('test.preview', public.preview_import(current_setting('test.rows')::jsonb)::text, true);

select is(pg_temp.stored()::text, current_setting('test.before'), 'a preview writes nothing');

select is(
  (select jsonb_agg(jsonb_build_object('row', p -> 'row', 'field', p -> 'field', 'code', p -> 'code'))
   from jsonb_array_elements(current_setting('test.preview')::jsonb -> 'problems') p),
  '[{"row": 6, "field": "date", "code": "not_a_date"},
    {"row": 7, "field": "amount", "code": "not_positive"},
    {"row": 8, "field": "kind", "code": "unknown_kind"}]'::jsonb,
  'each problem carries the row it was found on');

select is(
  public.run_import(current_setting('test.rows')::jsonb) - 'problems',
  '{"ready": 4, "duplicates": 0}'::jsonb,
  'the readable rows are added');

select is(
  (select array_agg(t.is_builtin order by e.amount_cents) from public.expenses e join public.expense_types t on t.id = e.type_id),
  array[true, false],
  'Muu goes to the built-in type and an unknown type is created');

select is(
  array[private.month_income('00000000-0000-0000-0000-00000000000a', '2025-11-01'),
    private.month_income('00000000-0000-0000-0000-00000000000a', '2025-12-01')],
  array[null, 305000]::bigint[],
  'with the month starting on the 25th, income from 26 November and 1 December lands in December');

select set_config('test.before', pg_temp.stored()::text, true);
select is(
  public.run_import(current_setting('test.rows')::jsonb) - 'problems' || jsonb_build_object('stored', pg_temp.stored()),
  jsonb_build_object('ready', 0, 'duplicates', 4, 'stored', current_setting('test.before')::bigint[]),
  'a second run adds nothing');

select public.create_income_source('Side job', 20000);
select set_config('test.export', public.get_export()::text, true);
select set_config('test.totals', pg_temp.month_totals()::text, true);

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000b');
select public.run_import((
  select jsonb_agg(r)
  from (
    select e || '{"kind": "expense"}'::jsonb as r from jsonb_array_elements(current_setting('test.export')::jsonb -> 'expenses') e
    union all
    select i || '{"kind": "income"}'::jsonb from jsonb_array_elements(current_setting('test.export')::jsonb -> 'incomes') i
  ) rows
));
select is(pg_temp.month_totals()::text, current_setting('test.totals'), 'an export imported into an empty account gives the same month totals');

select pg_temp.sign_in_as('00000000-0000-0000-0000-00000000000c');
select public.create_income_source('Salary', 320000);
select set_config('test.before', pg_temp.stored()::text, true);
select set_config('test.again', public.run_import((
  select jsonb_agg(i || '{"kind": "income"}'::jsonb) from jsonb_array_elements(public.get_export() -> 'incomes') i
))::text, true);
select is(
  jsonb_build_object('ready', current_setting('test.again')::jsonb -> 'ready', 'stored', pg_temp.stored()),
  jsonb_build_object('ready', 0, 'stored', current_setting('test.before')::bigint[]),
  'incomes that come from a usual amount are duplicates when imported again');

select public.delete_income_source(public.create_income_source('Bonus', 10000));
select public.run_import(jsonb_build_array(jsonb_build_object(
  'row', 2, 'kind', 'income', 'date', private.current_month(private.signed_in_user()), 'type', 'Bonus', 'amount_cents', 5000
)));
select is(
  (select l.amount_cents from private.month_income_lines(private.signed_in_user(), private.current_month(private.signed_in_user())) l
   where l.name = 'Bonus'),
  5000,
  'an income for a source that has ended counts in its month');

select * from finish();
rollback;
