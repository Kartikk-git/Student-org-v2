-- =========================================================================
-- ClassNest 0003 (Phase 2): academic structure, enrolments, auto courses
-- =========================================================================
-- One institution per project. Reads are scoped through RLS; every write goes
-- through the `portal-api` Edge Function -> api_academics() (service_role only).

-- Shared active-role helpers used by RLS policies below and in later phases.
create or replace function app_private.is_active_role(p_role text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
        from public.users u
        where u.id = (select auth.uid())
          and u.active = true
          and u.status = 'ACTIVE'
          and u.role = p_role
    )
$$;
revoke all on function app_private.is_active_role(text) from public;
grant execute on function app_private.is_active_role(text) to authenticated, service_role;

create or replace function app_private.is_active_student() returns boolean
language sql stable security definer set search_path = ''
as $$ select app_private.is_active_role('STUDENT') $$;
create or replace function app_private.is_active_teacher() returns boolean
language sql stable security definer set search_path = ''
as $$ select app_private.is_active_role('TEACHER') $$;
create or replace function app_private.is_active_admin() returns boolean
language sql stable security definer set search_path = ''
as $$ select app_private.is_active_role('ADMIN') $$;
revoke all on function app_private.is_active_student() from public;
revoke all on function app_private.is_active_teacher() from public;
revoke all on function app_private.is_active_admin() from public;
grant execute on function app_private.is_active_student() to authenticated, service_role;
grant execute on function app_private.is_active_teacher() to authenticated, service_role;
grant execute on function app_private.is_active_admin() to authenticated, service_role;

-- -------------------------------------------------------------------------
-- Single-row institution settings
-- -------------------------------------------------------------------------
create table if not exists public.institution_config (
    id                        int primary key default 1 check (id = 1),
    name                      text not null default 'ClassNest Institution',
    timezone                  text not null default 'Asia/Kolkata',
    currency                  text not null default 'INR',
    structure_type            text not null default 'SEMESTER' check (structure_type in ('SEMESTER', 'CLASS')),
    term_label                text not null default 'Semester',
    qr_rotation_sec           int not null default 15 check (qr_rotation_sec between 5 and 120),
    qr_ttl_sec                int not null default 45 check (qr_ttl_sec between 10 and 300),
    session_grace_min         int not null default 10 check (session_grace_min between 0 and 120),
    allow_adhoc_sessions      boolean not null default false,
    attendance_threshold_pct  int not null default 75 check (attendance_threshold_pct between 0 and 100),
    updated_at                timestamptz not null default now()
);
insert into public.institution_config (id) values (1) on conflict (id) do nothing;
alter table public.institution_config enable row level security;
revoke all on table public.institution_config from public, anon, authenticated;
grant select on table public.institution_config to authenticated;
grant all on table public.institution_config to service_role;
drop policy if exists "institution_config_select_active" on public.institution_config;
create policy "institution_config_select_active" on public.institution_config
for select to authenticated using (app_private.current_app_role() is not null);

-- Add academic links + soft identity fields used by later phases.
alter table public.users add column if not exists programme_id uuid;
alter table public.users add column if not exists term_id uuid;
alter table public.users add column if not exists active_device_id text;
alter table public.users add column if not exists last_login_at timestamptz;

-- -------------------------------------------------------------------------
-- Academic catalogue
-- -------------------------------------------------------------------------
create table if not exists public.academic_years (
    id          uuid primary key default gen_random_uuid(),
    name        text not null unique,
    start_date  date not null,
    end_date    date not null,
    status      text not null default 'ARCHIVED' check (status in ('ACTIVE', 'ARCHIVED')),
    created_at  timestamptz not null default now(),
    constraint academic_years_dates check (end_date > start_date)
);
create unique index if not exists academic_years_one_active_idx
    on public.academic_years ((status)) where status = 'ACTIVE';

create table if not exists public.programmes (
    id              uuid primary key default gen_random_uuid(),
    code            text not null unique,
    name            text not null,
    duration_terms  int not null default 8 check (duration_terms between 1 and 20),
    active          boolean not null default true,
    created_at      timestamptz not null default now()
);

create table if not exists public.branches (
    id            uuid primary key default gen_random_uuid(),
    programme_id  uuid not null references public.programmes(id) on delete cascade,
    code          text not null,
    name          text not null,
    active        boolean not null default true,
    unique (programme_id, code)
);

create table if not exists public.terms (
    id            uuid primary key default gen_random_uuid(),
    programme_id  uuid not null references public.programmes(id) on delete cascade,
    kind          text not null default 'SEMESTER' check (kind in ('SEMESTER', 'CLASS')),
    number        int not null check (number between 1 and 20),
    label         text not null,
    active        boolean not null default true,
    unique (programme_id, number)
);

create table if not exists public.sections (
    id                uuid primary key default gen_random_uuid(),
    academic_year_id  uuid not null references public.academic_years(id) on delete cascade,
    programme_id      uuid not null references public.programmes(id),
    branch_id         uuid references public.branches(id),
    year_of_study     int check (year_of_study between 1 and 10),
    class_level       int check (class_level between 1 and 12),
    label             text not null,
    class_teacher_id  uuid references public.users(id) on delete set null,
    active            boolean not null default true,
    created_at        timestamptz not null default now(),
    unique (academic_year_id, programme_id, label)
);

create table if not exists public.subjects (
    id                 uuid primary key default gen_random_uuid(),
    code               text not null,
    name               text not null,
    programme_id       uuid not null references public.programmes(id),
    term_id            uuid not null references public.terms(id),
    required           boolean not null default true,
    credits            numeric(4, 1),
    primary_teacher_id uuid references public.users(id) on delete set null,
    active             boolean not null default true,
    created_at         timestamptz not null default now(),
    unique (code, programme_id, term_id)
);

create table if not exists public.offerings (
    id                  uuid primary key default gen_random_uuid(),
    academic_year_id    uuid not null references public.academic_years(id) on delete cascade,
    subject_id          uuid not null references public.subjects(id),
    subject_code        text not null,
    subject_name        text not null,
    term_id             uuid not null references public.terms(id),
    programme_id        uuid not null references public.programmes(id),
    branch_id           uuid references public.branches(id),
    section_id          uuid not null references public.sections(id) on delete cascade,
    year_of_study       int,
    primary_teacher_id  uuid not null references public.users(id),
    primary_teacher_name text not null default '',
    status              text not null default 'ACTIVE' check (status in ('ACTIVE', 'ARCHIVED')),
    created_at          timestamptz not null default now(),
    unique (academic_year_id, subject_id, section_id)
);

create table if not exists public.offering_teachers (
    offering_id uuid not null references public.offerings(id) on delete cascade,
    teacher_id  uuid not null references public.users(id) on delete cascade,
    primary key (offering_id, teacher_id)
);

create table if not exists public.timetable_slots (
    id             uuid primary key default gen_random_uuid(),
    offering_id    uuid not null references public.offerings(id) on delete cascade,
    section_id     uuid not null references public.sections(id) on delete cascade,
    day_of_week    int not null check (day_of_week between 1 and 7),
    start_time     time not null,
    end_time       time not null,
    room           text,
    effective_from date not null default current_date,
    effective_to   date,
    active         boolean not null default true,
    created_at     timestamptz not null default now(),
    constraint timetable_slots_time check (end_time > start_time)
);

create table if not exists public.enrollments (
    id                uuid primary key default gen_random_uuid(),
    academic_year_id  uuid not null references public.academic_years(id) on delete cascade,
    student_id        uuid not null references public.users(id) on delete cascade,
    student_name      text not null,
    roll_number       text not null,
    programme_id      uuid not null references public.programmes(id),
    term_id           uuid not null references public.terms(id),
    section_id        uuid not null references public.sections(id),
    branch_id         uuid references public.branches(id),
    year_of_study     int,
    status            text not null default 'ACTIVE' check (status in ('ACTIVE', 'LEFT', 'TRANSFERRED')),
    enrolled_at       timestamptz not null default now()
);
create unique index if not exists enrollments_active_student_idx
    on public.enrollments (academic_year_id, student_id) where status = 'ACTIVE';
create unique index if not exists enrollments_active_roll_idx
    on public.enrollments (academic_year_id, section_id, roll_number) where status = 'ACTIVE';
create index if not exists enrollments_section_idx
    on public.enrollments (academic_year_id, section_id, status);
create index if not exists enrollments_student_idx
    on public.enrollments (student_id, status);

create table if not exists public.student_course_enrollments (
    student_id   uuid not null references public.users(id) on delete cascade,
    subject_id   uuid not null references public.subjects(id) on delete cascade,
    term_id      uuid not null references public.terms(id),
    subject_code text not null,
    subject_name text not null,
    programme_id uuid not null references public.programmes(id),
    source       text not null default 'AUTO_REQUIRED'
                 check (source in ('AUTO_REQUIRED', 'ELECTIVE', 'ADMIN_OVERRIDE')),
    active       boolean not null default true,
    created_at   timestamptz not null default now(),
    primary key (student_id, subject_id, term_id)
);

create table if not exists public.teacher_profiles (
    user_id     uuid primary key references public.users(id) on delete cascade,
    employee_id text,
    designation text,
    branch_id   uuid references public.branches(id) on delete set null,
    join_date   date,
    status      text not null default 'ACTIVE' check (status in ('ACTIVE', 'INACTIVE')),
    updated_at  timestamptz not null default now()
);

create table if not exists public.student_profiles (
    user_id        uuid primary key references public.users(id) on delete cascade,
    date_of_birth  date,
    phone          text,
    guardian_name  text,
    guardian_phone text,
    address        text,
    admission_year int,
    updated_at     timestamptz not null default now()
);

-- -------------------------------------------------------------------------
-- RLS: authenticated scoped reads only, no direct writes
-- -------------------------------------------------------------------------
do $$
declare t text;
begin
    foreach t in array array[
        'academic_years','programmes','branches','terms','sections','subjects',
        'offerings','offering_teachers','timetable_slots'
    ] loop
        execute format('alter table public.%I enable row level security', t);
        execute format('revoke all on table public.%I from public, anon, authenticated', t);
        execute format('grant select on table public.%I to authenticated', t);
        execute format('grant all on table public.%I to service_role', t);
        execute format('drop policy if exists "%I_select_active" on public.%I', t, t);
        execute format(
            'create policy "%I_select_active" on public.%I for select to authenticated using (app_private.current_app_role() is not null)',
            t, t
        );
    end loop;
end $$;

alter table public.enrollments enable row level security;
revoke all on table public.enrollments from public, anon, authenticated;
grant select on table public.enrollments to authenticated;
grant all on table public.enrollments to service_role;
drop policy if exists "enrollments_select_scoped" on public.enrollments;
create policy "enrollments_select_scoped" on public.enrollments
for select to authenticated using (
    student_id = (select auth.uid())
    or app_private.is_active_admin()
    or app_private.is_active_teacher()
);

alter table public.student_course_enrollments enable row level security;
revoke all on table public.student_course_enrollments from public, anon, authenticated;
grant select on table public.student_course_enrollments to authenticated;
grant all on table public.student_course_enrollments to service_role;
drop policy if exists "student_course_enrollments_select_scoped" on public.student_course_enrollments;
create policy "student_course_enrollments_select_scoped" on public.student_course_enrollments
for select to authenticated using (
    student_id = (select auth.uid())
    or app_private.is_active_admin()
);

alter table public.teacher_profiles enable row level security;
revoke all on table public.teacher_profiles from public, anon, authenticated;
grant select on table public.teacher_profiles to authenticated;
grant all on table public.teacher_profiles to service_role;
drop policy if exists "teacher_profiles_select_scoped" on public.teacher_profiles;
create policy "teacher_profiles_select_scoped" on public.teacher_profiles
for select to authenticated using (
    user_id = (select auth.uid()) or app_private.is_active_admin()
);

alter table public.student_profiles enable row level security;
revoke all on table public.student_profiles from public, anon, authenticated;
grant select on table public.student_profiles to authenticated;
grant all on table public.student_profiles to service_role;
drop policy if exists "student_profiles_select_scoped" on public.student_profiles;
create policy "student_profiles_select_scoped" on public.student_profiles
for select to authenticated using (
    user_id = (select auth.uid()) or app_private.is_active_admin() or app_private.is_active_teacher()
);

-- Active admins may also read inactive teacher rows (already covered by admin
-- policy on public.users); nothing else changes on users.

-- -------------------------------------------------------------------------
-- Narrow student directory search (peer note sharing). Active users only.
-- -------------------------------------------------------------------------
create or replace function public.search_students(p_query text)
returns table (id uuid, name text, roll_number text, email text)
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    v_q text := lower(btrim(coalesce(p_query, '')));
begin
    if app_private.current_app_role() is null then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;
    if char_length(v_q) < 2 then
        return;
    end if;
    return query
        select u.id, u.name, u.roll_number, u.email
        from public.users u
        where u.role = 'STUDENT'
          and u.active = true
          and u.status = 'ACTIVE'
          and u.id <> (select auth.uid())
          and (
              lower(u.name) like '%' || v_q || '%'
              or lower(coalesce(u.roll_number, '')) like '%' || v_q || '%'
              or lower(u.email) like '%' || v_q || '%'
          )
        order by u.name
        limit 10;
end;
$$;
revoke all on function public.search_students(text) from public, anon;
grant execute on function public.search_students(text) to authenticated;

-- -------------------------------------------------------------------------
-- Phase 2 RPC: approve_student_registration now auto-adds required subjects
-- for the student's chosen programme + term. Same signature/behaviour as 0002
-- plus student_course_enrollments population.
-- -------------------------------------------------------------------------
create or replace function public.approve_student_registration(
    p_admin_id      uuid,
    p_user_id       uuid,
    p_decision_note text default null,
    p_enquiry_id    uuid default null,
    p_roll_number   text default null
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_admin      public.users%rowtype;
    v_user       public.users%rowtype;
    v_reg        public.registration_requests%rowtype;
    v_enquiry    public.admission_enquiries%rowtype;
    v_note       text := nullif(btrim(coalesce(p_decision_note, '')), '');
    v_roll       text := nullif(upper(btrim(coalesce(p_roll_number, ''))), '');
    v_enquiry_id uuid := p_enquiry_id;
    v_now        timestamptz := now();
    v_courses    int := 0;
begin
    select * into v_admin from public.users u where u.id = p_admin_id;
    if v_admin.id is null
        or v_admin.role <> 'ADMIN'
        or not v_admin.active
        or v_admin.status <> 'ACTIVE' then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;

    if p_user_id is null then
        raise exception 'user_required' using errcode = 'P0001';
    end if;
    if v_note is not null and char_length(v_note) > 500 then
        raise exception 'note_too_long' using errcode = 'P0001';
    end if;
    if v_roll is not null and char_length(v_roll) > 40 then
        raise exception 'invalid_roll_number' using errcode = 'P0001';
    end if;

    select * into v_user from public.users u where u.id = p_user_id for update;
    if v_user.id is null then
        raise exception 'not_found' using errcode = 'P0001';
    end if;
    if v_user.role <> 'STUDENT' then
        raise exception 'not_a_student' using errcode = 'P0001';
    end if;

    select * into v_reg
    from public.registration_requests r
    where r.user_id = p_user_id
    for update;

    if v_reg.user_id is null then
        raise exception 'not_found' using errcode = 'P0001';
    end if;

    if v_reg.status = 'APPROVED' and v_user.active and v_user.status = 'ACTIVE' then
        return jsonb_build_object(
            'ok', true, 'already_approved', true, 'user_id', v_user.id,
            'status', 'ACTIVE', 'active', true, 'roll_number', v_user.roll_number,
            'enquiry_id', v_reg.enquiry_id
        );
    end if;

    if v_reg.status <> 'PENDING' then
        raise exception 'not_pending' using errcode = 'P0001';
    end if;

    if v_enquiry_id is null then
        v_enquiry_id := v_reg.enquiry_id;
    end if;

    if v_enquiry_id is not null then
        select * into v_enquiry
        from public.admission_enquiries e
        where e.id = v_enquiry_id
        for update;

        if v_enquiry.id is null then
            raise exception 'enquiry_not_found' using errcode = 'P0001';
        end if;
        if (v_enquiry.user_id is not null and v_enquiry.user_id <> p_user_id)
            or (v_enquiry.registration_user_id is not null
                and v_enquiry.registration_user_id <> p_user_id)
            or (v_enquiry.converted_user_id is not null
                and v_enquiry.converted_user_id <> p_user_id) then
            raise exception 'enquiry_mismatch' using errcode = 'P0001';
        end if;

        update public.admission_enquiries e
        set user_id              = coalesce(e.user_id, p_user_id),
            registration_user_id = coalesce(e.registration_user_id, p_user_id),
            status               = 'ADMITTED',
            converted_user_id    = p_user_id,
            updated_at           = v_now
        where e.id = v_enquiry_id;
    end if;

    update public.users u
    set active      = true,
        status      = 'ACTIVE',
        roll_number = coalesce(v_roll, u.roll_number, v_reg.desired_roll_number),
        programme_id = coalesce(u.programme_id, v_reg.desired_programme_id),
        term_id      = coalesce(u.term_id, v_reg.desired_term_id),
        updated_at  = v_now
    where u.id = p_user_id;

    update public.registration_requests r
    set status        = 'APPROVED',
        reviewed_by   = p_admin_id,
        reviewed_at   = v_now,
        decision_note = v_note,
        enquiry_id    = coalesce(v_enquiry_id, r.enquiry_id),
        updated_at    = v_now
    where r.user_id = p_user_id;

    -- Auto-populate required subjects for the requested programme + term.
    if v_reg.desired_programme_id is not null and v_reg.desired_term_id is not null then
        insert into public.student_course_enrollments (
            student_id, subject_id, term_id, subject_code, subject_name,
            programme_id, source, active
        )
        select p_user_id, s.id, s.term_id, s.code, s.name,
               s.programme_id, 'AUTO_REQUIRED', true
        from public.subjects s
        where s.programme_id = v_reg.desired_programme_id
          and s.term_id = v_reg.desired_term_id
          and s.required = true
          and s.active = true
        on conflict (student_id, subject_id, term_id) do nothing;
        get diagnostics v_courses = row_count;
    end if;

    insert into public.audit_logs (
        actor_id, actor_role, action, entity_type, entity_id, before, after, reason
    ) values (
        p_admin_id, 'ADMIN', 'APPROVE_STUDENT', 'registration_request', p_user_id::text,
        jsonb_build_object(
            'registration_status', v_reg.status,
            'user_status', v_user.status,
            'active', v_user.active
        ),
        jsonb_build_object(
            'registration_status', 'APPROVED',
            'user_status', 'ACTIVE',
            'active', true,
            'roll_number', coalesce(v_roll, v_user.roll_number, v_reg.desired_roll_number),
            'enquiry_id', v_enquiry_id,
            'courses_added', v_courses
        ),
        v_note
    );

    return jsonb_build_object(
        'ok', true,
        'already_approved', false,
        'user_id', p_user_id,
        'status', 'ACTIVE',
        'active', true,
        'roll_number', coalesce(v_roll, v_user.roll_number, v_reg.desired_roll_number),
        'enquiry_id', v_enquiry_id,
        'courses_added', v_courses
    );
end;
$$;
revoke all on function public.approve_student_registration(uuid, uuid, text, uuid, text)
    from public, anon, authenticated;
grant execute on function public.approve_student_registration(uuid, uuid, text, uuid, text)
    to service_role;

-- -------------------------------------------------------------------------
-- API: api_academics(actor, payload) - admin setup operations
-- -------------------------------------------------------------------------
create or replace function public.api_academics(p_actor_id uuid, p_payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_actor      public.users%rowtype;
    v_op         text := lower(coalesce(p_payload ->> 'op', ''));
    v_id         uuid;
    v_year       uuid;
    v_row        jsonb;
    v_name       text;
    v_start      time;
    v_end        time;
    v_day        int;
    v_teacher    public.users%rowtype;
    v_subject    public.subjects%rowtype;
    v_offering   public.offerings%rowtype;
    v_section    public.sections%rowtype;
    v_student    public.users%rowtype;
    v_roll       text;
    v_reason     text;
    v_removed    int := 0;
begin
    select * into v_actor from public.users where id = p_actor_id;
    if v_actor.id is null or v_actor.role <> 'ADMIN'
        or not v_actor.active or v_actor.status <> 'ACTIVE' then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;

    -- ------------------------------------------------------------------
    if v_op = 'upsert_year' then
        v_name := btrim(coalesce(p_payload ->> 'name', ''));
        if char_length(v_name) < 2 then raise exception 'invalid_name' using errcode = 'P0001'; end if;
        if p_payload ->> 'start_date' is null or p_payload ->> 'end_date' is null then
            raise exception 'dates_required' using errcode = 'P0001';
        end if;
        if (p_payload ->> 'id') is not null and btrim(p_payload ->> 'id') <> '' then
            v_id := (p_payload ->> 'id')::uuid;
            update public.academic_years
            set name = v_name, start_date = (p_payload ->> 'start_date')::date,
                end_date = (p_payload ->> 'end_date')::date
            where id = v_id;
        else
            insert into public.academic_years (name, start_date, end_date)
            values (v_name, (p_payload ->> 'start_date')::date, (p_payload ->> 'end_date')::date)
            returning id into v_id;
        end if;
        if coalesce((p_payload ->> 'activate')::boolean, false) then
            update public.academic_years set status = 'ARCHIVED' where status = 'ACTIVE' and id <> v_id;
            update public.academic_years set status = 'ACTIVE' where id = v_id;
        end if;
        select to_jsonb(a) into v_row from public.academic_years a where a.id = v_id;
        return jsonb_build_object('ok', true, 'year', v_row);

    -- ------------------------------------------------------------------
    elsif v_op = 'upsert_programme' then
        v_name := btrim(coalesce(p_payload ->> 'name', ''));
        if v_name = '' then raise exception 'invalid_name' using errcode = 'P0001'; end if;
        if p_payload ? 'id' and btrim(coalesce(p_payload ->> 'id', '')) <> '' then
            v_id := (p_payload ->> 'id')::uuid;
            update public.programmes p
            set code = upper(btrim(coalesce(p_payload ->> 'code', p.code))),
                name = v_name,
                duration_terms = coalesce((p_payload ->> 'duration_terms')::int, p.duration_terms),
                active = coalesce((p_payload ->> 'active')::boolean, p.active)
            where p.id = v_id;
        else
            insert into public.programmes (code, name, duration_terms, active)
            values (
                upper(btrim(coalesce(p_payload ->> 'code', ''))), v_name,
                coalesce((p_payload ->> 'duration_terms')::int, 8),
                coalesce((p_payload ->> 'active')::boolean, true)
            ) returning id into v_id;
        end if;
        select to_jsonb(p) into v_row from public.programmes p where p.id = v_id;
        return jsonb_build_object('ok', true, 'programme', v_row);

    -- ------------------------------------------------------------------
    elsif v_op = 'upsert_branch' then
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        if v_id is not null then
            update public.branches b
            set code = upper(btrim(coalesce(p_payload ->> 'code', b.code))),
                name = coalesce(nullif(btrim(coalesce(p_payload ->> 'name', '')), ''), b.name),
                active = coalesce((p_payload ->> 'active')::boolean, b.active)
            where b.id = v_id;
        else
            insert into public.branches (programme_id, code, name, active)
            values (
                (p_payload ->> 'programme_id')::uuid,
                upper(btrim(coalesce(p_payload ->> 'code', ''))),
                btrim(coalesce(p_payload ->> 'name', '')),
                coalesce((p_payload ->> 'active')::boolean, true)
            ) returning id into v_id;
        end if;
        select to_jsonb(b) into v_row from public.branches b where b.id = v_id;
        return jsonb_build_object('ok', true, 'branch', v_row);

    -- ------------------------------------------------------------------
    elsif v_op = 'upsert_term' then
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        if v_id is not null then
            update public.terms t
            set number = coalesce((p_payload ->> 'number')::int, t.number),
                label = coalesce(nullif(btrim(coalesce(p_payload ->> 'label', '')), ''), t.label),
                kind = coalesce(nullif(upper(btrim(coalesce(p_payload ->> 'kind', ''))), ''), t.kind),
                active = coalesce((p_payload ->> 'active')::boolean, t.active)
            where t.id = v_id;
        else
            insert into public.terms (programme_id, kind, number, label, active)
            values (
                (p_payload ->> 'programme_id')::uuid,
                coalesce(nullif(upper(btrim(coalesce(p_payload ->> 'kind', ''))), ''), 'SEMESTER'),
                (p_payload ->> 'number')::int,
                coalesce(
                    nullif(btrim(coalesce(p_payload ->> 'label', '')), ''),
                    'Semester ' || (p_payload ->> 'number')
                ),
                coalesce((p_payload ->> 'active')::boolean, true)
            ) returning id into v_id;
        end if;
        select to_jsonb(t) into v_row from public.terms t where t.id = v_id;
        return jsonb_build_object('ok', true, 'term', v_row);

    -- ------------------------------------------------------------------
    elsif v_op = 'upsert_section' then
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        v_year := coalesce(
            nullif(btrim(coalesce(p_payload ->> 'academic_year_id', '')), '')::uuid,
            (select a.id from public.academic_years a where a.status = 'ACTIVE' limit 1)
        );
        if v_year is null then raise exception 'active_year_required' using errcode = 'P0001'; end if;
        if v_id is not null then
            update public.sections s
            set programme_id = coalesce(nullif(btrim(coalesce(p_payload ->> 'programme_id', '')), '')::uuid, s.programme_id),
                branch_id = case when p_payload ? 'branch_id'
                    then nullif(btrim(coalesce(p_payload ->> 'branch_id', '')), '')::uuid else s.branch_id end,
                year_of_study = coalesce((p_payload ->> 'year_of_study')::int, s.year_of_study),
                class_level = coalesce((p_payload ->> 'class_level')::int, s.class_level),
                label = coalesce(nullif(btrim(coalesce(p_payload ->> 'label', '')), ''), s.label),
                class_teacher_id = case when p_payload ? 'class_teacher_id'
                    then nullif(btrim(coalesce(p_payload ->> 'class_teacher_id', '')), '')::uuid
                    else s.class_teacher_id end,
                active = coalesce((p_payload ->> 'active')::boolean, s.active)
            where s.id = v_id;
        else
            insert into public.sections (
                academic_year_id, programme_id, branch_id, year_of_study,
                class_level, label, class_teacher_id
            ) values (
                v_year,
                (p_payload ->> 'programme_id')::uuid,
                nullif(btrim(coalesce(p_payload ->> 'branch_id', '')), '')::uuid,
                (p_payload ->> 'year_of_study')::int,
                (p_payload ->> 'class_level')::int,
                btrim(coalesce(p_payload ->> 'label', '')),
                nullif(btrim(coalesce(p_payload ->> 'class_teacher_id', '')), '')::uuid
            ) returning id into v_id;
        end if;
        select to_jsonb(s) into v_row from public.sections s where s.id = v_id;
        return jsonb_build_object('ok', true, 'section', v_row);

    -- ------------------------------------------------------------------
    elsif v_op = 'upsert_subject' then
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        if v_id is not null then
            update public.subjects s
            set code = upper(btrim(coalesce(p_payload ->> 'code', s.code))),
                name = coalesce(nullif(btrim(coalesce(p_payload ->> 'name', '')), ''), s.name),
                required = coalesce((p_payload ->> 'required')::boolean, s.required),
                credits = coalesce((p_payload ->> 'credits')::numeric, s.credits),
                primary_teacher_id = case when p_payload ? 'primary_teacher_id'
                    then nullif(btrim(coalesce(p_payload ->> 'primary_teacher_id', '')), '')::uuid
                    else s.primary_teacher_id end,
                active = coalesce((p_payload ->> 'active')::boolean, s.active)
            where s.id = v_id;
        else
            insert into public.subjects (
                code, name, programme_id, term_id, required, credits,
                primary_teacher_id, active
            ) values (
                upper(btrim(coalesce(p_payload ->> 'code', ''))),
                btrim(coalesce(p_payload ->> 'name', '')),
                (p_payload ->> 'programme_id')::uuid,
                (p_payload ->> 'term_id')::uuid,
                coalesce((p_payload ->> 'required')::boolean, true),
                (p_payload ->> 'credits')::numeric,
                nullif(btrim(coalesce(p_payload ->> 'primary_teacher_id', '')), '')::uuid,
                coalesce((p_payload ->> 'active')::boolean, true)
            ) returning id into v_id;
        end if;
        -- Keep existing auto-added course names in sync.
        update public.student_course_enrollments c
        set subject_code = s.code, subject_name = s.name
        from public.subjects s where s.id = v_id and c.subject_id = v_id and c.active;
        select to_jsonb(s) into v_row from public.subjects s where s.id = v_id;
        return jsonb_build_object('ok', true, 'subject', v_row);

    -- ------------------------------------------------------------------
    elsif v_op = 'upsert_offering' then
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        if v_id is not null then
            select * into v_offering from public.offerings where id = v_id for update;
            if v_offering.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
            select * into v_teacher from public.users
            where id = coalesce(nullif(btrim(coalesce(p_payload ->> 'primary_teacher_id', '')), '')::uuid, v_offering.primary_teacher_id);
            if v_teacher.id is null or v_teacher.role <> 'TEACHER' or not v_teacher.active then
                raise exception 'teacher_required' using errcode = 'P0001';
            end if;
            update public.offerings
            set primary_teacher_id = v_teacher.id,
                primary_teacher_name = v_teacher.name,
                status = coalesce(nullif(upper(btrim(coalesce(p_payload ->> 'status', ''))), ''), status)
            where id = v_id;
            insert into public.offering_teachers (offering_id, teacher_id)
            values (v_id, v_teacher.id) on conflict do nothing;
            select to_jsonb(o) into v_row from public.offerings o where o.id = v_id;
            return jsonb_build_object('ok', true, 'offering', v_row);
        end if;

        select * into v_subject from public.subjects where id = (p_payload ->> 'subject_id')::uuid;
        if v_subject.id is null then raise exception 'subject_not_found' using errcode = 'P0001'; end if;
        if not v_subject.active then raise exception 'subject_inactive' using errcode = 'P0001'; end if;
        select * into v_section from public.sections where id = (p_payload ->> 'section_id')::uuid;
        if v_section.id is null then raise exception 'section_not_found' using errcode = 'P0001'; end if;

        v_id := coalesce(
            nullif(btrim(coalesce(p_payload ->> 'primary_teacher_id', '')), '')::uuid,
            v_subject.primary_teacher_id
        );
        if v_id is null then raise exception 'teacher_required' using errcode = 'P0001'; end if;
        select * into v_teacher from public.users where id = v_id;
        if v_teacher.id is null or v_teacher.role <> 'TEACHER' or not v_teacher.active or v_teacher.status <> 'ACTIVE' then
            raise exception 'teacher_required' using errcode = 'P0001';
        end if;

        insert into public.offerings (
            academic_year_id, subject_id, subject_code, subject_name, term_id,
            programme_id, branch_id, section_id, year_of_study,
            primary_teacher_id, primary_teacher_name
        ) values (
            v_section.academic_year_id, v_subject.id, v_subject.code, v_subject.name,
            v_subject.term_id, v_subject.programme_id, v_section.branch_id,
            v_section.id, v_section.year_of_study, v_teacher.id, v_teacher.name
        )
        on conflict (academic_year_id, subject_id, section_id) do update
        set primary_teacher_id = excluded.primary_teacher_id,
            primary_teacher_name = excluded.primary_teacher_name,
            status = 'ACTIVE'
        returning id into v_id;

        insert into public.offering_teachers (offering_id, teacher_id)
        values (v_id, v_teacher.id) on conflict do nothing;

        select to_jsonb(o) into v_row from public.offerings o where o.id = v_id;
        return jsonb_build_object('ok', true, 'offering', v_row);

    -- ------------------------------------------------------------------
    elsif v_op = 'upsert_slot' then
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        select * into v_offering from public.offerings where id = (p_payload ->> 'offering_id')::uuid;
        if v_offering.id is null then raise exception 'offering_not_found' using errcode = 'P0001'; end if;
        v_day := (p_payload ->> 'day_of_week')::int;
        v_start := (p_payload ->> 'start_time')::time;
        v_end := (p_payload ->> 'end_time')::time;
        if v_day is null or v_day < 1 or v_day > 7 then raise exception 'invalid_day' using errcode = 'P0001'; end if;
        if v_start is null or v_end is null or v_end <= v_start then
            raise exception 'invalid_time' using errcode = 'P0001';
        end if;
        if v_id is not null then
            update public.timetable_slots t
            set day_of_week = v_day, start_time = v_start, end_time = v_end,
                room = nullif(btrim(coalesce(p_payload ->> 'room', '')), ''),
                active = coalesce((p_payload ->> 'active')::boolean, t.active)
            where t.id = v_id;
        else
            insert into public.timetable_slots (
                offering_id, section_id, day_of_week, start_time, end_time, room, active
            ) values (
                v_offering.id, v_offering.section_id, v_day, v_start, v_end,
                nullif(btrim(coalesce(p_payload ->> 'room', '')), ''),
                coalesce((p_payload ->> 'active')::boolean, true)
            ) returning id into v_id;
        end if;
        select to_jsonb(t) into v_row from public.timetable_slots t where t.id = v_id;
        return jsonb_build_object('ok', true, 'slot', v_row);

    -- ------------------------------------------------------------------
    elsif v_op = 'delete_slot' then
        delete from public.timetable_slots where id = (p_payload ->> 'id')::uuid;
        return jsonb_build_object('ok', true);

    -- ------------------------------------------------------------------
    elsif v_op = 'enroll_student' then
        select * into v_student from public.users where id = (p_payload ->> 'student_id')::uuid;
        if v_student.id is null or v_student.role <> 'STUDENT' or not v_student.active or v_student.status <> 'ACTIVE' then
            raise exception 'student_not_found' using errcode = 'P0001';
        end if;
        select * into v_section from public.sections where id = (p_payload ->> 'section_id')::uuid;
        if v_section.id is null then raise exception 'section_not_found' using errcode = 'P0001'; end if;

        v_year := coalesce(
            nullif(btrim(coalesce(p_payload ->> 'academic_year_id', '')), '')::uuid,
            v_section.academic_year_id
        );
        v_roll := upper(btrim(coalesce(nullif(p_payload ->> 'roll_number', ''), v_student.roll_number, '')));
        if v_roll = '' then raise exception 'roll_required' using errcode = 'P0001'; end if;

        insert into public.enrollments (
            academic_year_id, student_id, student_name, roll_number, programme_id,
            term_id, section_id, branch_id, year_of_study, status
        ) values (
            v_year, v_student.id, v_student.name, v_roll,
            coalesce(nullif(btrim(coalesce(p_payload ->> 'programme_id', '')), '')::uuid, v_section.programme_id),
            (p_payload ->> 'term_id')::uuid,
            v_section.id, v_section.branch_id, v_section.year_of_study, 'ACTIVE'
        )
        on conflict (academic_year_id, student_id) where status = 'ACTIVE' do update
        set student_name = excluded.student_name,
            roll_number = excluded.roll_number,
            programme_id = excluded.programme_id,
            term_id = excluded.term_id,
            section_id = excluded.section_id,
            branch_id = excluded.branch_id,
            year_of_study = excluded.year_of_study
        returning id into v_id;

        update public.users u
        set roll_number = v_roll,
            programme_id = (select e.programme_id from public.enrollments e where e.id = v_id),
            term_id = (select e.term_id from public.enrollments e where e.id = v_id),
            updated_at = now()
        where u.id = v_student.id;

        -- Auto-add required subjects for the enrolled programme + term.
        insert into public.student_course_enrollments (
            student_id, subject_id, term_id, subject_code, subject_name,
            programme_id, source, active
        )
        select v_student.id, s.id, s.term_id, s.code, s.name, s.programme_id, 'AUTO_REQUIRED', true
        from public.enrollments e
        join public.subjects s
          on s.programme_id = e.programme_id and s.term_id = e.term_id
         and s.required = true and s.active = true
        where e.id = v_id
        on conflict (student_id, subject_id, term_id) do update set active = true;

        update public.registration_requests r
        set enrollment_id = v_id, updated_at = now()
        where r.user_id = v_student.id and r.enrollment_id is null;

        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (v_actor.id, 'ADMIN', 'ENROLL_STUDENT', 'enrollment', v_id::text,
            jsonb_build_object('student_id', v_student.id, 'section_id', v_section.id, 'roll_number', v_roll));

        select to_jsonb(e) into v_row from public.enrollments e where e.id = v_id;
        return jsonb_build_object('ok', true, 'enrollment', v_row);

    -- ------------------------------------------------------------------
    elsif v_op = 'unenroll_student' then
        update public.enrollments set status = 'LEFT' where id = (p_payload ->> 'enrollment_id')::uuid;
        return jsonb_build_object('ok', true);

    -- ------------------------------------------------------------------
    elsif v_op = 'add_elective' then
        v_teacher := null;
        insert into public.student_course_enrollments (
            student_id, subject_id, term_id, subject_code, subject_name,
            programme_id, source, active
        )
        select (p_payload ->> 'student_id')::uuid, s.id, s.term_id, s.code, s.name,
               s.programme_id, 'ELECTIVE', true
        from public.subjects s
        where s.id = (p_payload ->> 'subject_id')::uuid
          and s.active = true and s.required = false
        on conflict (student_id, subject_id, term_id) do update set active = true
        returning subject_id into v_id;
        if v_id is null then raise exception 'elective_not_found' using errcode = 'P0001'; end if;
        return jsonb_build_object('ok', true, 'subject_id', v_id);

    -- ------------------------------------------------------------------
    elsif v_op = 'update_config' then
        update public.institution_config
        set name = coalesce(nullif(btrim(coalesce(p_payload ->> 'name', '')), ''), name),
            structure_type = coalesce(nullif(upper(btrim(coalesce(p_payload ->> 'structure_type', ''))), ''), structure_type),
            term_label = coalesce(nullif(btrim(coalesce(p_payload ->> 'term_label', '')), ''), term_label),
            allow_adhoc_sessions = coalesce((p_payload ->> 'allow_adhoc_sessions')::boolean, allow_adhoc_sessions),
            attendance_threshold_pct = coalesce((p_payload ->> 'attendance_threshold_pct')::int, attendance_threshold_pct),
            updated_at = now()
        where id = 1;
        select to_jsonb(c) into v_row from public.institution_config c where c.id = 1;
        return jsonb_build_object('ok', true, 'config', v_row);
    end if;

    raise exception 'unknown_op' using errcode = 'P0001';
exception
    when unique_violation then
        raise exception 'duplicate_entry' using errcode = 'P0001';
    when foreign_key_violation then
        raise exception 'reference_missing' using errcode = 'P0001';
end;
$$;
revoke all on function public.api_academics(uuid, jsonb) from public, anon, authenticated;
grant execute on function public.api_academics(uuid, jsonb) to service_role;
