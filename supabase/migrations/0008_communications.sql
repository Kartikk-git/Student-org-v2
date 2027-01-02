-- =========================================================================
-- ClassNest 0008 (Phase 10): announcements (broadcast + one-to-one),
-- polls with action-required notifications, audience fan-out and
-- notification read-state RPCs. No push provider is required: every
-- event is an in-app notification row; devices are ready for optional push.
-- =========================================================================

create table if not exists public.announcements (
    id               uuid primary key default gen_random_uuid(),
    title            text not null,
    body             text not null,
    attachments      jsonb not null default '[]'::jsonb check (jsonb_typeof(attachments) = 'array'),
    audience         jsonb not null default '{}'::jsonb,
    audience_summary text not null default '',
    created_by       uuid references public.users(id) on delete set null,
    created_by_name  text not null default '',
    created_by_role  text not null default 'ADMIN',
    published_at     timestamptz not null default now(),
    pinned           boolean not null default false,
    expires_at       timestamptz,
    status           text not null default 'PUBLISHED' check (status in ('PUBLISHED', 'RETRACTED')),
    recipient_count  int not null default 0,
    read_count       int not null default 0,
    created_at       timestamptz not null default now(),
    updated_at       timestamptz not null default now()
);
create index if not exists announcements_status_idx on public.announcements (status, pinned desc, published_at desc);
create index if not exists announcements_creator_idx on public.announcements (created_by, created_at desc);

create table if not exists public.announcement_receipts (
    announcement_id uuid not null references public.announcements(id) on delete cascade,
    user_id         uuid not null references public.users(id) on delete cascade,
    delivered_at    timestamptz not null default now(),
    read_at         timestamptz,
    primary key (announcement_id, user_id)
);
create index if not exists announcement_receipts_user_idx on public.announcement_receipts (user_id, read_at);

create table if not exists public.polls (
    id            uuid primary key default gen_random_uuid(),
    question      text not null,
    description   text,
    options       jsonb not null check (jsonb_typeof(options) = 'array' and jsonb_array_length(options) between 2 and 10),
    allow_multiple boolean not null default false,
    audience      jsonb not null default '{}'::jsonb,
    audience_summary text not null default '',
    anonymous     boolean not null default true,
    opens_at      timestamptz not null default now(),
    closes_at     timestamptz not null,
    status        text not null default 'OPEN' check (status in ('DRAFT', 'OPEN', 'CLOSED')),
    option_counts jsonb not null default '{}'::jsonb,
    total_responses int not null default 0,
    created_by    uuid references public.users(id) on delete set null,
    created_by_name text not null default '',
    created_at    timestamptz not null default now(),
    updated_at    timestamptz not null default now(),
    constraint polls_window check (closes_at > opens_at)
);
create index if not exists polls_status_idx on public.polls (status, closes_at);
create index if not exists polls_creator_idx on public.polls (created_by, created_at desc);

create table if not exists public.poll_responses (
    poll_id             uuid not null references public.polls(id) on delete cascade,
    user_id             uuid not null references public.users(id) on delete cascade,
    selected_option_ids jsonb not null check (jsonb_typeof(selected_option_ids) = 'array'),
    submitted_at        timestamptz not null default now(),
    updated_at          timestamptz not null default now(),
    primary key (poll_id, user_id)
);
create index if not exists poll_responses_poll_idx on public.poll_responses (poll_id);
revoke all on table public.poll_responses from public, anon, authenticated;
grant all on table public.poll_responses to service_role;
alter table public.poll_responses enable row level security;

-- -------------------------------------------------------------------------
-- RLS
-- -------------------------------------------------------------------------
create or replace function app_private.can_read_announcement(p_id uuid) returns boolean
language sql stable security definer set search_path = ''
as $$
    select exists (
        select 1 from public.announcements a
        where a.id = p_id
          and (
              a.created_by = (select auth.uid())
              or app_private.is_active_admin()
              or exists (select 1 from public.announcement_receipts r
                         where r.announcement_id = a.id and r.user_id = (select auth.uid()))
          )
    )
$$;
revoke all on function app_private.can_read_announcement(uuid) from public, anon, authenticated;

alter table public.announcements enable row level security;
revoke all on table public.announcements from public, anon, authenticated;
grant select on table public.announcements to authenticated;
grant all on table public.announcements to service_role;
drop policy if exists "announcements_select_scoped" on public.announcements;
create policy "announcements_select_scoped" on public.announcements
for select to authenticated using (app_private.can_read_announcement(id));

alter table public.announcement_receipts enable row level security;
revoke all on table public.announcement_receipts from public, anon, authenticated;
grant select on table public.announcement_receipts to authenticated;
grant all on table public.announcement_receipts to service_role;
drop policy if exists "announcement_receipts_select_scoped" on public.announcement_receipts;
create policy "announcement_receipts_select_scoped" on public.announcement_receipts
for select to authenticated using (
    user_id = (select auth.uid())
    or app_private.is_active_admin()
    or exists (select 1 from public.announcements a where a.id = announcement_id and a.created_by = (select auth.uid()))
);

-- Polls are only served through api_communications so targeting is enforced.
alter table public.polls enable row level security;
revoke all on table public.polls from public, anon, authenticated;
grant all on table public.polls to service_role;

-- -------------------------------------------------------------------------
-- Audience fan-out helper
-- -------------------------------------------------------------------------
create or replace function app_private.audience_recipients(p_audience jsonb)
returns setof uuid
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    v_type text := upper(coalesce(p_audience ->> 'type', ''));
    v_year uuid := nullif(btrim(coalesce(p_audience ->> 'academic_year_id', '')), '')::uuid;
begin
    if v_type = 'ALL_STUDENTS' then
        return query select u.id from public.users u
            where u.role = 'STUDENT' and u.active and u.status = 'ACTIVE';
    elsif v_type = 'ALL_TEACHERS' then
        return query select u.id from public.users u
            where u.role = 'TEACHER' and u.active and u.status = 'ACTIVE';
    elsif v_type = 'EVERYONE' then
        return query select u.id from public.users u
            where u.role in ('STUDENT', 'TEACHER') and u.active and u.status = 'ACTIVE';
    elsif v_type = 'ROLE' then
        return query select u.id from public.users u
            where u.role = upper(p_audience ->> 'role') and u.active and u.status = 'ACTIVE'
              and u.role in ('STUDENT', 'TEACHER');
    elsif v_type = 'SECTION' then
        return query
            select distinct u.id
            from public.enrollments e
            join public.users u on u.id = e.student_id
            join public.sections s on s.id = e.section_id
            where e.section_id = (p_audience ->> 'section_id')::uuid
              and e.status = 'ACTIVE' and s.academic_year_id = e.academic_year_id
              and (v_year is null or e.academic_year_id = v_year)
              and u.role = 'STUDENT' and u.active and u.status = 'ACTIVE';
    elsif v_type = 'OFFERING' then
        return query
            select distinct u.id
            from public.offerings o
            join public.enrollments e
              on e.section_id = o.section_id and e.academic_year_id = o.academic_year_id and e.status = 'ACTIVE'
            join public.users u on u.id = e.student_id
            where o.id = (p_audience ->> 'offering_id')::uuid
              and u.role = 'STUDENT' and u.active and u.status = 'ACTIVE';
    elsif v_type = 'USER' then
        return query select u.id from public.users u
            where u.id = (p_audience ->> 'user_id')::uuid and u.active and u.status = 'ACTIVE';
    end if;
    return;
end;
$$;
revoke all on function app_private.audience_recipients(jsonb) from public, anon, authenticated;

create or replace function app_private.describe_audience(p_audience jsonb)
returns text
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    v_type text := upper(coalesce(p_audience ->> 'type', ''));
    v_text text;
begin
    if v_type = 'ALL_STUDENTS' then return 'All students';
    elsif v_type = 'ALL_TEACHERS' then return 'All teachers';
    elsif v_type = 'EVERYONE' then return 'All students and teachers';
    elsif v_type = 'ROLE' then return 'All ' || lower(coalesce(p_audience ->> 'role', ''));
    elsif v_type = 'SECTION' then
        select coalesce(s.label || ' (' || coalesce(p.name, '') || ')', 'Class') into v_text
        from public.sections s left join public.programmes p on p.id = s.programme_id
        where s.id = (p_audience ->> 'section_id')::uuid;
        return coalesce(v_text, 'Class');
    elsif v_type = 'OFFERING' then
        select o.subject_name || ' - ' || coalesce(sec.label, '') into v_text
        from public.offerings o left join public.sections sec on sec.id = o.section_id
        where o.id = (p_audience ->> 'offering_id')::uuid;
        return coalesce(v_text, 'Subject');
    elsif v_type = 'USER' then
        select 'One-to-one: ' || name into v_text from public.users where id = (p_audience ->> 'user_id')::uuid;
        return coalesce(v_text, 'Direct message');
    end if;
    return 'Selected audience';
end;
$$;
revoke all on function app_private.describe_audience(jsonb) from public, anon, authenticated;

-- -------------------------------------------------------------------------
-- api_communications(actor, payload)
-- -------------------------------------------------------------------------
create or replace function public.api_communications(p_actor_id uuid, p_payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_actor     public.users%rowtype;
    v_op        text := lower(coalesce(p_payload ->> 'op', ''));
    v_audience  jsonb;
    v_type      text;
    v_id        uuid;
    v_ann       public.announcements%rowtype;
    v_poll      public.polls%rowtype;
    v_resp      public.poll_responses%rowtype;
    v_offering  public.offerings%rowtype;
    v_section   public.sections%rowtype;
    v_target    public.users%rowtype;
    v_title     text;
    v_body      text;
    v_question  text;
    v_options   jsonb;
    v_allow     boolean;
    v_anon      boolean;
    v_opens     timestamptz;
    v_closes    timestamptz;
    v_summary   text;
    v_count     int := 0;
    v_is_admin  boolean := false;
    v_selected  jsonb;
    v_row       jsonb;
    v_changed   int;
    v_opt_id    text;
    v_new_counts jsonb;
    v_valid     boolean;
    v_total     int;
    v_items     jsonb;
    v_resp_items jsonb;
    v_att       jsonb;
    v_pin       boolean;
    v_expires   timestamptz;
begin
    select * into v_actor from public.users where id = p_actor_id;
    if v_actor.id is null or not v_actor.active or v_actor.status <> 'ACTIVE' then
        raise exception 'forbidden' using errcode = 'P0001';
    v_is_admin := v_actor.role = 'ADMIN';
    end if;

    -- =====================================================================
    -- Notifications (own rows)
    -- =====================================================================
    if v_op = 'mark_notification_read' then
        update public.notifications set read_at = coalesce(read_at, now())
        where id = (p_payload ->> 'notification_id')::uuid and user_id = p_actor_id;
        get diagnostics v_changed = row_count;
        return jsonb_build_object('ok', true, 'updated', v_changed);

    elsif v_op = 'mark_all_notifications_read' then
        update public.notifications set read_at = coalesce(read_at, now())
        where user_id = p_actor_id and read_at is null;
        get diagnostics v_changed = row_count;
        return jsonb_build_object('ok', true, 'updated', v_changed);

    elsif v_op = 'notifications_overview' then
        return jsonb_build_object(
            'ok', true,
            'notifications', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.created_at desc) from (
                    select n.id, n.type, n.title, n.body, n.ref_type, n.ref_id, n.action_required,
                           n.action_completed_at, n.read_at, n.created_at
                    from public.notifications n where n.user_id = p_actor_id
                    order by n.created_at desc limit 100
                ) t
            ), '[]'::jsonb),
            'unread_count', (select count(*) from public.notifications where user_id = p_actor_id and read_at is null),
            'action_count', (select count(*) from public.notifications
                             where user_id = p_actor_id and action_required and action_completed_at is null)
        );

    -- =====================================================================
    -- Announcements
    -- =====================================================================
    elsif v_op = 'publish_announcement' then
        if v_actor.role not in ('ADMIN', 'TEACHER') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_title := btrim(coalesce(p_payload ->> 'title', ''));
        v_body := btrim(coalesce(p_payload ->> 'body', ''));
        if char_length(v_title) < 2 or char_length(v_title) > 140 then raise exception 'invalid_title' using errcode = 'P0001'; end if;
        if char_length(v_body) < 1 or char_length(v_body) > 8000 then raise exception 'invalid_body' using errcode = 'P0001'; end if;
        v_att := coalesce(p_payload -> 'attachments', '[]'::jsonb);
        if jsonb_typeof(v_att) <> 'array' then raise exception 'invalid_attachments' using errcode = 'P0001'; end if;
        v_audience := coalesce(p_payload -> 'audience', '{}'::jsonb);
        if jsonb_typeof(v_audience) <> 'object' then raise exception 'invalid_audience' using errcode = 'P0001'; end if;
        v_type := upper(coalesce(v_audience ->> 'type', ''));
        if v_type not in ('ALL_STUDENTS', 'ALL_TEACHERS', 'EVERYONE', 'ROLE', 'SECTION', 'OFFERING', 'USER') then
            raise exception 'invalid_audience' using errcode = 'P0001';
        end if;
        v_pin := coalesce((p_payload ->> 'pinned')::boolean, false);
        v_expires := nullif(btrim(coalesce(p_payload ->> 'expires_at', '')), '')::timestamptz;
        if v_expires is not null and v_expires <= now() then raise exception 'invalid_expiry' using errcode = 'P0001'; end if;

        if v_actor.role = 'ADMIN' then
            if v_type = 'ROLE' and upper(coalesce(v_audience ->> 'role', '')) not in ('STUDENT', 'TEACHER') then
                raise exception 'invalid_audience' using errcode = 'P0001';
            end if;
            if v_type = 'USER' then
                select * into v_target from public.users where id = (v_audience ->> 'user_id')::uuid;
                if v_target.id is null or not v_target.active or v_target.status <> 'ACTIVE' then
                    raise exception 'recipient_not_found' using errcode = 'P0001';
                end if;
                v_summary := 'One-to-one: ' || v_target.name;
            else
                v_summary := app_private.describe_audience(v_audience);
            end if;
        elsif v_actor.role = 'TEACHER' then
            if v_type = 'OFFERING' then
                select * into v_offering from public.offerings where id = (v_audience ->> 'offering_id')::uuid;
                if v_offering.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
                if not app_private.actor_teaches(p_actor_id, v_offering.id) then raise exception 'forbidden' using errcode = 'P0001'; end if;
                v_summary := 'Students: ' || v_offering.subject_name;
            elsif v_type = 'SECTION' then
                select * into v_section from public.sections where id = (v_audience ->> 'section_id')::uuid;
                if v_section.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
                if v_section.class_teacher_id is distinct from p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
                v_summary := 'My class: ' || v_section.label;
            else
                raise exception 'forbidden' using errcode = 'P0001';
            end if;
        end if;
        if v_type = 'USER' and v_actor.role <> 'ADMIN' then raise exception 'forbidden' using errcode = 'P0001'; end if;

        insert into public.announcements (
            title, body, attachments, audience, audience_summary, created_by, created_by_name,
            created_by_role, pinned, expires_at
        ) values (
            v_title, v_body, v_att, v_audience, v_summary, p_actor_id, v_actor.name, v_actor.role, v_pin, v_expires
        ) returning * into v_ann;

        insert into public.announcement_receipts (announcement_id, user_id)
        select v_ann.id, r from app_private.audience_recipients(v_audience) r
        on conflict do nothing;
        select count(*) into v_count from public.announcement_receipts where announcement_id = v_ann.id;

        insert into public.notifications (user_id, type, title, body, ref_type, ref_id)
        select r.user_id, 'ANNOUNCEMENT', v_ann.title, left(v_ann.body, 240), 'announcement', v_ann.id::text
        from public.announcement_receipts r where r.announcement_id = v_ann.id;

        update public.announcements set recipient_count = v_count where id = v_ann.id returning * into v_ann;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, v_actor.role, 'PUBLISH_ANNOUNCEMENT', 'announcement', v_ann.id::text,
                jsonb_build_object('title', v_ann.title, 'audience', v_audience, 'recipients', v_count));
        return jsonb_build_object('ok', true, 'announcement', to_jsonb(v_ann));

    elsif v_op = 'retract_announcement' then
        v_id := (p_payload ->> 'announcement_id')::uuid;
        select * into v_ann from public.announcements where id = v_id for update;
        if v_ann.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_ann.created_by <> p_actor_id and not v_is_admin then raise exception 'forbidden' using errcode = 'P0001'; end if;
        update public.announcements set status = 'RETRACTED', updated_at = now() where id = v_id returning * into v_ann;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where ref_type = 'announcement' and ref_id = v_id::text;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id)
        values (p_actor_id, v_actor.role, 'RETRACT_ANNOUNCEMENT', 'announcement', v_id::text);
        return jsonb_build_object('ok', true, 'announcement', to_jsonb(v_ann));

    elsif v_op = 'mark_announcement_read' then
        v_id := (p_payload ->> 'announcement_id')::uuid;
        update public.announcement_receipts set read_at = coalesce(read_at, now())
        where announcement_id = v_id and user_id = p_actor_id and read_at is null;
        get diagnostics v_changed = row_count;
        if v_changed > 0 then
            update public.announcements set read_count = read_count + 1 where id = v_id;
        end if;
        update public.notifications set read_at = coalesce(read_at, now())
        where user_id = p_actor_id and ref_type = 'announcement' and ref_id = v_id::text and read_at is null;
        return jsonb_build_object('ok', true);

    elsif v_op = 'list_announcements' then
        return jsonb_build_object(
            'ok', true,
            'announcements', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.pinned desc, t.published_at desc) from (
                    select a.id, a.title, a.body, a.attachments, a.audience_summary, a.created_by,
                           a.created_by_name, a.created_by_role, a.published_at, a.pinned, a.expires_at,
                           a.status, a.recipient_count, a.read_count,
                           (a.created_by = p_actor_id) as is_mine,
                           r.read_at, r.delivered_at
                    from public.announcements a
                    left join public.announcement_receipts r on r.announcement_id = a.id and r.user_id = p_actor_id
                    where ((v_actor.role = 'ADMIN') or a.created_by = p_actor_id or r.user_id is not null)
                      and (coalesce((p_payload ->> 'include_retracted')::boolean, false) or a.status = 'PUBLISHED'
                           or a.created_by = p_actor_id or (v_actor.role = 'ADMIN'))
                    order by a.pinned desc, a.published_at desc
                    limit 80
                ) t
            ), '[]'::jsonb)
        );

    -- =====================================================================
    -- Polls
    -- =====================================================================
    elsif v_op = 'create_poll' then
        if v_actor.role not in ('ADMIN', 'TEACHER') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_question := btrim(coalesce(p_payload ->> 'question', ''));
        if char_length(v_question) < 3 or char_length(v_question) > 300 then raise exception 'invalid_question' using errcode = 'P0001'; end if;
        v_body := nullif(btrim(coalesce(p_payload ->> 'description', '')), '');
        if v_body is not null and char_length(v_body) > 1000 then raise exception 'invalid_description' using errcode = 'P0001'; end if;
        v_options := coalesce(p_payload -> 'options', '[]'::jsonb);
        if jsonb_typeof(v_options) <> 'array' or jsonb_array_length(v_options) < 2 or jsonb_array_length(v_options) > 10 then
            raise exception 'invalid_options' using errcode = 'P0001';
        end if;
        if exists (select 1 from jsonb_array_elements(v_options) o
                   where char_length(btrim(coalesce(o ->> 'text', ''))) < 1
                      or char_length(btrim(coalesce(o ->> 'text', ''))) > 140) then
            raise exception 'invalid_options' using errcode = 'P0001';
        end if;
        -- normalise option ids and counts map
        select jsonb_agg(jsonb_build_object('id', coalesce(nullif(btrim(coalesce(o ->> 'id', '')), ''), 'o' || ord),
                                             'text', btrim(o ->> 'text')) order by ord),
               jsonb_object_agg(coalesce(nullif(btrim(coalesce(o ->> 'id', '')), ''), 'o' || ord), 0)
        into v_options, v_new_counts
        from jsonb_array_elements(v_options) with ordinality as e(o, ord);
        if (select count(distinct value ->> 'id') from jsonb_array_elements(v_options)) <> jsonb_array_length(v_options) then
            raise exception 'invalid_options' using errcode = 'P0001';
        end if;
        v_allow := coalesce((p_payload ->> 'allow_multiple')::boolean, false);
        v_anon := coalesce((p_payload ->> 'anonymous')::boolean, true);
        v_opens := coalesce(nullif(btrim(coalesce(p_payload ->> 'opens_at', '')), '')::timestamptz, now());
        v_closes := nullif(btrim(coalesce(p_payload ->> 'closes_at', '')), '')::timestamptz;
        if v_closes is null or v_closes <= v_opens then raise exception 'invalid_window' using errcode = 'P0001'; end if;
        if v_closes <= now() then raise exception 'closes_in_past' using errcode = 'P0001'; end if;
        v_audience := coalesce(p_payload -> 'audience', '{}'::jsonb);
        if jsonb_typeof(v_audience) <> 'object' then raise exception 'invalid_audience' using errcode = 'P0001'; end if;
        v_type := upper(coalesce(v_audience ->> 'type', ''));
        if v_type not in ('ALL_STUDENTS', 'ALL_TEACHERS', 'EVERYONE', 'ROLE', 'SECTION', 'OFFERING') then
            raise exception 'invalid_audience' using errcode = 'P0001';
        end if;
        if v_actor.role = 'ADMIN' then
            if v_type = 'ROLE' and upper(coalesce(v_audience ->> 'role', '')) not in ('STUDENT', 'TEACHER') then
                raise exception 'invalid_audience' using errcode = 'P0001';
            end if;
            v_summary := app_private.describe_audience(v_audience);
        else
            if v_type = 'OFFERING' then
                select * into v_offering from public.offerings where id = (v_audience ->> 'offering_id')::uuid;
                if v_offering.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
                if not app_private.actor_teaches(p_actor_id, v_offering.id) then raise exception 'forbidden' using errcode = 'P0001'; end if;
                v_summary := 'Students: ' || v_offering.subject_name;
            elsif v_type = 'SECTION' then
                select * into v_section from public.sections where id = (v_audience ->> 'section_id')::uuid;
                if v_section.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
                if v_section.class_teacher_id is distinct from p_actor_id then raise exception 'forbidden' using errcode = 'P0001'; end if;
                v_summary := 'My class: ' || v_section.label;
            else
                raise exception 'forbidden' using errcode = 'P0001';
            end if;
        end if;

        insert into public.polls (
            question, description, options, allow_multiple, audience, audience_summary, anonymous,
            opens_at, closes_at, status, option_counts, created_by, created_by_name
        ) values (
            v_question, v_body, v_options, v_allow, v_audience, v_summary, v_anon,
            v_opens, v_closes, 'DRAFT', v_new_counts, p_actor_id, v_actor.name
        ) returning * into v_poll;

        if coalesce((p_payload ->> 'publish')::boolean, true) then
            update public.polls set status = 'OPEN', updated_at = now() where id = v_poll.id returning * into v_poll;
            insert into public.notifications (user_id, type, title, body, ref_type, ref_id, action_required)
            select r, 'POLL', 'Poll: ' || v_poll.question,
                   coalesce(nullif(v_poll.description, ''), 'Tap to respond') ||
                   ' - closes ' || to_char(v_poll.closes_at at time zone 'Asia/Kolkata', 'DD Mon HH24:MI'),
                   'poll', v_poll.id::text, true
            from app_private.audience_recipients(v_audience) r;
            insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
            values (p_actor_id, v_actor.role, 'CREATE_POLL', 'poll', v_poll.id::text,
                    jsonb_build_object('question', v_poll.question, 'audience', v_audience, 'anonymous', v_anon));
        end if;
        return jsonb_build_object('ok', true, 'poll', to_jsonb(v_poll));

    elsif v_op = 'publish_poll' then
        v_id := (p_payload ->> 'poll_id')::uuid;
        select * into v_poll from public.polls where id = v_id for update;
        if v_poll.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_poll.created_by <> p_actor_id and not v_is_admin then raise exception 'forbidden' using errcode = 'P0001'; end if;
        if v_poll.status <> 'DRAFT' then raise exception 'not_draft' using errcode = 'P0001'; end if;
        if v_poll.closes_at <= now() then raise exception 'closes_in_past' using errcode = 'P0001'; end if;
        update public.polls set status = 'OPEN', opens_at = coalesce(opens_at, now()), updated_at = now()
        where id = v_id returning * into v_poll;
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id, action_required)
        select r, 'POLL', 'Poll: ' || v_poll.question,
               coalesce(nullif(v_poll.description, ''), 'Tap to respond'),
               'poll', v_poll.id::text, true
        from app_private.audience_recipients(v_poll.audience) r;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id)
        values (p_actor_id, v_actor.role, 'PUBLISH_POLL', 'poll', v_id::text);
        return jsonb_build_object('ok', true, 'poll', to_jsonb(v_poll));

    elsif v_op = 'close_poll' then
        v_id := (p_payload ->> 'poll_id')::uuid;
        select * into v_poll from public.polls where id = v_id for update;
        if v_poll.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_poll.created_by <> p_actor_id and not v_is_admin then raise exception 'forbidden' using errcode = 'P0001'; end if;
        update public.polls set status = 'CLOSED', updated_at = now() where id = v_id returning * into v_poll;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where ref_type = 'poll' and ref_id = v_id::text and action_completed_at is null;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, v_actor.role, 'CLOSE_POLL', 'poll', v_id::text,
                jsonb_build_object('total_responses', v_poll.total_responses));
        return jsonb_build_object('ok', true, 'poll', to_jsonb(v_poll));

    elsif v_op = 'respond_poll' then
        v_id := (p_payload ->> 'poll_id')::uuid;
        select * into v_poll from public.polls where id = v_id for update;
        if v_poll.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_poll.status = 'DRAFT' then raise exception 'poll_not_open' using errcode = 'P0001'; end if;
        if v_poll.status = 'CLOSED' or now() > v_poll.closes_at then
            update public.polls set status = 'CLOSED', updated_at = now() where id = v_id and status <> 'CLOSED';
            update public.notifications set action_completed_at = coalesce(action_completed_at, now())
            where ref_type = 'poll' and ref_id = v_id::text and action_completed_at is null;
            raise exception 'poll_closed' using errcode = 'P0001';
        end if;
        if now() < v_poll.opens_at then raise exception 'poll_not_open' using errcode = 'P0001'; end if;
        if not exists (
            select 1 from app_private.audience_recipients(v_poll.audience) r where r = p_actor_id
        ) then raise exception 'not_in_audience' using errcode = 'P0001'; end if;
        select * into v_resp from public.poll_responses where poll_id = v_id and user_id = p_actor_id;
        if v_resp.poll_id is not null then raise exception 'already_responded' using errcode = 'P0001'; end if;
        v_selected := coalesce(p_payload -> 'selected_option_ids', '[]'::jsonb);
        if jsonb_typeof(v_selected) <> 'array' or jsonb_array_length(v_selected) = 0 then
            raise exception 'select_option' using errcode = 'P0001';
        end if;
        if not v_poll.allow_multiple and jsonb_array_length(v_selected) <> 1 then
            raise exception 'single_choice_only' using errcode = 'P0001';
        end if;
        if (select count(distinct value) from jsonb_array_elements_text(v_selected)) <> jsonb_array_length(v_selected) then
            raise exception 'invalid_option' using errcode = 'P0001';
        end if;
        if exists (
            select 1 from jsonb_array_elements_text(v_selected) s
            where not exists (select 1 from jsonb_array_elements(v_poll.options) o where o ->> 'id' = s)
        ) then raise exception 'invalid_option' using errcode = 'P0001'; end if;

        insert into public.poll_responses (poll_id, user_id, selected_option_ids)
        values (v_id, p_actor_id, v_selected) returning * into v_resp;
        v_new_counts := v_poll.option_counts;
        for v_opt_id in select jsonb_array_elements_text(v_selected) loop
            v_new_counts := jsonb_set(v_new_counts, array[v_opt_id],
                to_jsonb(coalesce((v_new_counts ->> v_opt_id)::int, 0) + 1), true);
        end loop;
        update public.polls
        set option_counts = v_new_counts, total_responses = total_responses + 1, updated_at = now()
        where id = v_id returning * into v_poll;
        update public.notifications set read_at = coalesce(read_at, now()),
            action_completed_at = coalesce(action_completed_at, now())
        where user_id = p_actor_id and ref_type = 'poll' and ref_id = v_id::text;
        return jsonb_build_object('ok', true, 'response', to_jsonb(v_resp), 'poll', to_jsonb(v_poll));

    elsif v_op = 'poll_results' then
        v_id := (p_payload ->> 'poll_id')::uuid;
        select * into v_poll from public.polls where id = v_id;
        if v_poll.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_poll.created_by <> p_actor_id and not v_is_admin then raise exception 'forbidden' using errcode = 'P0001'; end if;
        select coalesce(jsonb_agg(jsonb_build_object(
                    'id', o ->> 'id', 'text', o ->> 'text',
                    'count', coalesce((v_poll.option_counts ->> (o ->> 'id'))::int, 0)
                ) order by ord), '[]'::jsonb)
        into v_items
        from jsonb_array_elements(v_poll.options) with ordinality as e(o, ord);
        if not v_poll.anonymous then
            select coalesce(jsonb_agg(jsonb_build_object(
                        'user_id', r.user_id, 'name', u.name, 'submitted_at', r.submitted_at,
                        'selected_option_ids', r.selected_option_ids) order by r.submitted_at desc), '[]'::jsonb)
            into v_resp_items
            from public.poll_responses r join public.users u on u.id = r.user_id
            where r.poll_id = v_id;
        else
            select coalesce(jsonb_agg(jsonb_build_object(
                        'selected_option_ids', r.selected_option_ids, 'submitted_at', r.submitted_at)
                        order by r.submitted_at desc), '[]'::jsonb)
            into v_resp_items
            from public.poll_responses r where r.poll_id = v_id;
        end if;
        return jsonb_build_object('ok', true, 'poll', to_jsonb(v_poll), 'results', v_items,
                                  'total_responses', v_poll.total_responses, 'responses', v_resp_items,
                                  'is_anonymous', v_poll.anonymous);

    elsif v_op = 'list_polls' then
        select coalesce(jsonb_agg(to_jsonb(t) order by t.created_at desc), '[]'::jsonb) into v_items from (
            select p.id, p.question, p.description, p.options, p.allow_multiple, p.anonymous,
                   p.audience_summary, p.opens_at, p.closes_at, p.status, p.total_responses,
                   p.created_by, p.created_by_name, p.created_at,
                   case when p.status = 'OPEN' and p.closes_at < now() then 'CLOSED' else p.status end as effective_status,
                   (select r.selected_option_ids from public.poll_responses r
                    where r.poll_id = p.id and r.user_id = p_actor_id) as my_selection,
                   exists (select 1 from public.poll_responses r where r.poll_id = p.id and r.user_id = p_actor_id) as has_responded
            from public.polls p
            where p.created_by = p_actor_id or (v_actor.role = 'ADMIN')
            order by p.created_at desc limit 50
        ) t;
        select coalesce(jsonb_agg(to_jsonb(t) order by t.created_at desc), '[]'::jsonb) into v_resp_items from (
            select p.id, p.question, p.description, p.options, p.allow_multiple, p.anonymous,
                   p.audience_summary, p.opens_at, p.closes_at,
                   case when p.status = 'OPEN' and p.closes_at < now() then 'CLOSED' else p.status end as status,
                   p.created_by_name, p.created_at, p.total_responses,
                   r.selected_option_ids as my_selection, r.submitted_at as responded_at,
                   (r.poll_id is not null) as has_responded
            from public.polls p
            left join public.poll_responses r on r.poll_id = p.id and r.user_id = p_actor_id
            where p.status <> 'DRAFT' and (
                exists (select 1 from public.notifications n
                        where n.user_id = p_actor_id and n.ref_type = 'poll' and n.ref_id = p.id::text)
                or r.poll_id is not null
            ) and (p.created_by is null or p.created_by <> p_actor_id)
            order by p.created_at desc limit 60
        ) t;
        return jsonb_build_object('ok', true, 'created', v_items, 'visible', v_resp_items);
    end if;

    raise exception 'unknown_op' using errcode = 'P0001';
end;
$$;
revoke all on function public.api_communications(uuid, jsonb) from public, anon, authenticated;
grant execute on function public.api_communications(uuid, jsonb) to service_role;
