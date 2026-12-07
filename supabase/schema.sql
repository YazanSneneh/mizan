-- Run once in Supabase: SQL Editor -> New query -> paste -> Run

create table if not exists categories (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  name text not null,
  kind text not null default 'expense' check (kind in ('expense','income')),
  monthly_budget numeric(12,3),
  unique (user_id, name)
);

create table if not exists transactions (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  amount numeric(12,3) not null check (amount > 0),
  type text not null check (type in ('expense','income')),
  category_id bigint references categories(id) on delete set null,
  merchant text,
  note text,
  occurred_at timestamptz not null default now(),
  source text not null default 'manual',
  needs_review boolean not null default false,
  dedupe_hash text,
  created_at timestamptz not null default now(),
  unique (user_id, dedupe_hash)
);
create index if not exists tx_user_time on transactions (user_id, occurred_at desc);

create table if not exists merchant_rules (
  id bigint generated always as identity primary key,
  user_id uuid not null default auth.uid(),
  pattern text not null,
  category_id bigint not null references categories(id) on delete cascade,
  unique (user_id, pattern)
);

alter table categories enable row level security;
alter table transactions enable row level security;
alter table merchant_rules enable row level security;

create policy "own rows" on categories for all
  using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy "own rows" on transactions for all
  using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy "own rows" on merchant_rules for all
  using (user_id = auth.uid()) with check (user_id = auth.uid());

-- Let the signed-in app user reach the tables through the API
grant usage on schema public to authenticated;
grant select, insert, update, delete on all tables in schema public to authenticated;
