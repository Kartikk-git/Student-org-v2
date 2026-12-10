# Architecture — Student Organizer v2

> State as of v1.0.0 (2026-12-11). Update this file whenever a package boundary or
> schema decision changes.

## 1. High-level shape

```
Compose UI (feature/*)
    ↓ collects StateFlow / calls lambdas
ViewModels (added per feature)
    ↓ suspend calls / Flow
Repositories (core/data/repository)
    ↓
Room DAOs + AppPreferences
```

`AppContainer` is created once by `StudentOrganizerApp` and owns the single
`AppPreferences`, lazy `AppDatabase`, and repositories. There is no DI framework yet;
when a feature gets a ViewModel it receives the container through a factory.

## 2. UI layer

### Root graph (`navigation/AppNavHost.kt`)

| Route | Screen | Notes |
|---|---|---|
| `splash` | `SplashScreen` | 1.7 s branded intro, then decides the destination |
| `onboarding` | `OnboardingScreen` | First launch only; persisted in prefs |
| `auth` | `AuthScreen` | Local PBKDF2 accounts; `AuthViewModel` owns validation |
| `setup?editing={editing}` | `ProfileSetupScreen` | Required 4-step student profile; also used for edits |
| `main` | `MainScreen` | Bottom bar + nested tab graph |
| `profile` | `ProfileScreen` | Student record, theme mode, sign-out |

Splash decision order: onboarding not completed → onboarding; not logged in → auth;
logged in but no profile row → `setup`; otherwise → main. Sign-in repeats the profile
check, so an account can never reach `main` without a student record.

The setup wizard has four steps: Personal (name, roll number, date of birth),
Course (programme, branch), Academic (year, semester, section) and Contact (phone,
optional guardian phone and address). Validation lives in `StudentProfileValidation`
and is unit-tested; the ViewModel saves through `ProfileRepository`, which normalises
roll number, section and phone numbers on write.

### Tab graph (`feature/main/MainScreen.kt`)

Five destinations (`tab/home`, `tab/courses`, `tab/notes`, `tab/calendar`,
`tab/assignments`) share one `SnackbarHost`, one bottom bar and state-saving tab
navigation (`saveState`/`restoreState`/`launchSingleTop`). The profile screen lives in
the root graph so it can hide the bottom bar.

The courses tab has its own nested graph (`list` → `detail/{courseId}`) and keeps the
add/edit `ModalBottomSheet` at tab level, so editing from the detail screen updates the
same list flow. The tasks tab keeps its `AssignmentsViewModel` scoped to the tab entry
and renders the add/edit sheet from the same state flow. The notes tab has its own
nested graph (`list` → `detail/{noteId}`) with the add/edit sheet at tab level, so
editing from the detail screen updates the same list flow.

The calendar tab renders a swipeable month pager (`HorizontalPager` centred on the
current month), a selected-day card and that day's agenda. Visible month and selected
day live in `CalendarViewModel`, so rotation keeps the same day; all grid maths
(Monday-first cells, attendance cycle, month summary, streak) lives in the pure
`CalendarMath` object. Attendance is the student's own per-day mark
(`attendance_records`, epoch-day); teacher-recorded subject-wise attendance remains
future scope.

Home derives everything from the same four repository Flows (courses, assignments,
notes, attendance) via the pure `HomeDashboardMath` (attendance percentage half-up,
open-task ordering by due date then priority, per-course summaries, today's status).
Pull-to-refresh bumps a tick combined into those Flows, which recomputes the cached
emissions — greeting, today label and streak are re-read then — without issuing any
extra DAO queries. Because the Flows stay collected, edits made in other tabs are
visible on Home the moment the user returns.

### Design system (`core/designsystem`)

- **Theme:** `StudentOrganizerTheme(themeMode)` supports `SYSTEM`, `LIGHT`, `DARK`.
  The palette is "Paper & Ink": warm paper backgrounds, ink-dark text, one gold
  accent. Material colors + `OrganizerColors` (icon gradients, glass, status accents)
  via `LocalOrganizerColors`. Screens use `MaterialTheme.organizerColors`.
  Headings are serif; body/labels are sans.
- **Background:** `AuroraBackground` is one global, slowly drifting canvas of
  low-opacity lamp glows. Screens stay transparent so transitions never flash a flat
  color.
- **Components:** `GlassCard`, `GradientButton`, `AnimatedBottomBar`, `Avatar`,
  `GlassIconButton`, `SectionHeader`, `pressScale` modifier.
- **Feedback:** `rememberHaptics()` exposes `tap()` and `confirm()`; buttons and
  cards apply the press-scale spring.

### Interaction conventions

- Tap targets always animate; no dead cards.
- Important actions fire `confirm` haptics, navigation fires `tap`.
- Text entry screens use `imePadding()` and `WindowInsets.systemBars`.
- All inset handling is Compose-side (`windowInsetsPadding`), never XML.

## 3. Data layer

### Room schema (v4)

| Table | PK | Key columns | Relationships |
|---|---|---|---|
| `users` | id | name, email (unique NOCASE), passwordHash, role, createdAt | — |
| `student_profiles` | id | userId (unique), rollNumber, programme, branch, year, semester, section, dateOfBirth, phone, guardianPhone, address, updatedAt | `userId → users.id` CASCADE |
| `courses` | id | code (unique), name, instructor, colorArgb, createdAt | — |
| `assignments` | id | title, subject, description, dueAt, status, priority, courseId, completedAt | `courseId → courses.id` CASCADE, indexed |
| `notes` | id | title, subject, content, courseId, attachmentUri/Name/Type, pinned, updatedAt | `courseId → courses.id` CASCADE, indexed |
| `attendance_records` | id | dateEpochDay (unique), status, note, recordedAt | — |

- Dates: instants are `Long` epoch millis; calendar days are `LocalDate.toEpochDay()`.
  Task due dates are stored as **local midnight** so grouping by day is stable; the
  Material date picker works in UTC, so `TaskDates.pickerMillis`/`fromPickerMillis`
  convert both ways instead of shifting a day.
- Enums (`AssignmentStatus`, `AttendanceStatus`, `TaskPriority`, `UserRole`) are
  persisted by name through `Converters`; unknown stored values fall back safely.
- `User.role` is `TEXT NOT NULL DEFAULT 'STUDENT'`. Teacher and admin accounts will
  share this table later; student-only fields stay in `student_profiles`.
- `OrganizerMigrations.MIGRATION_1_2` adds the role column and creates
  `student_profiles` plus its unique `userId` index. Existing accounts survive and
  are routed through profile setup because they have no profile row.
- `OrganizerMigrations.MIGRATION_2_3` adds `assignments.priority TEXT NOT NULL DEFAULT
  'NORMAL'`, so tasks created before v3 stay open with normal priority.
- `OrganizerMigrations.MIGRATION_3_4` adds `notes.pinned INTEGER NOT NULL DEFAULT 0`,
  so existing notes simply start unpinned.
- No `fallbackToDestructiveMigration`. Schema JSONs v1–v4 are committed under
  `app/schemas/com.kartik.studentorganizer.core.data.local.AppDatabase/`.
- Course deletion intentionally cascades to its assignments and notes. For notes the
  repository collects copied attachment paths first, because the cascade removes the
  rows without touching files.

### Note attachments (`core/data/attachments`)

- Picked files are **copied** into `filesDir/note_attachments/<uuid>-<sanitised name>`
  by `NoteAttachmentStore`; the note row only stores the copied path, display name and
  MIME type, so notes survive the source file moving or being deleted.
- Cleanup is guarded: `NoteAttachmentPaths.isInside` canonicalises both paths and
  requires the store folder plus a separator, so sibling-prefix paths
  (`note_attachments_old/…`) and `../` traversal are never deleted.
- The editor stages a copy while the sheet is open. Cancelling, replacing or removing
  it deletes the staged file; the previously saved file is deleted only after a
  successful save (in `OrganizerRepository.saveNote`) or when the note/course is deleted.
- Opening an attachment goes through the app's `FileProvider`
  (`${applicationId}.fileprovider`, paths in `res/xml/file_paths.xml`) with a
  `FLAG_GRANT_READ_URI_PERMISSION` chooser.

### Preferences (`AppPreferences`)

Single owner of `student_organizer_prefs`:
`onboardingCompleted`, `themeMode`, `isLoggedIn`, `userId`, `displayName`, `email`,
plus the reminder settings added in Step 8 (`taskRemindersEnabled` default on,
`reminderLead` default `DAY_BEFORE`, `checkInReminderEnabled` default off).
Exposes `StateFlow`s and `signIn`/`updateSession`/`signOut`/`setThemeMode`/
`completeOnboarding`/`setTaskRemindersEnabled`/`setReminderLead`/
`setCheckInReminderEnabled`. Sign-out clears the identity fields so PII does not
linger, but reminder choices are device-level settings and intentionally survive
it (covered by `AppPreferencesTest`). There is no guest flag; every session points
at a real `users` row. App version is read from `BuildConfig` (Profile About and
the splash footer), never hardcoded.

### Notifications (`core/notifications`)

- `ReminderScheduler` is the single scheduling entry point: `resync()` cancels
  every previously scheduled alarm (task ids tracked in its own
  `reminder_state` prefs) and re-schedules from the repository + preference
  Flows — exact alarms when the system permits them, inexact
  `setAndAllowWhileIdle` otherwise. Nothing is scheduled without the
  POST_NOTIFICATIONS permission, which Profile requests the first time a
  reminder is switched on.
- `ReminderTimes` holds the pure rules: Day before = due−1d 18:00, Morning of =
  due day 08:00, Hour before = due-day midnight −1h; check-in = next 18:00.
  Task alarms key on the task id; the check-in alarm uses request code 77.
- `ReminderReceiver` posts via NotificationCompat (channels and copy live in
  `strings.xml`) and resyncs for the next check-in; `ReminderBootReceiver`
  resyncs after reboot. Resync also runs on every foreground
  (`MainActivity.onResume`), after task save/complete/delete, and after any
  reminder-settings change.
- Release signing is opt-in via a gitignored `keystore.properties` +
  local `keystore/release.keystore` (see `app/build.gradle.kts`); without the
  properties file the R8 release build stays unsigned.

### Authentication (`core/security`, `AuthRepository`)

- `PasswordHasher`: PBKDF2-HMAC-SHA256, 120 000 iterations, 16-byte random salt,
  256-bit key. Stored as `pbkdf2:<iterations>:<saltHex>:<hashHex>` (hex avoids the
  API 26-only `java.util.Base64`). Verification is constant-time; malformed rows
  fail closed. Legacy plaintext rows verify once, then upgrade in place.
- `EmailNormalizer`: trims and lower-cases; the Room `email` column is also `NOCASE`.
- `AuthRepository`: `register`, `login`, `signOut`, `revalidateSession`.
  It owns session persistence, so the ViewModel never touches hashes or prefs.
- `AuthViewModel`: per-field validation (`AuthValidation`), inline errors and a
  one-shot `AuthEvent.SignedIn(userId, name, email)`.
- Launch: the splash screen calls `revalidateSession()`. If the account row is gone,
  the user is signed out before the app opens; every valid session is re-read from the
  database and refreshed in prefs.

## 4. Navigation state & lifecycle

- Session state lives in `AppPreferences`, so a process restart opens directly into the
  right graph.
- Nested tab state is retained with Navigation Compose `saveState`/`restoreState`.
- `AuthViewModel` is scoped to the `auth` back-stack entry; future feature ViewModels
  should follow the same pattern.

## 5. Build configuration

- AGP 9.5.3 uses **built-in Kotlin 2.2.10**; there is no `kotlin-android` plugin.
  The Compose compiler plugin version must match: `2.2.10`.
- KSP `2.2.10-2.0.2` generates Room code. AGP 9 blocks the legacy Kotlin source-set
  API KSP uses, so `android.disallowKotlinSourceSets=false` is set in `gradle.properties`.
- `compileSdk` 37.1 is required by Compose 1.12/Core 1.19; `targetSdk` stays 36.
- Java 17 + core library desugaring for `java.time` on API 24.
- Compose BOM `2026.08.00`, Navigation `2.9.3`, Room `2.8.5`.

## 6. Testing strategy

- JVM tests live in `app/src/test` and run with `:app:testDebugUnitTest`.
  Current: theme-mode parsing, PBKDF2 hash/verify contract, email normalization,
  auth/course/profile validation, phone normalization, task due-state calculations
  (`TaskDatesTest`), task editor rules (`TaskValidationTest`), note search matching /
  validation / attachment path guard (`NotesLogicTest`), calendar grid / cycle /
  summary / streak rules (`CalendarLogicTest`), and home dashboard derivations
  (`HomeDashboardMathTest`), reminder-lead storage mapping (`ReminderLeadTest`),
  and reminder instant rules (`ReminderTimesTest`).
- Each feature step should add tests for pure logic (date math, matching, validation)
  before UI wiring.
- Instrumented tests live in `app/src/androidTest`.
  - `AuthRepositoryTest`: register, duplicate email, wrong password, hashed storage,
    session re-validation and removal of legacy user-less sessions.
  - `ProfileRepositoryTest`: normalisation, single row per user, cascade delete.
  - `OrganizerRepositoryTest`: course normalisation, case-insensitive uniqueness,
    cascade delete, task field trimming, priority defaults, completion round-trip and
    delete, note trimming/pinning and attachment cleanup on delete and replace, and
    attendance upsert-overwrite/clear.
  - `MigrationTest`: committed v1 schema upgrades to v4, accounts keep `STUDENT`, the
    profile table accepts a row, existing tasks gain `priority = 'NORMAL'` and existing
    notes gain `pinned = 0`.
  - `AppPreferencesTest`: reminder defaults, persistence across instances, and
    reminder choices surviving sign-out while identity clears.
  - `ReminderSchedulerTest`: notification channels created, resync completes
    with enabled reminders, and a check-in intent really posts a notification
    when permission is granted.

## 7. Known intentional gaps

- Accounts are local-only: no cloud sync, password recovery or multi-device session.
- Tasks, Notes and Calendar now read and write real data; there are no placeholder
  tabs left.
- Teacher/admin tools, class rosters, timetables, fees and announcements are roadmap
  items; `UserRole` reserves the account shape they need.
- The task editor supports one due date per task (no time-of-day or recurrence yet) and
  `AssignmentStatus.IN_PROGRESS` is reserved for a later workflow.
- Reminder alarms use exact alarms only when the system already permits them;
  otherwise they are inexact and may be batched by Doze. Note attachments are
  single-file copies opened in external apps; there is no in-app preview yet. The
  calendar shows tasks and personal attendance only — timetables, classes and
  teacher-recorded subject-wise attendance are future scope. Home's “Up next” is
  therefore the next task deadline, not a class: there is no timetable entity to
  read a next class from.
- In-app copy is still inline in Compose (single locale); only system-level
  strings (app name, notification channels/titles) live in `strings.xml` until a
  localization pass is requested.
- The release keystore in this workspace is a locally generated self-signed key
  kept out of git; back it up before relying on it for store updates.
