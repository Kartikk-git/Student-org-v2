-- =========================================================================
-- ClassNest 0007 (Phase 9): fee heads, concessions, versioned fee structures,
-- invoices, payments (+ transactional receipt counter), append-only
-- adjustments and student-submitted payment references.
-- No gateway / card data: external https:// payment links only. All money is
-- integer paise. Students read only their own rows; writes via portal-api.
-- =========================================================================

create table if not exists public.counters (
    name  text primary key,
    value bigint not null default 0
);
revoke all on table public.counters from public, anon, authenticated;
grant all on table public.counters to service_role;
alter table public.counters enable row level security;

create table if not exists public.fee_heads (
    id          uuid primary key default gen_random_uuid(),
    code        text not null unique,
    name        text not null,
    category    text not null default 'TUITION'
                check (category in ('TUITION', 'TRANSPORT', 'HOSTEL', 'EXAM', 'LIBRARY', 'LAB', 'SPORTS', 'OTHER')),
    refundable  boolean not null default false,
    active      boolean not null default true,
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now()
);

create table if not exists public.concessions (
    id                  uuid primary key default gen_random_uuid(),
    code                text not null unique,
    name                text not null,
    category            text not null default 'OTHER'
                        check (category in ('SCHOLARSHIP', 'STAFF_WARD', 'SIBLING', 'MERIT', 'OTHER')),
    default_amount_paise bigint check (default_amount_paise is null or default_amount_paise >= 0),
    default_percent_bps  int check (default_percent_bps is null or default_percent_bps between 0 and 10000),
    active              boolean not null default true,
    created_at          timestamptz not null default now(),
    updated_at          timestamptz not null default now()
);

create table if not exists public.fee_structures (
    id                uuid primary key default gen_random_uuid(),
    academic_year_id  uuid not null references public.academic_years(id) on delete cascade,
    name              text not null,
    programme_id      uuid references public.programmes(id) on delete set null,
    branch_id         uuid references public.branches(id) on delete set null,
    term_id           uuid references public.terms(id) on delete set null,
    year_of_study     int check (year_of_study is null or year_of_study between 1 and 10),
    items             jsonb not null default '[]'::jsonb
                      check (jsonb_typeof(items) = 'array' and jsonb_array_length(items) > 0),
    total_paise       bigint not null check (total_paise >= 0),
    payment_link_url  text check (payment_link_url is null or payment_link_url ~ '^https://'),
    payment_link_label text,
    instructions      text,
    version           int not null default 1 check (version >= 1),
    root_structure_id uuid,
    status            text not null default 'DRAFT' check (status in ('DRAFT', 'ACTIVE', 'ARCHIVED')),
    created_by        uuid references public.users(id) on delete set null,
    created_at        timestamptz not null default now(),
    updated_at        timestamptz not null default now()
);
create index if not exists fee_structures_year_idx on public.fee_structures (academic_year_id, status);
create index if not exists fee_structures_scope_idx on public.fee_structures (programme_id, term_id, status);

create table if not exists public.fee_invoices (
    id                 uuid primary key default gen_random_uuid(),
    invoice_no         text not null unique,
    student_id         uuid not null references public.users(id) on delete cascade,
    student_name       text not null,
    roll_number        text not null default '',
    academic_year_id   uuid not null references public.academic_years(id) on delete cascade,
    section_id         uuid references public.sections(id) on delete set null,
    structure_id       uuid references public.fee_structures(id) on delete set null,
    structure_version  int not null default 1,
    title              text not null,
    line_items         jsonb not null default '[]'::jsonb check (jsonb_typeof(line_items) = 'array'),
    concessions        jsonb not null default '[]'::jsonb,
    total_paise        bigint not null check (total_paise >= 0),
    conceded_paise     bigint not null default 0 check (conceded_paise >= 0),
    paid_paise         bigint not null default 0 check (paid_paise >= 0),
    balance_paise      bigint not null default 0 check (balance_paise >= 0),
    due_date           date,
    payment_link_url   text check (payment_link_url is null or payment_link_url ~ '^https://'),
    payment_link_label text,
    instructions       text,
    status             text not null default 'UNPAID' check (status in ('UNPAID', 'PARTIAL', 'PAID', 'CANCELLED')),
    created_at         timestamptz not null default now(),
    updated_at         timestamptz not null default now()
);
create index if not exists fee_invoices_student_idx on public.fee_invoices (student_id, academic_year_id);
create index if not exists fee_invoices_status_idx on public.fee_invoices (status, due_date);
create unique index if not exists fee_invoices_structure_unique
    on public.fee_invoices (student_id, structure_id, structure_version) where structure_id is not null;

create table if not exists public.fee_payments (
    id                uuid primary key default gen_random_uuid(),
    receipt_no        text not null unique,
    invoice_id        uuid not null references public.fee_invoices(id) on delete cascade,
    student_id        uuid not null references public.users(id) on delete cascade,
    student_name      text not null default '',
    amount_paise      bigint not null check (amount_paise > 0),
    method            text not null check (method in ('CASH', 'CHEQUE', 'DD', 'BANK_TRANSFER', 'UPI')),
    mode              text not null default 'OFFLINE_COLLECTION' check (mode in ('OFFLINE_COLLECTION', 'EXTERNAL_LINK')),
    reference_no      text,
    verified_by       uuid references public.users(id) on delete set null,
    status            text not null default 'SUCCESS' check (status in ('SUCCESS', 'PENDING', 'FAILED', 'REVERSED')),
    paid_at           timestamptz not null default now(),
    recorded_by       uuid references public.users(id) on delete set null,
    idempotency_key   text not null unique,
    note              text,
    receipt_snapshot  jsonb not null default '{}'::jsonb,
    created_at        timestamptz not null default now(),
    updated_at        timestamptz not null default now()
);
create index if not exists fee_payments_student_idx on public.fee_payments (student_id, paid_at desc);
create index if not exists fee_payments_invoice_idx on public.fee_payments (invoice_id, status);

create table if not exists public.fee_adjustments (
    id            uuid primary key default gen_random_uuid(),
    invoice_id    uuid not null references public.fee_invoices(id) on delete cascade,
    student_id    uuid not null references public.users(id) on delete cascade,
    kind          text not null check (kind in ('CONCESSION', 'WAIVER', 'LATE_FEE', 'REFUND', 'REVERSAL', 'CORRECTION')),
    concession_id uuid references public.concessions(id) on delete set null,
    amount_paise  bigint not null,
    reason        text not null,
    approved_by   uuid references public.users(id) on delete set null,
    created_at    timestamptz not null default now()
);
create index if not exists fee_adjustments_invoice_idx on public.fee_adjustments (invoice_id, created_at desc);

create table if not exists public.payment_references (
    id           uuid primary key default gen_random_uuid(),
    invoice_id   uuid not null references public.fee_invoices(id) on delete cascade,
    student_id   uuid not null references public.users(id) on delete cascade,
    amount_paise bigint not null check (amount_paise > 0),
    reference_no text not null,
    note         text,
    status       text not null default 'SUBMITTED' check (status in ('SUBMITTED', 'VERIFIED', 'REJECTED')),
    submitted_at timestamptz not null default now(),
    reviewed_by  uuid references public.users(id) on delete set null,
    reviewed_at  timestamptz
);
create index if not exists payment_references_invoice_idx on public.payment_references (invoice_id, status);
create index if not exists payment_references_student_idx on public.payment_references (student_id, submitted_at desc);

-- -------------------------------------------------------------------------
-- RLS
-- -------------------------------------------------------------------------
alter table public.fee_heads enable row level security;
revoke all on table public.fee_heads from public, anon, authenticated;
grant select on table public.fee_heads to authenticated;
grant all on table public.fee_heads to service_role;
drop policy if exists "fee_heads_select_active" on public.fee_heads;
create policy "fee_heads_select_active" on public.fee_heads
for select to authenticated using (app_private.current_app_role() is not null);

alter table public.concessions enable row level security;
revoke all on table public.concessions from public, anon, authenticated;
grant select on table public.concessions to authenticated;
grant all on table public.concessions to service_role;
drop policy if exists "concessions_select_active" on public.concessions;
create policy "concessions_select_active" on public.concessions
for select to authenticated using (app_private.current_app_role() is not null);

alter table public.fee_structures enable row level security;
revoke all on table public.fee_structures from public, anon, authenticated;
grant select on table public.fee_structures to authenticated;
grant all on table public.fee_structures to service_role;
drop policy if exists "fee_structures_select_active" on public.fee_structures;
create policy "fee_structures_select_active" on public.fee_structures
for select to authenticated using (app_private.current_app_role() is not null);

alter table public.fee_invoices enable row level security;
revoke all on table public.fee_invoices from public, anon, authenticated;
grant select on table public.fee_invoices to authenticated;
grant all on table public.fee_invoices to service_role;
drop policy if exists "fee_invoices_select_scoped" on public.fee_invoices;
create policy "fee_invoices_select_scoped" on public.fee_invoices
for select to authenticated using (student_id = (select auth.uid()) or app_private.is_active_admin());

alter table public.fee_payments enable row level security;
revoke all on table public.fee_payments from public, anon, authenticated;
grant select on table public.fee_payments to authenticated;
grant all on table public.fee_payments to service_role;
drop policy if exists "fee_payments_select_scoped" on public.fee_payments;
create policy "fee_payments_select_scoped" on public.fee_payments
for select to authenticated using (student_id = (select auth.uid()) or app_private.is_active_admin());

alter table public.fee_adjustments enable row level security;
revoke all on table public.fee_adjustments from public, anon, authenticated;
grant select on table public.fee_adjustments to authenticated;
grant all on table public.fee_adjustments to service_role;
drop policy if exists "fee_adjustments_select_scoped" on public.fee_adjustments;
create policy "fee_adjustments_select_scoped" on public.fee_adjustments
for select to authenticated using (student_id = (select auth.uid()) or app_private.is_active_admin());

alter table public.payment_references enable row level security;
revoke all on table public.payment_references from public, anon, authenticated;
grant select on table public.payment_references to authenticated;
grant all on table public.payment_references to service_role;
drop policy if exists "payment_references_select_scoped" on public.payment_references;
create policy "payment_references_select_scoped" on public.payment_references
for select to authenticated using (student_id = (select auth.uid()) or app_private.is_active_admin());

-- -------------------------------------------------------------------------
-- Helpers
-- -------------------------------------------------------------------------
create or replace function app_private.next_counter(p_name text)
returns bigint
language plpgsql
security definer
set search_path = ''
as $$
declare v bigint;
begin
    insert into public.counters (name, value) values (p_name, 1)
    on conflict (name) do update set value = public.counters.value + 1
    returning value into v;
    return v;
end;
$$;
revoke all on function app_private.next_counter(text) from public, anon, authenticated;

create or replace function app_private.recompute_invoice(p_invoice_id uuid)
returns public.fee_invoices
language plpgsql
security definer
set search_path = ''
as $$
declare v public.fee_invoices%rowtype;
begin
    select * into v from public.fee_invoices where id = p_invoice_id for update;
    if v.id is null then return v; end if;
    v.balance_paise := greatest(0, v.total_paise - v.conceded_paise - v.paid_paise);
    if v.status <> 'CANCELLED' then
        v.status := case
            when v.balance_paise = 0 then 'PAID'
            when v.paid_paise > 0 then 'PARTIAL'
            else 'UNPAID' end;
    end if;
    update public.fee_invoices
    set balance_paise = v.balance_paise, status = v.status, updated_at = now()
    where id = v.id returning * into v;
    return v;
end;
$$;
revoke all on function app_private.recompute_invoice(uuid) from public, anon, authenticated;

-- -------------------------------------------------------------------------
-- api_fees(actor, payload)
-- -------------------------------------------------------------------------
create or replace function public.api_fees(p_actor_id uuid, p_payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_actor      public.users%rowtype;
    v_op         text := lower(coalesce(p_payload ->> 'op', ''));
    v_id         uuid;
    v_head       public.fee_heads%rowtype;
    v_conc       public.concessions%rowtype;
    v_struct     public.fee_structures%rowtype;
    v_inv        public.fee_invoices%rowtype;
    v_pay        public.fee_payments%rowtype;
    v_adj        public.fee_adjustments%rowtype;
    v_ref        public.payment_references%rowtype;
    v_code       text;
    v_name       text;
    v_url        text;
    v_label      text;
    v_reason     text;
    v_note       text;
    v_refno      text;
    v_items      jsonb;
    v_total      bigint;
    v_amt        bigint;
    v_n          bigint;
    v_key        text;
    v_method     text;
    v_audience   text;
    v_stu        record;
    v_row        jsonb;
    v_rows       jsonb;
    v_count      int := 0;
    v_year       int;
    v_year_id    uuid;
    v_limit      bigint;
begin
    select * into v_actor from public.users where id = p_actor_id;
    if v_actor.id is null or not v_actor.active or v_actor.status <> 'ACTIVE' then
        raise exception 'forbidden' using errcode = 'P0001';
    end if;
    select coalesce(timezone, 'Asia/Kolkata') into v_audience from public.institution_config where id = 1;
    v_year := extract(year from (now() at time zone coalesce(v_audience, 'Asia/Kolkata')))::int;

    -- =====================================================================
    -- Admin: configuration
    -- =====================================================================
    if v_op = 'upsert_fee_head' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_code := upper(btrim(coalesce(p_payload ->> 'code', '')));
        v_name := btrim(coalesce(p_payload ->> 'name', ''));
        if char_length(v_code) < 2 or char_length(v_code) > 24 or v_code !~ '^[A-Z0-9_]+$' then raise exception 'invalid_code' using errcode = 'P0001'; end if;
        if char_length(v_name) < 2 or char_length(v_name) > 100 then raise exception 'invalid_name' using errcode = 'P0001'; end if;
        v_audience := upper(coalesce(p_payload ->> 'category', 'TUITION'));
        if v_audience not in ('TUITION', 'TRANSPORT', 'HOSTEL', 'EXAM', 'LIBRARY', 'LAB', 'SPORTS', 'OTHER') then raise exception 'invalid_category' using errcode = 'P0001'; end if;
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        if v_id is not null then
            update public.fee_heads
            set code = v_code, name = v_name, category = v_audience,
                refundable = coalesce((p_payload ->> 'refundable')::boolean, refundable),
                active = coalesce((p_payload ->> 'active')::boolean, active), updated_at = now()
            where id = v_id returning * into v_head;
            if v_head.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        else
            insert into public.fee_heads (code, name, category, refundable, active)
            values (v_code, v_name, v_audience, coalesce((p_payload ->> 'refundable')::boolean, false),
                    coalesce((p_payload ->> 'active')::boolean, true))
            returning * into v_head;
        end if;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'UPSERT_FEE_HEAD', 'fee_head', v_head.id::text, to_jsonb(v_head));
        return jsonb_build_object('ok', true, 'fee_head', to_jsonb(v_head));

    elsif v_op = 'upsert_concession' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_code := upper(btrim(coalesce(p_payload ->> 'code', '')));
        v_name := btrim(coalesce(p_payload ->> 'name', ''));
        if char_length(v_code) < 2 or char_length(v_code) > 24 then raise exception 'invalid_code' using errcode = 'P0001'; end if;
        if char_length(v_name) < 2 or char_length(v_name) > 100 then raise exception 'invalid_name' using errcode = 'P0001'; end if;
        v_audience := upper(coalesce(p_payload ->> 'category', 'OTHER'));
        if v_audience not in ('SCHOLARSHIP', 'STAFF_WARD', 'SIBLING', 'MERIT', 'OTHER') then raise exception 'invalid_category' using errcode = 'P0001'; end if;
        v_amt := nullif(btrim(coalesce(p_payload ->> 'default_amount_paise', '')), '')::bigint;
        v_limit := nullif(btrim(coalesce(p_payload ->> 'default_percent_bps', '')), '')::bigint;
        if v_amt is not null and v_amt < 0 then raise exception 'invalid_amount' using errcode = 'P0001'; end if;
        if v_limit is not null and (v_limit < 0 or v_limit > 10000) then raise exception 'invalid_percent' using errcode = 'P0001'; end if;
        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        if v_id is not null then
            update public.concessions
            set code = v_code, name = v_name, category = v_audience,
                default_amount_paise = v_amt, default_percent_bps = v_limit::int,
                active = coalesce((p_payload ->> 'active')::boolean, active), updated_at = now()
            where id = v_id returning * into v_conc;
            if v_conc.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        else
            insert into public.concessions (code, name, category, default_amount_paise, default_percent_bps, active)
            values (v_code, v_name, v_audience, v_amt, v_limit::int, coalesce((p_payload ->> 'active')::boolean, true))
            returning * into v_conc;
        end if;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'UPSERT_CONCESSION', 'concession', v_conc.id::text, to_jsonb(v_conc));
        return jsonb_build_object('ok', true, 'concession', to_jsonb(v_conc));

    elsif v_op = 'upsert_structure' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_name := btrim(coalesce(p_payload ->> 'name', ''));
        if char_length(v_name) < 2 or char_length(v_name) > 140 then raise exception 'invalid_name' using errcode = 'P0001'; end if;
        v_url := nullif(btrim(coalesce(p_payload ->> 'payment_link_url', '')), '');
        if v_url is not null and (v_url !~ '^https://' or char_length(v_url) > 600) then raise exception 'invalid_link' using errcode = 'P0001'; end if;
        v_label := nullif(btrim(coalesce(p_payload ->> 'payment_link_label', '')), '');
        if v_label is not null and char_length(v_label) > 60 then raise exception 'invalid_label' using errcode = 'P0001'; end if;
        v_items := coalesce(p_payload -> 'items', '[]'::jsonb);
        if jsonb_typeof(v_items) <> 'array' or jsonb_array_length(v_items) = 0 then raise exception 'items_required' using errcode = 'P0001'; end if;
        select coalesce(sum((x ->> 'amount_paise')::bigint), 0) into v_total
        from jsonb_array_elements(v_items) x
        where (x ->> 'amount_paise') ~ '^[0-9]+$';
        if v_total <= 0 then raise exception 'items_required' using errcode = 'P0001'; end if;
        if exists (select 1 from jsonb_array_elements(v_items) x
                   where coalesce(x ->> 'head_name', '') = '' or coalesce(x ->> 'amount_paise', '') !~ '^[0-9]+$'
                      or (x ->> 'amount_paise')::bigint < 0) then
            raise exception 'invalid_items' using errcode = 'P0001';
        end if;
        v_year_id := nullif(btrim(coalesce(p_payload ->> 'academic_year_id', '')), '')::uuid;
        if v_year_id is null then
            select id into v_year_id from public.academic_years where status = 'ACTIVE' limit 1;
        end if;
        if v_year_id is null then raise exception 'active_year_required' using errcode = 'P0001'; end if;

        v_id := nullif(btrim(coalesce(p_payload ->> 'id', '')), '')::uuid;
        if v_id is not null then
            select * into v_struct from public.fee_structures where id = v_id for update;
            if v_struct.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
            if v_struct.status = 'ACTIVE' then
                -- Editing an ACTIVE structure is refused; supersede via supersede_structure.
                raise exception 'structure_immutable' using errcode = 'P0001';
            end if;
            update public.fee_structures
            set academic_year_id = v_year_id, name = v_name,
                programme_id = nullif(btrim(coalesce(p_payload ->> 'programme_id', '')), '')::uuid,
                branch_id = nullif(btrim(coalesce(p_payload ->> 'branch_id', '')), '')::uuid,
                term_id = nullif(btrim(coalesce(p_payload ->> 'term_id', '')), '')::uuid,
                year_of_study = nullif(btrim(coalesce(p_payload ->> 'year_of_study', '')), '')::int,
                items = v_items, total_paise = v_total, payment_link_url = v_url,
                payment_link_label = v_label, instructions = nullif(btrim(coalesce(p_payload ->> 'instructions', '')), ''),
                updated_at = now()
            where id = v_id returning * into v_struct;
        else
            insert into public.fee_structures (
                academic_year_id, name, programme_id, branch_id, term_id, year_of_study, items, total_paise,
                payment_link_url, payment_link_label, instructions, version, status, created_by
            ) values (
                v_year_id, v_name,
                nullif(btrim(coalesce(p_payload ->> 'programme_id', '')), '')::uuid,
                nullif(btrim(coalesce(p_payload ->> 'branch_id', '')), '')::uuid,
                nullif(btrim(coalesce(p_payload ->> 'term_id', '')), '')::uuid,
                nullif(btrim(coalesce(p_payload ->> 'year_of_study', '')), '')::int,
                v_items, v_total, v_url, v_label,
                nullif(btrim(coalesce(p_payload ->> 'instructions', '')), ''), 1, 'DRAFT', p_actor_id
            ) returning * into v_struct;
            update public.fee_structures set root_structure_id = id where id = v_struct.id;
            select * into v_struct from public.fee_structures where id = v_struct.id;
        end if;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'UPSERT_FEE_STRUCTURE', 'fee_structure', v_struct.id::text,
                jsonb_build_object('name', v_struct.name, 'total_paise', v_struct.total_paise, 'version', v_struct.version));
        return jsonb_build_object('ok', true, 'structure', to_jsonb(v_struct));

    elsif v_op = 'activate_structure' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'structure_id')::uuid;
        select * into v_struct from public.fee_structures where id = v_id for update;
        if v_struct.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_struct.status = 'ARCHIVED' then raise exception 'structure_archived' using errcode = 'P0001'; end if;
        if v_struct.payment_link_url is not null and v_struct.payment_link_url !~ '^https://' then raise exception 'invalid_link' using errcode = 'P0001'; end if;
        update public.fee_structures set status = 'ACTIVE', updated_at = now() where id = v_id returning * into v_struct;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'ACTIVATE_FEE_STRUCTURE', 'fee_structure', v_id::text,
                jsonb_build_object('version', v_struct.version));
        return jsonb_build_object('ok', true, 'structure', to_jsonb(v_struct));

    elsif v_op = 'supersede_structure' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'structure_id')::uuid;
        select * into v_struct from public.fee_structures where id = v_id for update;
        if v_struct.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        v_url := nullif(btrim(coalesce(p_payload ->> 'payment_link_url', v_struct.payment_link_url)), '');
        if v_url is not null and (v_url !~ '^https://' or char_length(v_url) > 600) then raise exception 'invalid_link' using errcode = 'P0001'; end if;
        update public.fee_structures set status = 'ARCHIVED', updated_at = now() where id = v_struct.id;
        insert into public.fee_structures (
            academic_year_id, name, programme_id, branch_id, term_id, year_of_study, items, total_paise,
            payment_link_url, payment_link_label, instructions, version, root_structure_id, status, created_by
        ) values (
            v_struct.academic_year_id, v_struct.name, v_struct.programme_id, v_struct.branch_id, v_struct.term_id,
            v_struct.year_of_study, v_struct.items, v_struct.total_paise, v_url,
            nullif(btrim(coalesce(p_payload ->> 'payment_link_label', v_struct.payment_link_label)), ''),
            v_struct.instructions,
            (select coalesce(max(version), 0) + 1 from public.fee_structures
              where root_structure_id = coalesce(v_struct.root_structure_id, v_struct.id)),
            coalesce(v_struct.root_structure_id, v_struct.id), 'DRAFT', p_actor_id
        ) returning * into v_struct;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'SUPERSEDE_FEE_STRUCTURE', 'fee_structure', v_struct.id::text,
                jsonb_build_object('version', v_struct.version, 'payment_link_url', v_url));
        return jsonb_build_object('ok', true, 'structure', to_jsonb(v_struct));

    elsif v_op = 'generate_invoices' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'structure_id')::uuid;
        select * into v_struct from public.fee_structures where id = v_id;
        if v_struct.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_struct.status <> 'ACTIVE' then raise exception 'structure_not_active' using errcode = 'P0001'; end if;
        v_limit := coalesce((p_payload ->> 'limit_users')::int, 300)::bigint;
        v_count := 0;
        for v_stu in
            select u.id, u.name, coalesce(u.roll_number, '') as roll_number, u.programme_id, u.term_id,
                   (select e.section_id from public.enrollments e
                    where e.student_id = u.id and e.status = 'ACTIVE' and e.academic_year_id = v_struct.academic_year_id
                    order by e.enrolled_at desc limit 1) as section_id
            from public.users u
            where u.role = 'STUDENT' and u.active and u.status = 'ACTIVE'
              and (v_struct.programme_id is null or u.programme_id = v_struct.programme_id)
              and (v_struct.term_id is null or u.term_id = v_struct.term_id)
              and not exists (
                  select 1 from public.fee_invoices i
                  where i.student_id = u.id and i.structure_id = v_struct.id and i.structure_version = v_struct.version
              )
            order by u.name
            limit v_limit
        loop
            v_n := app_private.next_counter('fee_invoice_' || v_year);
            insert into public.fee_invoices (
                invoice_no, student_id, student_name, roll_number, academic_year_id, section_id,
                structure_id, structure_version, title, line_items, total_paise, balance_paise, due_date,
                payment_link_url, payment_link_label, instructions, status
            ) values (
                'INV-' || v_year || '-' || lpad(v_n::text, 6, '0'),
                v_stu.id, v_stu.name, v_stu.roll_number, v_struct.academic_year_id, v_stu.section_id,
                v_struct.id, v_struct.version, v_struct.name, v_struct.items, v_struct.total_paise,
                v_struct.total_paise, (p_payload ->> 'due_date')::date,
                v_struct.payment_link_url, v_struct.payment_link_label, v_struct.instructions, 'UNPAID'
            ) on conflict do nothing returning * into v_inv;
            if v_inv.id is not null then
                v_count := v_count + 1;
                insert into public.notifications (user_id, type, title, body, ref_type, ref_id, action_required)
                values (v_stu.id, 'FEE', 'New fee invoice', v_inv.title || ' - due ' ||
                        coalesce(v_inv.due_date::text, 'on notice'), 'fee_invoice', v_inv.id::text, true);
            end if;
        end loop;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'GENERATE_FEE_INVOICES', 'fee_structure', v_struct.id::text,
                jsonb_build_object('generated', v_count, 'version', v_struct.version));
        return jsonb_build_object('ok', true, 'generated', v_count);

    elsif v_op = 'set_invoice_payment_link' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'invoice_id')::uuid;
        v_url := nullif(btrim(coalesce(p_payload ->> 'payment_link_url', '')), '');
        if v_url is not null and (v_url !~ '^https://' or char_length(v_url) > 600) then raise exception 'invalid_link' using errcode = 'P0001'; end if;
        v_label := nullif(btrim(coalesce(p_payload ->> 'payment_link_label', '')), '');
        if v_label is not null and char_length(v_label) > 60 then raise exception 'invalid_label' using errcode = 'P0001'; end if;
        select * into v_inv from public.fee_invoices where id = v_id for update;
        if v_inv.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        v_reason := nullif(btrim(coalesce(p_payload ->> 'reason', '')), '');
        if char_length(coalesce(v_reason, '')) < 2 then raise exception 'reason_required' using errcode = 'P0001'; end if;
        v_note := v_inv.payment_link_url;
        update public.fee_invoices
        set payment_link_url = v_url, payment_link_label = v_label, updated_at = now()
        where id = v_id returning * into v_inv;
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, before, after, reason)
        values (p_actor_id, 'ADMIN', 'UPDATE_INVOICE_PAYMENT_LINK', 'fee_invoice', v_id::text,
                jsonb_build_object('payment_link_url', v_note),
                jsonb_build_object('payment_link_url', v_url), v_reason);
        return jsonb_build_object('ok', true, 'invoice', to_jsonb(v_inv));

    elsif v_op = 'record_payment' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_key := btrim(coalesce(p_payload ->> 'idempotency_key', ''));
        if char_length(v_key) < 6 or char_length(v_key) > 100 then raise exception 'idempotency_key_required' using errcode = 'P0001'; end if;
        select * into v_pay from public.fee_payments where idempotency_key = v_key;
        if v_pay.id is not null then
            select * into v_inv from public.fee_invoices where id = v_pay.invoice_id;
            return jsonb_build_object('ok', true, 'already_recorded', true, 'payment', to_jsonb(v_pay), 'invoice', to_jsonb(v_inv));
        end if;
        v_id := (p_payload ->> 'invoice_id')::uuid;
        select * into v_inv from public.fee_invoices where id = v_id for update;
        if v_inv.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_inv.status = 'CANCELLED' then raise exception 'invoice_cancelled' using errcode = 'P0001'; end if;
        v_amt := nullif(btrim(coalesce(p_payload ->> 'amount_paise', '')), '')::bigint;
        if v_amt is null or v_amt <= 0 then raise exception 'invalid_amount' using errcode = 'P0001'; end if;
        if v_amt > v_inv.balance_paise then raise exception 'exceeds_balance' using errcode = 'P0001'; end if;
        v_method := upper(btrim(coalesce(p_payload ->> 'method', '')));
        if v_method not in ('CASH', 'CHEQUE', 'DD', 'BANK_TRANSFER', 'UPI') then raise exception 'invalid_method' using errcode = 'P0001'; end if;
        v_audience := upper(coalesce(p_payload ->> 'mode', 'OFFLINE_COLLECTION'));
        if v_audience not in ('OFFLINE_COLLECTION', 'EXTERNAL_LINK') then raise exception 'invalid_mode' using errcode = 'P0001'; end if;
        if v_audience = 'EXTERNAL_LINK' and v_inv.payment_link_url is null then
            raise exception 'no_payment_link' using errcode = 'P0001';
        end if;
        v_refno := nullif(btrim(coalesce(p_payload ->> 'reference_no', '')), '');
        if v_refno is not null and char_length(v_refno) > 120 then raise exception 'reference_too_long' using errcode = 'P0001'; end if;
        v_note := nullif(btrim(coalesce(p_payload ->> 'note', '')), '');
        v_ref := null;
        if nullif(btrim(coalesce(p_payload ->> 'payment_reference_id', '')), '') is not null then
            select * into v_ref from public.payment_references
            where id = (p_payload ->> 'payment_reference_id')::uuid and invoice_id = v_inv.id for update;
            if v_ref.id is null then raise exception 'reference_not_found' using errcode = 'P0001'; end if;
        end if;
        v_n := app_private.next_counter('fee_receipt_' || v_year);
        insert into public.fee_payments (
            receipt_no, invoice_id, student_id, student_name, amount_paise, method, mode, reference_no,
            verified_by, status, paid_at, recorded_by, idempotency_key, note, receipt_snapshot
        ) values (
            'RCPT-' || v_year || '-' || lpad(v_n::text, 6, '0'), v_inv.id, v_inv.student_id, v_inv.student_name,
            v_amt, v_method, v_audience, v_refno, p_actor_id, 'SUCCESS',
            coalesce(nullif(btrim(coalesce(p_payload ->> 'paid_at', '')), '')::timestamptz, now()),
            p_actor_id, v_key, v_note,
            jsonb_build_object(
                'receipt_no', 'RCPT-' || v_year || '-' || lpad(v_n::text, 6, '0'),
                'invoice_no', v_inv.invoice_no, 'invoice_title', v_inv.title,
                'student_id', v_inv.student_id, 'student_name', v_inv.student_name,
                'roll_number', v_inv.roll_number, 'amount_paise', v_amt, 'method', v_method,
                'mode', v_audience, 'reference_no', v_refno, 'paid_at', now(),
                'invoice_total_paise', v_inv.total_paise, 'conceded_paise', v_inv.conceded_paise,
                'paid_before_paise', v_inv.paid_paise, 'balance_after_paise', v_inv.balance_paise - v_amt,
                'recorded_by_name', v_actor.name, 'currency', 'INR'
            )
        ) returning * into v_pay;
        update public.fee_invoices set paid_paise = paid_paise + v_amt, updated_at = now() where id = v_inv.id;
        select * into v_inv from app_private.recompute_invoice(v_inv.id);
        if v_ref.id is not null and v_ref.status = 'SUBMITTED' then
            update public.payment_references set status = 'VERIFIED', reviewed_by = p_actor_id, reviewed_at = now()
            where id = v_ref.id;
        end if;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where user_id = v_inv.student_id and ref_type = 'fee_invoice' and ref_id = v_inv.id::text
          and v_inv.balance_paise = 0;
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id)
        values (v_inv.student_id, 'FEE', 'Payment recorded', 'Receipt ' || v_pay.receipt_no || ' - ' ||
                v_inv.title || ' (' || v_pay.method || ')', 'fee_payment', v_pay.id::text);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'ADMIN', 'RECORD_FEE_PAYMENT', 'fee_payment', v_pay.id::text,
                jsonb_build_object('receipt_no', v_pay.receipt_no, 'invoice_id', v_inv.id, 'amount_paise', v_amt,
                                   'method', v_method, 'balance_paise', v_inv.balance_paise,
                                   'payment_reference_id', v_ref.id));
        return jsonb_build_object('ok', true, 'already_recorded', false, 'payment', to_jsonb(v_pay), 'invoice', to_jsonb(v_inv));

    elsif v_op = 'add_adjustment' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'invoice_id')::uuid;
        select * into v_inv from public.fee_invoices where id = v_id for update;
        if v_inv.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_inv.status = 'CANCELLED' then raise exception 'invoice_cancelled' using errcode = 'P0001'; end if;
        v_audience := upper(btrim(coalesce(p_payload ->> 'kind', '')));
        if v_audience not in ('CONCESSION', 'WAIVER', 'LATE_FEE', 'REFUND', 'REVERSAL', 'CORRECTION') then
            raise exception 'invalid_kind' using errcode = 'P0001';
        end if;
        v_amt := nullif(btrim(coalesce(p_payload ->> 'amount_paise', '')), '')::bigint;
        if v_amt is null then raise exception 'invalid_amount' using errcode = 'P0001'; end if;
        v_reason := btrim(coalesce(p_payload ->> 'reason', ''));
        if char_length(v_reason) < 2 or char_length(v_reason) > 500 then raise exception 'reason_required' using errcode = 'P0001'; end if;
        v_conc := null;
        if nullif(btrim(coalesce(p_payload ->> 'concession_id', '')), '') is not null then
            select * into v_conc from public.concessions where id = (p_payload ->> 'concession_id')::uuid;
            if v_conc.id is null then raise exception 'concession_not_found' using errcode = 'P0001'; end if;
        end if;

        if v_audience in ('CONCESSION', 'WAIVER') then
            if v_amt <= 0 then raise exception 'invalid_amount' using errcode = 'P0001'; end if;
            if v_amt > v_inv.balance_paise + 0 then
                -- concession can never exceed the remaining uninvoiced balance
                raise exception 'exceeds_balance' using errcode = 'P0001';
            end if;
            update public.fee_invoices
            set conceded_paise = conceded_paise + v_amt,
                concessions = concessions || jsonb_build_array(jsonb_build_object(
                    'kind', v_audience, 'concession_id', v_conc.id, 'code', v_conc.code, 'name', v_conc.name,
                    'amount_paise', v_amt, 'reason', v_reason, 'at', now(), 'by', v_actor.name))
            where id = v_inv.id;
        elsif v_audience = 'LATE_FEE' then
            if v_amt <= 0 then raise exception 'invalid_amount' using errcode = 'P0001'; end if;
            update public.fee_invoices set total_paise = total_paise + v_amt where id = v_inv.id;
        elsif v_audience in ('REFUND', 'REVERSAL') then
            if v_amt <= 0 then raise exception 'invalid_amount' using errcode = 'P0001'; end if;
            if v_amt > v_inv.paid_paise then raise exception 'exceeds_paid' using errcode = 'P0001'; end if;
            update public.fee_invoices set paid_paise = paid_paise - v_amt where id = v_inv.id;
            if v_audience = 'REVERSAL' then
                update public.fee_payments set status = 'REVERSED', updated_at = now()
                where id = (select id from public.fee_payments
                            where invoice_id = v_inv.id and status = 'SUCCESS'
                              and amount_paise = v_amt order by paid_at desc limit 1);
            end if;
        else -- CORRECTION: signed amount adjusts total
            if v_amt = 0 or v_inv.total_paise + v_amt < 0 then raise exception 'invalid_amount' using errcode = 'P0001'; end if;
            update public.fee_invoices set total_paise = total_paise + v_amt where id = v_inv.id;
        end if;
        insert into public.fee_adjustments (invoice_id, student_id, kind, concession_id, amount_paise, reason, approved_by)
        values (v_inv.id, v_inv.student_id, v_audience, v_conc.id, v_amt, v_reason, p_actor_id)
        returning * into v_adj;
        select * into v_inv from app_private.recompute_invoice(v_inv.id);
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id)
        values (v_inv.student_id, 'FEE', 'Invoice updated', v_inv.title || ' - ' || v_audience || ' ' || v_reason,
                'fee_invoice', v_inv.id::text);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after, reason)
        values (p_actor_id, 'ADMIN', 'ADD_FEE_ADJUSTMENT', 'fee_adjustment', v_adj.id::text,
                jsonb_build_object('invoice_id', v_inv.id, 'kind', v_audience, 'amount_paise', v_amt,
                                   'total_paise', v_inv.total_paise, 'conceded_paise', v_inv.conceded_paise,
                                   'balance_paise', v_inv.balance_paise, 'status', v_inv.status), v_reason);
        return jsonb_build_object('ok', true, 'adjustment', to_jsonb(v_adj), 'invoice', to_jsonb(v_inv));

    elsif v_op = 'cancel_invoice' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'invoice_id')::uuid;
        v_reason := btrim(coalesce(p_payload ->> 'reason', ''));
        if char_length(v_reason) < 2 then raise exception 'reason_required' using errcode = 'P0001'; end if;
        select * into v_inv from public.fee_invoices where id = v_id for update;
        if v_inv.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_inv.paid_paise > 0 then raise exception 'cannot_cancel_paid' using errcode = 'P0001'; end if;
        if v_inv.status = 'CANCELLED' then return jsonb_build_object('ok', true, 'invoice', to_jsonb(v_inv)); end if;
        update public.fee_invoices set status = 'CANCELLED', updated_at = now() where id = v_id returning * into v_inv;
        update public.notifications set action_completed_at = coalesce(action_completed_at, now())
        where ref_type = 'fee_invoice' and ref_id = v_id::text;
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id)
        values (v_inv.student_id, 'FEE', 'Invoice cancelled', v_inv.title || ' - ' || v_reason, 'fee_invoice', v_id::text);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after, reason)
        values (p_actor_id, 'ADMIN', 'CANCEL_FEE_INVOICE', 'fee_invoice', v_id::text,
                jsonb_build_object('status', 'CANCELLED'), v_reason);
        return jsonb_build_object('ok', true, 'invoice', to_jsonb(v_inv));

    elsif v_op = 'review_payment_reference' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'reference_id')::uuid;
        select * into v_ref from public.payment_references where id = v_id for update;
        if v_ref.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_ref.status <> 'SUBMITTED' then raise exception 'already_reviewed' using errcode = 'P0001'; end if;
        v_audience := upper(btrim(coalesce(p_payload ->> 'decision', '')));
        if v_audience not in ('VERIFIED', 'REJECTED') then raise exception 'invalid_decision' using errcode = 'P0001'; end if;
        v_note := nullif(btrim(coalesce(p_payload ->> 'note', '')), '');
        update public.payment_references
        set status = v_audience, reviewed_by = p_actor_id, reviewed_at = now()
        where id = v_id returning * into v_ref;
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id)
        values (v_ref.student_id, 'FEE', 'Payment reference ' || lower(v_audience),
                'Reference ' || v_ref.reference_no || coalesce(' - ' || v_note, ''),
                'payment_reference', v_id::text);
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after, reason)
        values (p_actor_id, 'ADMIN', 'REVIEW_PAYMENT_REFERENCE', 'payment_reference', v_id::text,
                jsonb_build_object('status', v_audience, 'invoice_id', v_ref.invoice_id), v_note);
        return jsonb_build_object('ok', true, 'reference', to_jsonb(v_ref));

    -- =====================================================================
    -- Student: submit payment reference; read own overview
    -- =====================================================================
    elsif v_op = 'submit_payment_reference' then
        if v_actor.role <> 'STUDENT' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        v_id := (p_payload ->> 'invoice_id')::uuid;
        select * into v_inv from public.fee_invoices where id = v_id and student_id = p_actor_id;
        if v_inv.id is null then raise exception 'not_found' using errcode = 'P0001'; end if;
        if v_inv.status in ('PAID', 'CANCELLED') then raise exception 'invoice_closed' using errcode = 'P0001'; end if;
        v_amt := nullif(btrim(coalesce(p_payload ->> 'amount_paise', '')), '')::bigint;
        if v_amt is null or v_amt <= 0 then raise exception 'invalid_amount' using errcode = 'P0001'; end if;
        if v_amt > v_inv.balance_paise then raise exception 'exceeds_balance' using errcode = 'P0001'; end if;
        v_refno := btrim(coalesce(p_payload ->> 'reference_no', ''));
        if char_length(v_refno) < 3 or char_length(v_refno) > 120 then raise exception 'reference_required' using errcode = 'P0001'; end if;
        v_note := nullif(btrim(coalesce(p_payload ->> 'note', '')), '');
        if v_note is not null and char_length(v_note) > 300 then raise exception 'note_too_long' using errcode = 'P0001'; end if;
        select count(*) into v_count from public.payment_references
        where student_id = p_actor_id and status = 'SUBMITTED' and submitted_at > now() - interval '1 day';
        if v_count >= 10 then raise exception 'rate_limited' using errcode = 'P0001'; end if;
        insert into public.payment_references (invoice_id, student_id, amount_paise, reference_no, note)
        values (v_inv.id, p_actor_id, v_amt, v_refno, v_note) returning * into v_ref;
        insert into public.notifications (user_id, type, title, body, ref_type, ref_id, action_required)
        select u.id, 'FEE', 'Payment reference awaiting verification',
               v_actor.name || ' - ' || v_ref.reference_no || ' (' || v_inv.invoice_no || ')',
               'payment_reference', v_ref.id::text, true
        from public.users u where u.role = 'ADMIN' and u.active and u.status = 'ACTIVE';
        insert into public.audit_logs (actor_id, actor_role, action, entity_type, entity_id, after)
        values (p_actor_id, 'STUDENT', 'SUBMIT_PAYMENT_REFERENCE', 'payment_reference', v_ref.id::text,
                jsonb_build_object('invoice_id', v_inv.id, 'amount_paise', v_amt));
        return jsonb_build_object('ok', true, 'reference', to_jsonb(v_ref));

    elsif v_op = 'student_overview' then
        if v_actor.role <> 'STUDENT' then raise exception 'forbidden' using errcode = 'P0001'; end if;
        return jsonb_build_object(
            'ok', true,
            'invoices', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.created_at desc) from (
                    select i.* from public.fee_invoices i where i.student_id = p_actor_id
                    order by i.created_at desc limit 60
                ) t
            ), '[]'::jsonb),
            'payments', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.paid_at desc) from (
                    select p.* from public.fee_payments p where p.student_id = p_actor_id
                    order by p.paid_at desc limit 60
                ) t
            ), '[]'::jsonb),
            'references', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.submitted_at desc) from (
                    select r.* from public.payment_references r where r.student_id = p_actor_id
                    order by r.submitted_at desc limit 40
                ) t
            ), '[]'::jsonb)
        );

    elsif v_op = 'admin_overview' then
        if not (v_actor.role = 'ADMIN') then raise exception 'forbidden' using errcode = 'P0001'; end if;
        return jsonb_build_object(
            'ok', true,
            'summary', (
                select jsonb_build_object(
                    'invoices', count(*),
                    'unpaid', count(*) filter (where status = 'UNPAID'),
                    'partial', count(*) filter (where status = 'PARTIAL'),
                    'paid', count(*) filter (where status = 'PAID'),
                    'invoiced_paise', coalesce(sum(total_paise) filter (where status <> 'CANCELLED'), 0),
                    'conceded_paise', coalesce(sum(conceded_paise) filter (where status <> 'CANCELLED'), 0),
                    'collected_paise', coalesce(sum(paid_paise) filter (where status <> 'CANCELLED'), 0),
                    'outstanding_paise', coalesce(sum(balance_paise) filter (where status <> 'CANCELLED'), 0)
                ) from public.fee_invoices
            ),
            'references', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.submitted_at desc) from (
                    select r.*, i.invoice_no, i.title as invoice_title, u.name as student_name
                    from public.payment_references r
                    join public.fee_invoices i on i.id = r.invoice_id
                    join public.users u on u.id = r.student_id
                    order by r.submitted_at desc limit 60
                ) t
            ), '[]'::jsonb),
            'recent_payments', coalesce((
                select jsonb_agg(to_jsonb(t) order by t.paid_at desc) from (
                    select p.* from public.fee_payments p order by p.paid_at desc limit 40
                ) t
            ), '[]'::jsonb)
        );
    end if;

    raise exception 'unknown_op' using errcode = 'P0001';
end;
$$;
revoke all on function public.api_fees(uuid, jsonb) from public, anon, authenticated;
grant execute on function public.api_fees(uuid, jsonb) to service_role;
