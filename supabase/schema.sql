-- Mizan v2 schema. Run the WHOLE file once in Supabase: SQL Editor -> New query -> paste -> Run.
-- It drops and recreates the tables, so it is only safe while the app holds no real data.

drop table if exists merchant_rules, transactions, commitments, debts, goals, investments,
  allocation_rules, income_sources, settings, categories cascade;
drop function if exists public.account_balance();

create table categories (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  name text not null,
  name_en text,
  kind text not null default 'expense' check (kind in ('expense','income')),
  tag text,
  monthly_budget numeric(12,3),
  unique (user_id, name)
);

create table income_sources (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  name text not null,
  kind text not null default 'regular' check (kind in ('regular','occasional')),
  expected numeric(12,3) not null default 0,
  pay_day int
);

create table transactions (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  amount numeric(12,3) not null check (amount > 0),
  type text not null check (type in ('expense','income')),
  category_id bigint references categories(id) on delete set null,
  income_source_id bigint references income_sources(id) on delete set null,
  merchant text,
  note text,
  occurred_at timestamptz not null default now(),
  source text not null default 'manual',
  payment_method text not null default 'card' check (payment_method in ('card','cliq','cash','other')),
  scope text not null default 'family' check (scope in ('family','personal')),
  needs_review boolean not null default false,
  dedupe_hash text,
  created_at timestamptz not null default now(),
  unique (user_id, dedupe_hash)
);
create index tx_user_time on transactions (user_id, occurred_at desc);

create table merchant_rules (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  pattern text not null,
  category_id bigint not null references categories(id) on delete cascade,
  unique (user_id, pattern)
);

create table commitments (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  name text not null,
  amount numeric(12,3) not null,
  due_day int not null default 1,
  payment_method text
);

create table debts (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  name text not null,
  direction text not null default 'owe' check (direction in ('owe','owed')),
  original numeric(12,3) not null default 0,
  remaining numeric(12,3) not null default 0,
  interest_rate numeric(6,2),
  monthly_payment numeric(12,3),
  due_day int
);

create table goals (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  name text not null,
  kind text not null default 'savings' check (kind in ('emergency','savings','car','other')),
  target numeric(12,3) not null default 0,
  saved numeric(12,3) not null default 0,
  target_date date
);

create table investments (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  name text not null,
  contributed numeric(12,3) not null default 0,
  current_value numeric(12,3) not null default 0
);

create table allocation_rules (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  applies_to text not null check (applies_to in ('regular','occasional')),
  bucket text not null,
  kind text not null check (kind in ('fixed','percent')),
  value numeric(12,3) not null default 0
);

create table settings (
  user_id uuid primary key default auth.uid(),
  opening_balance numeric(12,3) not null default 0
);

-- Money you actually have = opening balance + income - expenses (row-level security limits it to you)
create function public.account_balance() returns numeric
language sql stable security invoker as $$
  select coalesce((select opening_balance from public.settings limit 1), 0)
       + coalesce((select sum(case when type = 'income' then amount else -amount end) from public.transactions), 0)
$$;

do $$
declare t text;
begin
  foreach t in array array['categories','income_sources','transactions','merchant_rules','commitments',
                           'debts','goals','investments','allocation_rules','settings'] loop
    execute format('alter table %I enable row level security', t);
    execute format('create policy "own rows" on %I for all using (user_id = auth.uid()) with check (user_id = auth.uid())', t);
  end loop;
end $$;

grant usage on schema public to authenticated;
grant select, insert, update, delete on all tables in schema public to authenticated;
grant execute on function public.account_balance() to authenticated;
