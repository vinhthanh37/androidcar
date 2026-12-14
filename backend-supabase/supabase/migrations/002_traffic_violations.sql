-- =========================================================
-- AutoCar OS - Migration 002: Traffic Violations (Phạt Nguội)
-- =========================================================

-- 1. Extend devices table with vehicle plate & auto-check settings
alter table public.devices
    add column if not exists license_plate text,
    add column if not exists vehicle_type int not null default 1,
    add column if not exists auto_check_violation boolean not null default true;

create index if not exists idx_devices_auto_check
    on public.devices(auto_check_violation)
    where license_plate is not null;

-- 2. Traffic Violations table with deduplication hash & one-time notification lock
create table if not exists public.traffic_violations (
    id uuid primary key default gen_random_uuid(),
    hardware_id text not null references public.devices(hardware_id) on delete cascade,
    license_plate text not null,
    violation_hash text unique not null,
    violation_time text not null,
    location text not null,
    behavior text not null,
    status text not null default 'CHƯA XỬ PHẠT',
    detection_unit text default '',
    is_notified boolean not null default false,
    created_at timestamptz not null default now()
);

create index if not exists idx_traffic_violations_hw_notified
    on public.traffic_violations(hardware_id, is_notified);

create index if not exists idx_traffic_violations_plate
    on public.traffic_violations(license_plate);

-- 3. Row Level Security (RLS)
alter table public.traffic_violations enable row level security;

create policy "Service role full access traffic_violations"
    on public.traffic_violations for all
    using (auth.role() = 'service_role')
    with check (auth.role() = 'service_role');

-- Allow Android client (anon key) to read violations filtered by hardware_id
create policy "Anon can read traffic_violations"
    on public.traffic_violations for select
    to anon, authenticated
    using (true);
