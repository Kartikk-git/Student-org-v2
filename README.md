# Student Organizer v2

A Compose-first rebuild of Student Organizer. Kotlin + Jetpack Compose + Material 3,
with as little XML as possible (only the manifest, launch theme and the attachment
FileProvider paths are XML).

**Current status:** `v1.0.0` — paper-and-ink theme, animated navigation, PBKDF2
accounts with launch-time session re-validation, a required four-step student profile,
the Room v4 schema with real v1→v2→v3→v4 migrations, a working course list with
add / edit / delete, a task list grouped by due date with completion, filters,
priorities and course links, notes with search, pinning, course links and copied
file attachments, a calendar with a swipeable month grid, per-day agenda and
one-tap attendance marking with streaks, a fully wired home dashboard
(attendance percentage, Up next agenda, per-course summaries, pull-to-refresh),
profile settings with working deadline/check-in reminder alerts, a branded
launcher icon, reduced-motion support, and a signed R8 release build.
Every screen renders only data that is actually stored: empty sections show honest
empty states, never sample rows.

There is no guest mode. An account must sign in, and a new account must finish the
student profile before the main app opens.

## Screenshots

| Home | Tasks | Calendar | Profile |
|---|---|---|---|
| <img src="docs/store-listing/screenshots/home.png" width="200" alt="Home dashboard with courses, Up next task and attendance"> | <img src="docs/store-listing/screenshots/tasks.png" width="200" alt="Tasks grouped by due date"> | <img src="docs/store-listing/screenshots/calendar.png" width="200" alt="Calendar month grid with attendance streak and agenda"> | <img src="docs/store-listing/screenshots/profile.png" width="200" alt="Profile with reminder settings"> |

## Stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.2.10 (AGP 9.5.3 built-in Kotlin) |
| UI | Jetpack Compose + Material 3, no XML layouts |
| Navigation | Navigation Compose (root graph + nested tab graph) |
| State | StateFlow + Compose state, one ViewModel per feature |
| Local data | Room 2.8.5 (KSP), schema exported to `app/schemas/` |
| Min / target / compile SDK | 24 / 36 / 37.1 |
| Java | 17 + core library desugaring (`java.time` on API 24) |

## Run

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:installDebug   # with a device/emulator connected
```

Or open the folder in Android Studio and run `app`.

## What works today

- **Accounts:** register with name, email and password; sign in; sign out; duplicate
  emails are rejected case-insensitively; passwords are PBKDF2 hashes.
- **Student profile:** mandatory wizard (Personal → Course → Year → Contact) collecting
  full name, roll/enrollment number, date of birth, programme, branch, year, semester,
  section, phone, optional guardian phone and address. Profile reopens the same wizard
  in edit mode.
- **Courses:** real subject list from Room, add/edit sheet with code uniqueness and
  colour, per-course task/note counts, detail screen, cascade delete confirmation.
- **Tasks:** real Room list grouped Overdue → Today → Tomorrow → This week → Later →
  Completed, animated checkbox, All/Open/Done filters, overdue treatment, add/edit sheet
  with date picker, optional course link and Low/Normal/High priority.
- **Home:** greeting/date plus live course/task/note counts; per-course summaries
  (open tasks, notes, next due); an “Up next” agenda with the next deadline featured
  (overdue/due-today pills, high-priority flags); an attendance card with the real
  present percentage, today's status, proportion bar and streak. Pull-to-refresh
  recomputes from the same Room Flows, and cards deep-link to their tabs.
- **Notes:** real Room list with token search, course chips, pinned section, detail
  screen and an editor that copies picked files into app storage (cleaned up on
  delete/replace/cancel) and opens them again through a FileProvider chooser.
- **Calendar:** Monday-first month grid you can swipe or step through, attendance /
  task-due dots per day, a selected-day card with one-tap attendance cycling
  (Present → Absent → clear; long-press clears with confirmation), the day's agenda,
  month present/absent summary and a present-streak pill.
- **Profile:** real student record (edits update the header immediately), theme
  mode, reminder settings that actually fire (permission requested on first
  enable; alarms resync on foreground, edits and reboot), About with the
  BuildConfig version/credits, and sign-out.

## Structure

```
com.kartik.studentorganizer
├── MainActivity.kt               # edge-to-edge Compose host
├── StudentOrganizerApp.kt        # Application + container
├── AppContainer.kt               # manual DI (prefs, database, repositories)
├── StudentOrganizerRoot.kt       # theme + aurora background + nav host
├── navigation/                   # route constants + root NavHost
├── core/
│   ├── designsystem/
│   │   ├── theme/                # colors, typography, shapes, theme modes
│   │   └── component/            # GlassCard, GradientButton, AuroraBackground,
│   │                             # AnimatedBottomBar, Avatar, ...
│   ├── data/
│   │   ├── local/                # Room database, DAOs, entities, migrations
│   │   ├── prefs/                # AppPreferences (session + settings)
│   │   └── repository/           # Organizer, User, Auth and Profile repositories
│   ├── notifications/            # ReminderScheduler, receivers, reminder times
│   ├── model/                    # enums shared across layers (roles, statuses)
│   └── util/                     # date/time, phone and haptics helpers
└── feature/
    ├── splash/ onboarding/ auth/ setup/
    ├── main/                     # bottom bar + nested tab NavHost
    ├── home/ courses/ notes/ calendar/ assignments/
    └── profile/ common/          # settings, shared empty-state layout
```

## Rules for this rebuild

1. **Compose first.** No XML layouts, `findViewById`, ViewBinding or Fragments.
2. **Design tokens only.** Read colors from `MaterialTheme.colorScheme` or
   `MaterialTheme.organizerColors`; never hardcode hex in screens.
3. **Feature folders.** A feature owns its screens, ViewModel and private components.
   Shared look-and-feel goes in `core/designsystem`.
4. **One data owner.** Screens talk to ViewModels → repositories → DAOs. No screen
   touches Room directly.
5. **Dates are typed.** Store instants as epoch millis and calendar days as
   `LocalDate` (epoch-day for day-only records, local midnight for task due dates).
   No free-form date strings.
6. **Immersive by default.** Animated transitions, haptics, aurora background and
   edge-to-edge are part of the baseline, not a later polish pass.
7. **No invented data.** If a feature has no rows, show a real empty state. Never ship
   demo accounts, sample timetable entries or fake statistics.

## Workflow

The app is built one testable step at a time. See `docs/ROADMAP.md` for the current
checklist and `docs/ARCHITECTURE.md` for the technical map.
