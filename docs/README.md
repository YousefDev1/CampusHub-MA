# Campus Hub (CampusHub-MA) — Team Documentation

Complete end-to-end documentation (**Frontend + Backend + Database**) for all 5 team members of **Campus Hub (Smart University Services)**.

## Team Member Guides

| Member | Module Owned | Documentation |
| --- | --- | --- |
| **Member 1** | Authentication & Profiles (Team Leader) | [member-1-authentication-and-profiles.md](./member-1-authentication-and-profiles.md) |
| **Member 2** | Announcements & Notifications | [member-2-announcements-and-notifications.md](./member-2-announcements-and-notifications.md) |
| **Member 3** | Timetable & Events | [member-3-timetable-and-events.md](./member-3-timetable-and-events.md) |
| **Member 4** | Courses & Materials | [member-4-courses-and-materials.md](./member-4-courses-and-materials.md) |
| **Member 5** | Grades & Admin (Testing & Documentation) | [member-5-grades-and-admin.md](./member-5-grades-and-admin.md) |

---

## Overall System Architecture

```mermaid
flowchart LR
    UI["Android App (SGU-Mobile)<br/>Kotlin · Jetpack Compose Material 3<br/>Navigation Compose · MVVM · StateFlow"]
    CACHE["Local Persistence<br/>Room DB (timetable_slots)<br/>Encrypted SharedPreferences + Snapshot Cache"]
    API["Laravel 12 REST API (Mobile-Project)<br/>/api/v1/* · RS256 JWT · Role Middleware"]
    DB["Relational Database<br/>SQLite / MySQL<br/>7 Consolidated Migrations"]

    UI <--> CACHE
    UI <-->|Retrofit + OkHttp + Bearer JWT| API
    API <--> DB
```

---

## Frontend Structure (`SGU-Mobile/`)

Architecture: **Kotlin + Jetpack Compose (Material 3) + Navigation Compose + MVVM (`ViewModel` + `StateFlow`) + Hilt DI + Retrofit + Room**.

```text
SGU-Mobile/app/src/main/java/com/sgu/app/
├── CampusApplication.kt              # Hilt @HiltAndroidApp entry point
├── MainActivity.kt                   # Launch animation, POST_NOTIFICATIONS, deep links
├── MainComposeHost.kt                # Compose host & first-frame handoff
├── navigation/
│   ├── AppRoute.kt                   # Sealed routes, role bottom-nav tabs, RBAC matrix
│   └── CampusApp.kt                  # Root Scaffold, HorizontalPager, NavHost, snackbar, live sync
├── state/
│   ├── AppState.kt                   # Global SguAppState ViewModel (navigation, session, snapshot)
│   ├── AppStateSession.kt            # Session hydration, login/logout lifecycle
│   ├── AppStateSync.kt               # Per-route scoped refresh & silent notification sync
│   └── UiState.kt                    # Immutable SguUiState & SguDataSnapshot
├── core/
│   ├── common/                       # Base SguFeatureViewModel & shared helpers
│   ├── data/                         # Repository, RemoteSyncService, UserSessionStore, Room cache, mappers
│   ├── designsystem/                 # Material 3 light theme, tokens, cards, controls, top/bottom nav
│   ├── di/                           # Hilt AppModule (Retrofit, OkHttp, Room, SessionStore)
│   ├── domain/                       # AcademicGradingRules (GPA & grade thresholds)
│   ├── model/                        # Immutable domain models (User, Course, Announcement, Event, Grade...)
│   ├── network/                      # Retrofit interfaces, DTOs, JWT interceptor, token storage
│   └── notifications/                # SguFirebaseMessagingService + CampusLocalNotifier + deep link router
└── features/
    ├── auth/                         # Splash, Login, Register (Member 1)
    ├── profile/                      # Profile & Edit Profile + Avatar upload (Member 1)
    ├── dashboard/                    # Student Home Dashboard (GPA card, Quick Access, Today's Schedule)
    ├── announcements/                # Feed, Detail, Create/Edit Editor (Member 2)
    ├── notifications/                # Notifications Center (Member 2)
    ├── schedule/                     # Weekly Timetable + Admin Timetable CRUD (Member 3)
    ├── events/                       # Events List, Detail + RSVP, Create/Edit Editor (Member 3)
    ├── academic/                     # Courses, Course Detail, Materials Viewer, Student Grades (Members 4 & 5)
    └── admin/                        # Role Dashboard, Users/Courses/Enrollments/Grades Workspaces (Member 5)
```

---

## Backend Structure (`Mobile-Project/`)

Architecture: **Laravel 12 Modular Monolith** with strict separation per domain (`Http/Controllers`, `Http/Requests`, `Http/Resources`, `Application/Services`, `Domain/Models`). All API routes are prefixed with `/api/v1` via `routes/api.php`.

```text
Mobile-Project/
├── routes/api.php                    # All /api/v1 REST endpoints grouped by Member 1–5
├── app/
│   ├── Shared/                       # Cross-cutting infrastructure
│   │   ├── Auth/                     # DatabaseTokenBlacklist
│   │   ├── Domain/                   # InstitutionContext, HasPublicId (ULID), ScopedToInstitution
│   │   ├── Exceptions/               # ApiExceptionHandler (uniform JSON error envelope)
│   │   ├── Http/Controllers/         # BaseApiController (success, created, paginated, error)
│   │   ├── Http/Middleware/          # JwtAuthenticate, RequireRole, Idempotency, RequestId, SecurityHeaders
│   │   └── Infrastructure/Models/    # JwtRevokedToken, MediaFile
│   └── Modules/
│       ├── Identity/                 # Auth, JWT, Users, Roles, Profiles, Devices (Members 1 & 5)
│       ├── Organization/             # Faculties, Departments, Programs, AcademicYears, Terms, Rooms
│       ├── Communications/           # Announcements, Notifications, FCM Push, Events, RSVPs (Members 2 & 3)
│       ├── Academic/                 # Courses, Offerings, Sections, Enrollments, Timetable (Members 3 & 4)
│       ├── AcademicOperations/       # Course Materials, Grading Schemes, Student Grades, GPA (Members 4 & 5)
│       ├── Files/                    # Presigned/direct media upload & signed download (Member 4)
│       ├── Search/                   # Unified search across courses & announcements (Member 4)
│       └── Platform/                 # Health checks & Role/Admin Dashboard Analytics (Member 5)
├── database/
│   ├── migrations/                   # 7 clean consolidated migration files
│   └── seeders/                      # 5 Faculties, 8 Departments, 25 Students, 25 Instructors, 2 Admins
└── tests/Feature/CampusHubApiTest.php # End-to-end API test suite (9 tests, 123 assertions)
```

---

## Database Migrations Overview (`Mobile-Project/database/migrations/`)

| Migration File | Tables Created | Primary Owner |
| --- | --- | --- |
| `0001_01_01_000001_create_framework_tables.php` | `cache`, `jobs`, `failed_jobs`, `jwt_revoked_tokens`, `media_files`, `idempotency_keys` | Shared / Member 1 & 4 |
| `2026_01_01_000001_create_identity_and_roles_tables.php` | `institutions`, `campuses`, `users`, `profiles`, `roles`, `user_role_assignments`, `refresh_tokens`, `user_devices`, `employees`, `students` | Member 1 & 5 |
| `2026_01_01_000002_create_organization_tables.php` | `faculties`, `departments`, `programs`, `academic_years`, `terms`, `rooms` | Shared / Member 3 & 5 |
| `2026_01_01_000003_create_courses_and_enrollments_tables.php` | `courses`, `course_offerings`, `course_sections`, `course_instructors`, `enrollments`, `course_materials` | Member 4 & 5 |
| `2026_01_01_000004_create_timetable_and_grades_tables.php` | `class_sessions`, `grading_schemes`, `student_course_grades` | Member 3 & 5 |
| `2026_01_01_000005_create_announcements_and_notifications_tables.php` | `announcements`, `announcement_audiences`, `announcement_reads`, `notifications` | Member 2 |
| `2026_01_01_000006_create_events_and_rsvps_tables.php` | `events`, `event_registrations` | Member 3 |
