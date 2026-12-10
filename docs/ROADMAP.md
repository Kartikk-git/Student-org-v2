# Roadmap — Student Organizer v2

> One testable step per prompt. Do not start a step until it is requested.
> After each step: compile, run unit tests, install and test manually on a device.

## Step 1 — Foundation ✅ (2026-12-10)

- [x] Compose-first Gradle setup (AGP 9.5.3 built-in Kotlin, Compose BOM, KSP, Room)
- [x] Minimal XML: manifest + launch theme only; no layout/fragment XML
- [x] Package structure: `core/` (design system, data, model, util) + `feature/` folders
- [x] Aurora design system: light/dark/system theme, glass surfaces, gradient buttons,
      animated background, press-scale + haptics
- [x] Root navigation: splash → onboarding → auth → main; profile in root graph
- [x] Animated splash, 3-page onboarding (persisted once), interactive auth screen
- [x] Main shell: custom animated bottom bar, 5 tabs, snackbars, nested nav state
- [x] Home dashboard shell with attendance ring, timeline and actions
- [x] Profile screen with working theme switcher and sign-out session clear
- [x] Room v1 schema + DAOs + repositories + manual DI container
- [x] Build green: `assembleDebug`, `testDebugUnitTest`; schema JSON exported

**Manual test pass for Step 1**
1. Fresh install → splash → onboarding → auth.
2. Swipe all onboarding pages; Continue and Skip both reach auth.
3. Create an account (8+ character password) and finish the student setup.
4. Open profile from the avatar; switch System/Light/Dark; sign out.
5. Relaunch: onboarding is skipped; signed-out state opens auth.

## Step 2 — Real authentication ✅ (2026-12-10)

- [x] Paper-and-ink theme retune: warm paper background, ink text, single gold accent,
      serif headings, low-opacity lamp glows (removed the purple/teal gradient look)
- [x] PBKDF2 password hashing utility + tests (120k iterations, salted, hex-encoded)
- [x] `AuthViewModel` + `AuthRepository` using `UserDao`
- [x] Register: duplicate email, normalization, validation errors surfaced inline
- [x] Login: hash verify, legacy-safe handling, errors surfaced inline
- [x] Session re-validation on launch; auto sign-out if account is missing
- [x] Replace placeholder auth copy with real states; guest mode removed entirely
- [x] Tests: password round-trip, wrong password, email normalization, form rules
- [x] Acceptance: create account → kill app → relaunch lands in main; delete account row →
      next launch returns to auth

**Manual test pass for Step 2**
1. Create an account with a real-looking email and an 8+ character password.
2. Try submitting with blank fields, a bad email, a short password and mismatched
   confirmation — each should show an inline message.
3. Try registering the same email again (any letter case) — it should be rejected.
4. Sign out, then sign in with a wrong password → error; correct password → main.
5. Kill the app from recents and relaunch → it should open straight into main.
6. Confirm there is no guest / demo sign-in path anywhere.
7. Confirm the palette in both light and dark themes (Profile → Appearance).

## Step 3 — Courses ✅ (2026-12-10)

- [x] Courses list with Room Flow, empty state, add/edit sheet (Compose `ModalBottomSheet`)
- [x] Colour picker, code uniqueness validation, delete confirmation
- [x] Course detail screen: linked assignments + notes with live counts
- [x] Repository-level code/name normalisation and a case-insensitive unique index
- [x] Tests: `CourseValidationTest`, `OrganizerRepositoryTest` (uniqueness + cascade)
- [x] Acceptance: create/edit/delete course; deletion cascades correctly

## Step 3.5 — Required student profile ✅ (2026-12-10)

- [x] Room v2: `users.role` plus `student_profiles` (1:1, cascade delete) and a real
      `MIGRATION_1_2`; no destructive fallback
- [x] Four-step wizard: Personal → Course → Year/semester/section → Contact
- [x] Required completion before main; existing accounts without a profile are routed
      to setup; Profile reopens the wizard in edit mode
- [x] Validation + normalisation for roll number, section, phones and date of birth
- [x] Remove every guest/demo path and all fake dashboard/profile statistics
- [x] Tests: `StudentProfileValidationTest`, `PhoneNumbersTest`, `ProfileRepositoryTest`,
      `MigrationTest`
- [x] Acceptance: new account cannot reach main until setup is finished; relaunch keeps
      the saved record; editing updates the same row

**Manual test pass for Steps 3 & 3.5** (SM-A356E, Android 15)
1. Install over a v1 database → splash → auth; the existing account is still present
   and opens the setup wizard because it has no profile row.
2. Create a fresh account → personal step blocks an empty roll number → course →
   year/semester/section → contact → finish → home shows real zero counts.
3. Add a course (`CS301`); adding `cs301` again is rejected inline.
4. Open the course → edit its name → delete with confirmation → empty state returns.
5. Profile → Edit details: all four steps are prefilled; add an address → Save →
   profile shows the updated value.
6. Sign out → sign in again → lands in main, not setup; data is unchanged.

## Step 4 — Assignments / Tasks ✅ (2026-12-10)

- [x] Room v3: `assignments.priority` with a real `MIGRATION_2_3`; existing tasks
      default to `NORMAL`; no destructive fallback
- [x] Task list grouped by due date (Overdue → Today → Tomorrow → This week → Later →
      Completed); status toggle with a drawn completion animation
- [x] Add/edit sheet with date picker, optional course link and Low/Normal/High priority
- [x] Overdue banner and red due labels; filters (All / Open / Done) with live counts
- [x] Due dates stored as local midnight; `TaskDates` owns bucketing, labels and the
      UTC-midnight date-picker conversion
- [x] Home and Course Detail read real task rows with relative due labels
- [x] Tests: `TaskDatesTest` (buckets, labels, round-trip, picker conversion),
      `TaskValidationTest`, repository priority/status/delete tests, `MigrationTest` v2→v3
- [x] Acceptance: create task → change status → restart retains everything

**Manual test pass for Step 4** (SM-A356E, Android 15)
1. Restore a v2 database over the v3 build → sign in with the preserved account; both
   accounts survive, `PRAGMA user_version` is 3 and `assignments.priority` exists.
2. Tasks tab with no rows shows the honest empty state; the FAB opens the editor.
3. Add `Submit DBMS assignment` due today, linked to `CS301`, priority High → it lands
   under Today with the course tag, high flag and “Due today”.
4. Pick an earlier date for a second task → it appears under Overdue with an overdue
   banner and “Overdue by 2 days”.
5. Tick a task → checkbox animates, the title strikethroughs and the row moves to
   Completed with “Completed 10 Dec”.
6. Filters: Done shows only completed rows; Open hides them; counts update everywhere.
7. Edit a task (title, priority Low) → the list and Home refresh; delete with
   confirmation → row disappears and the filter empty state returns.
8. Kill and relaunch the app → tasks, links, priorities and completion state persist;
   Home shows the open-task count and the next deadline.

## Step 5 — Notes ✅ (2026-12-10)

- [x] Room v4: `notes.pinned` with a real `MIGRATION_3_4`; existing notes start unpinned
- [x] Notes list with search (title/body/subject/course code, all tokens must match),
      course chips and Pinned / All sections; pin toggle from list and detail
- [x] Note editor with attachments: picked files are copied into `files/note_attachments/`,
      staged copies are cleaned up on cancel/replace, saved files are removed on
      delete, replace, course deletion and note deletion
- [x] Detail screen (selectable body, course tag, attachment card opened via
      FileProvider chooser), delete confirmation
- [x] Attachment deletion guarded to the app folder only (`NoteAttachmentPaths` —
      canonical path + separator check, so sibling-prefix and `../` tricks fail)
- [x] Tests: `NoteSearchTest`, `NoteValidationTest`, `NoteAttachmentPathsTest`,
      repository pin/trim/delete/replace-cleanup tests, `MigrationTest` v3→v4
- [x] Acceptance: create note with attachment → edit → delete → file removed

**Manual test pass for Step 5** (SM-A356E, Android 15)
1. Restore a v3 database over the v4 build → sign in with the preserved account;
   `PRAGMA user_version` is 4 and `notes.pinned` exists.
2. Notes tab with no rows shows the honest empty state and course chips once a
   course exists.
3. Add `Normalisation and 3NF`, body text, linked to `CS301`, pinned → it lands under
   Pinned with the course tag and correct snippet.
4. Search `graphs` with the `CS301` filter → “Nothing found” with a clear action;
   search `3nf` → the note matches; clearing restores the list.
5. Open the note → detail shows course/pinned/updated meta. Edit → attach
   `window.xml` from the system picker → “Copied into this app” → Save → the copied
   file exists under `files/note_attachments/` and the detail shows the attachment card.
6. Tap the attachment → the system chooser opens through our FileProvider.
7. Course Detail → the note appears under Notes (1) as “Pinned · File · Updated …”.
8. Kill and relaunch → note, pin, link and copied file persist; Home notes count updates.
9. Delete the note with confirmation → row disappears, the empty state returns and
   `files/note_attachments/` is empty again.

## Step 6 — Calendar & attendance ✅ (2026-12-10)

- [x] Month grid (Monday-first, 6 rows) in a swipeable `HorizontalPager` with
      prev/next chevrons and a Today shortcut
- [x] Selected-day card + agenda list from real task rows (due-date dots on the grid)
- [x] One-tap attendance cycle (unmarked → Present → Absent → unmarked) stored by
      epoch-day; long-press a marked day clears it behind a confirmation dialog
- [x] Month present/absent summary and a present-streak pill (an unmarked today keeps
      yesterday's streak alive; an absence today ends it)
- [x] Home attendance card shows real present/absent counts and streak copy
- [x] Tests: `CalendarLogicTest` (grid math, labels, cycle, month summary, streak),
      repository attendance upsert/clear test; no schema change needed
- [x] Acceptance: mark/clear attendance, rotate screen, restart persistence

**Manual test pass for Step 6** (SM-A356E, Android 15)
1. Calendar tab → December 2026 grid is Monday-first (1 Dec under Tue), today (Thu 10)
   is ringed and selected, and the agenda lists the task due today with its course tag.
2. Tap “Mark present” → “Marked present”, a green dot on the 10th, month summary
   “Present 1”, and a 1-day streak pill. Tap again → “Marked absent” (red dot, streak
   gone); again → “Clear mark” returns to unmarked.
3. Mark the 9th and 10th present → 2-day streak pill; long-press the 10th → clear
   confirmation dialog → confirm → today unmarked, streak back to 1 (from the 9th).
4. Swipe the grid → January 2027 with “Present 0”; tap Today → back to December with
   today selected and its agenda restored.
5. Rotate to landscape and back → December and the selected day are retained.
6. Kill and relaunch → attendance persists; Home shows “Your recorded days” with the
   present count and streak copy, and the dashboard counts update.

## Step 7 — Wire the home dashboard ✅ (2026-12-11)

- [x] Replace demo data with `OrganizerRepository` Flows (counts + real lists)
- [x] Real attendance percentage (present / marked, half-up) with a proportion bar,
      today's attendance status and the streak
- [x] “Up next” agenda: featured next open task (earliest due; high priority breaks
      same-day ties) with overdue / due-today pills, then the following deadlines
- [x] Subject-wise summaries on each course row (open tasks, notes, next due label)
- [x] Pull-to-refresh recomputes from the same four Room Flows via a refresh tick —
      no duplicate queries; greeting/today/streak roll over at midnight on refresh
- [x] Home cards navigate to their tabs (task → Tasks, attendance → Calendar,
      course → Courses); changes in other tabs appear on Home on return
- [x] Tests: `HomeDashboardMathTest` (percentage rounding, next-agenda ordering/counts,
      course summaries, empty inputs)
- [x] Acceptance: changes in other tabs appear on home on return

**Manual test pass for Step 7** (SM-A356E, Android 15)
1. Seed `CS301` plus a task due today linked to it, and attendance marks
   (9th Present, 10th Present, 11th Present → Absent).
2. Home → course row shows “1 open task · Due today”; “Up next” features the task
   with “1 due today” pill; attendance card shows “67% present”, “Today: absent”,
   the proportion bar and Present 2 / Absent 1.
3. Those attendance edits were made in Calendar after Home had already rendered —
   returning to Home shows them immediately, with no restart.
4. Pull down on Home → refresh completes and all values remain correct.
5. Tap the NEXT UP card → Tasks tab; tap the attendance card → Calendar tab.
6. Home in landscape renders full-width and nothing is lost on returning to portrait.

## Step 8 — Profile & settings ✅ (2026-12-11)

- [x] Editable student profile (name, roll, programme, branch, year, semester, section,
      contact details) persisted in `student_profiles`
- [x] Reminder settings wired to the real store: task-reminder toggle, lead choice
      (Day before / Morning of / Hour before) and daily check-in toggle persist in
      `AppPreferences` via `SettingsViewModel`; delivery arrives with Step 9
      notifications and the UI says so honestly
- [x] About/credits: version name + code read from `BuildConfig` (splash derives its
      short version the same way), plus accounts/storage/credits rows
- [x] Tests: `ReminderLeadTest` (storage mapping/fallback/labels) and
      `AppPreferencesTest` (defaults, persistence across instances, survive sign-out)
- [x] Acceptance: edit profile → header updates after back navigation

**Manual test pass for Step 8** (SM-A356E, Android 15)
1. Profile → Reminders: task reminders default ON (Day before selected), check-in OFF.
2. Turn check-in ON and pick “Hour before” → switch/chip states update immediately.
3. Force-stop and relaunch → ON + Hour before + check-in ON are all still selected;
   About shows “0.9.0 (9)” from BuildConfig.
4. Edit details → change the name to “Kartik Sharma” → save through the wizard →
   back on Profile the header (and avatar initial source) shows the new name.
5. Edit again → revert to “Kartik Test” → header reverts too.
6. Splash footer shows the derived short version (v0.9 · on-device).

## Future scope — teacher & admin platform

Reserved by `UserRole` today; build only when requested.

- Teacher and admin accounts provisioned by an admin (no self-registration)
- Class rosters by programme / branch / year / semester / section
- Assignment upload and review by course, semester and class
- Subject-wise attendance recorded only by teachers/admins, with a student
  attendance-streak heatmap
- Admin-uploaded timetables per class and section
- Student ID cards generated from the student profile
- Fee receipts, payment reminders and class fees
- Teacher management, reports and announcements (low attendance, late fees)

## Step 9 — Polish & release ✅ (2026-12-11, one item deferred below)

- [x] Branded launcher icon + adaptive icon: paper notebook page with gold ribbon
      and done-check (vector foreground/background for adaptive + themed icons,
      generated PNG densities for legacy launchers, 512px Play icon)
- [x] Notifications (deadlines, check-in reminder) with permission flow:
      AlarmManager scheduling from `ReminderScheduler` (exact when permitted,
      inexact fallback), resync on app foreground / task & settings changes /
      boot-completed, channels + strings in resources, POST_NOTIFICATIONS asked
      for when a reminder is first enabled in Profile
- [x] Motion audit, reduced-motion support, TalkBack pass, 48 dp touch targets:
      system animator-scale=0 freezes the aurora drift, press-scale, bottom-bar
      and navigation transitions; GlassIconButton and sub-48dp targets bumped to
      48dp; interactive elements carry content descriptions / selected / checked
      semantics (verified in UI hierarchy dumps)
- [x] R8 release build check: minified, signed release APK installs and launches
- [ ] Full string resources — deferred by decision: the app ships single-locale;
      system-level strings (notification channels/titles, app name) live in
      `strings.xml`, in-app Compose copy stays inline until a localization pass
      is requested (extracting ~300 literals now would be churn without a locale)
- [x] Release signing + Play Store listing assets: gitignored
      `keystore.properties` + generated local release keystore wire the release
      signing config; `docs/store-listing/` holds the 512 icon, feature graphic,
      four device screenshots and listing copy

**Manual test pass for Step 9** (SM-A356E, Android 15/16)
1. Fresh install → splash footer reads v1.0 (from BuildConfig); launcher drawer
   shows the new notebook icon.
2. Profile → Reminders: task reminders ON by default, check-in OFF. Turning
   check-in ON shows the system “Allow Student Organizer to send you
   notifications?” dialog; Allow applies the toggle (granted=true in dumpsys).
3. `dumpsys alarm` shows a RTC_WAKEUP CHECK_IN_REMINDER at today 18:00.
4. Create a task due tomorrow (lead = Day before) → `dumpsys alarm` shows
   TASK_REMINDER at today 18:00.
5. Screenshots captured from the live app (home/tasks/calendar/profile) match
   the store assets.
6. Signed release APK: `apksigner verify` passes (v2), installs over the debug
   build after uninstall, launches to onboarding/splash under R8.
7. With animator duration scale set to 0 the app still launches and navigates
   (animations stand still); restored to 1 afterwards.

## Commands

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :app:installDebug
```

## Guard rails

- Never re-enable destructive migrations; chain new Room migrations from v1.
- Do not put data access in composables.
- Keep XML to manifest/theme/resources; new UI is Compose only.
- Prefer explicit foreign keys over string matching for relationships.
