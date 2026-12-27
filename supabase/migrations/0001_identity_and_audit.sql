-- =========================================================================
-- ClassNest 0001: identity, audit, RLS helper pattern
-- =========================================================================
-- Apply this file before 0002. It can be re-run safely on a fresh dev project.
--
-- public.users is the application authority for role + active/status. Supabase
-- Auth only proves who signed in. All client writes are denied; Edge Functions
-- using the server secret key (or service-role RPCs) are the only writers.

-- Private schema: not exposed through PostgREST.
create schema if not exists app_private;
revoke all on schema app_private from public;

-- -------------------------------------------------------------------------
-- public.users: one row per Auth user. Minimal directory data only; sensitive
-- profile data goes in student_profiles / teacher_profiles in a later phase.
-- -------------------------------------------------------------------------
create table if not exists public.users (
    id          uuid primary key references auth.users(id) on delete cascade,
    role        text not null check (role in ('STUDENT', 'TEACHER', 'ADMIN')),
    active      boolean not null default false,
    status      text not null default 'PENDING'
                check (status in ('ACTIVE', 'PENDING', 'REJECTED', 'DISABLED')),
    name        text not null,
    email       text not null,
    roll_number text,
    employee_id text,
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now(),
    constraint users_active_requires_active_status
      check (not active or status = 'ACTIVE')
);

create index if not exists users_role_status_idx on public.users (role, status);

alter table public.users enable row level security;

-- No direct client writes at all. Clients may only SELECT rows allowed below.
revoke all on table public.users from anon, authenticated;
grant select on table public.users to authenticated;
grant all on table public.users to service_role;

-- Returns the caller's role ONLY when the caller is active and ACTIVE.
-- SECURITY DEFINER lets the function read public.users without recursive RLS;
-- empty search_path + schema-qualified names prevent search_path hijacking.
create or replace function app_private.current_app_role()
returns text
language sql
stable
security definer
set search_path = ''
as $$
    select u.role
    from public.users u
    where u.id = (select auth.uid())
      and u.active = true
      and u.status = 'ACTIVE'
$$;

revoke all on function app_private.current_app_role() from public, anon, authenticated;
grant usage on schema app_private to authenticated;
grant execute on function app_private.current_app_role() to authenticated;

-- A user always sees their own row (pending/rejected/disabled users too, so
-- the app can show the right gate). Active admins see every row.
drop policy if exists "users_select_own_or_admin" on public.users;
create policy "users_select_own_or_admin"
on public.users for select
to authenticated
using (
    id = (select auth.uid())
    or app_private.current_app_role() = 'ADMIN'
);

-- -------------------------------------------------------------------------
-- Append-only audit log. Edge Functions / service-role RPCs write with the
-- server secret key only; active admins can read through RLS. Never store
-- secrets, payment credentials or medical documents here.
-- -------------------------------------------------------------------------
create table if not exists public.audit_logs (
    id          bigint generated always as identity primary key,
    actor_id    uuid,
    actor_role  text,
    action      text not null,
    entity_type text not null,
    entity_id   text,
    before      jsonb,
    after       jsonb,
    reason      text,
    request_id  text,
    created_at  timestamptz not null default now()
);

create index if not exists audit_logs_entity_idx
    on public.audit_logs (entity_type, entity_id, created_at desc);
create index if not exists audit_logs_created_idx
    on public.audit_logs (created_at desc);

alter table public.audit_logs enable row level security;
revoke all on table public.audit_logs from anon, authenticated;
grant select on table public.audit_logs to authenticated;
grant all on table public.audit_logs to service_role;
grant usage, select on all sequences in schema public to service_role;

drop policy if exists "audit_logs_select_admin" on public.audit_logs;
create policy "audit_logs_select_admin"
on public.audit_logs for select
to authenticated
using (app_private.current_app_role() = 'ADMIN');

-- -------------------------------------------------------------------------
-- Private Storage buckets (used by later phases). No client storage.objects
-- policies are created here: attachments are uploaded/downloaded only through
-- short-lived signed URLs issued by Edge Functions after they verify the caller.
-- -------------------------------------------------------------------------
insert into storage.buckets (id, name, public)
values
    ('leave-docs', 'leave-docs', false),
    ('note-attachments', 'note-attachments', false),
    ('announcement-attachments', 'announcement-attachments', false),
    ('fee-receipts', 'fee-receipts', false),
    ('offline-sheets', 'offline-sheets', false)
on conflict (id) do nothing;
