-- =========================================================================
-- ClassNest 0004 (Phases 3-5): notifications/devices, people & profile RPCs,
-- notes (broadcast, private, peer share) and self-study sessions.
-- All authoritative writes go through security-definer RPCs called only by
-- the `portal-api` Edge Function (service_role). Clients only get scoped
-- SELECTs where explicitly listed.
-- =========================================================================

-- -------------------------------------------------------------------------
-- Shared helpers
-- -------------------------------------------------------------------------
create or replace function app_private.local_today()
returns date
language sql
stable
security definer
set search_path = ''
as $$
    select (now() at time zone coalesce(
        (select c.timezone from public.institution_config c where c.id = 1),
        'Asia/Kolkata'
    ))::date
$$;

-- -------------------------------------------------------------------------
-- Notifications + devices (push tokens). In-app notifications work without
-- any push provider; devices keeps tokens ready for optional FCM/OneSignal.
-- -------------------------------------------------------------------------
create table if not exists public.notifications (
    id                  uuid primary key default gen_random_uuid(),
    user_id             uuid not null references public.users(id) on delete cascade,
    type                text not null,
    title               text not null,
    body                text not null default '',
    ref_type            text,
    ref_id              text,
    action_required     boolean not null default false,
    action_completed_at timestamptz,
    read_at             timestamptz,
    created_at          timestamptz not null default now()
);
create index if not exists notifications_user_created_idx
    on public.notifications (user_id, created_at desc);
create index if not exists notifications_unread_idx
    on public.notifications (user_id, created_at desc) where read_at is null;
create index if not exists notifications_action_idx
    on public.notifications (user_id, created_at desc)
    where action_required and action_completed_at is null;

alter table public.notifications enable row level security;
revoke all on table public.notifications from public, anon, authenticated;
grant select on table public.notifications to authenticated;
grant all on table public.notifications to service_role;
drop policy if exists "notifications_select_own" on public.notifications;
create policy "notifications_select_own" on public.notifications
for select to authenticated using (user_id = (select auth.uid()));

create table if not exists public.devices (
    id          text primary key,
    user_id     uuid not null references public.users(id) on delete cascade,
    fcm_token   text,
    platform    text not null default 'ANDROID' check (platform in ('ANDROID')),
    app_version text not null default '',
    updated_at  timestamptz not null default now()
);
create index if not exists devices_user_idx on public.devices (user_id);
alter table public.devices enable row level security;
revoke all on table public.devices from public, anon, authenticated;
grant all on table public.devices to service_role;

revoke all on function app_private.local_today() from public, anon, authenticated;

create or replace function app_private.notify(
    p_user_id   uuid,
    p_type      text,
    p_title     text,
    p_body      text,
    p_ref_type  text default null,
    p_ref_id    text default null,
    p_action    boolean default false
) returns void
language sql
security definer
set search_path = ''
as $$
    insert into public.notifications (user_id, type, title, body, ref_type, ref_id, action_required)
    values (p_user_id, p_type, p_title, coalesce(p_body, ''), p_ref_type, p_ref_id, coalesce(p_action, false));
$$;
revoke all on function app_private.notify(uuid, text, text, text, text, text, boolean) from public, anon, authenticated;

-- -------------------------------------------------------------------------
-- Notes: teacher broadcasts, student private notes, peer share requests
-- -------------------------------------------------------------------------
create table if not exists public.notes (
    id          uuid primary key default gen_random_uuid(),
    owner_id    uuid not null references public.users(id) on delete cascade,
    kind        text not null check (kind in ('TEACHER_BROADCAST', 'STUDENT_PRIVATE')),
    title       text not null,
    body        text not null,
    attachments jsonb not null default '[]'::jsonb check (jsonb_typeof(attachments) = 'array'),
    subject_id  uuid references public.subjects(id) on delete set null,
    offering_id uuid references public.offerings(id) on delete set null,
    section_id  uuid references public.sections(id) on delete set null,
    audience    text not null default 'PRIVATE'
                check (audience in ('SUBJECT', 'MENTOR_CLASS', 'PRIVATE')),
    published_at timestamptz not null default now(),
    revision    int not null default 1,
    status      text not null default 'ACTIVE' check (status in ('ACTIVE', 'RETRACTED')),
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now(),
    constraint notes_broadcast_has_target check (
        kind <> 'TEACHER_BROADCAST' or offering_id is not null or (section_id is not null and audience = 'MENTOR_CLASS')
    )
);
create index if not exists notes_owner_kind_idx on public.notes (owner_id, kind, updated_at desc);
create index if not exists notes_subject_idx on public.notes (subject_id, status);
create index if not exists notes_section_idx on public.notes (section_id, status);

create table if not exists public.note_revisions (
    id          bigint generated always as identity primary key,
    note_id     uuid not null references public.notes(id) on delete cascade,
    revision    int not null,
    title       text not null,
    body        text not null,
    attachments jsonb not null default '[]'::jsonb,
    edited_by   uuid references public.users(id) on delete set null,
    created_at  timestamptz not null default now()
);
create index if not exists note_revisions_note_idx on public.note_revisions (note_id, revision desc);

create table if not exists public.note_deliveries (
    note_id     uuid not null references public.notes(id) on delete cascade,
    student_id  uuid not null references public.users(id) on delete cascade,
    subject_id  uuid references public.subjects(id) on delete set null,
    offering_id uuid references public.offerings(id) on delete set null,
    status      text not null default 'AUTO_ACCEPTED' check (status in ('AUTO_ACCEPTED', 'REVOKED')),
    delivered_at timestamptz not null default now(),
    read_at     timestamptz,
    primary key (note_id, student_id)
);
create index if not exists note_deliveries_student_idx
    on public.note_deliveries (student_id, status, delivered_at desc);
create index if not exists note_deliveries_note_idx on public.note_deliveries (note_id, status);

create table if not exists public.note_share_requests (
    id                   uuid primary key default gen_random_uuid(),
    from_user_id         uuid not null references public.users(id) on delete cascade,
    to_user_id           uuid not null references public.users(id) on delete cascade,
    note_id              uuid references public.notes(id) on delete set null,
    title                text not null,
    message              text,
    status               text not null default 'PENDING'
                         check (status in ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED', 'EXPIRED')),
    snapshot_body        text not null,
    snapshot_attachments jsonb not null default '[]'::jsonb,
    created_at           timestamptz not null default now(),
    decided_at           timestamptz,
    expires_at           timestamptz not null default (now() + interval '14 days'),
    accepted_note_id     uuid references public.notes(id) on delete set null,
    constraint note_share_not_self check (from_user_id <> to_user_id)
);
create index if not exists note_share_to_idx
    on public.note_share_requests (to_user_id, status, created_at desc);
create index if not exists note_share_from_idx
    on public.note_share_requests (from_user_id, status, created_at desc);

-- Security-definer visibility helpers avoid recursive RLS subqueries.
create or replace function app_private.owns_note(p_note_id uuid) returns boolean
language sql stable security definer set search_path = ''
as $$ select exists (select 1 from public.notes n where n.id = p_note_id and n.owner_id = (select auth.uid())) $$;

create or replace function app_private.can_read_note(p_note_id uuid) returns boolean
language sql stable security definer set search_path = ''
as $$
    select exists (
        select 1 from public.notes n
        where n.id = p_note_id
          and (
              n.owner_id = (select auth.uid())
              or app_private.is_active_admin()
              or exists (
                  select 1 from public.note_deliveries d
                  where d.note_id = n.id
                    and d.student_id = (select auth.uid())
                    and d.status = 'AUTO_ACCEPTED'
              )
          )
    )
$$;
revoke all on function app_private.owns_note(uuid) from public, anon, authenticated;
revoke all on function app_private.can_read_note(uuid) from public, anon, authenticated;

alter table public.notes enable row level security;
revoke all on table public.notes from public, anon, authenticated;
grant select on table public.notes to authenticated;
grant all on table public.notes to service_role;
drop policy if exists "notes_select_scoped" on public.notes;
create policy "notes_select_scoped" on public.notes
for select to authenticated using (app_private.can_read_note(id));

alter table public.note_deliveries enable row level security;
revoke all on table public.note_deliveries from public, anon, authenticated;
grant select on table public.note_deliveries to authenticated;
grant all on table public.note_deliveries to service_role;
drop policy if exists "note_deliveries_select_scoped" on public.note_deliveries;
create policy "note_deliveries_select_scoped" on public.note_deliveries
for select to authenticated using (
    student_id = (select auth.uid())
    or app_private.is_active_admin()
    or app_private.owns_note(note_id)
);

-- Revisions and share requests are only served through portal-api.
alter table public.note_revisions enable row level security;
revoke all on table public.note_revisions from public, anon, authenticated;
grant all on table public.note_revisions to service_role;

alter table public.note_share_requests enable row level security;
revoke all on table public.note_share_requests from public, anon, authenticated;
grant all on table public.note_share_requests to service_role;

-- Private bucket uploads: owners upload only under their own folder. Reads are
-- short-lived signed URLs issued after an access check.
drop policy if exists "note_attachments_insert_own" on storage.objects;
create policy "note_attachments_insert_own" on storage.objects
for insert to authenticated with check (
    bucket_id = 'note-attachments'
    and (storage.foldername(name))[1] = (select auth.uid())::text
);
drop policy if exists "leave_docs_insert_own" on storage.objects;
create policy "leave_docs_insert_own" on storage.objects
for insert to authenticated with check (
    bucket_id = 'leave-docs'
    and (storage.foldername(name))[1] = (select auth.uid())::text
);

-- -------------------------------------------------------------------------
-- api_notes
-- -------------------------------------------------------------------------
create or replace function public.api_notes(p_actor_id uuid, p_payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_actor       public.users%rowtype;
    v_op          text := lower(coalesce(p_payload ->> 'op', ''));
    v_id          uuid;
    v_note        public.notes%rowtype;
    v_req         public.note_share_requests%rowtype;
    v_offering    public.offerings%rowtype;
    v_section     public.sections%rowtype;
    v_target      public.users%rowtype;
    v_title       text;
    v_body        text;
    v_attachments jsonb;
    v_audience    text;
    v_subject     uuid;
    v_message     text;
    v_action      text;
    v_new_note    uuid;
    v_count       int := 0;
    v_row         jsonb;
    v_files       jsonb;
begin
    select * into v_actor from public.users where id = p_actor_id;
    if v_actor.id is null or not v_actor.active or v_actor.status <> 'ACTIVE' then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;

    if v_op = 'create_broadcast' then
        if v_actor.role <> 'TEACHER' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_title := btrim(coalesce(p_payload ->> 'title', ''));
        v_body := btrim(coalesce(p_payload ->> 'body', ''));
        if char_length(v_title) < 2 or char_length(v_title) > 140 then raise exception 'invalid_title' using errcode = 'P0001'; end if;
        if char_length(v_body) < 1 or char_length(v_body) > 10000 then raise exception 'invalid_body' using errcode = 'P0001'; end if;
        v_attachments := coalesce(p_payload -> 'attachments', '[]'::jsonb);
        if jsonb_typeof(v_attachments) <> 'array' then raise exception 'invalid_attachments' using errcode = 'P0001'; end if;

        if nullif(btrim(coalesce(p_payload ->> 'offering_id', '')), '') is not null then
            v_id := (p_payload ->> 'offering_id')::uuid;
            select * into v_offering from public.offerings where id = v_id;
            if v_offering.id is null or v_offering.status <> 'ACTIVE' then raise exception 'not_found' using errcode = 'P0001'; end if;
            if v_offering.primary_teacher_id <> p_actor_id
               and not exists (select 1 from public.offering_teachers ot where ot.offering_id = v_offering.id and ot.teacher_id = p_actor_id) then
                raise exception 'forbidden' using errcode = 'P0001';
            end if;
            v_audience := 'SUBJECT';
            v_subject := v_offering.subject_id;
            v_id := null;
        elsif nullif(btrim(coalesce(p_payload ->> 'section_id', '')), '') is not null then
            v_id := (p_payload ->> 'section_id')::uuid;
            select * into v_section from public.sections where id = v_id;
            if v_section.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
            if v_section.class_teacher_id is distinct from p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
            v_audience := 'MENTOR_CLASS';
            v_subject := null;
        else
            raise exception 'target_required' using errcode = 'P0001';
        end if;

        insert into public.notes (owner_id, kind, title, body, attachments, subject_id, offering_id, section_id, audience)
        values (
            p_actor_id, 'TEACHER_BROADCAST', v_title, v_body, v_attachments, v_subject,
            case when v_audience = 'SUBJECT' then (p_payload ->> 'offering_id')::uuid else null end,
            case when v_audience = 'MENTOR_CLASS' then (p_payload ->> 'section_id')::uuid else null end,
            v_audience
        )
        returning * into v_note;

        if v_audience = 'SUBJECT' then
            insert into public.note_deliveries (note_id, student_id, subject_id, offering_id)
            select v_note.id, e.student_id, v_note.subject_id, v_note.offering_id
            from public.enrollments e
            join public.users u on u.id = e.student_id and u.role = 'STUDENT' and u.active and u.status = 'ACTIVE'
            where e.status = 'ACTIVE'
              and e.section_id = (select o.section_id from public.offerings o where o.id = v_note.offering_id)
              and e.academic_year_id = (select o.academic_year_id from public.offerings o where o.id = v_note.offering_id)
            on conflict do nothing;
        else
            insert into public.note_deliveries (note_id, student_id, subject_id, offering_id)
            select v_note.id, e.student_id, null, null
            from public.enrollments e
            join public.users u on u.id = e.student_id and u.role = 'STUDENT' and u.active and u.status = 'ACTIVE'
            where e.status = 'ACTIVE'
              and e.section_id = (select s.id from public.sections s where s.id = v_note.section_id)
              and e.academic_year_id = (select s.academic_year_id from public.sections s where s.id = v_note.section_id)
            on conflict do nothing;
        end if;
        get diagnostics v_count = row_count;

        insert into public.notifications (user_id, type, title, body, ref_type, ref_id, action_required)
        select d.student_id, 'NOTE_BROADCAST', v_note.title,
               'New note from ' || v_actor.name, 'note', v_note.id::text, false
        from public.note_deliveries d where d.note_id = v_note.id and d.status = 'AUTO_ACCEPTED';

        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, v_actor.role, 'PUBLISH_BROADCAST', 'note', v_note.id::text,
                jsonb_build_object('title', v_note.title, 'audience', v_note.audience, 'delivered', v_count));

        return jsonb_build_object('ok', true, 'note', to_jsonb(v_note), 'delivered_count', v_count);

    elsif v_op = 'update_broadcast' then
        v_id := (p_payload ->> 'note_id')::uuid;
        select * into v_note from public.notes where id = v_id for update;
        if v_note.id is null or v_note.kind <> 'TEACHER_BROADCAST' then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_note.owner_id <> p_actor_id and not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_note.status <> 'ACTIVE' then raise exception 'note_retracted' using errcode = 'P0001'; end if;
        v_title := coalesce(nullif(btrim(coalesce(p_payload ->> 'title', '')), ''), v_note.title);
        v_body := coalesce(nullif(btrim(coalesce(p_payload ->> 'body', '')), ''), v_note.body);
        v_attachments := coalesce(p_payload -> 'attachments', v_note.attachments);
        if char_length(v_title) > 140 or char_length(v_body) > 10000 then raise exception 'invalid_body' using errcode = 'P0001'; end if;
        if jsonb_typeof(v_attachments) <> 'array' then raise exception 'invalid_attachments' using errcode = 'P0001'; end if;
        insert into public.note_revisions (note_id, revision, title, body, attachments, edited_by)
        values (v_note.id, v_note.revision, v_note.title, v_note.body, v_note.attachments, p_actor_id);
        update public.notes
        set title = v_title, body = v_body, attachments = v_attachments,
            revision = v_note.revision + 1, updated_at = now()
        where id = v_note.id returning * into v_note;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, v_actor.role, 'EDIT_BROADCAST', 'note', v_note.id::text,
                jsonb_build_object('revision', v_note.revision));
        return jsonb_build_object('ok', true, 'note', to_jsonb(v_note));

    elsif v_op = 'retract_broadcast' then
        v_id := (p_payload ->> 'note_id')::uuid;
        select * into v_note from public.notes where id = v_id for update;
        if v_note.id is null or v_note.kind <> 'TEACHER_BROADCAST' then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_note.owner_id <> p_actor_id and not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        update public.notes set status = 'RETRACTED', updated_at = now() where id = v_id;
        update public.note_deliveries set status = 'REVOKED' where note_id = v_id;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where ref_type = 'note' and ref_id = v_id::text;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id)
        values (p_actor_id, v_actor.role, 'RETRACT_BROADCAST', 'note', v_id::text);
        return jsonb_build_object('ok', true);

    elsif v_op = 'create_private' then
        if v_actor.role <> 'STUDENT' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_title := btrim(coalesce(p_payload ->> 'title', ''));
        v_body := btrim(coalesce(p_payload ->> 'body', ''));
        if char_length(v_title) < 1 or char_length(v_title) > 140 then raise exception 'invalid_title' using errcode = 'P0001'; end if;
        if char_length(v_body) < 1 or char_length(v_body) > 10000 then raise exception 'invalid_body' using errcode = 'P0001'; end if;
        v_attachments := coalesce(p_payload -> 'attachments', '[]'::jsonb);
        if jsonb_typeof(v_attachments) <> 'array' then raise exception 'invalid_attachments' using errcode = 'P0001'; end if;
        v_id := coalesce(
            case when nullif(btrim(coalesce(p_payload ->> 'id', '')), '') is not null then (p_payload ->> 'id')::uuid end,
            gen_random_uuid()
        );
        insert into public.notes (id, owner_id, kind, title, body, attachments, audience)
        values (v_id, p_actor_id, 'STUDENT_PRIVATE', v_title, v_body, v_attachments, 'PRIVATE')
        returning * into v_note;
        return jsonb_build_object('ok', true, 'note', to_jsonb(v_note));

    elsif v_op = 'update_private' then
        v_id := (p_payload ->> 'note_id')::uuid;
        select * into v_note from public.notes where id = v_id for update;
        if v_note.id is null or v_note.kind <> 'STUDENT_PRIVATE' then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_note.owner_id <> p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_note.status <> 'ACTIVE' then raise exception 'not_found' using errcode = 'P0001'; end if;
        v_title := coalesce(nullif(btrim(coalesce(p_payload ->> 'title', '')), ''), v_note.title);
        v_body := coalesce(nullif(btrim(coalesce(p_payload ->> 'body', '')), ''), v_note.body);
        v_attachments := coalesce(p_payload -> 'attachments', v_note.attachments);
        if char_length(v_title) > 140 or char_length(v_body) > 10000 then raise exception 'invalid_body' using errcode = 'P0001'; end if;
        if jsonb_typeof(v_attachments) <> 'array' then raise exception 'invalid_attachments' using errcode = 'P0001'; end if;
        update public.notes
        set title = v_title, body = v_body, attachments = v_attachments,
            revision = v_note.revision + 1, updated_at = now()
        where id = v_id returning * into v_note;
        return jsonb_build_object('ok', true, 'note', to_jsonb(v_note));

    elsif v_op = 'delete_private' then
        v_id := (p_payload ->> 'note_id')::uuid;
        select * into v_note from public.notes where id = v_id;
        if v_note.id is null or v_note.kind <> 'STUDENT_PRIVATE' then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_note.owner_id <> p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
        delete from public.notes where id = v_id;
        return jsonb_build_object('ok', true);

    elsif v_op = 'request_share' then
        if v_actor.role <> 'STUDENT' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'note_id')::uuid;
        select * into v_note from public.notes where id = v_id;
        if v_note.id is null or v_note.owner_id <> p_actor_id or v_note.kind <> 'STUDENT_PRIVATE' or v_note.status <> 'ACTIVE' then
            raise exception 'not_found' using errcode = 'P0001';
        end if;
        select * into v_target from public.users where id = (p_payload ->> 'to_user_id')::uuid;
        if v_target.id is null or v_target.role <> 'STUDENT' or not v_target.active or v_target.status <> 'ACTIVE' then
            raise exception 'recipient_not_found' using errcode = 'P0001';
        end if;
        if v_target.id = p_actor_id then raise exception 'cannot_share_self' using errcode = 'P0001'; end if;
        v_message := nullif(btrim(coalesce(p_payload ->> 'message', '')), '');
        if v_message is not null and char_length(v_message) > 300 then raise exception 'message_too_long' using errcode = 'P0001'; end if;

        select * into v_req from public.note_share_requests
        where from_user_id = p_actor_id and to_user_id = v_target.id and note_id = v_note.id and status = 'PENDING' limit 1;
        if v_req.id is not null then
            return jsonb_build_object('ok', true, 'request_id', v_req.id, 'already_pending', true);
        end if;
        if (select count(*) from public.note_share_requests where from_user_id = p_actor_id and status = 'PENDING') >= 20 then
            raise exception 'rate_limited' using errcode = 'P0001';
        end if;

        insert into public.note_share_requests (from_user_id, to_user_id, note_id, title, message, snapshot_body, snapshot_attachments)
        values (p_actor_id, v_target.id, v_note.id, v_note.title, v_message, v_note.body, v_note.attachments)
        returning * into v_req;

        perform app_private.notify(v_target.id, 'NOTE_SHARE_REQUEST', 'Note shared with you',
            v_actor.name || ' wants to share "' || v_req.title || '"', 'note_share', v_req.id::text, true);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, v_actor.role, 'REQUEST_NOTE_SHARE', 'note_share_request', v_req.id::text,
                jsonb_build_object('to_user_id', v_target.id, 'note_id', v_note.id));
        return jsonb_build_object('ok', true, 'request_id', v_req.id, 'already_pending', false);

    elsif v_op = 'list_share_requests' then
        update public.note_share_requests set status = 'EXPIRED', decided_at = now()
        where status = 'PENDING' and expires_at < now()
          and (from_user_id = p_actor_id or to_user_id = p_actor_id);

        return jsonb_build_object(
            'incoming', coalesce((
                select jsonb_agg(to_jsonb(t)) from (
                    select r.id, r.from_user_id, r.to_user_id, r.note_id, r.title, r.message, r.status,
                           r.created_at, r.decided_at, r.expires_at, r.accepted_note_id,
                           fu.name as from_name, tu.name as to_name,
                           case when r.status in ('ACCEPTED') then r.snapshot_body else null end as preview_body,
                           case when r.status in ('ACCEPTED') then r.snapshot_attachments else '[]'::jsonb end as preview_attachments
                    from public.note_share_requests r
                    join public.users fu on fu.id = r.from_user_id
                    join public.users tu on tu.id = r.to_user_id
                    where r.to_user_id = p_actor_id
                    order by r.created_at desc limit 100
                ) t
            ), '[]'::jsonb),
            'outgoing', coalesce((
                select jsonb_agg(to_jsonb(t)) from (
                    select r.id, r.from_user_id, r.to_user_id, r.note_id, r.title, r.message, r.status,
                           r.created_at, r.decided_at, r.expires_at, r.accepted_note_id,
                           fu.name as from_name, tu.name as to_name,
                           r.snapshot_body as preview_body, r.snapshot_attachments as preview_attachments
                    from public.note_share_requests r
                    join public.users fu on fu.id = r.from_user_id
                    join public.users tu on tu.id = r.to_user_id
                    where r.from_user_id = p_actor_id
                    order by r.created_at desc limit 100
                ) t
            ), '[]'::jsonb)
        );

    elsif v_op = 'respond_share' then
        v_id := (p_payload ->> 'request_id')::uuid;
        v_action := upper(btrim(coalesce(p_payload ->> 'action', '')));
        select * into v_req from public.note_share_requests where id = v_id for update;
        if v_req.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_req.to_user_id <> p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_req.status <> 'PENDING' then raise exception 'not_pending' using errcode = 'P0001'; end if;
        if v_req.expires_at < now() then
            update public.note_share_requests set status = 'EXPIRED', decided_at = now() where id = v_id;
            raise exception 'share_expired' using errcode = 'P0001';
        end if;
        if v_action = 'ACCEPT' then
            insert into public.notes (owner_id, kind, title, body, attachments, audience)
            values (p_actor_id, 'STUDENT_PRIVATE', v_req.title, v_req.snapshot_body, v_req.snapshot_attachments, 'PRIVATE')
            returning id into v_new_note;
            update public.note_share_requests
            set status = 'ACCEPTED', decided_at = now(), accepted_note_id = v_new_note
            where id = v_id;
            perform app_private.notify(v_req.from_user_id, 'NOTE_SHARE_ACCEPTED', 'Note shared accepted',
                v_actor.name || ' accepted "' || v_req.title || '"', 'note', v_new_note::text, false);
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
            values (p_actor_id, v_actor.role, 'ACCEPT_NOTE_SHARE', 'note_share_request', v_id::text,
                    jsonb_build_object('note_id', v_new_note));
        elsif v_action = 'DECLINE' then
            update public.note_share_requests set status = 'DECLINED', decided_at = now() where id = v_id;
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id)
            values (p_actor_id, v_actor.role, 'DECLINE_NOTE_SHARE', 'note_share_request', v_id::text);
        else
            raise exception 'invalid_action' using errcode = 'P0001';
        end if;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where user_id = p_actor_id and ref_type = 'note_share' and ref_id = v_id::text;
        return jsonb_build_object('ok', true, 'status', case when v_action = 'ACCEPT' then 'ACCEPTED' else 'DECLINED' end,
                                  'note_id', v_new_note);

    elsif v_op = 'cancel_share' then
        v_id := (p_payload ->> 'request_id')::uuid;
        select * into v_req from public.note_share_requests where id = v_id for update;
        if v_req.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_req.from_user_id <> p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_req.status <> 'PENDING' then raise exception 'not_pending' using errcode = 'P0001'; end if;
        update public.note_share_requests set status = 'CANCELLED', decided_at = now() where id = v_id;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where user_id = v_req.to_user_id and ref_type = 'note_share' and ref_id = v_id::text;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id)
        values (p_actor_id, v_actor.role, 'CANCEL_NOTE_SHARE', 'note_share_request', v_id::text);
        return jsonb_build_object('ok', true);

    elsif v_op = 'mark_delivery_read' then
        v_id := (p_payload ->> 'note_id')::uuid;
        update public.note_deliveries set read_at = coalesce(read_at, now())
        where note_id = v_id and student_id = p_actor_id;
        update public.notifications set read_at = coalesce(read_at, now())
        where user_id = p_actor_id and ref_type = 'note' and ref_id = v_id::text and read_at is null;
        return jsonb_build_object('ok', true);

    elsif v_op = 'note_attachment_paths' then
        v_id := (p_payload ->> 'note_id')::uuid;
        if not (v_actor.role = 'ADMIN') and not app_private.can_read_note(v_id) then
            -- service-role calls have no auth.uid; check the actor explicitly
            if not exists (
                select 1 from public.notes n
                where n.id = v_id
                  and (n.owner_id = p_actor_id
                       or exists (select 1 from public.note_deliveries d
                                  where d.note_id = n.id and d.student_id = p_actor_id and d.status = 'AUTO_ACCEPTED'))
            ) then
                raise exception 'forbidden' using errcode = 'P0001';
            end if;
        end if;
        select attachments into v_files from public.notes where id = v_id;
        return jsonb_build_object('ok', true, 'attachments', coalesce(v_files, '[]'::jsonb));

    elsif v_op = 'sync_device' then
        v_id := nullif(btrim(coalesce(p_payload ->> 'device_id', '')), '')::text;
        if v_id is null or char_length(v_id) > 80 then raise exception 'invalid_device' using errcode = 'P0001'; end if;
        insert into public.devices (id, user_id, fcm_token, platform, app_version, updated_at)
        values (v_id, p_actor_id, nullif(btrim(coalesce(p_payload ->> 'fcm_token', '')), ''),
                'ANDROID', coalesce(nullif(btrim(coalesce(p_payload ->> 'app_version', '')), ''), ''), now())
        on conflict (id) do update
        set user_id = excluded.user_id, fcm_token = coalesce(excluded.fcm_token, public.devices.fcm_token),
            app_version = excluded.app_version, updated_at = now();
        return jsonb_build_object('ok', true);

    elsif v_op = 'remove_device' then
        delete from public.devices where id = coalesce(p_payload ->> 'device_id', '') and user_id = p_actor_id;
        return jsonb_build_object('ok', true);
    end if;

    raise exception 'unknown_op' using errcode = 'P0001';
end;
$$;
revoke all on function public.api_notes(uuid, jsonb) from public, anon, authenticated;
grant execute on function public.api_notes(uuid, jsonb) to service_role;

-- -------------------------------------------------------------------------
-- Self-study sessions (student-private; teachers and admins cannot read)
-- -------------------------------------------------------------------------
create table if not exists public.study_sessions (
    id           uuid primary key default gen_random_uuid(),
    student_id   uuid not null references public.users(id) on delete cascade,
    subject_id   uuid references public.subjects(id) on delete set null,
    start_at     timestamptz not null,
    end_at       timestamptz not null,
    duration_sec int not null check (duration_sec between 1 and 86400),
    source       text not null check (source in ('TIMER', 'MANUAL')),
    note         text,
    device_id    text,
    request_key  text,
    created_at   timestamptz not null default now(),
    updated_at   timestamptz not null default now(),
    constraint study_sessions_end_after_start check (end_at > start_at)
);
create unique index if not exists study_sessions_request_idx
    on public.study_sessions (student_id, request_key) where request_key is not null;
create index if not exists study_sessions_student_idx
    on public.study_sessions (student_id, start_at desc);

create table if not exists public.active_study_sessions (
    student_id   uuid primary key references public.users(id) on delete cascade,
    started_at   timestamptz not null default now(),
    subject_id   uuid references public.subjects(id) on delete set null,
    goal_minutes int check (goal_minutes between 1 and 1440),
    focus_mode   boolean not null default false,
    device_id    text,
    updated_at   timestamptz not null default now()
);
create index if not exists active_study_started_idx on public.active_study_sessions (started_at);

alter table public.study_sessions enable row level security;
revoke all on table public.study_sessions from public, anon, authenticated;
grant select on table public.study_sessions to authenticated;
grant all on table public.study_sessions to service_role;
drop policy if exists "study_sessions_select_own" on public.study_sessions;
create policy "study_sessions_select_own" on public.study_sessions
for select to authenticated using (student_id = (select auth.uid()));

alter table public.active_study_sessions enable row level security;
revoke all on table public.active_study_sessions from public, anon, authenticated;
grant all on table public.active_study_sessions to service_role;

create or replace function public.api_study(p_actor_id uuid, p_payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_actor    public.users%rowtype;
    v_op       text := lower(coalesce(p_payload ->> 'op', ''));
    v_active   public.active_study_sessions%rowtype;
    v_session  public.study_sessions%rowtype;
    v_start    timestamptz;
    v_end      timestamptz;
    v_secs     int;
    v_key      text := nullif(btrim(coalesce(p_payload ->> 'request_key', '')), '');
    v_overlap  boolean := false;
    v_note     text := nullif(btrim(coalesce(p_payload ->> 'note', '')), '');
begin
    select * into v_actor from public.users where id = p_actor_id;
    if v_actor.id is null or not v_actor.active or v_actor.status <> 'ACTIVE' or v_actor.role <> 'STUDENT' then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;

    if v_op = 'get_active' then
        select * into v_active from public.active_study_sessions where student_id = p_actor_id;
        return jsonb_build_object('ok', true, 'active', case when v_active.student_id is null then null else to_jsonb(v_active) end);

    elsif v_op = 'start_session' then
        select * into v_active from public.active_study_sessions where student_id = p_actor_id;
        if v_active.student_id is not null then
            update public.active_study_sessions
            set focus_mode = coalesce((p_payload ->> 'focus_mode')::boolean, focus_mode),
                goal_minutes = coalesce((p_payload ->> 'goal_minutes')::int, goal_minutes),
                updated_at = now()
            where student_id = p_actor_id returning * into v_active;
            return jsonb_build_object('ok', true, 'active', to_jsonb(v_active), 'already_active', true);
        end if;
        insert into public.active_study_sessions (student_id, subject_id, goal_minutes, focus_mode, device_id)
        values (
            p_actor_id,
            nullif(btrim(coalesce(p_payload ->> 'subject_id', '')), '')::uuid,
            (p_payload ->> 'goal_minutes')::int,
            coalesce((p_payload ->> 'focus_mode')::boolean, false),
            nullif(btrim(coalesce(p_payload ->> 'device_id', '')), '')
        ) returning * into v_active;
        return jsonb_build_object('ok', true, 'active', to_jsonb(v_active), 'already_active', false);

    elsif v_op = 'update_active' then
        update public.active_study_sessions
        set focus_mode = coalesce((p_payload ->> 'focus_mode')::boolean, focus_mode),
            goal_minutes = case when p_payload ? 'goal_minutes' then (p_payload ->> 'goal_minutes')::int else goal_minutes end,
            updated_at = now()
        where student_id = p_actor_id returning * into v_active;
        if v_active.student_id is null then raise exception 'no_active_session' using errcode = 'P0001'; end if;
        return jsonb_build_object('ok', true, 'active', to_jsonb(v_active));

    elsif v_op = 'end_session' then
        select * into v_active from public.active_study_sessions where student_id = p_actor_id for update;
        if v_active.student_id is null then raise exception 'no_active_session' using errcode = 'P0001'; end if;
        v_end := clock_timestamp();
        v_secs := greatest(1, least(86400, extract(epoch from (v_end - v_active.started_at))::int));
        insert into public.study_sessions (student_id, subject_id, start_at, end_at, duration_sec, source, device_id)
        values (p_actor_id, v_active.subject_id, v_active.started_at, v_end, v_secs, 'TIMER', v_active.device_id)
        returning * into v_session;
        delete from public.active_study_sessions where student_id = p_actor_id;
        return jsonb_build_object('ok', true, 'session', to_jsonb(v_session));

    elsif v_op = 'log_manual' then
        if v_key is null then raise exception 'request_key_required' using errcode = 'P0001'; end if;
        select * into v_session from public.study_sessions where student_id = p_actor_id and request_key = v_key;
        if v_session.id is not null then
            return jsonb_build_object('ok', true, 'session', to_jsonb(v_session), 'already_saved', true, 'overlap', false);
        end if;
        begin
            v_start := (p_payload ->> 'start_at')::timestamptz;
            v_end := (p_payload ->> 'end_at')::timestamptz;
        exception when others then
            raise exception 'invalid_time' using errcode = 'P0001';
        end;
        if v_start is null or v_end is null or v_end <= v_start then raise exception 'invalid_range' using errcode = 'P0001'; end if;
        if v_end > now() + interval '2 minutes' then raise exception 'future_session' using errcode = 'P0001'; end if;
        v_secs := extract(epoch from (v_end - v_start))::int;
        if v_secs < 60 or v_secs > 86400 then raise exception 'invalid_duration' using errcode = 'P0001'; end if;
        select exists (
            select 1 from public.study_sessions s
            where s.student_id = p_actor_id and s.start_at < v_end and s.end_at > v_start
        ) into v_overlap;
        insert into public.study_sessions (student_id, subject_id, start_at, end_at, duration_sec, source, note, request_key)
        values (
            p_actor_id,
            nullif(btrim(coalesce(p_payload ->> 'subject_id', '')), '')::uuid,
            v_start, v_end, v_secs, 'MANUAL', v_note, v_key
        ) returning * into v_session;
        return jsonb_build_object('ok', true, 'session', to_jsonb(v_session), 'already_saved', false, 'overlap', v_overlap);

    elsif v_op = 'delete_session' then
        delete from public.study_sessions
        where id = (p_payload ->> 'session_id')::uuid and student_id = p_actor_id;
        if not found then raise exception 'not_found' using errcode = 'P0001'; end if;
        return jsonb_build_object('ok', true);
    end if;

    raise exception 'unknown_op' using errcode = 'P0001';
end;
$$;
revoke all on function public.api_study(uuid, jsonb) from public, anon, authenticated;
grant execute on function public.api_study(uuid, jsonb) to service_role;

-- -------------------------------------------------------------------------
-- api_people: profile self-service, enquiry updates, admin provisioning
-- -------------------------------------------------------------------------
create or replace function public.api_people(p_actor_id uuid, p_payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_actor   public.users%rowtype;
    v_op      text := lower(coalesce(p_payload ->> 'op', ''));
    v_target  public.users%rowtype;
    v_enq     public.admission_enquiries%rowtype;
    v_id      uuid;
    v_phone   text;
    v_dob     date;
    v_row     jsonb;
    v_action  text;
    v_note    text;
begin
    select * into v_actor from public.users where id = p_actor_id;
    if v_actor.id is null or not v_actor.active or v_actor.status <> 'ACTIVE' then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;

    if v_op = 'update_my_profile' then
        if v_actor.role <> 'STUDENT' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_phone := nullif(btrim(coalesce(p_payload ->> 'phone', '')), '');
        if v_phone is not null and (char_length(v_phone) < 6 or char_length(v_phone) > 32) then
            raise exception 'invalid_phone' using errcode = 'P0001';
        end if;
        begin
            v_dob := nullif(btrim(coalesce(p_payload ->> 'date_of_birth', '')), '')::date;
        exception when others then
            raise exception 'invalid_date' using errcode = 'P0001';
        end;
        if v_dob is not null and v_dob > current_date - interval '10 years' then
            raise exception 'invalid_date' using errcode = 'P0001';
        end if;
        insert into public.student_profiles (user_id, date_of_birth, phone, guardian_name, guardian_phone, address, admission_year, updated_at)
        values (
            p_actor_id, v_dob, v_phone,
            nullif(btrim(coalesce(p_payload ->> 'guardian_name', '')), ''),
            nullif(btrim(coalesce(p_payload ->> 'guardian_phone', '')), ''),
            nullif(btrim(coalesce(p_payload ->> 'address', '')), ''),
            (p_payload ->> 'admission_year')::int,
            now()
        )
        on conflict (user_id) do update
        set date_of_birth = excluded.date_of_birth,
            phone = excluded.phone,
            guardian_name = excluded.guardian_name,
            guardian_phone = excluded.guardian_phone,
            address = excluded.address,
            admission_year = excluded.admission_year,
            updated_at = now();
        select to_jsonb(sp) into v_row from public.student_profiles sp where sp.user_id = p_actor_id;
        return jsonb_build_object('ok', true, 'profile', v_row);

    elsif v_op = 'update_enquiry' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        select * into v_enq from public.admission_enquiries where id = (p_payload ->> 'enquiry_id')::uuid for update;
        if v_enq.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        v_action := upper(btrim(coalesce(p_payload ->> 'status', v_enq.status)));
        if v_action not in ('OPEN', 'CONTACTED', 'FOLLOW_UP', 'ADMITTED', 'REJECTED', 'CLOSED') then
            raise exception 'invalid_status' using errcode = 'P0001';
        end if;
        v_note := nullif(btrim(coalesce(p_payload ->> 'note', '')), '');
        if v_note is not null and char_length(v_note) > 1000 then raise exception 'note_too_long' using errcode = 'P0001'; end if;
        update public.admission_enquiries
        set status = v_action,
            follow_up_at = case when p_payload ? 'follow_up_at' then (p_payload ->> 'follow_up_at')::timestamptz else follow_up_at end,
            notes = case when v_note is null then notes
                         else notes || jsonb_build_array(jsonb_build_object('at', now(), 'by', v_actor.name, 'text', v_note)) end,
            updated_at = now()
        where id = v_enq.id returning * into v_enq;
        if v_action in ('ADMITTED', 'REJECTED', 'CLOSED') and v_enq.registration_user_id is not null then
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
            values (p_actor_id, 'ADMIN', 'UPDATE_ENQUIRY', 'admission_enquiry', v_enq.id::text,
                    jsonb_build_object('status', v_enq.status, 'note', v_note));
        else
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
            values (p_actor_id, 'ADMIN', 'UPDATE_ENQUIRY', 'admission_enquiry', v_enq.id::text,
                    jsonb_build_object('status', v_enq.status, 'note', v_note));
        end if;
        return jsonb_build_object('ok', true, 'enquiry', to_jsonb(v_enq));

    elsif v_op = 'create_teacher' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'user_id')::uuid;
        if exists (select 1 from public.users where id = v_id) then raise exception 'account_exists' using errcode = 'P0001'; end if;
        v_phone := nullif(btrim(coalesce(p_payload ->> 'name', '')), '');
        if v_phone is null or char_length(v_phone) < 2 or char_length(v_phone) > 120 then raise exception 'invalid_name' using errcode = 'P0001'; end if;
        insert into public.users (id, role, active, status, name, email, employee_id)
        values (
            v_id, 'TEACHER', true, 'ACTIVE', v_phone,
            lower(btrim(coalesce(p_payload ->> 'email', ''))),
            nullif(btrim(coalesce(p_payload ->> 'employee_id', '')), '')
        );
        insert into public.teacher_profiles (user_id, employee_id, designation, branch_id, join_date, status, updated_at)
        values (
            v_id,
            nullif(btrim(coalesce(p_payload ->> 'employee_id', '')), ''),
            nullif(btrim(coalesce(p_payload ->> 'designation', '')), ''),
            nullif(btrim(coalesce(p_payload ->> 'branch_id', '')), '')::uuid,
            nullif(btrim(coalesce(p_payload ->> 'join_date', '')), '')::date,
            'ACTIVE', now()
        );
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'CREATE_TEACHER', 'user', v_id::text,
                jsonb_build_object('name', v_phone, 'email', lower(btrim(coalesce(p_payload ->> 'email', '')))));
        select to_jsonb(u) into v_row from public.users u where u.id = v_id;
        return jsonb_build_object('ok', true, 'user', v_row);

    elsif v_op = 'set_user_status' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_action := upper(btrim(coalesce(p_payload ->> 'action', '')));
        select * into v_target from public.users where id = (p_payload ->> 'user_id')::uuid for update;
        if v_target.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_target.id = p_actor_id then raise exception 'cannot_modify_self' using errcode = 'P0001'; end if;
        if v_action = 'DISABLE' then
            update public.users set active = false, status = 'DISABLED', updated_at = now() where id = v_target.id;
        elsif v_action = 'ENABLE' then
            if v_target.status <> 'DISABLED' then raise exception 'not_disabled' using errcode = 'P0001'; end if;
            update public.users set active = true, status = 'ACTIVE', updated_at = now() where id = v_target.id;
        elsif v_action = 'REJECT' then
            if v_target.role <> 'STUDENT' then raise exception 'not_a_student' using errcode = 'P0001'; end if;
            update public.users set active = false, status = 'REJECTED', updated_at = now() where id = v_target.id;
            update public.registration_requests
            set status = 'REJECTED', reviewed_by = p_actor_id, reviewed_at = now(),
                decision_note = coalesce(nullif(btrim(coalesce(p_payload ->> 'reason', '')), ''), 'Rejected by administrator'),
                updated_at = now()
            where user_id = v_target.id and status = 'PENDING';
        else
            raise exception 'invalid_action' using errcode = 'P0001';
        end if;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, before, after, reason)
        values (p_actor_id, 'ADMIN', 'SET_USER_' || v_action, 'user', v_target.id::text,
                jsonb_build_object('status', v_target.status, 'active', v_target.active),
                jsonb_build_object('status', (select status from public.users where id = v_target.id)),
                nullif(btrim(coalesce(p_payload ->> 'reason', '')), ''));
        select to_jsonb(u) into v_row from public.users u where u.id = v_target.id;
        return jsonb_build_object('ok', true, 'user', v_row);
    end if;

    raise exception 'unknown_op' using errcode = 'P0001';
end;
$$;
revoke all on function public.api_people(uuid, jsonb) from public, anon, authenticated;
grant execute on function public.api_people(uuid, jsonb) to service_role;
