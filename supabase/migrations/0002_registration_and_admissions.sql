-- =========================================================================
-- ClassNest 0002: registration requests, admission enquiries and the trusted
-- registration/approval RPCs used by Edge Functions.
-- =========================================================================
-- Phase 1 has no academic tables yet, so desired_programme_id / desired_term_id
-- and enrollment_id are plain UUID columns for now. Academic structure arrives
-- in a later migration; these columns will be linked then.
--
-- Access model:
--   * registration_requests: student reads own row, active admin reads all.
--   * admission_enquiries: active admin reads all; linked students only see the
--     narrow status returned by public.get_my_admission_enquiry_status().
--   * no direct INSERT/UPDATE/DELETE grants or policies for clients.
--   * public.register_student_account / approve_student_registration /
--     reject_student_registration / raise_admission_enquiry are SECURITY DEFINER
--     RPCs executable ONLY by service_role (called from Edge Functions).

create index if not exists users_lower_email_idx on public.users (lower(email));

-- -------------------------------------------------------------------------
-- registration_requests: one row per self-registered student Auth user.
-- -------------------------------------------------------------------------
create table if not exists public.registration_requests (
    user_id                uuid primary key references public.users(id) on delete cascade,
    name                   text not null,
    email                  text not null,
    phone                  text,
    desired_programme_id   uuid,
    desired_term_id        uuid,
    desired_roll_number    text,
    status                 text not null default 'PENDING'
                           check (status in ('PENDING', 'APPROVED', 'REJECTED', 'WITHDRAWN')),
    submitted_at           timestamptz not null default now(),
    reviewed_by            uuid references public.users(id) on delete set null,
    reviewed_at            timestamptz,
    decision_note          text,
    enquiry_id             uuid,
    enrollment_id          uuid,
    updated_at             timestamptz not null default now()
);

create index if not exists registration_requests_status_idx
    on public.registration_requests (status, submitted_at desc);
create index if not exists registration_requests_lower_email_idx
    on public.registration_requests (lower(email));

alter table public.registration_requests enable row level security;
revoke all on table public.registration_requests from anon, authenticated;
grant select on table public.registration_requests to authenticated;
grant all on table public.registration_requests to service_role;

drop policy if exists "registration_requests_select_own_or_admin"
    on public.registration_requests;
create policy "registration_requests_select_own_or_admin"
on public.registration_requests for select
to authenticated
using (
    user_id = (select auth.uid())
    or app_private.current_app_role() = 'ADMIN'
);

-- -------------------------------------------------------------------------
-- admission_enquiries: raised by an administrator when no student record
-- exists yet (or for a walk-in applicant with no account).
-- -------------------------------------------------------------------------
create table if not exists public.admission_enquiries (
    id                      uuid primary key default gen_random_uuid(),
    name                    text not null,
    email                   text,
    phone                   text,
    user_id                 uuid references public.users(id) on delete set null,
    registration_user_id    uuid references public.users(id) on delete set null,
    desired_programme_id    uuid,
    desired_term_id         uuid,
    source                  text not null
                            check (source in ('STUDENT_REGISTRATION', 'WALK_IN')),
    status                  text not null default 'OPEN'
                            check (status in ('OPEN', 'CONTACTED', 'FOLLOW_UP', 'ADMITTED', 'REJECTED', 'CLOSED')),
    notes                   jsonb not null default '[]'::jsonb
                            check (jsonb_typeof(notes) = 'array'),
    follow_up_at            timestamptz,
    created_by              uuid references public.users(id) on delete set null,
    created_at              timestamptz not null default now(),
    updated_at              timestamptz not null default now(),
    converted_user_id       uuid references public.users(id) on delete set null,
    constraint admission_enquiries_contact_present
      check (email is not null or phone is not null),
    constraint admission_enquiries_registration_source_has_user
      check (source <> 'STUDENT_REGISTRATION' or registration_user_id is not null)
);

create index if not exists admission_enquiries_status_idx
    on public.admission_enquiries (status, follow_up_at nulls last, created_at desc);
create index if not exists admission_enquiries_user_idx
    on public.admission_enquiries (user_id);
create index if not exists admission_enquiries_registration_user_idx
    on public.admission_enquiries (registration_user_id);
create index if not exists admission_enquiries_lower_email_idx
    on public.admission_enquiries (lower(email));

alter table public.admission_enquiries enable row level security;
revoke all on table public.admission_enquiries from anon, authenticated;
grant select on table public.admission_enquiries to authenticated;
grant all on table public.admission_enquiries to service_role;

-- Admins can read the full enquiry table. Students cannot select it directly;
-- they use the narrow status RPC defined below.
drop policy if exists "admission_enquiries_select_admin" on public.admission_enquiries;
create policy "admission_enquiries_select_admin"
on public.admission_enquiries for select
to authenticated
using (app_private.current_app_role() = 'ADMIN');

-- -------------------------------------------------------------------------
-- Narrow student-facing status read: returns only enquiry id/status/updated_at
-- for enquiries linked to the caller. No notes, contact details or admin data.
-- -------------------------------------------------------------------------
create or replace function public.get_my_admission_enquiry_status()
returns table (
    enquiry_id uuid,
    status     text,
    updated_at timestamptz
)
language sql
stable
security definer
set search_path = ''
as $$
    select e.id, e.status, e.updated_at
    from public.admission_enquiries e
    where e.user_id = (select auth.uid())
       or e.registration_user_id = (select auth.uid())
    order by e.updated_at desc
    limit 5
$$;

revoke all on function public.get_my_admission_enquiry_status()
    from public, anon, authenticated;
grant execute on function public.get_my_admission_enquiry_status() to authenticated;

-- -------------------------------------------------------------------------
-- RPC: register_student_account
-- Called by Edge Function register-student AFTER it has verified the caller's
-- Supabase Auth JWT. Creates/updates the PENDING student row + request + audit
-- atomically. Idempotent for a PENDING re-submission; allows a REJECTED student
-- to re-apply (admin approval is still required); refuses staff/active/disabled
-- accounts and duplicate emails.
-- -------------------------------------------------------------------------
create or replace function public.register_student_account(
    p_user_id               uuid,
    p_name                  text,
    p_email                 text,
    p_phone                 text default null,
    p_desired_programme_id  uuid default null,
    p_desired_term_id       uuid default null,
    p_desired_roll_number   text default null
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_name    text := regexp_replace(btrim(coalesce(p_name, '')), '[[:space:]]+', ' ', 'g');
    v_email   text := lower(btrim(coalesce(p_email, '')));
    v_phone   text := nullif(btrim(coalesce(p_phone, '')), '');
    v_roll    text := nullif(upper(btrim(coalesce(p_desired_roll_number, ''))), '');
    v_user    public.users%rowtype;
    v_request public.registration_requests%rowtype;
    v_now     timestamptz := now();
begin
    if p_user_id is null then
        raise exception 'unauthenticated' using errcode = 'P0001';
    end if;

    if char_length(v_name) < 2 or char_length(v_name) > 120 then
        raise exception 'invalid_name' using errcode = 'P0001';
    end if;

    if v_email !~ '^[^[:space:]@]+@[^[:space:]@]+[.][^[:space:]@]+$' then
        raise exception 'invalid_email' using errcode = 'P0001';
    end if;

    if v_phone is not null and char_length(v_phone) > 32 then
        raise exception 'invalid_phone' using errcode = 'P0001';
    end if;

    if v_roll is not null and char_length(v_roll) > 40 then
        raise exception 'invalid_roll_number' using errcode = 'P0001';
    end if;

    -- Defense in depth: the Auth user must still exist (FK also enforces this).
    if not exists (select 1 from auth.users a where a.id = p_user_id) then
        raise exception 'unauthenticated' using errcode = 'P0001';
    end if;

    select * into v_user
    from public.users u
    where u.id = p_user_id
    for update;

    -- One application account per email across existing users too (covers a
    -- rejected student re-applying after changing their Auth email).
    if exists (
        select 1 from public.users u
        where lower(u.email) = v_email
          and u.id <> p_user_id
    ) then
        raise exception 'email_taken' using errcode = 'P0001';
    end if;

    if v_user.id is not null then
        if v_user.role <> 'STUDENT' then
            raise exception 'account_exists' using errcode = 'P0001';
        end if;

        if v_user.active and v_user.status = 'ACTIVE' then
            raise exception 'account_exists' using errcode = 'P0001';
        end if;

        if v_user.status = 'DISABLED' then
            raise exception 'account_disabled' using errcode = 'P0001';
        end if;

        -- PENDING (idempotent retry) or REJECTED (re-application) are allowed.
        update public.users u
        set name        = v_name,
            email       = v_email,
            roll_number = coalesce(v_roll, u.roll_number),
            active      = false,
            status      = 'PENDING',
            updated_at  = v_now
        where u.id = p_user_id;
    else
        insert into public.users (
            id, role, active, status, name, email, roll_number, updated_at
        ) values (
            p_user_id, 'STUDENT', false, 'PENDING', v_name, v_email, v_roll, v_now
        );
    end if;

    insert into public.registration_requests as r (
        user_id, name, email, phone,
        desired_programme_id, desired_term_id, desired_roll_number,
        status, submitted_at, reviewed_by, reviewed_at, decision_note,
        enquiry_id, enrollment_id, updated_at
    ) values (
        p_user_id, v_name, v_email, v_phone,
        p_desired_programme_id, p_desired_term_id, v_roll,
        'PENDING', v_now, null, null, null,
        null, null, v_now
    )
    on conflict (user_id) do update
    set name                 = excluded.name,
        email                = excluded.email,
        phone                = coalesce(excluded.phone, r.phone),
        desired_programme_id = coalesce(excluded.desired_programme_id, r.desired_programme_id),
        desired_term_id      = coalesce(excluded.desired_term_id, r.desired_term_id),
        desired_roll_number  = coalesce(excluded.desired_roll_number, r.desired_roll_number),
        status               = 'PENDING',
        submitted_at         = case when r.status = 'PENDING' then r.submitted_at else v_now end,
        reviewed_by          = null,
        reviewed_at          = null,
        decision_note        = null,
        enquiry_id           = case when r.status = 'PENDING' then r.enquiry_id else null end,
        enrollment_id        = case when r.status = 'PENDING' then r.enrollment_id else null end,
        updated_at           = v_now;

    insert into public.audit_logs (
        actor_id, actor_role, action, entity_type, entity_id, after
    ) values (
        p_user_id, 'STUDENT', 'REGISTER_STUDENT', 'registration_request', p_user_id::text,
        jsonb_build_object(
            'status', 'PENDING',
            'name', v_name,
            'email', v_email
        )
    );

    select * into v_request
    from public.registration_requests r
    where r.user_id = p_user_id;

    return jsonb_build_object(
        'ok', true,
        'user_id', p_user_id,
        'role', 'STUDENT',
        'active', false,
        'status', 'PENDING',
        'name', v_name,
        'email', v_email,
        'roll_number', v_request.desired_roll_number,
        'submitted_at', v_request.submitted_at
    );
end;
$$;

revoke all on function public.register_student_account(uuid, text, text, text, uuid, uuid, text)
    from public, anon, authenticated;
grant execute on function public.register_student_account(uuid, text, text, text, uuid, uuid, text)
    to service_role;

-- -------------------------------------------------------------------------
-- RPC: approve_student_registration
-- Called by Edge Function approve-student after verifying an ACTIVE admin.
-- Atomically activates the student, marks the request APPROVED, optionally
-- links/converts an admission enquiry, and writes an audit row.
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

    -- Idempotent repeat approval.
    if v_reg.status = 'APPROVED' and v_user.active and v_user.status = 'ACTIVE' then
        return jsonb_build_object(
            'ok', true,
            'already_approved', true,
            'user_id', v_user.id,
            'status', 'ACTIVE',
            'active', true,
            'roll_number', v_user.roll_number,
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

        -- A walk-in enquiry has no user ids yet; convert it to this student.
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
            'enquiry_id', v_enquiry_id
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
        'enquiry_id', v_enquiry_id
    );
end;
$$;

revoke all on function public.approve_student_registration(uuid, uuid, text, uuid, text)
    from public, anon, authenticated;
grant execute on function public.approve_student_registration(uuid, uuid, text, uuid, text)
    to service_role;

-- -------------------------------------------------------------------------
-- RPC: reject_student_registration
-- Marks a PENDING registration REJECTED and keeps the student able to sign in
-- to the gate so they can see the status. A linked active enquiry is closed as
-- REJECTED. Idempotent for an already rejected request.
-- -------------------------------------------------------------------------
create or replace function public.reject_student_registration(
    p_admin_id uuid,
    p_user_id  uuid,
    p_reason   text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_admin   public.users%rowtype;
    v_user    public.users%rowtype;
    v_reg     public.registration_requests%rowtype;
    v_reason  text := nullif(btrim(coalesce(p_reason, '')), '');
    v_now     timestamptz := now();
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

    if v_reason is null or char_length(v_reason) < 2 then
        raise exception 'reason_required' using errcode = 'P0001';
    end if;
    if char_length(v_reason) > 500 then
        raise exception 'reason_too_long' using errcode = 'P0001';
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

    if v_reg.status = 'REJECTED' and v_user.status = 'REJECTED' and not v_user.active then
        return jsonb_build_object(
            'ok', true,
            'already_rejected', true,
            'user_id', p_user_id,
            'status', 'REJECTED',
            'active', false
        );
    end if;

    if v_reg.status <> 'PENDING' then
        raise exception 'not_pending' using errcode = 'P0001';
    end if;

    if v_reg.enquiry_id is not null then
        update public.admission_enquiries e
        set status     = 'REJECTED',
            updated_at = v_now
        where e.id = v_reg.enquiry_id
          and e.status in ('OPEN', 'CONTACTED', 'FOLLOW_UP');
    end if;

    update public.users u
    set active     = false,
        status     = 'REJECTED',
        updated_at = v_now
    where u.id = p_user_id;

    update public.registration_requests r
    set status        = 'REJECTED',
        reviewed_by   = p_admin_id,
        reviewed_at   = v_now,
        decision_note = v_reason,
        updated_at    = v_now
    where r.user_id = p_user_id;

    insert into public.audit_logs (
        actor_id, actor_role, action, entity_type, entity_id, before, after, reason
    ) values (
        p_admin_id, 'ADMIN', 'REJECT_STUDENT', 'registration_request', p_user_id::text,
        jsonb_build_object(
            'registration_status', v_reg.status,
            'user_status', v_user.status,
            'active', v_user.active
        ),
        jsonb_build_object(
            'registration_status', 'REJECTED',
            'user_status', 'REJECTED',
            'active', false
        ),
        v_reason
    );

    return jsonb_build_object(
        'ok', true,
        'already_rejected', false,
        'user_id', p_user_id,
        'status', 'REJECTED',
        'active', false
    );
end;
$$;

revoke all on function public.reject_student_registration(uuid, uuid, text)
    from public, anon, authenticated;
grant execute on function public.reject_student_registration(uuid, uuid, text)
    to service_role;

-- -------------------------------------------------------------------------
-- RPC: raise_admission_enquiry
-- Called by Edge Function raise-admission-enquiry for an ACTIVE admin. For a
-- student registration it links the request (idempotent while an enquiry is
-- open) and snapshots the applicant's submitted details. WALK_IN enquiries need
-- no account. The admin contacts the applicant outside the app for now.
-- -------------------------------------------------------------------------
create or replace function public.raise_admission_enquiry(
    p_admin_id              uuid,
    p_registration_user_id  uuid default null,
    p_name                  text default null,
    p_email                 text default null,
    p_phone                 text default null,
    p_source                text default 'STUDENT_REGISTRATION',
    p_note                  text default null,
    p_follow_up_at          timestamptz default null
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_admin    public.users%rowtype;
    v_user     public.users%rowtype;
    v_reg      public.registration_requests%rowtype;
    v_enquiry  public.admission_enquiries%rowtype;
    v_source   text := upper(btrim(coalesce(p_source, 'STUDENT_REGISTRATION')));
    v_name     text := nullif(btrim(coalesce(p_name, '')), '');
    v_email    text := nullif(lower(btrim(coalesce(p_email, ''))), '');
    v_phone    text := nullif(btrim(coalesce(p_phone, '')), '');
    v_note     text := nullif(btrim(coalesce(p_note, '')), '');
    v_notes    jsonb := '[]'::jsonb;
    v_now      timestamptz := now();
begin
    select * into v_admin from public.users u where u.id = p_admin_id;
    if v_admin.id is null
        or v_admin.role <> 'ADMIN'
        or not v_admin.active
        or v_admin.status <> 'ACTIVE' then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;

    if v_source not in ('STUDENT_REGISTRATION', 'WALK_IN') then
        raise exception 'invalid_source' using errcode = 'P0001';
    end if;

    if v_note is not null and char_length(v_note) > 1000 then
        raise exception 'note_too_long' using errcode = 'P0001';
    end if;

    if v_source = 'STUDENT_REGISTRATION' then
        if p_registration_user_id is null then
            raise exception 'registration_required' using errcode = 'P0001';
        end if;

        select * into v_user from public.users u where u.id = p_registration_user_id;
        if v_user.id is null or v_user.role <> 'STUDENT' then
            raise exception 'not_found' using errcode = 'P0001';
        end if;

        select * into v_reg
        from public.registration_requests r
        where r.user_id = p_registration_user_id
        for update;

        if v_reg.user_id is null then
            raise exception 'not_found' using errcode = 'P0001';
        end if;

        if v_reg.status not in ('PENDING', 'REJECTED') then
            raise exception 'registration_closed' using errcode = 'P0001';
        end if;

        -- Do not duplicate an already-open enquiry for the same registration.
        if v_reg.enquiry_id is not null then
            select * into v_enquiry
            from public.admission_enquiries e
            where e.id = v_reg.enquiry_id;

            if v_enquiry.id is not null
                and v_enquiry.status in ('OPEN', 'CONTACTED', 'FOLLOW_UP') then
                return jsonb_build_object(
                    'ok', true,
                    'already_open', true,
                    'enquiry_id', v_enquiry.id,
                    'status', v_enquiry.status
                );
            end if;
        end if;

        v_name := coalesce(
            v_name,
            nullif(btrim(v_reg.name), ''),
            nullif(btrim(v_user.name), '')
        );
        v_email := coalesce(
            v_email,
            nullif(lower(btrim(v_reg.email)), ''),
            nullif(lower(btrim(v_user.email)), '')
        );
        v_phone := coalesce(
            v_phone,
            nullif(btrim(coalesce(v_reg.phone, '')), '')
        );
    else
        if v_name is null or char_length(v_name) < 2 or char_length(v_name) > 120 then
            raise exception 'invalid_name' using errcode = 'P0001';
        end if;
        if v_email is null and v_phone is null then
            raise exception 'contact_required' using errcode = 'P0001';
        end if;
    end if;

    if v_email is not null and v_email !~ '^[^[:space:]@]+@[^[:space:]@]+[.][^[:space:]@]+$' then
        raise exception 'invalid_email' using errcode = 'P0001';
    end if;
    if v_phone is not null and char_length(v_phone) > 32 then
        raise exception 'invalid_phone' using errcode = 'P0001';
    end if;

    if v_note is not null then
        v_notes := jsonb_build_array(
            jsonb_build_object('at', v_now, 'by', p_admin_id, 'text', v_note)
        );
    end if;

    insert into public.admission_enquiries (
        name, email, phone, user_id, registration_user_id,
        desired_programme_id, desired_term_id, source, status, notes,
        follow_up_at, created_by, created_at, updated_at
    ) values (
        coalesce(v_name, 'Applicant'),
        v_email,
        v_phone,
        case when v_source = 'STUDENT_REGISTRATION' then p_registration_user_id else null end,
        case when v_source = 'STUDENT_REGISTRATION' then p_registration_user_id else null end,
        case when v_source = 'STUDENT_REGISTRATION' then v_reg.desired_programme_id else null end,
        case when v_source = 'STUDENT_REGISTRATION' then v_reg.desired_term_id else null end,
        v_source,
        'OPEN',
        v_notes,
        p_follow_up_at,
        p_admin_id,
        v_now,
        v_now
    )
    returning * into v_enquiry;

    if v_source = 'STUDENT_REGISTRATION' then
        update public.registration_requests r
        set enquiry_id = v_enquiry.id,
            updated_at = v_now
        where r.user_id = p_registration_user_id;
    end if;

    insert into public.audit_logs (
        actor_id, actor_role, action, entity_type, entity_id, after
    ) values (
        p_admin_id, 'ADMIN', 'RAISE_ADMISSION_ENQUIRY', 'admission_enquiry',
        v_enquiry.id::text,
        jsonb_build_object(
            'source', v_source,
            'status', 'OPEN',
            'registration_user_id', p_registration_user_id
        )
    );

    return jsonb_build_object(
        'ok', true,
        'already_open', false,
        'enquiry_id', v_enquiry.id,
        'status', 'OPEN'
    );
end;
$$;

revoke all on function public.raise_admission_enquiry(uuid, uuid, text, text, text, text, text, timestamptz)
    from public, anon, authenticated;
grant execute on function public.raise_admission_enquiry(uuid, uuid, text, text, text, text, text, timestamptz)
    to service_role;
