-- =========================================================================
-- ClassNest 0005 (Phases 6-7): QR attendance sessions, offline admin
-- attendance, reconciliation cases, corrections, summaries and holidays.
-- Tokens live only in the server-only attendance_session_secrets table.
-- =========================================================================

create table if not exists public.holidays (
    id               uuid primary key default gen_random_uuid(),
    academic_year_id uuid not null references public.academic_years(id) on delete cascade,
    date             date not null,
    name             text not null,
    created_at       timestamptz not null default now(),
    unique (academic_year_id, date)
);

create table if not exists public.attendance_sessions (
    id                      uuid primary key default gen_random_uuid(),
    offering_id             uuid not null references public.offerings(id) on delete cascade,
    subject_id              uuid references public.subjects(id) on delete set null,
    subject_code            text not null default '',
    subject_name            text not null default '',
    section_id              uuid not null references public.sections(id) on delete cascade,
    branch_id               uuid,
    teacher_id              uuid not null references public.users(id),
    teacher_name            text not null default '',
    slot_id                 uuid references public.timetable_slots(id) on delete set null,
    date                    date not null,
    scheduled_start_at      timestamptz,
    scheduled_end_at        timestamptz,
    started_at              timestamptz,
    closed_at               timestamptz,
    status                  text not null default 'OPEN'
                            check (status in ('OPEN', 'CLOSED', 'DISCREPANCY', 'FINALIZED')),
    origin                  text not null default 'TEACHER_QR'
                            check (origin in ('TEACHER_QR', 'ADMIN_OFFLINE_CHECK')),
    adhoc                   boolean not null default false,
    teacher_session_missing boolean not null default false,
    qr_rotation_sec         int not null default 15,
    counts                  jsonb not null default '{"present":0,"absent":0,"manual":0,"offline":0}'::jsonb,
    offline_batch_id        uuid,
    finalized_at            timestamptz,
    created_at              timestamptz not null default now(),
    updated_at              timestamptz not null default now()
);
create index if not exists attendance_sessions_teacher_idx
    on public.attendance_sessions (teacher_id, date desc);
create index if not exists attendance_sessions_offering_idx
    on public.attendance_sessions (offering_id, date desc);
create index if not exists attendance_sessions_section_idx
    on public.attendance_sessions (section_id, date desc);
create index if not exists attendance_sessions_status_idx
    on public.attendance_sessions (status, scheduled_end_at);

create table if not exists public.attendance_session_secrets (
    session_id    uuid primary key references public.attendance_sessions(id) on delete cascade,
    token_hash    text not null,
    token_version int not null default 1,
    expires_at    timestamptz not null,
    rotated_at    timestamptz not null default now(),
    created_at    timestamptz not null default now()
);

create table if not exists public.offline_attendance_batches (
    id                 uuid primary key default gen_random_uuid(),
    session_id         uuid not null references public.attendance_sessions(id) on delete cascade,
    offering_id        uuid not null references public.offerings(id) on delete cascade,
    section_id         uuid not null references public.sections(id) on delete cascade,
    date               date not null,
    slot_id            uuid,
    entered_by         uuid not null references public.users(id),
    entered_at         timestamptz not null default now(),
    source             text not null default 'PHYSICAL_ROLLCALL'
                       check (source in ('PHYSICAL_ROLLCALL', 'CSV', 'PAPER_REGISTER')),
    sheet_path         text,
    version            int not null default 1,
    supersedes_batch_id uuid,
    reason             text,
    status             text not null default 'APPLIED' check (status in ('APPLIED', 'SUPERSEDED'))
);
create index if not exists offline_batches_session_idx
    on public.offline_attendance_batches (session_id, version desc);

create table if not exists public.offline_attendance_entries (
    batch_id     uuid not null references public.offline_attendance_batches(id) on delete cascade,
    student_id   uuid not null references public.users(id),
    student_name text not null,
    roll_number  text not null default '',
    status       text not null check (status in ('PRESENT', 'ABSENT')),
    note         text,
    primary key (batch_id, student_id)
);

create table if not exists public.attendance_records (
    id                  uuid primary key default gen_random_uuid(),
    session_id          uuid not null references public.attendance_sessions(id) on delete cascade,
    offering_id         uuid not null references public.offerings(id) on delete cascade,
    section_id          uuid not null references public.sections(id) on delete cascade,
    teacher_id          uuid not null references public.users(id),
    student_id          uuid not null references public.users(id) on delete cascade,
    student_name        text not null,
    roll_number         text not null default '',
    date                date not null,
    teacher_status      text check (teacher_status in ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED')),
    teacher_source      text check (teacher_source in ('QR', 'MANUAL_TEACHER', 'ADMIN_OFFLINE_ONLY')),
    marked_at           timestamptz,
    marked_by           uuid,
    manual_reason       text,
    device_id_hash      text,
    token_version       int,
    offline_status      text check (offline_status in ('PRESENT', 'ABSENT')),
    offline_batch_id    uuid,
    verification_status text not null default 'PENDING'
                        check (verification_status in ('PENDING', 'MATCHED', 'CONFLICT', 'RESOLVED', 'TEACHER_MISSING')),
    conflict_type       text,
    finalized           boolean not null default false,
    final_status        text check (final_status in ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED')),
    finalized_at        timestamptz,
    resolved_by         uuid,
    resolution_reason   text,
    created_at          timestamptz not null default now(),
    updated_at          timestamptz not null default now(),
    unique (session_id, student_id)
);
create index if not exists attendance_records_student_idx
    on public.attendance_records (student_id, finalized, date desc);
create index if not exists attendance_records_session_idx
    on public.attendance_records (session_id, verification_status);
create index if not exists attendance_records_offering_idx
    on public.attendance_records (offering_id, student_id);

create table if not exists public.reconciliation_cases (
    id              uuid primary key default gen_random_uuid(),
    session_id      uuid not null references public.attendance_sessions(id) on delete cascade,
    offering_id     uuid not null references public.offerings(id) on delete cascade,
    section_id      uuid not null references public.sections(id) on delete cascade,
    teacher_id      uuid not null references public.users(id),
    student_id      uuid not null references public.users(id) on delete cascade,
    student_name    text not null,
    roll_number     text not null default '',
    date            date not null,
    teacher_status  text,
    offline_status  text,
    conflict_type   text not null,
    status          text not null default 'OPEN' check (status in ('OPEN', 'RESOLVED')),
    resolution      text check (resolution in ('FINAL_PRESENT', 'FINAL_ABSENT', 'FINAL_LATE', 'FINAL_EXCUSED', 'SUPERSEDED')),
    resolution_note text,
    resolved_by     uuid,
    resolved_at     timestamptz,
    created_at      timestamptz not null default now()
);
create index if not exists reconciliation_cases_status_idx
    on public.reconciliation_cases (status, created_at desc);
create index if not exists reconciliation_cases_teacher_idx
    on public.reconciliation_cases (teacher_id, status);
create index if not exists reconciliation_cases_session_idx
    on public.reconciliation_cases (session_id);

create table if not exists public.attendance_corrections (
    id            bigint generated always as identity primary key,
    session_id    uuid not null references public.attendance_sessions(id) on delete cascade,
    student_id    uuid not null references public.users(id) on delete cascade,
    before_status text not null,
    after_status  text not null,
    reason        text not null,
    corrected_by  uuid not null references public.users(id),
    created_at    timestamptz not null default now()
);
create index if not exists attendance_corrections_session_idx
    on public.attendance_corrections (session_id, created_at desc);

create table if not exists public.attendance_summaries (
    student_id        uuid not null references public.users(id) on delete cascade,
    offering_id       uuid not null references public.offerings(id) on delete cascade,
    section_id        uuid not null references public.sections(id) on delete cascade,
    academic_year_id  uuid not null references public.academic_years(id) on delete cascade,
    teacher_id        uuid not null references public.users(id),
    finalized_sessions int not null default 0,
    present           int not null default 0,
    absent            int not null default 0,
    late              int not null default 0,
    excused           int not null default 0,
    percentage_bps    int not null default 0,
    updated_at        timestamptz not null default now(),
    primary key (student_id, offering_id)
);

-- -------------------------------------------------------------------------
-- RLS
-- -------------------------------------------------------------------------
alter table public.holidays enable row level security;
revoke all on table public.holidays from public, anon, authenticated;
grant select on table public.holidays to authenticated;
grant all on table public.holidays to service_role;
drop policy if exists "holidays_select_active" on public.holidays;
create policy "holidays_select_active" on public.holidays
for select to authenticated using (app_private.current_app_role() is not null);

create or replace function app_private.teaches_offering(p_offering_id uuid) returns boolean
language sql stable security definer set search_path = ''
as $$
    select exists (
        select 1 from public.offerings o
        where o.id = p_offering_id
          and (o.primary_teacher_id = (select auth.uid())
               or exists (select 1 from public.offering_teachers ot
                          where ot.offering_id = o.id and ot.teacher_id = (select auth.uid())))
    )
$$;
revoke all on function app_private.teaches_offering(uuid) from public, anon, authenticated;

-- Actor-explicit variant for the service-role API RPCs (no auth.uid context).
create or replace function app_private.actor_teaches(p_actor uuid, p_offering_id uuid) returns boolean
language sql stable security definer set search_path = ''
as $$
    select exists (
        select 1 from public.offerings o
        where o.id = p_offering_id
          and (o.primary_teacher_id = p_actor
               or exists (select 1 from public.offering_teachers ot
                          where ot.offering_id = o.id and ot.teacher_id = p_actor))
    )
$$;
revoke all on function app_private.actor_teaches(uuid, uuid) from public, anon, authenticated;

alter table public.attendance_sessions enable row level security;
revoke all on table public.attendance_sessions from public, anon, authenticated;
grant select on table public.attendance_sessions to authenticated;
grant all on table public.attendance_sessions to service_role;
drop policy if exists "attendance_sessions_select_scoped" on public.attendance_sessions;
create policy "attendance_sessions_select_scoped" on public.attendance_sessions
for select to authenticated using (
    app_private.is_active_admin()
    or teacher_id = (select auth.uid())
    or app_private.teaches_offering(offering_id)
);

alter table public.attendance_session_secrets enable row level security;
revoke all on table public.attendance_session_secrets from public, anon, authenticated;
grant all on table public.attendance_session_secrets to service_role;

alter table public.offline_attendance_batches enable row level security;
revoke all on table public.offline_attendance_batches from public, anon, authenticated;
grant select on table public.offline_attendance_batches to authenticated;
grant all on table public.offline_attendance_batches to service_role;
drop policy if exists "offline_batches_select_scoped" on public.offline_attendance_batches;
create policy "offline_batches_select_scoped" on public.offline_attendance_batches
for select to authenticated using (app_private.is_active_admin() or app_private.teaches_offering(offering_id));

alter table public.offline_attendance_entries enable row level security;
revoke all on table public.offline_attendance_entries from public, anon, authenticated;
grant select on table public.offline_attendance_entries to authenticated;
grant all on table public.offline_attendance_entries to service_role;
drop policy if exists "offline_entries_select_scoped" on public.offline_attendance_entries;
create policy "offline_entries_select_scoped" on public.offline_attendance_entries
for select to authenticated using (
    app_private.is_active_admin()
    or exists (select 1 from public.offline_attendance_batches b
               where b.id = batch_id and app_private.teaches_offering(b.offering_id))
);

alter table public.attendance_records enable row level security;
revoke all on table public.attendance_records from public, anon, authenticated;
grant select on table public.attendance_records to authenticated;
grant all on table public.attendance_records to service_role;
drop policy if exists "attendance_records_select_scoped" on public.attendance_records;
create policy "attendance_records_select_scoped" on public.attendance_records
for select to authenticated using (
    app_private.is_active_admin()
    or app_private.teaches_offering(offering_id)
    or (student_id = (select auth.uid()) and finalized)
);

alter table public.reconciliation_cases enable row level security;
revoke all on table public.reconciliation_cases from public, anon, authenticated;
grant select on table public.reconciliation_cases to authenticated;
grant all on table public.reconciliation_cases to service_role;
drop policy if exists "reconciliation_cases_select_scoped" on public.reconciliation_cases;
create policy "reconciliation_cases_select_scoped" on public.reconciliation_cases
for select to authenticated using (
    app_private.is_active_admin()
    or teacher_id = (select auth.uid())
    or app_private.teaches_offering(offering_id)
);

alter table public.attendance_corrections enable row level security;
revoke all on table public.attendance_corrections from public, anon, authenticated;
grant select on table public.attendance_corrections to authenticated;
grant all on table public.attendance_corrections to service_role;
drop policy if exists "attendance_corrections_select_admin" on public.attendance_corrections;
create policy "attendance_corrections_select_admin" on public.attendance_corrections
for select to authenticated using (app_private.is_active_admin());

alter table public.attendance_summaries enable row level security;
revoke all on table public.attendance_summaries from public, anon, authenticated;
grant select on table public.attendance_summaries to authenticated;
grant all on table public.attendance_summaries to service_role;
drop policy if exists "attendance_summaries_select_scoped" on public.attendance_summaries;
create policy "attendance_summaries_select_scoped" on public.attendance_summaries
for select to authenticated using (
    app_private.is_active_admin()
    or app_private.teaches_offering(offering_id)
    or student_id = (select auth.uid())
);

-- -------------------------------------------------------------------------
-- Internal helpers (service_role / security definer only)
-- -------------------------------------------------------------------------
create or replace function app_private.issue_qr_token(p_session_id uuid, p_version int, p_ttl_sec int)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_token text;
    v_exp   timestamptz := now() + make_interval(secs => p_ttl_sec);
begin
    v_token := encode(sha256(convert_to(
        gen_random_uuid()::text || ':' || gen_random_uuid()::text || ':' || clock_timestamp()::text || ':' || random()::text,
        'UTF8'
    )), 'hex');
    insert into public.attendance_session_secrets (session_id, token_hash, token_version, expires_at, rotated_at)
    values (p_session_id, encode(sha256(convert_to(v_token, 'UTF8')), 'hex'), p_version, v_exp, now())
    on conflict (session_id) do update
    set token_hash = excluded.token_hash,
        token_version = excluded.token_version,
        expires_at = excluded.expires_at,
        rotated_at = now();
    return jsonb_build_object(
        'token', v_token, 'version', p_version, 'expires_at', v_exp,
        'payload', 'cn1.' || p_session_id::text || '.' || p_version::text || '.' || v_token
    );
end;
$$;
revoke all on function app_private.issue_qr_token(uuid, int, int) from public, anon, authenticated;

create or replace function app_private.refresh_session_counts(p_session_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_counts jsonb;
begin
    select jsonb_build_object(
        'present', count(*) filter (where r.teacher_status = 'PRESENT' or r.offline_status = 'PRESENT'),
        'absent', count(*) filter (where r.teacher_status = 'ABSENT'),
        'manual', count(*) filter (where r.teacher_source = 'MANUAL_TEACHER'),
        'scanned', count(*) filter (where r.teacher_source = 'QR'),
        'finalized', count(*) filter (where r.finalized)
    ) into v_counts
    from public.attendance_records r where r.session_id = p_session_id;
    update public.attendance_sessions set counts = coalesce(v_counts, '{}'::jsonb), updated_at = now()
    where id = p_session_id;
    return coalesce(v_counts, '{}'::jsonb);
end;
$$;
revoke all on function app_private.refresh_session_counts(uuid) from public, anon, authenticated;

create or replace function app_private.refresh_attendance_summary(p_student_id uuid, p_offering_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.attendance_summaries (
        student_id, offering_id, section_id, academic_year_id, teacher_id,
        finalized_sessions, present, absent, late, excused, percentage_bps, updated_at
    )
    select p_student_id, o.id, o.section_id, o.academic_year_id, o.primary_teacher_id,
           count(r.id),
           count(r.id) filter (where r.final_status = 'PRESENT'),
           count(r.id) filter (where r.final_status = 'ABSENT'),
           count(r.id) filter (where r.final_status = 'LATE'),
           count(r.id) filter (where r.final_status = 'EXCUSED'),
           case when count(r.id) = 0 then 0
                else ((count(r.id) filter (where r.final_status in ('PRESENT', 'LATE'))) * 10000 / count(r.id))::int end,
           now()
    from public.offerings o
    left join public.attendance_records r
      on r.offering_id = o.id and r.student_id = p_student_id and r.finalized = true
    where o.id = p_offering_id
    group by o.id, o.section_id, o.academic_year_id, o.primary_teacher_id
    on conflict (student_id, offering_id) do update
    set section_id = excluded.section_id,
        academic_year_id = excluded.academic_year_id,
        teacher_id = excluded.teacher_id,
        finalized_sessions = excluded.finalized_sessions,
        present = excluded.present,
        absent = excluded.absent,
        late = excluded.late,
        excused = excluded.excused,
        percentage_bps = excluded.percentage_bps,
        updated_at = now();
end;
$$;
revoke all on function app_private.refresh_attendance_summary(uuid, uuid) from public, anon, authenticated;

-- -------------------------------------------------------------------------
-- api_attendance(actor, payload)
-- -------------------------------------------------------------------------
create or replace function public.api_attendance(p_actor_id uuid, p_payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_actor        public.users%rowtype;
    v_op           text := lower(coalesce(p_payload ->> 'op', ''));
    v_cfg          public.institution_config%rowtype;
    v_tz           text;
    v_local_now    timestamp;
    v_today        date;
    v_offering     public.offerings%rowtype;
    v_section      public.sections%rowtype;
    v_slot         public.timetable_slots%rowtype;
    v_session      public.attendance_sessions%rowtype;
    v_secret       public.attendance_session_secrets%rowtype;
    v_rec          public.attendance_records%rowtype;
    v_case         public.reconciliation_cases%rowtype;
    v_batch        public.offline_attendance_batches%rowtype;
    v_issue        jsonb;
    v_id           uuid;
    v_pdate        date;
    v_version      int;
    v_grace        int;
    v_ttl          int;
    v_count        int;
    v_present      int;
    v_absent       int;
    v_manual       int;
    v_mark_count   int := 0;
    v_conflicts    int := 0;
    v_matched      int := 0;
    v_missing      boolean := false;
    v_teacher_st   text;
    v_offline_st   text;
    v_final_st     text;
    v_verif        text;
    v_conflict     text;
    v_case_id      uuid;
    v_reason       text;
    v_note         text;
    v_rows         jsonb;
    v_entries      jsonb;
    v_qr           text;
    v_m            text[];
    v_sid          uuid;
    v_ver          int;
    v_tok          text;
    v_hash         text;
    v_device       text;
    v_stu          record;
    v_roster       int;
    v_is_final     boolean;
    v_student      public.users%rowtype;
    v_action       text;
    v_res          text;
    v_before       text;
begin
    select * into v_actor from public.users where id = p_actor_id;
    if v_actor.id is null or not v_actor.active or v_actor.status <> 'ACTIVE' then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;
    select * into v_cfg from public.institution_config where id = 1;
    v_tz := coalesce(v_cfg.timezone, 'Asia/Kolkata');
    v_local_now := now() at time zone v_tz;
    v_today := v_local_now::date;

    -- =====================================================================
    -- Teacher: start / rotate / end / manual exception
    -- =====================================================================
    if v_op = 'start_session' then
        if v_actor.role <> 'TEACHER' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'offering_id')::uuid;
        select * into v_offering from public.offerings where id = v_id;
        if v_offering.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_offering.primary_teacher_id <> p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_offering.status <> 'ACTIVE' then raise exception 'offering_inactive' using errcode = 'P0001'; end if;
        if not exists (select 1 from public.academic_years a where a.id = v_offering.academic_year_id and a.status = 'ACTIVE') then
            raise exception 'year_not_active' using errcode = 'P0001';
        end if;
        v_pdate := coalesce(nullif(btrim(coalesce(p_payload ->> 'date', '')), '')::date, v_today);
        if v_pdate > v_today then raise exception 'invalid_date' using errcode = 'P0001'; end if;
        if exists (select 1 from public.holidays h where h.academic_year_id = v_offering.academic_year_id and h.date = v_pdate) then
            raise exception 'holiday' using errcode = 'P0001';
        end if;
        select * into v_section from public.sections where id = v_offering.section_id;

        -- Re-opening an already-open session rotates its QR instead of failing.
        select * into v_session from public.attendance_sessions s
        where s.offering_id = v_offering.id and s.date = v_pdate and s.status = 'OPEN' and s.origin = 'TEACHER_QR'
        order by s.created_at desc limit 1 for update;
        if v_session.id is not null then
            select coalesce(max(token_version), 0) into v_version from public.attendance_session_secrets where session_id = v_session.id;
            v_ttl := coalesce(v_cfg.qr_ttl_sec, 45);
            v_issue := app_private.issue_qr_token(v_session.id, v_version + 1, v_ttl);
            perform app_private.refresh_session_counts(v_session.id);
            select * into v_session from public.attendance_sessions where id = v_session.id;
            return jsonb_build_object('ok', true, 'already_open', true, 'session', to_jsonb(v_session),
                                      'qr', v_issue, 'server_now', now());
        end if;

        v_grace := coalesce(v_cfg.session_grace_min, 10);
        select * into v_slot from public.timetable_slots ts
        where ts.offering_id = v_offering.id and ts.active
          and ts.day_of_week = extract(isodow from v_pdate)::int
          and ts.effective_from <= v_pdate and (ts.effective_to is null or ts.effective_to >= v_pdate)
          and v_local_now::time between (ts.start_time - interval '10 minutes')
                                    and (ts.end_time + make_interval(mins => v_grace))
        order by ts.start_time desc limit 1;

        if v_slot.id is null then
            if coalesce(v_cfg.allow_adhoc_sessions, false) and v_pdate = v_today then
                v_missing := false;
                insert into public.attendance_sessions (
                    offering_id, subject_id, subject_code, subject_name, section_id, branch_id,
                    teacher_id, teacher_name, slot_id, date, scheduled_start_at, scheduled_end_at,
                    started_at, status, origin, adhoc, qr_rotation_sec
                ) values (
                    v_offering.id, v_offering.subject_id, v_offering.subject_code, v_offering.subject_name,
                    v_offering.section_id, v_offering.branch_id, v_actor.id, v_actor.name, null, v_pdate,
                    now(), now() + interval '60 minutes', now(), 'OPEN', 'TEACHER_QR', true,
                    coalesce(v_cfg.qr_rotation_sec, 15)
                ) returning * into v_session;
            else
                raise exception 'outside_timetable' using errcode = 'P0001';
            end if;
        else
            insert into public.attendance_sessions (
                offering_id, subject_id, subject_code, subject_name, section_id, branch_id,
                teacher_id, teacher_name, slot_id, date, scheduled_start_at, scheduled_end_at,
                started_at, status, origin, adhoc, qr_rotation_sec
            ) values (
                v_offering.id, v_offering.subject_id, v_offering.subject_code, v_offering.subject_name,
                v_offering.section_id, v_offering.branch_id, v_actor.id, v_actor.name, v_slot.id, v_pdate,
                (v_pdate + v_slot.start_time) at time zone v_tz,
                (v_pdate + v_slot.end_time) at time zone v_tz,
                now(), 'OPEN', 'TEACHER_QR', false, coalesce(v_cfg.qr_rotation_sec, 15)
            ) returning * into v_session;
        end if;
        v_issue := app_private.issue_qr_token(v_session.id, 1, coalesce(v_cfg.qr_ttl_sec, 45));
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'TEACHER', 'START_ATTENDANCE_SESSION', 'attendance_session', v_session.id::text,
                jsonb_build_object('offering_id', v_offering.id, 'date', v_pdate, 'adhoc', v_session.adhoc));
        return jsonb_build_object('ok', true, 'already_open', false, 'session', to_jsonb(v_session),
                                  'qr', v_issue, 'server_now', now());

    elsif v_op = 'rotate_qr' then
        if v_actor.role <> 'TEACHER' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'session_id')::uuid;
        select * into v_session from public.attendance_sessions where id = v_id for update;
        if v_session.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_session.teacher_id <> p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_session.status <> 'OPEN' then raise exception 'session_closed' using errcode = 'P0001'; end if;
        select coalesce(max(token_version), 0) into v_version from public.attendance_session_secrets where session_id = v_id;
        v_issue := app_private.issue_qr_token(v_id, v_version + 1, coalesce(v_cfg.qr_ttl_sec, 45));
        perform app_private.refresh_session_counts(v_id);
        select * into v_session from public.attendance_sessions where id = v_id;
        return jsonb_build_object('ok', true, 'session', to_jsonb(v_session), 'qr', v_issue, 'server_now', now());

    elsif v_op = 'end_session' then
        if v_actor.role <> 'TEACHER' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'session_id')::uuid;
        select * into v_session from public.attendance_sessions where id = v_id for update;
        if v_session.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_session.teacher_id <> p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_session.status <> 'OPEN' then
            return jsonb_build_object('ok', true, 'already_closed', true, 'session', to_jsonb(v_session));
        end if;
        delete from public.attendance_session_secrets where session_id = v_id;
        update public.attendance_sessions set status = 'CLOSED', closed_at = now(), updated_at = now() where id = v_id;
        perform app_private.refresh_session_counts(v_id);
        select * into v_session from public.attendance_sessions where id = v_id;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'TEACHER', 'END_ATTENDANCE_SESSION', 'attendance_session', v_id::text,
                jsonb_build_object('counts', v_session.counts));
        return jsonb_build_object('ok', true, 'already_closed', false, 'session', to_jsonb(v_session));

    elsif v_op = 'mark_manual_exception' then
        if v_actor.role <> 'TEACHER' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'session_id')::uuid;
        select * into v_session from public.attendance_sessions where id = v_id for update;
        if v_session.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_session.teacher_id <> p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_session.status <> 'OPEN' then raise exception 'session_closed' using errcode = 'P0001'; end if;
        select * into v_student from public.users where id = (p_payload ->> 'student_id')::uuid;
        if v_student.id is null or v_student.role <> 'STUDENT' then raise exception 'student_not_found' using errcode = 'P0001'; end if;
        if not exists (
            select 1 from public.enrollments e
            where e.student_id = v_student.id and e.section_id = v_session.section_id and e.status = 'ACTIVE'
              and e.academic_year_id = (select o.academic_year_id from public.offerings o where o.id = v_session.offering_id)
        ) then raise exception 'not_enrolled' using errcode = 'P0001'; end if;
        v_teacher_st := upper(btrim(coalesce(p_payload ->> 'status', '')));
        if v_teacher_st not in ('PRESENT', 'ABSENT') then raise exception 'invalid_status' using errcode = 'P0001'; end if;
        v_reason := btrim(coalesce(p_payload ->> 'reason', ''));
        if char_length(v_reason) < 2 or char_length(v_reason) > 300 then raise exception 'reason_required' using errcode = 'P0001'; end if;
        select * into v_rec from public.attendance_records where session_id = v_id and student_id = v_student.id for update;
        if v_rec.id is not null and v_rec.teacher_status = 'PRESENT' and v_rec.teacher_source = 'QR' then
            raise exception 'already_marked' using errcode = 'P0001';
        end if;
        if v_rec.id is null then
            insert into public.attendance_records (
                session_id, offering_id, section_id, teacher_id, student_id, student_name, roll_number, date,
                teacher_status, teacher_source, marked_at, marked_by, manual_reason, verification_status
            ) values (
                v_id, v_session.offering_id, v_session.section_id, v_session.teacher_id, v_student.id,
                v_student.name, coalesce(v_student.roll_number, ''), v_session.date,
                v_teacher_st, 'MANUAL_TEACHER', now(), p_actor_id, v_reason, 'PENDING'
            ) returning * into v_rec;
        else
            update public.attendance_records
            set teacher_status = v_teacher_st, teacher_source = 'MANUAL_TEACHER',
                marked_at = now(), marked_by = p_actor_id, manual_reason = v_reason, updated_at = now()
            where id = v_rec.id returning * into v_rec;
        end if;
        perform app_private.refresh_session_counts(v_id);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'TEACHER', 'MANUAL_ATTENDANCE_EXCEPTION', 'attendance_record', v_rec.id::text,
                jsonb_build_object('session_id', v_id, 'student_id', v_student.id, 'status', v_teacher_st, 'reason', v_reason));
        return jsonb_build_object('ok', true, 'record', to_jsonb(v_rec));

    -- =====================================================================
    -- Student: live-camera QR payload verification
    -- =====================================================================
    elsif v_op = 'mark_attendance' then
        if v_actor.role <> 'STUDENT' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        select count(*) into v_count from public.audit_logs
        where actor_id = p_actor_id and action in ('ATTENDANCE_SCAN_OK', 'ATTENDANCE_SCAN_FAILED')
          and created_at > now() - interval '1 minute';
        if v_count >= 30 then
            return jsonb_build_object('ok', false, 'error', 'rate_limited');
        end if;
        v_qr := btrim(coalesce(p_payload ->> 'qr_payload', ''));
        v_m := regexp_match(v_qr, E'^cn1\\.([0-9a-fA-F-]{36})\\.([0-9]+)\\.([0-9a-f]{32,128})$');
        if v_m is null then
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, reason)
            values (p_actor_id, 'STUDENT', 'ATTENDANCE_SCAN_FAILED', 'attendance_session', 'invalid_qr');
            return jsonb_build_object('ok', false, 'error', 'invalid_qr');
        end if;
        v_sid := v_m[1]::uuid;
        v_ver := v_m[2]::int;
        v_tok := v_m[3];
        select * into v_session from public.attendance_sessions where id = v_sid for update;
        if v_session.id is null then
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, reason)
            values (p_actor_id, 'STUDENT', 'ATTENDANCE_SCAN_FAILED', 'attendance_session', 'invalid_qr');
            return jsonb_build_object('ok', false, 'error', 'invalid_qr');
        end if;
        if v_session.status <> 'OPEN' then
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, reason)
            values (p_actor_id, 'STUDENT', 'ATTENDANCE_SCAN_FAILED', 'attendance_session', v_sid::text, 'session_closed');
            return jsonb_build_object('ok', false, 'error', 'session_closed');
        end if;
        select * into v_secret from public.attendance_session_secrets where session_id = v_sid;
        v_hash := encode(sha256(convert_to(v_tok, 'UTF8')), 'hex');
        if v_secret.session_id is null or v_secret.expires_at is null or v_secret.expires_at < now()
           or v_secret.token_version <> v_ver or v_secret.token_hash <> v_hash then
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, reason)
            values (p_actor_id, 'STUDENT', 'ATTENDANCE_SCAN_FAILED', 'attendance_session', v_sid::text, 'qr_expired');
            return jsonb_build_object('ok', false, 'error', 'qr_expired');
        end if;
        select * into v_offering from public.offerings where id = v_session.offering_id;
        if not exists (
            select 1 from public.enrollments e
            where e.student_id = p_actor_id and e.section_id = v_session.section_id and e.status = 'ACTIVE'
              and e.academic_year_id = v_offering.academic_year_id
        ) then
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, reason)
            values (p_actor_id, 'STUDENT', 'ATTENDANCE_SCAN_FAILED', 'attendance_session', v_sid::text, 'not_your_class');
            return jsonb_build_object('ok', false, 'error', 'not_your_class');
        end if;
        select * into v_rec from public.attendance_records where session_id = v_sid and student_id = p_actor_id;
        if v_rec.id is not null then
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, reason)
            values (p_actor_id, 'STUDENT', 'ATTENDANCE_SCAN_OK', 'attendance_session', v_sid::text, 'already_marked');
            return jsonb_build_object('ok', true, 'already_marked', true, 'marked_at', v_rec.marked_at,
                                      'status', coalesce(v_rec.teacher_status, 'ABSENT'),
                                      'subject_code', v_session.subject_code, 'subject_name', v_session.subject_name);
        end if;
        v_device := nullif(btrim(coalesce(p_payload ->> 'device_id', '')), '');
        if v_device is not null then
            if char_length(v_device) > 80 then v_device := substr(v_device, 1, 80); end if;
            if v_actor.active_device_id is null then
                update public.users set active_device_id = v_device, updated_at = now() where id = p_actor_id;
            elsif v_actor.active_device_id <> v_device then
                insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, reason)
                values (p_actor_id, 'STUDENT', 'ATTENDANCE_SCAN_FAILED', 'attendance_session', v_sid::text, 'device_mismatch');
                return jsonb_build_object('ok', false, 'error', 'device_mismatch');
            end if;
        end if;
        insert into public.attendance_records (
            session_id, offering_id, section_id, teacher_id, student_id, student_name, roll_number, date,
            teacher_status, teacher_source, marked_at, marked_by, device_id_hash, token_version, verification_status
        ) values (
            v_sid, v_session.offering_id, v_session.section_id, v_session.teacher_id, p_actor_id,
            v_actor.name, coalesce(v_actor.roll_number, ''), v_session.date,
            'PRESENT', 'QR', now(), p_actor_id,
            case when v_device is null then null else encode(sha256(convert_to(v_device, 'UTF8')), 'hex') end,
            v_ver, 'PENDING'
        ) returning * into v_rec;
        perform app_private.refresh_session_counts(v_sid);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'STUDENT', 'ATTENDANCE_SCAN_OK', 'attendance_session', v_sid::text,
                jsonb_build_object('record_id', v_rec.id, 'subject_code', v_session.subject_code));
        return jsonb_build_object('ok', true, 'already_marked', false, 'marked_at', v_rec.marked_at,
                                  'status', 'PRESENT', 'subject_code', v_session.subject_code,
                                  'subject_name', v_session.subject_name);

    elsif v_op = 'student_overview' then
        if v_actor.role <> 'STUDENT' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        return jsonb_build_object(
            'ok', true,
            'threshold_pct', coalesce(v_cfg.attendance_threshold_pct, 75),
            'pending_count', (select count(*) from public.attendance_records r
                              where r.student_id = p_actor_id and not r.finalized),
            'summaries', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.subject_code) from (
                    select s.offering_id, o.subject_code, o.subject_name, s.finalized_sessions, s.present,
                           s.absent, s.late, s.excused, s.percentage_bps, s.updated_at
                    from public.attendance_summaries s
                    join public.offerings o on o.id = s.offering_id
                    where s.student_id = p_actor_id
                ) t
            ), '[]'::jsonb),
            'recent', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.date desc, t.marked_at desc) from (
                    select r.id, r.date, r.session_id, s.subject_code, s.subject_name, r.teacher_status,
                           r.teacher_source, r.offline_status, r.verification_status, r.finalized, r.final_status,
                           r.marked_at, r.finalized_at, r.manual_reason
                    from public.attendance_records r
                    join public.attendance_sessions s on s.id = r.session_id
                    where r.student_id = p_actor_id
                    order by r.date desc, r.marked_at desc nulls last
                    limit 40
                ) t
            ), '[]'::jsonb)
        );

    -- =====================================================================
    -- Admin: offline attendance, reconciliation, corrections, reports
    -- =====================================================================
    elsif v_op = 'submit_offline_attendance' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'offering_id')::uuid;
        select * into v_offering from public.offerings where id = v_id;
        if v_offering.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        v_pdate := (p_payload ->> 'date')::date;
        if v_pdate is null or v_pdate > v_today then raise exception 'invalid_date' using errcode = 'P0001'; end if;
        v_entries := coalesce(p_payload -> 'entries', '[]'::jsonb);
        if jsonb_typeof(v_entries) <> 'array' then raise exception 'invalid_entries' using errcode = 'P0001'; end if;
        if exists (select 1 from jsonb_array_elements(v_entries) x
                   where upper(coalesce(x ->> 'status', '')) not in ('PRESENT', 'ABSENT')) then
            raise exception 'invalid_status' using errcode = 'P0001';
        end if;
        v_action := upper(btrim(coalesce(p_payload ->> 'source', 'PHYSICAL_ROLLCALL')));
        if v_action not in ('PHYSICAL_ROLLCALL', 'CSV', 'PAPER_REGISTER') then raise exception 'invalid_source' using errcode = 'P0001'; end if;
        v_reason := nullif(btrim(coalesce(p_payload ->> 'reason', '')), '');

        select * into v_session from public.attendance_sessions s
        where s.offering_id = v_offering.id and s.date = v_pdate and s.origin = 'TEACHER_QR'
        order by s.created_at desc limit 1 for update;
        if v_session.id is null then
            v_missing := true;
            select * into v_slot from public.timetable_slots ts
            where ts.offering_id = v_offering.id and ts.active
              and ts.day_of_week = extract(isodow from v_pdate)::int
              and ts.effective_from <= v_pdate and (ts.effective_to is null or ts.effective_to >= v_pdate)
            order by ts.start_time limit 1;
            insert into public.attendance_sessions (
                offering_id, subject_id, subject_code, subject_name, section_id, branch_id,
                teacher_id, teacher_name, slot_id, date, scheduled_start_at, scheduled_end_at,
                started_at, closed_at, status, origin, teacher_session_missing, qr_rotation_sec
            ) values (
                v_offering.id, v_offering.subject_id, v_offering.subject_code, v_offering.subject_name,
                v_offering.section_id, v_offering.branch_id, v_offering.primary_teacher_id, v_offering.primary_teacher_name,
                v_slot.id, v_pdate,
                case when v_slot.id is not null then (v_pdate + v_slot.start_time) at time zone v_tz else null end,
                case when v_slot.id is not null then (v_pdate + v_slot.end_time) at time zone v_tz else null end,
                null, now(), 'CLOSED', 'ADMIN_OFFLINE_CHECK', true, coalesce(v_cfg.qr_rotation_sec, 15)
            ) returning * into v_session;
        else
            v_missing := false;
            if v_session.status = 'OPEN' then
                delete from public.attendance_session_secrets where session_id = v_session.id;
                update public.attendance_sessions set status = 'CLOSED', closed_at = now(), updated_at = now() where id = v_session.id;
            end if;
            select ts.* into v_slot from public.timetable_slots ts where ts.id = v_session.slot_id;
        end if;

        select * into v_batch from public.offline_attendance_batches b
        where b.session_id = v_session.id and b.status = 'APPLIED' order by b.version desc limit 1 for update;
        if v_batch.id is not null then
            v_version := v_batch.version + 1;
            update public.offline_attendance_batches set status = 'SUPERSEDED' where id = v_batch.id;
            insert into public.offline_attendance_batches (
                session_id, offering_id, section_id, date, slot_id, entered_by, source, sheet_path,
                version, supersedes_batch_id, reason
            ) values (
                v_session.id, v_offering.id, v_offering.section_id, v_pdate, v_slot.id, p_actor_id, v_action,
                nullif(btrim(coalesce(p_payload ->> 'sheet_ref', '')), ''), v_version, v_batch.id, v_reason
            ) returning * into v_batch;
        else
            v_version := 1;
            insert into public.offline_attendance_batches (
                session_id, offering_id, section_id, date, slot_id, entered_by, source, sheet_path,
                version, reason
            ) values (
                v_session.id, v_offering.id, v_offering.section_id, v_pdate, v_slot.id, p_actor_id, v_action,
                nullif(btrim(coalesce(p_payload ->> 'sheet_ref', '')), ''), 1, v_reason
            ) returning * into v_batch;
        end if;

        update public.reconciliation_cases
        set status = 'RESOLVED', resolution = 'SUPERSEDED', resolved_by = p_actor_id, resolved_at = now(),
            resolution_note = 'Superseded by offline batch v' || v_version
        where session_id = v_session.id and status = 'OPEN';

        v_mark_count := 0;
        for v_stu in
            select e.student_id, u.name as student_name, coalesce(e.roll_number, u.roll_number, '') as roll_number
            from public.enrollments e
            join public.users u on u.id = e.student_id
            where e.status = 'ACTIVE' and e.section_id = v_offering.section_id
              and e.academic_year_id = v_offering.academic_year_id
            order by coalesce(e.roll_number, u.roll_number, ''), u.name
        loop
            select upper(coalesce(x ->> 'status', 'ABSENT')), nullif(btrim(coalesce(x ->> 'note', '')), '')
            into v_offline_st, v_note
            from jsonb_array_elements(v_entries) x
            where x ->> 'student_id' = v_stu.student_id::text limit 1;
            if v_offline_st is null then v_offline_st := 'ABSENT'; end if;

            insert into public.offline_attendance_entries (batch_id, student_id, student_name, roll_number, status, note)
            values (v_batch.id, v_stu.student_id, v_stu.student_name, v_stu.roll_number, v_offline_st, v_note)
            on conflict (batch_id, student_id) do nothing;

            select * into v_rec from public.attendance_records
            where session_id = v_session.id and student_id = v_stu.student_id for update;
            if v_rec.id is null then
                insert into public.attendance_records (
                    session_id, offering_id, section_id, teacher_id, student_id, student_name, roll_number, date,
                    teacher_status, teacher_source
                ) values (
                    v_session.id, v_offering.id, v_offering.section_id, v_session.teacher_id, v_stu.student_id,
                    v_stu.student_name, v_stu.roll_number, v_pdate, null, null
                ) returning * into v_rec;
            end if;
            v_teacher_st := v_rec.teacher_status;
            v_conflict := null;
            v_case_id := null;
            v_verif := 'MATCHED';
            v_final_st := null;
            v_is_final := false;

            if v_missing then
                v_conflict := 'TEACHER_MISSING_SESSION';
                v_verif := 'TEACHER_MISSING';
            elsif v_teacher_st is null then
                if v_offline_st = 'PRESENT' then
                    v_conflict := 'TEACHER_UNMARKED_OFFLINE_PRESENT';
                    v_verif := 'CONFLICT';
                else
                    v_final_st := 'ABSENT';
                    v_verif := 'MATCHED';
                    v_is_final := true;
                end if;
            elsif v_teacher_st in ('PRESENT', 'LATE', 'EXCUSED') then
                if v_offline_st = 'PRESENT' then
                    v_final_st := v_teacher_st;
                    v_verif := 'MATCHED';
                    v_is_final := true;
                else
                    v_conflict := case when v_rec.teacher_source = 'MANUAL_TEACHER'
                                       then 'MANUAL_EXCEPTION_MISMATCH'
                                       else 'TEACHER_PRESENT_OFFLINE_ABSENT' end;
                    v_verif := 'CONFLICT';
                end if;
            else -- teacher marked ABSENT
                if v_offline_st = 'PRESENT' then
                    v_conflict := 'TEACHER_ABSENT_OFFLINE_PRESENT';
                    v_verif := 'CONFLICT';
                else
                    v_final_st := 'ABSENT';
                    v_verif := 'MATCHED';
                    v_is_final := true;
                end if;
            end if;

            update public.attendance_records
            set teacher_source = case when v_teacher_st is null then 'ADMIN_OFFLINE_ONLY' else teacher_source end,
                offline_status = v_offline_st,
                offline_batch_id = v_batch.id,
                verification_status = v_verif,
                conflict_type = v_conflict,
                finalized = v_is_final,
                final_status = case when v_is_final then v_final_st else null end,
                finalized_at = case when v_is_final then coalesce(finalized_at, now()) else null end,
                updated_at = now()
            where id = v_rec.id;

            if v_conflict is not null then
                insert into public.reconciliation_cases (
                    session_id, offering_id, section_id, teacher_id, student_id, student_name, roll_number,
                    date, teacher_status, offline_status, conflict_type, status
                ) values (
                    v_session.id, v_offering.id, v_offering.section_id, v_session.teacher_id, v_stu.student_id,
                    v_stu.student_name, v_stu.roll_number, v_pdate, v_teacher_st, v_offline_st, v_conflict, 'OPEN'
                );
                v_conflicts := v_conflicts + 1;
            else
                v_matched := v_matched + 1;
            end if;
            perform app_private.refresh_attendance_summary(v_stu.student_id, v_offering.id);
        end loop;

        perform app_private.refresh_session_counts(v_session.id);
        update public.attendance_sessions
        set offline_batch_id = v_batch.id,
            status = case when v_conflicts > 0 then 'DISCREPANCY' else 'FINALIZED' end,
            finalized_at = case when v_conflicts = 0 then coalesce(finalized_at, now()) else null end,
            updated_at = now()
        where id = v_session.id;
        select * into v_session from public.attendance_sessions where id = v_session.id;

        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after, reason)
        values (p_actor_id, 'ADMIN', 'SUBMIT_OFFLINE_ATTENDANCE', 'offline_attendance_batch', v_batch.id::text,
                jsonb_build_object('session_id', v_session.id, 'version', v_version, 'matched', v_matched,
                                   'conflicts', v_conflicts, 'teacher_session_missing', v_missing,
                                   'session_status', v_session.status), v_reason);
        return jsonb_build_object('ok', true, 'batch_id', v_batch.id, 'version', v_version,
                                  'session_id', v_session.id, 'matched', v_matched, 'conflicts', v_conflicts,
                                  'teacher_session_missing', v_missing, 'session', to_jsonb(v_session));

    elsif v_op = 'resolve_case' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'case_id')::uuid;
        select * into v_case from public.reconciliation_cases where id = v_id for update;
        if v_case.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_case.status <> 'OPEN' then raise exception 'already_resolved' using errcode = 'P0001'; end if;
        v_res := upper(btrim(coalesce(p_payload ->> 'resolution', '')));
        if v_res not in ('FINAL_PRESENT', 'FINAL_ABSENT', 'FINAL_LATE', 'FINAL_EXCUSED') then
            raise exception 'invalid_resolution' using errcode = 'P0001';
        end if;
        v_note := nullif(btrim(coalesce(p_payload ->> 'note', '')), '');
        if v_note is not null and char_length(v_note) > 500 then raise exception 'note_too_long' using errcode = 'P0001'; end if;
        v_final_st := case v_res when 'FINAL_PRESENT' then 'PRESENT' when 'FINAL_ABSENT' then 'ABSENT'
                                 when 'FINAL_LATE' then 'LATE' else 'EXCUSED' end;
        select * into v_rec from public.attendance_records
        where session_id = v_case.session_id and student_id = v_case.student_id for update;
        if v_rec.id is null then raise exception 'record_missing' using errcode = 'P0001'; end if;
        update public.reconciliation_cases
        set status = 'RESOLVED', resolution = v_res, resolution_note = v_note,
            resolved_by = p_actor_id, resolved_at = now()
        where id = v_id returning * into v_case;
        update public.attendance_records
        set final_status = v_final_st, finalized = true, finalized_at = coalesce(finalized_at, now()),
            verification_status = 'RESOLVED', resolved_by = p_actor_id, resolution_reason = v_note, updated_at = now()
        where id = v_rec.id;
        perform app_private.refresh_attendance_summary(v_case.student_id, v_case.offering_id);
        select count(*) into v_count from public.reconciliation_cases
        where session_id = v_case.session_id and status = 'OPEN';
        update public.attendance_sessions
        set status = case when v_count > 0 then 'DISCREPANCY' else 'FINALIZED' end,
            finalized_at = case when v_count = 0 then coalesce(finalized_at, now()) else null end,
            updated_at = now()
        where id = v_case.session_id;
        perform app_private.refresh_session_counts(v_case.session_id);
        select * into v_session from public.attendance_sessions where id = v_case.session_id;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after, reason)
        values (p_actor_id, 'ADMIN', 'RESOLVE_RECONCILIATION', 'reconciliation_case', v_id::text,
                jsonb_build_object('session_id', v_case.session_id, 'student_id', v_case.student_id,
                                   'final_status', v_final_st, 'open_cases_left', v_count), v_note);
        return jsonb_build_object('ok', true, 'case', to_jsonb(v_case), 'session', to_jsonb(v_session));

    elsif v_op = 'correct_final_attendance' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'session_id')::uuid;
        select * into v_rec from public.attendance_records
        where session_id = v_id and student_id = (p_payload ->> 'student_id')::uuid for update;
        if v_rec.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if not v_rec.finalized then raise exception 'not_finalized' using errcode = 'P0001'; end if;
        v_final_st := upper(btrim(coalesce(p_payload ->> 'after_status', '')));
        if v_final_st not in ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED') then raise exception 'invalid_status' using errcode = 'P0001'; end if;
        if v_final_st = v_rec.final_status then raise exception 'no_change' using errcode = 'P0001'; end if;
        v_reason := btrim(coalesce(p_payload ->> 'reason', ''));
        if char_length(v_reason) < 2 or char_length(v_reason) > 500 then raise exception 'reason_required' using errcode = 'P0001'; end if;
        v_before := v_rec.final_status;
        insert into public.attendance_corrections (session_id, student_id, before_status, after_status, reason, corrected_by)
        values (v_id, v_rec.student_id, v_before, v_final_st, v_reason, p_actor_id);
        update public.attendance_records
        set final_status = v_final_st, resolved_by = p_actor_id, resolution_reason = v_reason, updated_at = now()
        where id = v_rec.id returning * into v_rec;
        perform app_private.refresh_attendance_summary(v_rec.student_id, v_rec.offering_id);
        perform app_private.refresh_session_counts(v_id);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, before, after, reason)
        values (p_actor_id, 'ADMIN', 'CORRECT_FINAL_ATTENDANCE', 'attendance_record', v_rec.id::text,
                jsonb_build_object('final_status', v_before), jsonb_build_object('final_status', v_final_st), v_reason);
        return jsonb_build_object('ok', true, 'record', to_jsonb(v_rec));

    elsif v_op = 'reset_student_device' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        update public.users set active_device_id = null, updated_at = now()
        where id = (p_payload ->> 'student_id')::uuid and role = 'STUDENT';
        if not found then raise exception 'not_found' using errcode = 'P0001'; end if;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id)
        values (p_actor_id, 'ADMIN', 'RESET_STUDENT_DEVICE', 'user', p_payload ->> 'student_id');
        return jsonb_build_object('ok', true);

    elsif v_op = 'upsert_holiday' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := coalesce(
            nullif(btrim(coalesce(p_payload ->> 'academic_year_id', '')), '')::uuid,
            (select a.id from public.academic_years a where a.status = 'ACTIVE' limit 1)
        );
        if v_id is null then raise exception 'active_year_required' using errcode = 'P0001'; end if;
        insert into public.holidays (academic_year_id, date, name)
        values (v_id, (p_payload ->> 'date')::date, btrim(coalesce(p_payload ->> 'name', '')))
        on conflict (academic_year_id, date) do update set name = excluded.name
        returning id into v_id;
        return jsonb_build_object('ok', true, 'id', v_id);

    elsif v_op = 'delete_holiday' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        delete from public.holidays where id = (p_payload ->> 'id')::uuid;
        return jsonb_build_object('ok', true);

    elsif v_op = 'session_detail' then
        v_id := (p_payload ->> 'session_id')::uuid;
        select * into v_session from public.attendance_sessions where id = v_id;
        if v_session.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if (v_actor.role <> 'ADMIN') and v_session.teacher_id <> p_actor_id
           and not app_private.actor_teaches(p_actor_id, v_session.offering_id) then
            raise exception 'forbidden' using errcode = 'P0001';
        end if;
        select coalesce(jsonb_agg(to_jsonb(t) order by t.roll_number, t.student_name), '[]'::jsonb) into v_rows from (
            select e.student_id, u.name as student_name, coalesce(e.roll_number, u.roll_number, '') as roll_number,
                   r.id as record_id, r.teacher_status, r.teacher_source, r.manual_reason, r.offline_status,
                   r.verification_status, r.conflict_type, r.finalized, r.final_status, r.marked_at,
                   r.finalized_at, r.resolution_reason
            from public.enrollments e
            join public.users u on u.id = e.student_id
            left join public.attendance_records r on r.session_id = v_session.id and r.student_id = e.student_id
            where e.status = 'ACTIVE' and e.section_id = v_session.section_id
              and e.academic_year_id = (select o.academic_year_id from public.offerings o where o.id = v_session.offering_id)
        ) t;
        return jsonb_build_object(
            'ok', true, 'session', to_jsonb(v_session), 'roster', v_rows,
            'open_cases', coalesce((
                select jsonb_agg(to_jsonb(c) order by c.created_at) from public.reconciliation_cases c
                where c.session_id = v_id and c.status = 'OPEN'
            ), '[]'::jsonb),
            'batches', coalesce((
                select jsonb_agg(to_jsonb(b) order by b.version desc) from public.offline_attendance_batches b
                where b.session_id = v_id
            ), '[]'::jsonb)
        );

    elsif v_op = 'list_sessions' then
        if v_actor.role = 'STUDENT' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        return jsonb_build_object('ok', true, 'sessions', coalesce((
            select jsonb_agg(to_jsonb(t) order by t.created_at desc) from (
                select s.id, s.offering_id, s.subject_code, s.subject_name, s.section_id, s.teacher_id,
                       s.teacher_name, s.date, s.status, s.origin, s.adhoc, s.teacher_session_missing,
                       s.counts, s.started_at, s.closed_at, s.scheduled_start_at, s.scheduled_end_at,
                       s.finalized_at, s.created_at, s.qr_rotation_sec
                from public.attendance_sessions s
                where ((v_actor.role = 'ADMIN') or s.teacher_id = p_actor_id or app_private.actor_teaches(p_actor_id, s.offering_id))
                  and (nullif(btrim(coalesce(p_payload ->> 'offering_id', '')), '') is null
                       or s.offering_id = (p_payload ->> 'offering_id')::uuid)
                  and (nullif(btrim(coalesce(p_payload ->> 'status', '')), '') is null
                       or s.status = upper(p_payload ->> 'status'))
                order by s.created_at desc
                limit least(coalesce((p_payload ->> 'limit')::int, 50), 100)
            ) t
        ), '[]'::jsonb));

    elsif v_op = 'list_cases' then
        if v_actor.role = 'STUDENT' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        return jsonb_build_object('ok', true, 'cases', coalesce((
            select jsonb_agg(to_jsonb(t) order by t.created_at desc) from (
                select c.id, c.session_id, c.offering_id, c.section_id, c.teacher_id, c.student_id,
                       c.student_name, c.roll_number, c.date, c.teacher_status, c.offline_status,
                       c.conflict_type, c.status, c.resolution, c.resolution_note, c.resolved_at, c.created_at,
                       o.subject_code, o.subject_name, s.teacher_name, s.status as session_status
                from public.reconciliation_cases c
                join public.offerings o on o.id = c.offering_id
                join public.attendance_sessions s on s.id = c.session_id
                where ((v_actor.role = 'ADMIN') or c.teacher_id = p_actor_id or app_private.actor_teaches(p_actor_id, c.offering_id))
                  and (coalesce(nullif(btrim(coalesce(p_payload ->> 'status', '')), ''), 'OPEN') = 'ALL'
                       or c.status = upper(coalesce(nullif(btrim(coalesce(p_payload ->> 'status', '')), ''), 'OPEN')))
                order by c.created_at desc limit 100
            ) t
        ), '[]'::jsonb));

    elsif v_op = 'attendance_report' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        return jsonb_build_object(
            'ok', true,
            'threshold_pct', coalesce(v_cfg.attendance_threshold_pct, 75),
            'rows', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.percentage_bps, t.student_name) from (
                    select s.student_id, u.name as student_name, coalesce(u.roll_number, '') as roll_number,
                           s.offering_id, o.subject_code, o.subject_name, s.finalized_sessions, s.present,
                           s.absent, s.late, s.excused, s.percentage_bps, s.updated_at
                    from public.attendance_summaries s
                    join public.users u on u.id = s.student_id
                    join public.offerings o on o.id = s.offering_id
                    order by s.percentage_bps, u.name limit 300
                ) t
            ), '[]'::jsonb),
            'unverified', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.date desc) from (
                    select s.id, s.date, s.subject_code, s.subject_name, s.teacher_name, s.status,
                           s.origin, s.teacher_session_missing, s.counts
                    from public.attendance_sessions s
                    where s.status in ('CLOSED', 'DISCREPANCY')
                    order by s.date desc limit 100
                ) t
            ), '[]'::jsonb)
        );
    end if;

    raise exception 'unknown_op' using errcode = 'P0001';
end;
$$;
revoke all on function public.api_attendance(uuid, jsonb) from public, anon, authenticated;
grant execute on function public.api_attendance(uuid, jsonb) to service_role;
