-- =========================================================
-- AutoCar OS - Supabase PostgreSQL Schema & RLS Policies
-- =========================================================

create extension if not exists "pgcrypto";

-- 1. Devices table (hardware-locked)
create table if not exists public.devices (
    id uuid primary key default gen_random_uuid(),
    hardware_id text unique not null,
    trial_activated boolean not null default false,
    is_first_purchase_claimed boolean not null default false,
    created_at timestamptz not null default now(),
    last_seen_at timestamptz not null default now()
);

-- 2. Subscriptions table
create table if not exists public.subscriptions (
    id uuid primary key default gen_random_uuid(),
    hardware_id text not null references public.devices(hardware_id) on delete cascade,
    status text not null check (status in ('TRIAL', 'ACTIVE', 'LIFETIME_GIFT', 'EXPIRED')),
    plan_months int not null default 0,
    order_code text unique,
    amount_vnd bigint not null default 0,
    expires_at timestamptz not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists idx_subscriptions_hardware_id on public.subscriptions(hardware_id);
create index if not exists idx_subscriptions_order_code on public.subscriptions(order_code);

-- 3. Single-use Gift Codes (LIFETIME_GIFT)
create table if not exists public.gift_codes (
    code text primary key,
    is_used boolean not null default false,
    used_by_hardware_id text references public.devices(hardware_id),
    used_at timestamptz,
    note text default '',
    created_at timestamptz not null default now()
);

-- 4. Community Crowdsourced Speed Cameras
create table if not exists public.community_cameras (
    id bigserial primary key,
    lat double precision not null,
    lon double precision not null,
    speed_limit int not null check (speed_limit between 10 and 150),
    bearing real not null default -1,
    reported_by_hardware_id text not null,
    status text not null default 'pending' check (status in ('pending', 'approved', 'rejected')),
    created_at timestamptz not null default now()
);

create index if not exists idx_community_cameras_status on public.community_cameras(status);

-- =========================================================
-- Row Level Security (RLS)
-- =========================================================
alter table public.devices enable row level security;
alter table public.subscriptions enable row level security;
alter table public.gift_codes enable row level security;
alter table public.community_cameras enable row level security;

-- Only Edge Functions (service_role) may read/write devices, subscriptions, gift_codes
create policy "Service role full access devices"
    on public.devices for all
    using (auth.role() = 'service_role')
    with check (auth.role() = 'service_role');

create policy "Service role full access subscriptions"
    on public.subscriptions for all
    using (auth.role() = 'service_role')
    with check (auth.role() = 'service_role');

create policy "Service role full access gift_codes"
    on public.gift_codes for all
    using (auth.role() = 'service_role')
    with check (auth.role() = 'service_role');

-- Crowdsourcing: clients can submit new cameras & read approved ones
create policy "Anon can report community cameras"
    on public.community_cameras for insert
    to anon, authenticated
    with check (true);

create policy "Anon can read approved community cameras"
    on public.community_cameras for select
    to anon, authenticated
    using (status = 'approved');
