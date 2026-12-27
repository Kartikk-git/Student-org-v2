# Supabase Setup & Shipping Guide (ClassNest)

> Status: setup guide and as-built notes for this repository (revised 2026-12-27). The dev project
> (`classnest-dev` Free plan) is wired through `local.properties`; migrations `0001`+`0002` are
> applied, the four Phase 1 Edge Functions are deployed (ACTIVE v1), Confirm email is OFF, and
> student registration was end-to-end smoke-tested, and the first administrator was bootstrapped
> (2026-12-27; credentials are deliberately not recorded here). Still remaining: rotate any
> exposed secret. The prod project does not exist yet.
> Settings, limits and version pins below were checked against Supabase's pricing/limits docs and
> Maven Central on 2026-12-27; re-check them before starting, because hosted plans change.
>
> **No billing card is needed.** ClassNest uses the Supabase **Free** plan for the pilot, with an
> optional free FCM (Firebase Spark) push sender added later. You do not need Firebase Auth,
> Firestore, Cloud Functions or Firebase Storage.

Companion design: [`INSTITUTION_PLATFORM_DESIGN.md`](INSTITUTION_PLATFORM_DESIGN.md).

---

## 0. Supabase in plain English (start here)

Supabase is **a rented backend for apps**. You do not install or run a server. You create a
project on their website, and they host the pieces below. On the Free plan you can have **two
active projects** (one for development, one for production) and you do **not** enter card details.

For ClassNest, each Supabase piece has one simple job:

| Supabase piece | Plain-English job | Used for |
|---|---|---|
| **Supabase Auth** | The gatekeeper that checks ID cards | Student/teacher/admin email + password login, JWTs, password reset, account disable |
| **PostgreSQL database** | The secure shared record room | Users, subjects, attendance, notes, fees, approvals, notifications — all tables |
| **Row Level Security (RLS)** | The rulebook on every table/door | "A student may read only their own fees", "a teacher sees only assigned classes", "nobody writes official records directly" |
| **Edge Functions** | Trusted office staff behind the counter | Sensitive actions: approve registration, start/rotate QR session, mark attendance, record a verified payment, publish a poll, send push |
| **Storage** | A locked filing cabinet with temporary passes | Leave documents, note/announcement attachments, optional receipts — private buckets with short-lived signed links |
| **Realtime** | An intercom while the app is open | In-app notifications, live attendance counts, new notes/announcements without refreshing |
| **Supabase Cron (`pg_cron`)** | A timer inside the database | Auto-close stale attendance sessions, close polls, send poll reminders, clean up expired study timers |

**Where ClassNest stands:** the `classnest-dev` project already exists on the Free plan and its URL
and publishable key are in the gitignored `local.properties`; the Phase 1 Android code and the SQL /
Edge Function sources in `supabase/` are written and **applied to the dev project (2026-12-27)**:
migrations `0001` + `0002` were run via the Management API (tables `users`, `registration_requests`,
`admission_enquiries`, `audit_logs`, all with RLS enabled; the five registration/admission RPCs;
five private Storage buckets), the four Phase 1 Edge Functions were deployed with the Supabase CLI
(all ACTIVE v1), and **Confirm email was turned off** (`mailer_autoconfirm: true` via
`PATCH /v1/projects/<ref>/config/auth`). Student registration was smoke-tested end to end
(sign-up -> `register-student` -> PENDING `public.users` + `registration_requests` rows, then
cleaned up). Because the SQL was applied over the Management API rather than `supabase db push`,
the CLI migration-history table has no rows for `0001`/`0002`; if this project later moves to
CLI-driven migrations, repair the history first or keep applying SQL the same way. The first
administrator was bootstrapped on 2026-12-27 (Auth user + ADMIN/ACTIVE `public.users` row;
credentials are deliberately not recorded in this repo). **Still to do by you:** revoke setup
tokens when finished with them, and rotate any server secret key that was ever exposed.
Create `classnest-prod` only
before the real pilot. You
still need a password manager and two-factor authentication on your Supabase/GitHub/Google accounts.
If a server secret key was ever exposed outside the Supabase dashboard, rotate it first — the app
never needs it (only the Edge Functions receive it from Supabase at runtime).

### Honest limits of the free plan (as checked on 2026-12-27)

| Limit | Free plan | What it means for ClassNest |
|---|---|---|
| Active projects | **2** | `classnest-dev` + `classnest-prod`; pause dev when not needed |
| Users | 50,000 monthly active users | More than enough for a department/college pilot |
| Database size | **500 MB** | Fine for a pilot; not years of whole-college attendance without archiving/upgrading |
| File storage | **1 GB** | Keep attachment caps strict (5–10 MB); generated PDF receipts optional |
| Egress / cached egress | 5 GB / 5 GB | Avoid sending large attachments in list responses |
| Edge Function calls | **500,000 / month** | Each action (attendance scan, fee payment record, publish poll) is one invocation; 500k is ample for a pilot |
| Edge Function runtime | 150 s wall clock, **2 s CPU** per worker | Keep functions thin: validate, then do real work in one Postgres transaction/RPC. No video/image processing in functions |
| Edge Functions per project | 100 | Plenty |
| Realtime | 2M messages/month, 200 concurrent connections | Use Realtime only for per-user notifications and the live session attendance count |
| Automatic backups | **None** | Take manual encrypted exports before milestones and before the pilot |
| Inactivity | Free project **pauses after 7 days without activity** | Unpause from the dashboard before a demo; use the app weekly during the pilot |
| Built-in Auth email | **2 emails/hour** (combined signup/recovery endpoints); custom SMTP removes this and is recommended for a real pilot | For a tiny pilot, disable "Confirm email" (admin approval still gates access) or configure free/paid SMTP. New free projects created on/after 2026-06-03 cannot edit email templates while using built-in email |
| Support / logs | Community support; short log retention | Review logs after tests; use an error reporter for the app |

If the institution adopts ClassNest formally later, move to Pro (requires a card) or self-host;
do not add a card just for this pilot.

---

## 1. Firebase features → Supabase equivalents

Almost everything Firebase Spark could **not** do is available on Supabase's free plan:

| Capability | Firebase plan we discussed | Supabase equivalent | Available now without a card? |
|---|---|---|---|
| Email/password accounts, JWT sessions, password reset | Firebase Auth (Spark) | Supabase Auth | Yes |
| Shared relational database + transactions | Firestore (Spark) | PostgreSQL | Yes |
| Live in-app updates | Firestore listeners | PostgREST reads + Supabase Realtime (Postgres Changes/Broadcast) | Yes |
| Per-row access rules | Firestore/Storage security rules | Postgres RLS + grants; Storage access policies | Yes |
| Trusted server code for approvals, QR validation, fees, polls, fan-out | Cloud Functions (**required Blaze + card**) | **Edge Functions** (TypeScript/Deno) + Postgres RPCs | **Yes — 500k calls/month** |
| File uploads/attachments | Cloud Storage (**Blaze/card** for project setup/practical use) | **Supabase Storage** private buckets + signed URLs | **Yes — 1 GB** |
| Scheduled jobs | Cloud Scheduler/Functions (Blaze) | **Supabase Cron / `pg_cron`** + `pg_net` | Yes |
| Phone notifications when app is closed | FCM (Spark if no Functions) | FCM HTTP v1 (still free, Spark, no card) or another push provider, called from an Edge Function | Yes, optional; add after in-app notifications |
| App attestation ("App Check") | Firebase App Check | **No exact equivalent.** Use JWT + RLS + server validation + rate limits + CAPTCHA on Auth; optionally add Play Integrity verification later | Partial |
| Local emulator | Firebase Emulator Suite | Supabase CLI local stack (needs Docker Desktop) **or** use the cloud `classnest-dev` project | Yes (cloud dev project) |
| Crash reporting / analytics | Firebase Crashlytics (free) | Not included; use Crashlytics/Sentry free tier if needed | Optional add-on |

**Bottom line:** yes — the server functions, file storage, secure approvals, QR validation, fee
receipts, realtime notifications and polls that Firebase Spark could not support are supported by
Supabase's free plan. ClassNest is not using Firebase Auth/Firestore/Functions/Storage at all;
Firebase may appear later **only as an optional push delivery pipe** (FCM), never as the database
or the authority.

---

## 2. Target architecture

```
Android app (ClassNest)
  ├─ Self mode: Room only, no Supabase calls
  └─ Organization mode:
        ├─ Supabase Auth  ── login → JWT
        ├─ PostgREST      ── scoped SELECTs, protected by RLS (no direct writes to official tables)
        ├─ Edge Functions ── ALL sensitive writes: validate JWT → read public.users → check role/scope
        │                         └─ Postgres transaction / RPC → audit row → optional push
        ├─ Storage        ── Edge Function issues short-lived signed upload/download URLs
        └─ Realtime       ── own notifications / poll actions / live session present count
Postgres (Supabase)
  ├─ public.* tables (RLS enabled, deny-by-default)
  ├─ app_private.* helpers (STABLE SECURITY DEFINER, not exposed via API)
  ├─ pg_cron jobs for session/poll/timer housekeeping
  └─ private storage buckets

Optional later: Edge Function → FCM HTTP v1 (Google service account key in function secrets)
                              or OneSignal → phone push. In-app notifications work before this.
```

Golden rules:

- The Android app ships only the **Project URL** and **publishable key** (`sb_publishable_...`).
  It never ships the **secret key** (`sb_secret_...`; older projects/docs call the equivalent
  `service_role`) or the database password.
- Clients read allowed rows through RLS; **all** official writes go through Edge Functions or
  reviewed security-definer RPCs.
- The JWT tells us *who is signed in*; the `public.users` row tells us *whether they are active
  and what role they have*. Edge Functions check both every time.

---

## 3. Decisions to lock before creating projects

1. **Package name stays `com.kartik.studentorganizer`** (only you have used the app; existing
   installs upgrade cleanly). Display name is **ClassNest**.
2. **Two projects from day one:** `classnest-dev` (testing, demos, experiments) and
   `classnest-prod` (real data). Never point a debug/dev build at prod. Free plan allows exactly
   two active projects.
3. **Region:** for an Indian institution choose **Mumbai (`ap-south-1`)** if offered in the
   project-creation form. Region cannot be changed in place later; changing it means creating a
   new project and migrating. Confirm current region list and data-residency terms.
4. **Owner accounts and credentials:** use an institution-owned email address for the Supabase
   organisation, enable 2FA on that email and on Supabase/GitHub, and store the database
   password in a password manager. The database password is for you/CLI/Edge Functions, **not**
   the Android app.
5. **Plan:** choose **Free**; do not add a card. Do not enable paid add-ons. If Supabase asks for
   card details unexpectedly, stop and check you selected the Free plan/organisation.
6. **Email policy:** decide before sharing the app with testers:
   - **Tiny pilot (≤ a few accounts, no email confirmations needed):** turn **Confirm email** off.
     Students still cannot read any institution data until an admin approves them, so approval
     is the real gate. Password resets either use the limited built-in email or an admin-assisted
     reset.
   - **Real pilot with password resets/confirmations:** configure custom SMTP (e.g. an email
     provider's transactional SMTP) before inviting many users. New free projects using built-in
     email cannot edit email templates and are limited to about 2 auth emails/hour.
7. **Data protection:** the institution is likely a data fiduciary under India's DPDP Act, 2023.
   Get sign-off on notice/consent, retention, staff access to leave documents, and who owns the
   Supabase organisation.

---

## 4. Create projects and collect the two public values

Do this once for **dev** and later again for **prod**.

1. Go to <https://supabase.com/dashboard> and sign in (GitHub or email). Create an organisation
   owned by the institution's email.
2. Click **New project**.
   - **Name:** `classnest-dev`
   - **Database password:** generate a long random password and save it in your password manager.
   - **Region:** Mumbai (`ap-south-1`) for India, if listed.
   - **Plan:** Free.
   - Do **not** enter card details anywhere.
3. Wait for the project to finish provisioning (a minute or two).
4. Open the project → **Project Settings → API Keys** (or the **Connect** button).
   Copy:
   - **Project URL:** `https://<project-ref>.supabase.co`
   - **Publishable key:** starts with `sb_publishable_...` (older projects label this the
     "anon" key; either works for the Android app).
5. Also visible on the API Keys page is a **Secret key** (`sb_secret_...`, or the legacy
   `service_role` key). Never copy a secret key into the app, `local.properties` for the Android
   build, a screenshot or a chat. It belongs only in Edge Function secrets/server-side tooling.
   - A secret key bypasses every RLS rule. Treat it like the master key to the database.
6. Repeat for `classnest-prod` when you are ready for real data. For now, only dev is needed.

Keep a small local note (not committed) of project refs, e.g. `classnest-dev` → `abcd...`.

---

## 5. Configure Supabase Auth

In the `classnest-dev` dashboard:

1. **Authentication → Providers → Email:** enabled. Keep password sign-in enabled.
2. **Confirm email:**
   - Small pilot: turn **Confirm email** off. When a student signs up with email/password, the
     account is immediately confirmed by Supabase Auth; our Edge Function then creates the
     `PENDING` public user and **admin approval** is still required before any data is visible.
     This avoids the built-in 2-emails/hour bottleneck and is acceptable for a controlled pilot
     with admin verification.
   - Larger/real pilot: configure **Authentication → Emails → SMTP Settings** with your own
     SMTP provider, then turn Confirm email on. Also check the sender/URL configuration.
3. **URL configuration / deep links:**
   - Register the custom scheme `classnest://login-callback` in **Additional Redirect URLs**
     (mobile deep link for password reset and, when email confirmation is enabled, sign-up
     confirmation). The Android manifest declares the same scheme + host; `MainActivity` hands
     incoming intents to `AppContainer.handleAuthDeepLink`, which validates the implicit-flow
     session with Supabase before importing it (Organization mode only - Self ignores the link
     without building the client or making a network call).
   - **Check the live setting:** `GET <project>/auth/v1/settings` reports `mailer_autoconfirm`.
     It is `true` when Confirm email is off. A `false` value means confirmation e-mails are
     required, so `register-student` cannot run right after sign-up - turn **Confirm email** off
     before testing registration. (`classnest-dev` was switched to `true` during setup on
     2026-12-27 via Management API `PATCH /v1/projects/<ref>/config/auth` with
     `{"mailer_autoconfirm": true}`.)
4. **Password settings:** minimum length 8 or more; require a mix if the institution wants it.
   (Leaked-password protection is listed as a Pro feature in the current pricing table; do not
   rely on it for the pilot.)
5. **Rate limits and CAPTCHA:** leave Auth rate limits at defaults for the pilot; enable
   hCaptcha/Turnstile on signup/login before public distribution if fake signups appear.
6. **Staff accounts are not self-registered.** Admin accounts are bootstrapped by hand (below);
   teacher accounts are created by an admin through an Edge Function using the Auth Admin API.
   Student registration is the only self-signup path and starts as `PENDING`.

### Bootstrap the first administrator

1. In **Authentication → Users**, click **Add user → Create new user**. Enter the institution
   admin's email and a strong password. Enable **Auto Confirm User** (so no confirmation email is
   needed). Create the user.
2. Copy the new user's **UID**.
3. Open **SQL Editor** and run the bootstrap SQL from Section 6.4 after you have created the
   starter schema. It inserts/updates `public.users` with `role = 'ADMIN'`, `active = true`,
   `status = 'ACTIVE'`.

The app never contains a hard-coded admin. The first admin comes from the dashboard + SQL.

---

## 6. Database: migrations, starter RLS and first admin

### 6.1 What lives in the repository

```
supabase/
  config.toml                  # CLI project config (`project_id = "classnest"`)
  migrations/
    0001_identity_and_audit.sql
    0002_registration_and_admissions.sql
    0003_academic_structure.sql   # later phase
    ...
  functions/
    _shared/
      auth.ts                  # verify JWT, load active public.users row
      response.ts              # JSON responses, input helpers, error envelope
      rpc.ts                   # Postgres RPC error-code matching
    register-student/
      index.ts
    approve-student/
      index.ts
    reject-student/
      index.ts
    raise-admission-enquiry/
      index.ts
    ...
```

Never edit production tables by hand without a matching migration file. Use the SQL Editor for
quick experiments on dev, then save the final SQL as a migration.

### 6.2 Supabase CLI on this machine

Node/npm are installed (Node 24, npm 11), so use `npx supabase` without a global install:

```powershell
npx supabase --version
npx supabase login
npx supabase link --project-ref <classnest-dev-ref>
```

- `npx supabase init` creates `supabase/config.toml` in the repo.
- `npx supabase db push` applies files in `supabase/migrations/` to the linked project.
- `npx supabase functions deploy <function-name>` deploys one Edge Function.
- **Docker Desktop is not installed on this machine.** The full local Supabase stack
  (`npx supabase start`) needs Docker. That is optional: for now test against the cloud
  `classnest-dev` project. Never run experiments against `classnest-prod`.

If you prefer the dashboard: each migration file can be pasted into **SQL Editor → New query**
and run once, in order, but keep the file in the repo as the source of truth.

### 6.3 Starter migration: `0001_identity_and_audit.sql`

The source of truth is [`supabase/migrations/0001_identity_and_audit.sql`](../supabase/migrations/0001_identity_and_audit.sql).
Apply it first, then [`0002_registration_and_admissions.sql`](../supabase/migrations/0002_registration_and_admissions.sql).
Between them they create:

- `app_private.current_app_role()` — a `security definer` helper (empty `search_path`) that returns the
  caller's role only when their `public.users` row is `active = true` and `status = 'ACTIVE'`.
- `public.users` — one row per Auth user, the authority for role + active/status. RLS lets a user read
  only their own row (whatever the status) and active admins read all rows; all client writes are
  revoked and there are no INSERT/UPDATE/DELETE policies.
- `public.audit_logs` — append-only; written by service-role RPCs/Edge Functions, readable by active
  admins only.
- Private Storage buckets (`leave-docs`, `note-attachments`, `announcement-attachments`,
  `fee-receipts`, `offline-sheets`) with no client `storage.objects` policies (signed URLs through
  Edge Functions only).
- `public.registration_requests` (student reads own, admin reads all) and `public.admission_enquiries`
  (admin reads all; linked students only get limited status through
  `get_my_admission_enquiry_status()`).
- Service-role-only RPCs for atomic registration/approval: `register_student_account`,
  `approve_student_registration`, `reject_student_registration`, `raise_admission_enquiry`. Execute is
  revoked from `anon`/`authenticated`, so the Android app cannot call them directly.

**Pattern for every later table:** `enable row level security`, `revoke all ... from anon,
authenticated`, `grant select` only where needed, and write explicit policies such as
`student_id = (select auth.uid())`, `app_private.current_app_role() = 'ADMIN'`, or an
`exists (...)` check for teacher assignment. There are **no** client INSERT/UPDATE/DELETE
policies for official tables. Edge Functions use the server-side secret-key client, so they
bypass RLS and must re-check authorisation themselves.

### 6.4 Bootstrap SQL for the first admin

After creating the admin user in **Authentication → Users → Add user** (Section 5):

```sql
insert into public.users (id, role, active, status, name, email)
select id, 'ADMIN', true, 'ACTIVE', 'Institution Admin', email
from auth.users
where email = 'admin@your-institution.example'
on conflict (id) do update
set role = 'ADMIN',
    active = true,
    status = 'ACTIVE',
    name = excluded.name,
    email = excluded.email,
    updated_at = now();
```

If 0 rows are affected, the email does not match an Auth user — check **Authentication → Users**.

### 6.5 Verify RLS immediately (after applying the SQL)

From PowerShell, sign in as a test user and query the REST API. Never put real passwords in
scripts or shell history for production.

```powershell
$base = "https://<classnest-dev-ref>.supabase.co"
$key  = "<sb_publishable_dev_key>"

# 1. Sign in (use a throwaway dev user)
$session = Invoke-RestMethod -Method Post `
  -Uri "$base/auth/v1/token?grant_type=password" `
  -Headers @{ apikey = $key } -ContentType "application/json" `
  -Body '{"email":"student-test@example.com","password":"<dev password>"}'
$token = $session.access_token

# 2. Read users: should return only this user's own row, never other users
Invoke-RestMethod -Uri "$base/rest/v1/users?select=id,role,status,name,email" `
  -Headers @{ apikey = $key; Authorization = "Bearer $token" }

# 3. Anonymous read without a user token must fail (401/403), not return rows
Invoke-RestMethod -Uri "$base/rest/v1/users?select=*" -Headers @{ apikey = $key }

# 4. Direct client write must fail (401/403) even with a valid user token
Invoke-RestMethod -Method Patch -Uri "$base/rest/v1/users?id=eq.<user-uuid>" `
  -Headers @{ apikey = $key; Authorization = "Bearer $token"; Prefer = "return=representation" } `
  -ContentType "application/json" -Body '{"role":"ADMIN","active":true,"status":"ACTIVE"}'
```

Expected: step 2 returns one row (or an empty array if the row is not inserted yet); step 3 and
step 4 fail with permission errors. If step 3/4 succeed, **stop** and fix grants/policies before
continuing.

---

## 7. Edge Functions: the trusted office counter

Every sensitive action gets one function with one clear job. **Implemented in Phase 1** (in
`supabase/functions/`): `register-student`, `approve-student`, `reject-student`,
`raise-admission-enquiry`. Shared code lives in `functions/_shared/` (`auth.ts`, `response.ts`,
`rpc.ts`). Remaining function names are the planned later-phase surface:

| Area | Edge Functions |
|---|---|
| Identity/registration | **Implemented:** `register-student`, `approve-student`, `reject-student`, `raise-admission-enquiry` · Planned: `provision-teacher`, `set-user-active`, a broader `manage-admission-enquiry` (status/notes updates) |
| Academics | `save-academic-setup`, `publish-subject`, `create-offering`, `assign-teacher`, `enrol-student`, `sync-student-courses` |
| QR attendance | `start-attendance-session`, `rotate-attendance-qr`, `mark-attendance`, `manual-attendance`, `close-attendance-session` |
| Offline verification | `submit-offline-attendance`, `resolve-reconciliation`, `correct-final-attendance` |
| Staff | `punch-staff`, `submit-leave-request`, `decide-leave-request`, `submit-regularization`, `decide-regularization` |
| Notes/self-study | `publish-note`, `retract-note`, `request-note-share`, `respond-note-share`, `start-study-session`, `end-study-session`, `add-manual-study-session` |
| Fees | `save-fee-setup`, `generate-invoices`, `set-invoice-payment-link`, `submit-payment-reference`, `record-fee-payment`, `issue-fee-receipt`, `record-fee-adjustment` |
| Communications | `publish-announcement`, `send-direct-message`, `create-poll`, `respond-to-poll`, `close-poll`, `sync-device`, `send-push` |

### 7.1 Shared helpers (`functions/_shared/`)

The source of truth is [`supabase/functions/_shared/auth.ts`](../supabase/functions/_shared/auth.ts),
[`response.ts`](../supabase/functions/_shared/response.ts) and
[`rpc.ts`](../supabase/functions/_shared/rpc.ts):

- `serviceClient()` builds a server-only `npm:@supabase/supabase-js@2` client from the injected
  `SUPABASE_URL` and the server secret (`SUPABASE_SECRET_KEYS.default`, falling back to
  `SUPABASE_SERVICE_ROLE_KEY`). It is only ever used inside Edge Functions.
- `requireAuthUser(req, admin)` validates the `Authorization: Bearer <jwt>` token with
  `admin.auth.getUser(token)` and returns the Auth `id`/`email`. Used by `register-student` where
  the caller is signed up but not yet an active `public.users` row.
- `requireActiveUser(req, admin, roles?)` builds on it and loads the caller's `public.users` row
  through the service client: missing row → 403 `NO_APP_ACCOUNT`, not active/ACTIVE → 403
  `ACCOUNT_NOT_ACTIVE`, role not in `roles` → 403 `FORBIDDEN`.
- `response.ts` provides `jsonResponse`, `errorResponse`, `handleError` (consistent
  `{ "error": "CODE", "message": "safe human message" }` envelope, never leaks SQL errors or
  secrets), `readJsonObject`, `isUuid`, `optionalTrimmed`, `normalizeEmail`,
  `parseOptionalTimestamp` and `methodNotAllowed` (POST only).
- `rpc.ts` matches Postgres RPC errors by text (`hasRpcCode`, `isSchemaMissingError`) so a missing
  migration becomes a clear `DATABASE_NOT_INITIALIZED` message instead of raw PostgREST details.
- Each function calls one `service_role`-only Postgres RPC from
  `0002_registration_and_admissions.sql` for the atomic write + audit row.

Rules that go with it:

- This helper uses `npm:@supabase/supabase-js@2` and the server-injected Supabase URL/secret key.
  Supabase also offers an official `npm:@supabase/server@1` `withSupabase({ auth: "user" }, ...)`
  wrapper as an alternative; whichever you use, still load and check the caller's
  `public.users` row for active state and role.
- The **JWT subject** (`authData.user.id`) decides who the caller is. Never accept a `user_id`,
  `role`, `active` or `student_id` from the request body as proof of identity.
- For pending student registration (`register-student`), accept a signed-in Auth user but do not
  require an ACTIVE `public.users` row; create/return the `PENDING` row idempotently.
- Use a **single Postgres RPC/transaction** for multi-table invariants: QR scan
  (`attendance_records` unique + session counter + audit), fee payment (payment + invoice balance
  + receipt counter + audit), leave approval (request + ledger/balance + audit), poll response
  (one per user + counts). The RPC is `security definer`, lives in `public` (or is invoked with
  the service client), has `search_path = ''`, and is not executable by `anon`/`authenticated`
  if only Edge Functions call it. Alternatively wrap SQL in one service-role call that runs as a
  single database function. Avoid several separate network calls that can half-succeed.
- Check the Edge Function's method, parse JSON safely, validate enums/ranges/URLs (`https://`
  only for payment links), enforce ownership/assignment via database queries, then write an
  `audit_logs` row.
- Return consistent JSON: `{ "error": "CODE", "message": "safe human message" }` with 400/401/
  403/404/409/429/500 status codes. Do not leak SQL errors or secrets.
- Edge Functions have a **2-second CPU limit** and 150-second wall-clock limit on Free. Keep the
  code lightweight; let Postgres do heavy joins/aggregations. Long fan-out/push work should be
  batched or queued in a database table processed by a short function/cron.
- Every function is deployed with JWT verification at the gateway by default; keep that on.
  Still call `requireActiveUser` inside, because a valid JWT is not the same as an active,
  authorised account.

### 7.2 Minimal function shape

```ts
import { HttpError, requireActiveUser, serviceClient } from "../_shared/auth.ts";

const admin = serviceClient();

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return Response.json({ error: "METHOD_NOT_ALLOWED" }, { status: 405 });
  }
  try {
    const actor = await requireActiveUser(req, admin, ["ADMIN"]);
    const body = await req.json().catch(() => null);
    // Validate body fields, call a Postgres RPC transaction, write audit log...
    return Response.json({ ok: true, actor: actor.id });
  } catch (err) {
    if (err instanceof HttpError) {
      return Response.json({ error: err.code, message: err.message }, { status: err.status });
    }
    console.error("unexpected function error", err);
    return Response.json({ error: "INTERNAL" }, { status: 500 });
  }
});
```

Deploy the Phase 1 functions (repeat `functions deploy` per name; or deploy all at once with
`npx supabase functions deploy` once linked):

```powershell
npx supabase functions deploy register-student --project-ref <classnest-dev-ref>
npx supabase functions deploy approve-student --project-ref <classnest-dev-ref>
npx supabase functions deploy reject-student --project-ref <classnest-dev-ref>
npx supabase functions deploy raise-admission-enquiry --project-ref <classnest-dev-ref>
```

Keep the default JWT verification on. `register-student` is called with the newly signed-up
student's JWT and `approve-student` / `reject-student` / `raise-admission-enquiry` require an ACTIVE
`ADMIN` row. Each calls a service-role-only Postgres RPC in `0002_registration_and_admissions.sql`
for the atomic write + audit row; apply the migrations **before** deploying the functions.

Server secrets (push service-account JSON, SMTP keys, external API tokens) are set with
`npx supabase secrets set NAME=value` (or `--env-file`) or in the dashboard's Edge Function
Secrets page; names may not start with `SUPABASE_`, which is reserved for variables Supabase
injects. They are available as `Deno.env.get` inside functions only. Never print secret values
in logs or responses. The local env file read by `supabase functions serve` is
`supabase/functions/.env`; add it to `.gitignore` before creating it.

### 7.3 Scheduling (poll close, session auto-close, reminders)

Use **Supabase Cron / `pg_cron`** (available in every project's Postgres) via the dashboard's
Cron integration or SQL, or call a SQL function that:
- closes attendance sessions whose slot end + grace has passed,
- closes polls at `closes_at` and inserts result notifications,
- expires share requests / active study timers,
- invokes an Edge Function through `pg_net` if push/HTTP work is needed.

Vault/secrets for any HTTP call from Postgres must be stored in Supabase Vault, not hard-coded in
cron SQL. Keep each job short (well under the recommended 10 minutes) and idempotent.

---

## 8. Android / Gradle wiring

The Phase 1 wiring below **is applied in this repository** (dev/prod flavours, client factory,
navigation, gates and Recovery screen). The version numbers in this guide were corrected after a
real `:app:compileDevDebugKotlin` run; the earlier draft's 3.9.0/3.6.3 pins were not compatible
with this project's Kotlin 2.2.10 toolchain.

### 8.1 Version pins (verified 2026-12-27)

- **supabase-kt:** `3.2.6` — Maven group `io.github.jan-tennert.supabase`, package root
  `io.github.jan.supabase`. 3.2.x is built with Kotlin 2.2.x, matching this project's compiler
  (`2.2.10`). Do not bump to a newer line without verifying Kotlin compatibility and compiling.
- The official `io.supabase:supabase-kt` 4.0.0 line is still alpha; do not mix 3.x and 4.x modules
  (Gradle capability conflicts). Migrate all modules/packages together when it is stable.
- **Ktor:** `3.3.1` (`io.ktor:ktor-client-okhttp`), matched to supabase-kt 3.2.6.
- **Kotlinx serialization:** `1.9.0` BOM + `kotlinx-serialization-json`, plugin version = Kotlin
  `2.2.10`. supabase-kt DTOs in `core/remote/` use `@Serializable`.
- Compile-only dependencies are also present (`kotlinx-coroutines-test`, `room-testing` etc.); no
  new runtime dependency beyond the supabase/ktor/serialization entries above was added for Phase 1.

### 8.2 `gradle/libs.versions.toml` additions (actual)

```toml
[versions]
kotlin = "2.2.10"
serialization = "1.9.0"
supabase = "3.2.6"
ktor = "3.3.1"

[libraries]
kotlinx-serialization-bom = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-bom", version.ref = "serialization" }
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "serialization" }
supabase-bom = { group = "io.github.jan-tennert.supabase", name = "bom", version.ref = "supabase" }
supabase-auth = { group = "io.github.jan-tennert.supabase", name = "auth-kt" }
supabase-postgrest = { group = "io.github.jan-tennert.supabase", name = "postgrest-kt" }
supabase-storage = { group = "io.github.jan-tennert.supabase", name = "storage-kt" }
supabase-realtime = { group = "io.github.jan-tennert.supabase", name = "realtime-kt" }
supabase-functions = { group = "io.github.jan-tennert.supabase", name = "functions-kt" }
ktor-client-okhttp = { group = "io.ktor", name = "ktor-client-okhttp", version.ref = "ktor" }

[plugins]
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
```

Root `build.gradle.kts` declares `alias(libs.plugins.kotlin.serialization) apply false`; the app
module applies it. The app also applies `platform(libs.kotlinx.serialization.bom)` and
`platform(libs.supabase.bom)` in its dependencies block.

### 8.3 Local keys (`local.properties`, gitignored) and flavours

Add to `local.properties` (never commit; already in `.gitignore`):

```properties
SUPABASE_URL_DEV=https://<classnest-dev-ref>.supabase.co
SUPABASE_PUBLISHABLE_KEY_DEV=sb_publishable_<dev-key>
SUPABASE_URL_PROD=https://<classnest-prod-ref>.supabase.co
SUPABASE_PUBLISHABLE_KEY_PROD=sb_publishable_<prod-key>
```

In `app/build.gradle.kts`, read them with a `Properties` loader and expose them as BuildConfig
fields through `dev` / `prod` product flavours:

```kotlin
val supabaseProps = java.util.Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun prop(name: String): String = supabaseProps.getProperty(name) ?: ""

android {
    // ... existing namespace / compileSdk / defaultConfig ...
    flavorDimensions += "env"
    productFlavors {
        create("dev") {
            dimension = "env"
            applicationIdSuffix = ".dev"       // installs beside prod; dev package = com.kartik.studentorganizer.dev
            versionNameSuffix = "-dev"
            buildConfigField("String", "SUPABASE_URL", "\"${prop("SUPABASE_URL_DEV")}\"")
            buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${prop("SUPABASE_PUBLISHABLE_KEY_DEV")}\"")
        }
        create("prod") {
            dimension = "env"
            buildConfigField("String", "SUPABASE_URL", "\"${prop("SUPABASE_URL_PROD")}\"")
            buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${prop("SUPABASE_PUBLISHABLE_KEY_PROD")}\"")
        }
    }
}

dependencies {
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.storage)
    implementation(libs.supabase.realtime)
    implementation(libs.supabase.functions)
    implementation(libs.ktor.client.okhttp)
}
```

Notes:
- With flavours, test/build tasks become `:app:testDevDebugUnitTest`,
  `:app:assembleDevDebug`, `:app:connectedDevDebugAndroidTest`, etc. Update any scripts that
  assumed flavour-less task names.
- `applicationIdSuffix = ".dev"` gives a separate dev application ID so the dev build can sit
  next to prod. Deep-link `classnest://login-callback` would be claimed by both builds if
  installed together; during development choose dev as the handler, or use a dev-only scheme if
  that becomes annoying.
- `buildConfig = true` and core library desugaring are already enabled. supabase-kt states min
  Android SDK 26 with desugaring for lower versions; the app is minSdk 24 with desugaring. If a
  future supabase-kt release rejects minSdk 24, raise `minSdk` to 26 (Android 8.0+) rather than
  fighting the SDK.

### 8.4 Manifest

Add **only** what is needed now:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

Inside `<activity android:name=".MainActivity" ...>` add the auth deep-link intent filter:

```xml
<intent-filter>
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data android:scheme="classnest" android:host="login-callback" />
</intent-filter>
```

Do not add storage/media/background-location permissions. `CAMERA` is added later only when the
QR scanner is implemented, requested at the moment of scanning. No Firebase Gradle plugin or
`google-services.json` is needed unless/until optional FCM push is added.

### 8.5 Client creation and initialization (applied)

`SupabaseClientFactory.create(url, publishableKey)` returns a configured client or `null` when the
BuildConfig values are blank/invalid (`https://` URL required), so a dev build without
`local.properties` still boots into Self mode and shows the "Backend not connected" gate for
Organization instead of crashing. `AppContainer` keeps it lazy: Self mode never touches the
`supabaseClient` or `organizationAuthRepository` properties, so no Supabase client, session restore
or network call happens in Self mode. Installed modules: `Auth` (`scheme = "classnest"`,
`host = "login-callback"`, `alwaysAutoRefresh = true`), `Postgrest`, `Storage`, `Realtime`,
`Functions`.

`MainActivity.onCreate` / `onNewIntent` launch `container.handleAuthDeepLink(intent)` (a suspend
call). That method:

1. returns immediately unless the stored app mode is `ORGANIZATION` (Self mode never handles or
   imports a Supabase Auth link and makes no network call);
2. checks the redirect is `classnest://login-callback`;
3. notes `type=recovery` from `intent.dataString` before the fragment is parsed;
4. calls `SupabaseClient.importClassNestAuthLink(intent)`: parses the implicit-flow fragment with
   `auth.parseSessionFromFragment`, verifies the access token with `auth.retrieveUser`, and only
   then calls `auth.importSession(..., source = SessionSource.External)`. The app deliberately does
   **not** call supabase-kt's `handleDeeplinks`: that helper performs the user lookup in its
   internal uncaught scope, so an expired, already-used or tampered link (or one carrying an
   `error=...` fragment) crashed the process with an uncaught `AuthRestException` on the emulator.
   Every step here is wrapped and a failure simply returns `null`;
5. on success, sets `AppContainer.passwordRecovery` when it was a recovery link so navigation opens
   `NewPassword`. On failure any existing session is left untouched and `authLinkNotice` is set:
   navigation opens `RoleChoice` with the banner "That link has expired or was already used.
   Request a new password reset from your portal sign-in screen." (cleared when a portal is picked
   or the user goes back);
6. `NewPasswordScreen` calls `auth.updateUser { password = ... }`; saving (or cancelling, which signs
   out) clears the flag and re-runs the Organization gate.

### 8.6 Auth, gates and navigation in Organization mode (applied)

- **Routes:** after onboarding `ModeChoice` chooses Self or Organization. Organization opens
  `RoleChoice` (Teacher / Student / Other=Admin), then the matching role login route; all three
  portals share `OrganizationAuthViewModel` but use separate screens, copy and accent tokens from
  `OrganizerColors` (`studentPortal`, `facultyPortal`, `adminPortal`). Self mode keeps the original
  local routes (`Auth`, `ProfileSetup`, `Main`, `Profile`) and `Self` is the default for installs
  that completed onboarding before modes existed.
- **Mode switching:** the mode is stored in `AppPreferences`. Profile and portal shells open the
  mode chooser without signing out. Selecting Self **while currently in Organization** awaits
  `organizationAuthRepository.signOut()` before switching; selecting Organization from Self makes no
  Supabase call. Self-mode account and Room data are left untouched by mode switches.
- **Login pre-check:** `OrganizationAuthViewModel` validates name/email/password (8+ chars, confirm
  match), calls `signIn` or `registerStudent`, then evaluates `OrganizationAccessPolicy`. Staff
  portals show sign-in only; Student shows sign-in + create account (which lands `PENDING`) + forgot
  password. Role choice is never trusted: `public.users.role` decides.
- **Registering a student:** `signUpWith(Email)` → `register-student` Edge Function with the new
  user's JWT → `register_student_account` RPC creates `PENDING` `public.users` +
  `registration_requests` atomically and writes an audit row. If the pilot project has Confirm email
  enabled, sign-up returns no session; the app asks the student to confirm and sign in, and
  `registerStudent` shows "Check your email..." until confirmation (the `register-student` call is
  not made yet). After confirming, signing in with no `public.users` row yet is signed out and
  shows the missing-account gate message; choosing **Create account** again with the same
  email/password signs in and completes `register-student` via `recoverExistingSignup`. Pilot setup
  keeps Confirm email **off** so registration runs immediately. Re-registering the same Auth email
  after a partial failure signs in and finishes the RPC only if no `public.users` row exists.
  `classnest-dev` was switched to Confirm email **off** during setup (2026-12-27, Management API
  `PATCH /config/auth`); `/auth/v1/settings` now reports `mailer_autoconfirm: true`, and an
  end-to-end smoke test (sign-up -> `register-student` -> PENDING rows -> cleanup) passed.
- **Gate (`OrganizationGateScreen` / `OrganizationGateViewModel`):** after login or session restore,
  reads the caller's own `public.users` row via RLS. States: `Active` → matching role shell
  (`StudentShell`, `FacultyShell`, `AdministrationShell`); `PendingApproval` (student) → waiting
  screen with account summary, "Check status again", sign out, switch mode; wrong portal / rejected /
  disabled → blocked screen with the reason; `NotConfigured` → backend-not-connected screen; network
  or schema error → retry screen; no session (or stale session with no row, which is signed out) →
  `RoleChoice`. Shell routes re-run the gate with their expected role, so a restored back stack
  cannot open the wrong shell.
- **What the Phase 1 shells contain:** approved-account summary + planned module list for each portal
  (courses, attendance, notes, self-study, fees, notifications for students; classes, QR sessions,
  notes broadcast, staff attendance/leave, announcements/polls for faculty; people/admissions,
  academics, attendance oversight, staff, fees, announcements/polls, audit for admin). Official
  tables beyond `users`/`registration_requests`/`admission_enquiries` and their UI arrive in later
  phases; the pending screen does not yet show submitted course/semester or enquiry status.
- **Sign-out:** explicit sign-out awaits `organizationAuthRepository.signOut()` (best-effort server
  logout bounded to 5 seconds, then unconditional local `clearSession()` so offline sign-out always
  works) and clears back to `RoleChoice`. Switch-mode keeps the session until Self is actually chosen.
- **Backend helper:** `register-student` calls `requireAuthUser` (JWT only, pending allowed);
  `approve-student`, `reject-student`, `raise-admission-enquiry` call `requireActiveUser(..., ["ADMIN"])`.
  Approving a registration with a linked enquiry closes it as `ADMITTED`; rejecting closes an open
  linked enquiry as `REJECTED`. Students never query `admission_enquiries` directly; they can later
  call `get_my_admission_enquiry_status()` for id/status/updated_at only.
- **Reads/writes:** PostgREST `select` reads for the caller's own `users` row only; all mutations go
  through Edge Functions. Do not add direct client writes to `public.users` or the registration
  tables.
- **Self mode:** never calls Supabase; keep using the local Room account/data. Test in airplane mode
  and confirm no Supabase requests are logged.

### 8.7 Optional push notifications (later)

In-app notifications through Realtime should ship first. Later, if background push is needed:

1. Create a free Firebase project on **Spark (no card)** and add the Android app (dev/prod
   variants may each need matching config if using the Firebase plugin), enable Cloud Messaging.
2. The Edge Function `sync-device` stores the FCM token on the user's device row; `send-push`
   reads recipient device rows and calls **FCM HTTP v1** using a service-account key stored in
   Supabase function secrets. FCM itself is free.
3. Never put the service-account JSON in the app. Push is a transport only; the notification
   row in Postgres remains the source of truth.
4. Alternatives such as OneSignal can be swapped behind the same `send-push` function if desired.

---

## 9. Tests and verification before officials see it

Run these against **`classnest-dev`** only, with throwaway test accounts.

1. **RLS and grants:** repeat Section 6.5, then test each new table:
   - `anon` (publishable key only) cannot read/write official data;
   - a student JWT sees only their own rows;
   - a pending/rejected/disabled user cannot read institution data or call functions;
   - a teacher sees only assigned offerings/sections;
   - direct `PATCH`/`POST`/`DELETE` from the app key + user JWT is rejected;
   - admin-only rows reject teacher/student tokens.
2. **Edge Functions (negative + positive):** missing/expired token, wrong role, pending account,
   wrong section/offering, replay/duplicate request (idempotency), invalid `https://` payment
   link, poll already closed, attendance QR expired/other section/scanner offline. Check one
   audit row per accepted mutation and no partial writes on failure.
3. **Concurrency:** two scans for the same student/session produce one attendance row; two
   simultaneous payment posts with the same idempotency key create one payment/receipt; repeated
   punch in/out follows the state machine; poll responses enforce one per user.
4. **Auth gates on device:** Student pending screen; Teacher/Admin login mismatch sign-out;
   disabled account sign-out; Self mode works in airplane mode with no Supabase requests.
5. **Release/minified build:** build `devRelease` signed with your dev key, install, sign in and
   exercise serialization/network; check for missing R8 rules. Test prod only right before launch.
6. **Backups:** run an encrypted database export with `pg_dump`/`supabase db dump` (verify the
   command works with Free-plan connections), restore it into a scratch database/dev, and check
   storage backup steps.
7. **Real devices:** QR scanner with bright/dark screens, multiple QRs in view, camera permission
   denial, no network, rotation/process death; self-study timer across process death.

---

## 10. Shipping to officials

### 10.1 Distribution

- Preferred: **Google Play internal testing / closed testing** track; later production track.
- If Play is not suitable for a controlled pilot, distribute the signed release APK through an
  MDM/private channel. Do not hand out debug builds or share signing keys.
- Keep one dev test build and one prod release build; never install prod over dev without
  expecting separate app IDs (`com.kartik.studentorganizer.dev` vs `...studentorganizer`).

### 10.2 Release build

Existing setup: release signing is read from gitignored `keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`); without it the release stays unsigned.
Back up the keystore offline — losing it blocks updates.

```powershell
.\gradlew.bat :app:assembleProdRelease
.\gradlew.bat :app:bundleProdRelease
```

With supabase-kt 3.2.6, Ktor and kotlinx.serialization, first test the minified release against
`classnest-dev`; add targeted keep rules only if the release test reveals a real issue. Check
`BuildConfig` points to the prod URL/key for `prod` and to dev for `dev`.

### 10.3 Play Console / compliance checklist

- [ ] Privacy policy URL, support email, data owner and grievance contact published.
- [ ] Data safety form answers are truthful: account email/name, optional profile phone/DOB,
      user content/notes, photos/files picked for attachments, app activity; encrypted in
      transit (HTTPS); user can request deletion. No location collected in v1.
- [ ] Account deletion path exists (admin disables/deletes; student can request deletion and
      understand retained official records).
- [ ] Camera permission only for QR scanning, with clear rationale; no gallery/photo permission
      for attendance; no background location.
- [ ] Notifications permission requested only when relevant; reminders/permission states tested.
- [ ] ClassNest app name/icon/screenshots/store listing; target API requirements met.
- [ ] Internal testing track with admin/teacher/student test accounts; testers added.
- [ ] Release signed with upload/Play App Signing; keystore backed up.

### 10.4 Cost and operating discipline on Free

- **Do not add a card.** Stay on Free; review the Supabase dashboard usage page weekly during
  the pilot.
- Free projects pause after **7 days of inactivity** — unpause from the dashboard before a demo,
  or keep weekly activity. Pausing is not data loss.
- **No automatic backups:** export before every milestone and before the pilot; store encrypted
  copies off-site (not in the repo). Keep dev and prod data separate.
- Keep database growth in check: attendance rows grow with students × sessions; archive/export
  old academic years and avoid storing large JSON blobs. Enforce 5–10 MB attachment limits and
  delete replaced uploads. Rely on summary tables/views for dashboards, not full-table scans.
- Free plan log retention is short; review logs after tests and use an error reporter for app
  crashes. No paid support SLA on Free.
- Do not let a large public demo hammer Realtime/Edge Functions; 500k function calls/month and
  200 concurrent Realtime connections are shared headroom for a pilot, not a whole-college
  launch day.
- If the institution formally adopts the platform, upgrade to Pro (card) or self-host with
  proper backups, SMTP, monitoring and support. That is an institutional decision, not required
  for this build.

### 10.5 Incident / rollback basics

- Keep the previous signed release APK/AAB and the last known-good database export.
- If a bad DB migration ships: stop writes (disable affected Edge Functions or put the app in
  maintenance), restore/forward-fix on dev first, then prod; never edit audit/attendance history
  in place.
- Rotate the secret keys and DB password immediately if either leaks, deploy updated
  secrets, and check logs/audit rows for misuse. The publishable key is public by design.

---

## 11. Suggested first implementation slice

A small, testable slice that proves the risky parts before building every screen:

1. **Projects + keys:** create `classnest-dev` (Free, Mumbai if available); save URL and
   publishable key in `local.properties`. Keep `classnest-prod` for later.
2. **Android wiring (done):** dev/prod flavours, `INTERNET`, deep-link intent filter,
   supabase-kt 3.2.6 + Ktor 3.3.1 engine, lazy `AppContainer` client, mode/role/login/gate
   navigation and Self-mode isolation; `:app:testDevDebugUnitTest` passes and the dev APK builds.
3. **Database foundation (applied 2026-12-27):** `0001_identity_and_audit.sql` and
   `0002_registration_and_admissions.sql` applied to `classnest-dev` via the Management API;
   first admin bootstrapped 2026-12-27 (credentials kept out of the repo); still pending: run
   the RLS checks in Section 6.5 with student/teacher test users.
4. **Edge Functions (deployed 2026-12-27, ACTIVE v1):** `register-student` creates the PENDING
   `public.users` row + `registration_requests`; `approve-student` / `reject-student` are the
   admin-only transactions; `raise-admission-enquiry` records/link enquiries. Smoke-tested
   2026-12-27 (unauthenticated invoke -> 401; full registration -> 201 PENDING, cleaned up);
   still test approve/reject/enquiry happy paths once an admin exists. Activating a
   student and auto-populating required subjects arrives with the academic tables (step 6).
5. **Auth gates + onboarding (done):** onboarding **Self/Organization** choice, role choice
   Teacher/Student/Other (Admin), three separate login screens and shells, pending/disabled/
   portal-mismatch/not-configured/offline gates, password reset; Self mode never calls Supabase.
6. **Academic setup + auto courses:** admin creates one programme/term/section/subject/offering,
   student selects course + semester/class, approval auto-adds required subjects, teacher sees
   only assigned offering.
7. Then proceed through the phases in [`INSTITUTION_PLATFORM_DESIGN.md`](INSTITUTION_PLATFORM_DESIGN.md#9-suggested-delivery-order)
   (attendance, reconciliation, staff leave, fees, communications, hardening).

Only after that slice is green on `classnest-dev` should you point a release build at
`classnest-prod` and invite officials.
