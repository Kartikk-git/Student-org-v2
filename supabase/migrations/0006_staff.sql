-- =========================================================================
-- ClassNest 0006 (Phase 8): staff shifts, punch events, derived daily
-- attendance, leave types/requests/balances/ledger, regularisation.
-- Staff attendance data is visible only to the staff member and admins.
-- =========================================================================

create table if not exists public.staff_shifts (
    id                  uuid primary key default gen_random_uuid(),
    name                text not null,
    start_time          time not null,
    end_time            time not null,
    late_grace_min      int not null default 10 check (late_grace_min between 0 and 120),
    half_day_min_minutes int not null default 240 check (half_day_min_minutes between 30 and 720),
    working_days        int[] not null default '{1,2,3,4,5}',
    active              boolean not null default true,
    created_at          timestamptz not null default now(),
    constraint staff_shifts_time check (end_time > start_time)
);
insert into public.staff_shifts (name, start_time, end_time, working_days)
select 'General shift', time '09:00', time '17:00', array[1, 2, 3, 4, 5]
where not exists (select 1 from public.staff_shifts);

create table if not exists public.staff_punch_events (
    id               uuid primary key default gen_random_uuid(),
    teacher_id       uuid not null references public.users(id) on delete cascade,
    type             text not null check (type in ('PUNCH_IN', 'PUNCH_OUT')),
    punched_at       timestamptz not null default now(),
    date             date not null,
    location         jsonb,
    geofence_passed  boolean,
    device_id        text,
    request_id       text not null,
    source           text not null default 'ANDROID' check (source in ('ANDROID')),
    unique (teacher_id, request_id)
);
create index if not exists staff_punch_teacher_idx on public.staff_punch_events (teacher_id, punched_at desc);
create index if not exists staff_punch_date_idx on public.staff_punch_events (date, type);

create table if not exists public.leave_types (
    id                      uuid primary key default gen_random_uuid(),
    code                    text not null unique,
    name                    text not null,
    paid                    boolean not null default true,
    requires_document       boolean not null default false,
    half_day_allowed        boolean not null default true,
    annual_entitlement_days numeric(5, 1) not null default 0 check (annual_entitlement_days >= 0),
    display_order           int not null default 0,
    active                  boolean not null default true,
    created_at              timestamptz not null default now()
);
insert into public.leave_types (code, name, paid, requires_document, half_day_allowed, annual_entitlement_days, display_order)
values
    ('CASUAL', 'Casual leave', true, false, true, 12, 1),
    ('SICK', 'Sick leave', true, false, true, 10, 2),
    ('EARNED', 'Earned leave', true, false, true, 15, 3),
    ('MATERNITY', 'Maternity leave', true, false, false, 180, 4),
    ('PATERNITY', 'Paternity leave', true, false, false, 15, 5),
    ('COMP_OFF', 'Compensatory off', true, false, true, 0, 6),
    ('ON_DUTY', 'On duty', true, false, true, 0, 7),
    ('LOP', 'Loss of pay', false, false, true, 0, 8)
on conflict (code) do nothing;

create table if not exists public.leave_requests (
    id                     uuid primary key default gen_random_uuid(),
    teacher_id             uuid not null references public.users(id) on delete cascade,
    teacher_name           text not null default '',
    type_id                uuid not null references public.leave_types(id),
    type_code              text not null,
    from_date              date not null,
    to_date                date not null,
    half_day               text not null default 'NONE' check (half_day in ('NONE', 'FIRST_HALF', 'SECOND_HALF')),
    working_days           numeric(5, 1) not null default 0,
    reason                 text not null,
    attachment_path        text,
    attachment_name        text,
    attachment_content_type text,
    attachment_size        bigint,
    status                 text not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    approver_id            uuid references public.users(id) on delete set null,
    decided_at             timestamptz,
    decision_note          text,
    created_at             timestamptz not null default now(),
    updated_at             timestamptz not null default now(),
    constraint leave_requests_dates check (to_date >= from_date)
);
create index if not exists leave_requests_teacher_idx on public.leave_requests (teacher_id, created_at desc);
create index if not exists leave_requests_status_idx on public.leave_requests (status, created_at);

create table if not exists public.leave_balances (
    teacher_id uuid not null references public.users(id) on delete cascade,
    year       int not null,
    type_id    uuid not null references public.leave_types(id) on delete cascade,
    entitled   numeric(6, 1) not null default 0,
    used       numeric(6, 1) not null default 0,
    pending    numeric(6, 1) not null default 0,
    updated_at timestamptz not null default now(),
    primary key (teacher_id, year, type_id)
);

create table if not exists public.leave_ledger (
    id         bigint generated always as identity primary key,
    teacher_id uuid not null references public.users(id) on delete cascade,
    year       int not null,
    type_id    uuid not null references public.leave_types(id),
    request_id uuid references public.leave_requests(id) on delete set null,
    kind       text not null check (kind in ('ALLOCATION', 'HOLD', 'APPROVE_DEBIT', 'RELEASE', 'CANCEL_CREDIT', 'ADJUSTMENT')),
    delta_days numeric(6, 1) not null,
    note       text,
    actor_id   uuid references public.users(id) on delete set null,
    created_at timestamptz not null default now()
);
create index if not exists leave_ledger_teacher_idx on public.leave_ledger (teacher_id, created_at desc);

create table if not exists public.staff_daily_attendance (
    teacher_id              uuid not null references public.users(id) on delete cascade,
    date                    date not null,
    shift_id                uuid,
    first_in_at             timestamptz,
    last_out_at             timestamptz,
    worked_minutes          int not null default 0,
    late_minutes            int not null default 0,
    early_leave_minutes     int not null default 0,
    status                  text not null default 'ABSENT'
                            check (status in ('PRESENT', 'LATE', 'HALF_DAY', 'ABSENT', 'ON_LEAVE', 'HOLIDAY')),
    leave_request_id        uuid,
    regularization_request_id uuid,
    computed_at             timestamptz not null default now(),
    primary key (teacher_id, date)
);
create index if not exists staff_daily_date_idx on public.staff_daily_attendance (date, status);

create table if not exists public.staff_regularization_requests (
    id               uuid primary key default gen_random_uuid(),
    teacher_id       uuid not null references public.users(id) on delete cascade,
    teacher_name     text not null default '',
    date             date not null,
    requested_in_at  time,
    requested_out_at time,
    reason           text not null,
    status           text not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED')),
    decided_by       uuid references public.users(id) on delete set null,
    decided_at       timestamptz,
    decision_note    text,
    created_at       timestamptz not null default now()
);
create index if not exists staff_reg_teacher_idx on public.staff_regularization_requests (teacher_id, created_at desc);
create index if not exists staff_reg_status_idx on public.staff_regularization_requests (status, created_at);

-- -------------------------------------------------------------------------
-- RLS: own rows + admin only; no client writes
-- -------------------------------------------------------------------------
do $$
declare t text;
begin
    foreach t in array array[
        'staff_shifts', 'leave_types'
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

do $$
declare t text;
begin
    foreach t in array array[
        'staff_punch_events', 'staff_daily_attendance', 'leave_requests', 'leave_balances',
        'leave_ledger', 'staff_regularization_requests'
    ] loop
        execute format('alter table public.%I enable row level security', t);
        execute format('revoke all on table public.%I from public, anon, authenticated', t);
        execute format('grant select on table public.%I to authenticated', t);
        execute format('grant all on table public.%I to service_role', t);
        execute format('drop policy if exists "%I_select_own_or_admin" on public.%I', t, t);
        execute format(
            'create policy "%I_select_own_or_admin" on public.%I for select to authenticated using (teacher_id = (select auth.uid()) or app_private.is_active_admin())',
            t, t
        );
    end loop;
end $$;

-- -------------------------------------------------------------------------
-- Internal helpers
-- -------------------------------------------------------------------------
create or replace function app_private.compute_working_days(p_from date, p_to date, p_half text)
returns numeric
language sql
stable
security definer
set search_path = ''
as $$
    select greatest(0, (
        select count(*)::numeric
        from generate_series(p_from, p_to, interval '1 day') d
        where exists (
            select 1 from public.staff_shifts s
            where s.active
              and extract(isodow from d)::int = any(s.working_days)
            order by s.created_at limit 1
        )
          and not exists (
            select 1 from public.holidays h
            join public.academic_years a on a.id = h.academic_year_id and a.status = 'ACTIVE'
            where h.date = d::date
          )
    )) - case when p_half in ('FIRST_HALF', 'SECOND_HALF') then 0.5 else 0 end
$$;
revoke all on function app_private.compute_working_days(date, date, text) from public, anon, authenticated;

create or replace function app_private.recompute_staff_daily(p_teacher uuid, p_date date)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_tz          text;
    v_shift       public.staff_shifts%rowtype;
    v_reg         public.staff_regularization_requests%rowtype;
    v_leave       public.leave_requests%rowtype;
    v_ev          record;
    v_open        timestamptz;
    v_first       timestamptz;
    v_last        timestamptz;
    v_worked_secs int := 0;
    v_worked      int := 0;
    v_late        int := 0;
    v_early       int := 0;
    v_status      text;
    v_eff_start   time;
    v_eff_end     time;
    v_first_local timestamp;
    v_last_local  timestamp;
    v_holiday     boolean := false;
    v_open_today  boolean := false;
begin
    select coalesce(timezone, 'Asia/Kolkata') into v_tz from public.institution_config where id = 1;
    select * into v_shift from public.staff_shifts where active order by created_at limit 1;
    if v_shift.id is null then
        v_shift.start_time := time '09:00';
        v_shift.end_time := time '17:00';
        v_shift.late_grace_min := 10;
        v_shift.half_day_min_minutes := 240;
        v_shift.working_days := array[1, 2, 3, 4, 5];
    end if;
    select exists (
        select 1 from public.holidays h
        join public.academic_years a on a.id = h.academic_year_id and a.status = 'ACTIVE'
        where h.date = p_date
    ) into v_holiday;
    if v_holiday or not (extract(isodow from p_date)::int = any(v_shift.working_days)) then
        insert into public.staff_daily_attendance (teacher_id, date, shift_id, worked_minutes, late_minutes, early_leave_minutes, status, computed_at)
        values (p_teacher, p_date, v_shift.id, 0, 0, 0, 'HOLIDAY', now())
        on conflict (teacher_id, date) do update
        set shift_id = excluded.shift_id, first_in_at = null, last_out_at = null, worked_minutes = 0,
            late_minutes = 0, early_leave_minutes = 0, status = 'HOLIDAY', leave_request_id = null,
            regularization_request_id = null, computed_at = now();
        return;
    end if;

    select * into v_leave from public.leave_requests
    where teacher_id = p_teacher and status = 'APPROVED' and from_date <= p_date and to_date >= p_date
    order by created_at desc limit 1;
    if v_leave.id is not null then
        insert into public.staff_daily_attendance (teacher_id, date, shift_id, worked_minutes, late_minutes, early_leave_minutes, status, leave_request_id, computed_at)
        values (p_teacher, p_date, v_shift.id, 0, 0, 0, 'ON_LEAVE', v_leave.id, now())
        on conflict (teacher_id, date) do update
        set shift_id = excluded.shift_id, first_in_at = null, last_out_at = null, worked_minutes = 0,
            late_minutes = 0, early_leave_minutes = 0, status = 'ON_LEAVE', leave_request_id = v_leave.id,
            regularization_request_id = null, computed_at = now();
        return;
    end if;

    select * into v_reg from public.staff_regularization_requests
    where teacher_id = p_teacher and date = p_date and status = 'APPROVED'
    order by decided_at desc nulls last limit 1;
    v_eff_start := coalesce(v_reg.requested_in_at, v_shift.start_time);
    v_eff_end := coalesce(v_reg.requested_out_at, v_shift.end_time);

    for v_ev in
        select type, punched_at from public.staff_punch_events
        where teacher_id = p_teacher and date = p_date order by punched_at
    loop
        if v_ev.type = 'PUNCH_IN' then
            if v_open is null then
                v_open := v_ev.punched_at;
                if v_first is null then v_first := v_ev.punched_at; end if;
            end if;
        else
            if v_open is not null then
                v_worked_secs := v_worked_secs + greatest(0, extract(epoch from (v_ev.punched_at - v_open))::int);
                v_open := null;
            end if;
            v_last := v_ev.punched_at;
        end if;
    end loop;
    if v_open is not null then v_open_today := true; end if;

    if v_first is null and v_reg.id is not null and v_reg.requested_in_at is not null then
        v_first := (p_date + v_eff_start) at time zone v_tz;
    end if;
    if v_last is null and v_reg.id is not null and v_reg.requested_out_at is not null then
        v_last := (p_date + v_eff_end) at time zone v_tz;
        if v_reg.requested_in_at is not null then
            v_worked_secs := greatest(v_worked_secs, extract(epoch from (
                v_last - ((p_date + v_eff_start) at time zone v_tz)
            ))::int);
        end if;
    end if;

    if v_first is not null then
        v_first_local := v_first at time zone v_tz;
        v_late := greatest(0, floor(extract(epoch from (
            v_first_local::time - (v_eff_start + make_interval(mins => v_shift.late_grace_min))
        )) / 60)::int);
    end if;
    if v_last is not null then
        v_last_local := v_last at time zone v_tz;
        v_early := greatest(0, floor(extract(epoch from (
            v_eff_end - v_last_local::time
        )) / 60)::int);
    end if;
    v_worked := v_worked_secs / 60;
    if v_first is null and v_last is null then
        v_status := 'ABSENT';
    elsif v_worked >= v_shift.half_day_min_minutes then
        v_status := case when v_late > 0 then 'LATE' else 'PRESENT' end;
    elsif v_worked > 0 then
        v_status := 'HALF_DAY';
    elsif v_open_today then
        v_status := case when v_late > 0 then 'LATE' else 'PRESENT' end;
    else
        v_status := 'ABSENT';
    end if;

    insert into public.staff_daily_attendance (
        teacher_id, date, shift_id, first_in_at, last_out_at, worked_minutes, late_minutes,
        early_leave_minutes, status, regularization_request_id, computed_at
    ) values (
        p_teacher, p_date, v_shift.id, v_first, v_last, v_worked, v_late,
        v_early, v_status, case when v_reg.id is not null then v_reg.id else null end, now()
    )
    on conflict (teacher_id, date) do update
    set shift_id = excluded.shift_id, first_in_at = excluded.first_in_at, last_out_at = excluded.last_out_at,
        worked_minutes = excluded.worked_minutes, late_minutes = excluded.late_minutes,
        early_leave_minutes = excluded.early_leave_minutes, status = excluded.status,
        regularization_request_id = excluded.regularization_request_id, leave_request_id = null,
        computed_at = now();
end;
$$;
revoke all on function app_private.recompute_staff_daily(uuid, date) from public, anon, authenticated;

create or replace function app_private.ensure_leave_balance(p_teacher uuid, p_year int, p_type_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.leave_balances (teacher_id, year, type_id, entitled, used, pending, updated_at)
    select p_teacher, p_year, lt.id, lt.annual_entitlement_days, 0, 0, now()
    from public.leave_types lt where lt.id = p_type_id
    on conflict (teacher_id, year, type_id) do nothing;
end;
$$;
revoke all on function app_private.ensure_leave_balance(uuid, int, uuid) from public, anon, authenticated;

-- -------------------------------------------------------------------------
-- api_staff(actor, payload)
-- -------------------------------------------------------------------------
create or replace function public.api_staff(p_actor_id uuid, p_payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_actor     public.users%rowtype;
    v_op        text := lower(coalesce(p_payload ->> 'op', ''));
    v_cfg       public.institution_config%rowtype;
    v_tz        text;
    v_today     date;
    v_id        uuid;
    v_id2       uuid;
    v_type      public.leave_types%rowtype;
    v_req       public.leave_requests%rowtype;
    v_reg       public.staff_regularization_requests%rowtype;
    v_bal       public.leave_balances%rowtype;
    v_event     public.staff_punch_events%rowtype;
    v_last      public.staff_punch_events%rowtype;
    v_action    text;
    v_reason    text;
    v_note      text;
    v_year      int;
    v_wd        numeric;
    v_half      text;
    v_from      date;
    v_to        date;
    v_ok        boolean;
    v_row       jsonb;
    v_rows      jsonb;
    v_shift     public.staff_shifts%rowtype;
begin
    select * into v_actor from public.users where id = p_actor_id;
    if v_actor.id is null or not v_actor.active or v_actor.status <> 'ACTIVE' then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;
    select * into v_cfg from public.institution_config where id = 1;
    v_tz := coalesce(v_cfg.timezone, 'Asia/Kolkata');
    v_today := (now() at time zone v_tz)::date;

    -- =====================================================================
    -- Staff self-service (teachers and admins both count as staff)
    -- =====================================================================
    if v_op = 'punch' then
        v_action := upper(btrim(coalesce(p_payload ->> 'type', '')));
        if v_action not in ('PUNCH_IN', 'PUNCH_OUT') then raise exception 'invalid_type' using errcode = 'P0001'; end if;
        v_reason := btrim(coalesce(p_payload ->> 'request_id', ''));
        if v_reason is null or v_reason = '' or char_length(v_reason) > 80 then raise exception 'request_id_required' using errcode = 'P0001'; end if;
        select * into v_event from public.staff_punch_events where teacher_id = p_actor_id and request_id = v_reason;
        if v_event.id is not null then
            select to_jsonb(d) into v_row from public.staff_daily_attendance d where d.teacher_id = p_actor_id and d.date = v_event.date;
            return jsonb_build_object('ok', true, 'already_recorded', true, 'event', to_jsonb(v_event), 'daily', to_jsonb(v_row));
        end if;
        select * into v_last from public.staff_punch_events
        where teacher_id = p_actor_id and date = v_today order by punched_at desc limit 1;
        if v_action = 'PUNCH_IN' and v_last.id is not null and v_last.type = 'PUNCH_IN' then
            raise exception 'already_punched_in' using errcode = 'P0001';
        end if;
        if v_action = 'PUNCH_OUT' and (v_last.id is null or v_last.type <> 'PUNCH_IN') then
            raise exception 'not_punched_in' using errcode = 'P0001';
        end if;
        insert into public.staff_punch_events (teacher_id, type, punched_at, date, device_id, request_id)
        values (p_actor_id, v_action, now(), v_today, nullif(btrim(coalesce(p_payload ->> 'device_id', '')), ''), v_reason)
        returning * into v_event;
        perform app_private.recompute_staff_daily(p_actor_id, v_today);
        select to_jsonb(d) into v_row from public.staff_daily_attendance d where d.teacher_id = p_actor_id and d.date = v_today;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, v_actor.role, 'STAFF_PUNCH', 'staff_punch_event', v_event.id::text,
                jsonb_build_object('type', v_action, 'date', v_today));
        return jsonb_build_object('ok', true, 'already_recorded', false, 'event', to_jsonb(v_event), 'daily', to_jsonb(v_row));

    elsif v_op = 'my_staff_overview' then
        v_year := extract(year from v_today)::int;
        insert into public.leave_balances (teacher_id, year, type_id, entitled, used, pending, updated_at)
        select p_actor_id, v_year, lt.id, lt.annual_entitlement_days, 0, 0, now()
        from public.leave_types lt where lt.active
        on conflict (teacher_id, year, type_id) do nothing;
        return jsonb_build_object(
            'ok', true, 'today', v_today, 'year', v_year,
            'daily', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.date desc) from (
                    select d.date, d.shift_id, d.first_in_at, d.last_out_at, d.worked_minutes, d.late_minutes,
                           d.early_leave_minutes, d.status, d.leave_request_id, d.regularization_request_id
                    from public.staff_daily_attendance d
                    where d.teacher_id = p_actor_id order by d.date desc limit 31
                ) t
            ), '[]'::jsonb),
            'balances', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.display_order) from (
                    select b.type_id, b.year, b.entitled, b.used, b.pending, lt.code, lt.name, lt.paid,
                           lt.requires_document, lt.half_day_allowed, lt.annual_entitlement_days, lt.display_order
                    from public.leave_balances b join public.leave_types lt on lt.id = b.type_id
                    where b.teacher_id = p_actor_id and b.year = v_year
                ) t
            ), '[]'::jsonb),
            'leave_types', coalesce((
                select jsonb_agg(to_jsonb(lt) order by lt.display_order) from public.leave_types lt where lt.active
            ), '[]'::jsonb),
            'requests', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.created_at desc) from (
                    select r.* from public.leave_requests r where r.teacher_id = p_actor_id order by r.created_at desc limit 30
                ) t
            ), '[]'::jsonb),
            'regularizations', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.created_at desc) from (
                    select r.* from public.staff_regularization_requests r where r.teacher_id = p_actor_id order by r.created_at desc limit 20
                ) t
            ), '[]'::jsonb),
            'events', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.punched_at desc) from (
                    select e.id, e.type, e.punched_at, e.date, e.request_id from public.staff_punch_events e
                    where e.teacher_id = p_actor_id order by e.punched_at desc limit 20
                ) t
            ), '[]'::jsonb)
        );

    elsif v_op = 'request_leave' then
        v_type := null;
        select * into v_type from public.leave_types where id = (p_payload ->> 'type_id')::uuid and active;
        if v_type.id is null then raise exception 'leave_type_not_found' using errcode = 'P0001'; end if;
        v_from := (p_payload ->> 'from_date')::date;
        v_to := coalesce(nullif(btrim(coalesce(p_payload ->> 'to_date', '')), '')::date, v_from);
        if v_from is null or v_to is null or v_to < v_from then raise exception 'invalid_range' using errcode = 'P0001'; end if;
        if v_to - v_from > 60 then raise exception 'range_too_long' using errcode = 'P0001'; end if;
        v_half := upper(btrim(coalesce(p_payload ->> 'half_day', 'NONE')));
        if v_half not in ('NONE', 'FIRST_HALF', 'SECOND_HALF') then raise exception 'invalid_half_day' using errcode = 'P0001'; end if;
        if v_half <> 'NONE' and (v_from <> v_to or not v_type.half_day_allowed) then raise exception 'half_day_not_allowed' using errcode = 'P0001'; end if;
        v_reason := btrim(coalesce(p_payload ->> 'reason', ''));
        if char_length(v_reason) < 2 or char_length(v_reason) > 500 then raise exception 'reason_required' using errcode = 'P0001'; end if;
        if v_type.requires_document and nullif(btrim(coalesce(p_payload ->> 'attachment_path', '')), '') is null then
            raise exception 'document_required' using errcode = 'P0001';
        end if;
        if exists (
            select 1 from public.leave_requests r
            where r.teacher_id = p_actor_id and r.status in ('PENDING', 'APPROVED')
              and r.from_date <= v_to and r.to_date >= v_from
        ) then raise exception 'leave_overlap' using errcode = 'P0001'; end if;

        v_wd := app_private.compute_working_days(v_from, v_to, v_half);
        if v_wd <= 0 then raise exception 'no_working_days' using errcode = 'P0001'; end if;
        v_year := extract(year from v_from)::int;
        perform app_private.ensure_leave_balance(p_actor_id, v_year, v_type.id);
        select * into v_bal from public.leave_balances
        where teacher_id = p_actor_id and year = v_year and type_id = v_type.id for update;
        if v_type.paid and (v_bal.entitled - v_bal.used - v_bal.pending) < v_wd then
            raise exception 'insufficient_balance' using errcode = 'P0001';
        end if;

        insert into public.leave_requests (
            teacher_id, teacher_name, type_id, type_code, from_date, to_date, half_day, working_days, reason,
            attachment_path, attachment_name, attachment_content_type, attachment_size
        ) values (
            p_actor_id, v_actor.name, v_type.id, v_type.code, v_from, v_to, v_half, v_wd, v_reason,
            nullif(btrim(coalesce(p_payload ->> 'attachment_path', '')), ''),
            nullif(btrim(coalesce(p_payload ->> 'attachment_name', '')), ''),
            nullif(btrim(coalesce(p_payload ->> 'attachment_content_type', '')), ''),
            (p_payload ->> 'attachment_size')::bigint
        ) returning * into v_req;

        if v_type.paid then
            update public.leave_balances set pending = pending + v_wd, updated_at = now()
            where teacher_id = p_actor_id and year = v_year and type_id = v_type.id;
            insert into public.leave_ledger (teacher_id, year, type_id, request_id, kind, delta_days, note, actor_id)
            values (p_actor_id, v_year, v_type.id, v_req.id, 'HOLD', v_wd, 'Leave request submitted', p_actor_id);
        end if;
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id, action_required)
        select u.id, 'LEAVE_REQUEST', 'Leave request pending', v_actor.name || ' - ' || v_type.name ||
               ' (' || v_from || ' to ' || v_to || ')', 'leave_request', v_req.id::text, true
        from public.users u where u.role = 'ADMIN' and u.active and u.status = 'ACTIVE';
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, v_actor.role, 'REQUEST_LEAVE', 'leave_request', v_req.id::text,
                jsonb_build_object('type', v_type.code, 'from', v_from, 'to', v_to, 'working_days', v_wd));
        select to_jsonb(b) into v_row from public.leave_balances b
        where b.teacher_id = p_actor_id and b.year = v_year and b.type_id = v_type.id;
        return jsonb_build_object('ok', true, 'request', to_jsonb(v_req), 'balance', v_row);

    elsif v_op = 'cancel_leave' then
        v_id := (p_payload ->> 'request_id')::uuid;
        select * into v_req from public.leave_requests where id = v_id for update;
        if v_req.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_req.teacher_id <> p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_req.status <> 'PENDING' then raise exception 'not_pending' using errcode = 'P0001'; end if;
        select * into v_type from public.leave_types where id = v_req.type_id;
        update public.leave_requests set status = 'CANCELLED', updated_at = now() where id = v_id;
        v_year := extract(year from v_req.from_date)::int;
        if v_type.paid then
            update public.leave_balances set pending = greatest(0, pending - v_req.working_days), updated_at = now()
            where teacher_id = p_actor_id and year = v_year and type_id = v_type.id;
            insert into public.leave_ledger (teacher_id, year, type_id, request_id, kind, delta_days, note, actor_id)
            values (p_actor_id, v_year, v_type.id, v_id, 'RELEASE', v_req.working_days, 'Leave request cancelled', p_actor_id);
        end if;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where ref_type = 'leave_request' and ref_id = v_id::text;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id)
        values (p_actor_id, v_actor.role, 'CANCEL_LEAVE', 'leave_request', v_id::text);
        return jsonb_build_object('ok', true);

    elsif v_op = 'request_regularization' then
        v_from := (p_payload ->> 'date')::date;
        if v_from is null or v_from > v_today or v_from < v_today - 60 then raise exception 'invalid_date' using errcode = 'P0001'; end if;
        if nullif(btrim(coalesce(p_payload ->> 'requested_in_at', '')), '') is null
           and nullif(btrim(coalesce(p_payload ->> 'requested_out_at', '')), '') is null then
            raise exception 'time_required' using errcode = 'P0001';
        end if;
        v_reason := btrim(coalesce(p_payload ->> 'reason', ''));
        if char_length(v_reason) < 2 or char_length(v_reason) > 500 then raise exception 'reason_required' using errcode = 'P0001'; end if;
        if exists (select 1 from public.staff_regularization_requests r where r.teacher_id = p_actor_id and r.date = v_from and r.status = 'PENDING') then
            raise exception 'already_pending' using errcode = 'P0001';
        end if;
        insert into public.staff_regularization_requests (teacher_id, teacher_name, date, requested_in_at, requested_out_at, reason)
        values (p_actor_id, v_actor.name, v_from,
                nullif(btrim(coalesce(p_payload ->> 'requested_in_at', '')), '')::time,
                nullif(btrim(coalesce(p_payload ->> 'requested_out_at', '')), '')::time, v_reason)
        returning * into v_reg;
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id, action_required)
        select u.id, 'STAFF_REGULARIZATION', 'Regularisation request pending', v_actor.name || ' - ' || v_from,
               'regularization', v_reg.id::text, true
        from public.users u where u.role = 'ADMIN' and u.active and u.status = 'ACTIVE';
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, v_actor.role, 'REQUEST_REGULARIZATION', 'regularization_request', v_reg.id::text,
                jsonb_build_object('date', v_from, 'requested_in_at', v_reg.requested_in_at, 'requested_out_at', v_reg.requested_out_at));
        return jsonb_build_object('ok', true, 'request', to_jsonb(v_reg));

    -- =====================================================================
    -- Admin configuration and approvals
    -- =====================================================================
    elsif v_op = 'upsert_shift' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_action := btrim(coalesce(p_payload ->> 'name', ''));
        if char_length(v_action) < 2 then raise exception 'invalid_name' using errcode = 'P0001'; end if;
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        if v_id is not null then
            update public.staff_shifts
            set name = v_action,
                start_time = (p_payload ->> 'start_time')::time,
                end_time = (p_payload ->> 'end_time')::time,
                late_grace_min = coalesce((p_payload ->> 'late_grace_min')::int, late_grace_min),
                half_day_min_minutes = coalesce((p_payload ->> 'half_day_min_minutes')::int, half_day_min_minutes),
                working_days = coalesce((select array_agg(value::int) from jsonb_array_elements_text(p_payload -> 'working_days')), working_days),
                active = coalesce((p_payload ->> 'active')::boolean, active)
            where id = v_id returning * into v_shift;
            if v_shift.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        else
            insert into public.staff_shifts (name, start_time, end_time, late_grace_min, half_day_min_minutes, working_days, active)
            values (
                v_action, (p_payload ->> 'start_time')::time, (p_payload ->> 'end_time')::time,
                coalesce((p_payload ->> 'late_grace_min')::int, 10),
                coalesce((p_payload ->> 'half_day_min_minutes')::int, 240),
                coalesce((select array_agg(value::int) from jsonb_array_elements_text(p_payload -> 'working_days')), array[1, 2, 3, 4, 5]),
                coalesce((p_payload ->> 'active')::boolean, true)
            ) returning * into v_shift;
        end if;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'UPSERT_SHIFT', 'staff_shift', v_shift.id::text, to_jsonb(v_shift));
        return jsonb_build_object('ok', true, 'shift', to_jsonb(v_shift));

    elsif v_op = 'upsert_leave_type' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_action := upper(btrim(coalesce(p_payload ->> 'code', '')));
        if char_length(v_action) < 2 then raise exception 'invalid_code' using errcode = 'P0001'; end if;
        if char_length(btrim(coalesce(p_payload ->> 'name', ''))) < 2 then raise exception 'invalid_name' using errcode = 'P0001'; end if;
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        if v_id is not null then
            update public.leave_types
            set code = v_action, name = btrim(p_payload ->> 'name'),
                paid = coalesce((p_payload ->> 'paid')::boolean, paid),
                requires_document = coalesce((p_payload ->> 'requires_document')::boolean, requires_document),
                half_day_allowed = coalesce((p_payload ->> 'half_day_allowed')::boolean, half_day_allowed),
                annual_entitlement_days = coalesce((p_payload ->> 'annual_entitlement_days')::numeric, annual_entitlement_days),
                display_order = coalesce((p_payload ->> 'display_order')::int, display_order),
                active = coalesce((p_payload ->> 'active')::boolean, active)
            where id = v_id returning * into v_type;
            if v_type.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        else
            insert into public.leave_types (code, name, paid, requires_document, half_day_allowed, annual_entitlement_days, display_order, active)
            values (
                v_action, btrim(p_payload ->> 'name'), coalesce((p_payload ->> 'paid')::boolean, true),
                coalesce((p_payload ->> 'requires_document')::boolean, false),
                coalesce((p_payload ->> 'half_day_allowed')::boolean, true),
                coalesce((p_payload ->> 'annual_entitlement_days')::numeric, 0),
                coalesce((p_payload ->> 'display_order')::int, 20), coalesce((p_payload ->> 'active')::boolean, true)
            ) returning * into v_type;
        end if;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'UPSERT_LEAVE_TYPE', 'leave_type', v_type.id::text, to_jsonb(v_type));
        return jsonb_build_object('ok', true, 'leave_type', to_jsonb(v_type));

    elsif v_op = 'decide_leave' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'request_id')::uuid;
        v_action := upper(btrim(coalesce(p_payload ->> 'decision', '')));
        if v_action not in ('APPROVE', 'REJECT') then raise exception 'invalid_decision' using errcode = 'P0001'; end if;
        v_note := nullif(btrim(coalesce(p_payload ->> 'note', '')), '');
        if v_note is not null and char_length(v_note) > 500 then raise exception 'note_too_long' using errcode = 'P0001'; end if;
        select * into v_req from public.leave_requests where id = v_id for update;
        if v_req.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_req.status <> 'PENDING' then raise exception 'not_pending' using errcode = 'P0001'; end if;
        if v_req.teacher_id = p_actor_id then raise exception 'cannot_approve_own' using errcode = 'P0001'; end if;
        select * into v_type from public.leave_types where id = v_req.type_id;
        v_year := extract(year from v_req.from_date)::int;
        perform app_private.ensure_leave_balance(v_req.teacher_id, v_year, v_type.id);
        if v_action = 'APPROVE' then
            update public.leave_requests set status = 'APPROVED', approver_id = p_actor_id, decided_at = now(),
                decision_note = v_note, updated_at = now() where id = v_id returning * into v_req;
            if v_type.paid then
                update public.leave_balances
                set pending = greatest(0, pending - v_req.working_days), used = used + v_req.working_days, updated_at = now()
                where teacher_id = v_req.teacher_id and year = v_year and type_id = v_type.id;
                insert into public.leave_ledger (teacher_id, year, type_id, request_id, kind, delta_days, note, actor_id)
                values (v_req.teacher_id, v_year, v_type.id, v_id, 'APPROVE_DEBIT', -v_req.working_days, v_note, p_actor_id);
            end if;
            for v_from in select generate_series(v_req.from_date, v_req.to_date, interval '1 day')::date loop
                perform app_private.recompute_staff_daily(v_req.teacher_id, v_from);
            end loop;
        else
            update public.leave_requests set status = 'REJECTED', approver_id = p_actor_id, decided_at = now(),
                decision_note = v_note, updated_at = now() where id = v_id returning * into v_req;
            if v_type.paid then
                update public.leave_balances
                set pending = greatest(0, pending - v_req.working_days), updated_at = now()
                where teacher_id = v_req.teacher_id and year = v_year and type_id = v_type.id;
                insert into public.leave_ledger (teacher_id, year, type_id, request_id, kind, delta_days, note, actor_id)
                values (v_req.teacher_id, v_year, v_type.id, v_id, 'RELEASE', v_req.working_days, v_note, p_actor_id);
            end if;
        end if;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where ref_type = 'leave_request' and ref_id = v_id::text;
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id)
        values (v_req.teacher_id, 'STAFF_LEAVE', 'Leave ' || lower(v_req.status),
                v_type.name || ' (' || v_req.from_date || ' to ' || v_req.to_date || ')' ||
                coalesce(' - ' || v_note, ''), 'leave_request', v_id::text);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after, reason)
        values (p_actor_id, 'ADMIN', 'DECIDE_LEAVE_' || v_action, 'leave_request', v_id::text,
                jsonb_build_object('status', v_req.status, 'working_days', v_req.working_days), v_note);
        return jsonb_build_object('ok', true, 'request', to_jsonb(v_req));

    elsif v_op = 'decide_regularization' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'request_id')::uuid;
        v_action := upper(btrim(coalesce(p_payload ->> 'decision', '')));
        if v_action not in ('APPROVE', 'REJECT') then raise exception 'invalid_decision' using errcode = 'P0001'; end if;
        v_note := nullif(btrim(coalesce(p_payload ->> 'note', '')), '');
        if v_note is not null and char_length(v_note) > 500 then raise exception 'note_too_long' using errcode = 'P0001'; end if;
        select * into v_reg from public.staff_regularization_requests where id = v_id for update;
        if v_reg.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_reg.status <> 'PENDING' then raise exception 'not_pending' using errcode = 'P0001'; end if;
        if v_reg.teacher_id = p_actor_id then raise exception 'cannot_approve_own' using errcode = 'P0001'; end if;
        update public.staff_regularization_requests
        set status = case when v_action = 'APPROVE' then 'APPROVED' else 'REJECTED' end,
            decided_by = p_actor_id, decided_at = now(), decision_note = v_note
        where id = v_id returning * into v_reg;
        if v_action = 'APPROVE' then perform app_private.recompute_staff_daily(v_reg.teacher_id, v_reg.date); end if;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where ref_type = 'regularization' and ref_id = v_id::text;
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id)
        values (v_reg.teacher_id, 'STAFF_REGULARIZATION', 'Regularisation ' || lower(v_reg.status),
                v_reg.date || coalesce(' - ' || v_note, ''), 'regularization', v_id::text);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after, reason)
        values (p_actor_id, 'ADMIN', 'DECIDE_REGULARIZATION_' || v_action, 'regularization_request', v_id::text,
                jsonb_build_object('status', v_reg.status, 'date', v_reg.date), v_note);
        return jsonb_build_object('ok', true, 'request', to_jsonb(v_reg));

    elsif v_op = 'staff_overview' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        return jsonb_build_object(
            'ok', true, 'today', v_today,
            'shifts', coalesce((select jsonb_agg(to_jsonb(s) order by s.created_at) from public.staff_shifts s), '[]'::jsonb),
            'leave_types', coalesce((select jsonb_agg(to_jsonb(lt) order by lt.display_order) from public.leave_types lt), '[]'::jsonb),
            'staff', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.name) from (
                    select u.id, u.name, u.email, u.role, u.employee_id, u.active, u.status,
                           d.status as today_status, d.first_in_at, d.last_out_at, d.worked_minutes, d.late_minutes
                    from public.users u
                    left join public.staff_daily_attendance d on d.teacher_id = u.id and d.date = v_today
                    where u.role in ('TEACHER', 'ADMIN')
                ) t
            ), '[]'::jsonb),
            'pending_leaves', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.created_at) from (
                    select r.* from public.leave_requests r where r.status = 'PENDING' order by r.created_at limit 100
                ) t
            ), '[]'::jsonb),
            'pending_regularizations', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.created_at) from (
                    select r.* from public.staff_regularization_requests r where r.status = 'PENDING' order by r.created_at limit 100
                ) t
            ), '[]'::jsonb)
        );
    end if;

    raise exception 'unknown_op' using errcode = 'P0001';
end;
$$;
revoke all on function public.api_staff(uuid, jsonb) from public, anon, authenticated;
grant execute on function public.api_staff(uuid, jsonb) to service_role;
