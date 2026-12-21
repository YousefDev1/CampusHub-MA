# Member 5 — Grades & Admin (Testing & Documentation)

## Scope & Responsibilities
- **UI:** Student Grades screen (`GradesOverviewScreen`, `CourseGradesDetailScreen`), Instructor Grade Entry (coursework-only 0–40 entry, draft/publish/unpublish), and Admin Dashboard & Management screens for Users (block/unblock), Courses (create/edit/archive/restore), and Enrollments (course-card enrollment manager).
- **API:** `GET/POST /api/v1/grades`, `PUT /api/v1/grades/{id}`, `POST /api/v1/grades/{id}/publish|unpublish`, `/api/v1/admin/dashboard`, `/api/v1/admin/analytics`, `/api/v1/admin/users/*`, `/api/v1/admin/courses/*` (including `/restore`), and `/api/v1/admin/enrollments/*`.
- **Database:** `grading_schemes`, `student_course_grades`, plus cross-table admin statistics queries (`users`, `courses`, `enrollments`, `announcements`, `events`).
- **Extra:** Automated backend & mobile test suites, API documentation, test report, and user manual.

---

## 1. Frontend (`SGU-Mobile/`)

### Files Owned

| Layer | File Path | Purpose |
| --- | --- | --- |
| **Student Grades UI** | `app/src/main/java/com/sgu/app/features/academic/GradesOverviewScreen.kt` | Student GPA summary, coursework & final breakdown per course, status badge (`Draft`/`Published`), tap to view detail |
| **Course Grade Detail** | `app/src/main/java/com/sgu/app/features/academic/CourseGradesDetailScreen.kt` | Detailed score breakdown (coursework `/40`, final `/60`, total `/100`, letter grade, grade points) |
| **Grading Rules** | `app/src/main/java/com/sgu/app/core/domain/academic/AcademicGradingRules.kt` | Pure-Kotlin GPA, letter-grade, and score calculation rules (unit-tested) |
| **Role Dashboard UI** | `app/src/main/java/com/sgu/app/features/admin/RoleDashboardScreen.kt` | Admin & Instructor Home screen with centered `KEY STATISTICS` KPI tiles (2×2 for Admin, 2+1 full-width for Instructor) and Quick Actions |
| **Crud Workspace UI** | `app/src/main/java/com/sgu/app/features/admin/RoleCrudWorkspaceScreen.kt` | Hosts Instructor tabs (`Courses`, `Grades` coursework entry) and Admin tabs (`Users`, `Courses`, `Enrollments`) |
| **Admin Sections UI** | `app/src/main/java/com/sgu/app/features/admin/AdminManageSections.kt` | Admin Users list (create, edit, block/unblock), Admin Courses (Active + Archived tabs with soft-delete & restore), Admin Enrollments (course cards → add/remove students; blocks removal if graded) |
| **Admin VM** | `app/src/main/java/com/sgu/app/features/admin/AdminViewModel.kt` | `AdminUiState`, CRUD actions for users, courses (archive/restore), roles, enrollments, pagination |
| **Grade Entry VM** | `app/src/main/java/com/sgu/app/features/academic/AcademicViewModel.kt` | `saveStudentCourseworkGrade()`, `publishGrade()`, `unpublishGrade()` |
| **Network & Sync** | `app/src/main/java/com/sgu/app/core/network/ServicesAndAdminApi.kt`, `ServicesAndAdminApiModels.kt`, `ServicesAdminSync.kt` | Retrofit endpoints for `/grades`, `/admin/dashboard`, `/admin/analytics`, `/admin/users`, `/admin/courses`, `/admin/enrollments` |
| **Models** | `app/src/main/java/com/sgu/app/core/model/AdminModels.kt`, `AcademicModels.kt` | `CourseGrade`, `StudentGradeRow`, `GradeStatus`, `AnalyticsSummary` |

### How the UI Is Built
1. **Student Grades (`GradesOverviewScreen.kt` + `CourseGradesDetailScreen.kt`)**:
   - Accessible from the **Grades** Quick Access card or GPA Hero Card on the Student Home screen.
   - Displays cumulative GPA, credit hours, and per-course cards with coursework score, final score, total, letter grade, and `GradeStatusBadge`.
2. **Instructor Grade Entry (`RoleCrudWorkspaceScreen.kt`)**:
   - Accessible directly from the **Grades** bottom navigation tab for Instructors.
   - Course picker limited strictly to courses assigned to the instructor.
   - Instructors enter **Coursework (0–40)** only (Final exam score is read-only for instructors), with one-tap **Save Draft**, **Publish**, and **Unpublish** controls.
3. **Admin Dashboard & Management (`RoleDashboardScreen.kt` + `AdminManageSections.kt`)**:
   - Direct 5-tab bottom nav: `Home` · `Users` · `Courses` · `Enroll` · `Profile`.
   - **Users Tab:** Search, role filter, pagination, create/edit user, **Block / Unblock** status toggle (hard user deletion is disabled by policy).
   - **Courses Tab:** Segmented `Active` / `Archived` tabs, create/edit course, **Archive (Soft Delete)** and **Restore** actions.
   - **Enrollments Tab:** Clean course cards → tap a course to view enrolled students, enroll faculty-matched students, or remove ungraded students (students with recorded grades cannot be removed).

---

## 2. Backend (`Mobile-Project/`)

### Files Owned & Backend Structure Location

```text
Mobile-Project/app/Modules/
├── AcademicOperations/
│   ├── Application/Services/
│   │   ├── GradebookService.php                    # Coursework/final validation, letter/points calculation, publish/unpublish
│   │   └── GpaCalculatorService.php                # Recomputes student cumulative GPA upon grade publish
│   ├── Domain/Models/
│   │   ├── GradingScheme.php
│   │   └── StudentCourseGrade.php
│   └── Http/
│       ├── Controllers/GradebookController.php     # Role-scoped index, recordGrade, update, publish, unpublish
│       ├── Requests/RecordGradeRequest.php
│       ├── Requests/UpdateGradeRequest.php
│       └── Resources/StudentCourseGradeResource.php
├── Platform/
│   └── Http/Controllers/
│       ├── DashboardController.php                 # /me/dashboard, /instructor/dashboard, /admin/dashboard, /admin/analytics
│       └── HealthController.php                    # /health, /health/ready
├── Identity/
│   ├── Application/Services/UserService.php        # Admin user listing, creation, role assignment
│   └── Http/
│       ├── Controllers/UserController.php          # Admin users CRUD + status suspend/activate + assignRole
│       └── Requests/StoreUserRequest.php, UpdateUserRequest.php, AssignRoleRequest.php
└── Academic/
    └── Http/
        ├── Controllers/CourseController.php        # Admin store, update, soft-delete destroy, restore
        └── Requests/StoreCourseRequest.php, UpdateCourseRequest.php
```

### API Endpoints

| Method | Endpoint | Role / Middleware | Controller Action | Description |
| --- | --- | --- | --- | --- |
| `GET` | `/api/v1/grades` | `jwt.auth` | `GradebookController@index` | Student: own published grades; Instructor: assigned course rosters/grades; Admin: all grades |
| `POST` | `/api/v1/grades` | `jwt.auth`, `role:admin,instructor` | `GradebookController@recordGrade` | Records grade (`coursework_score` 0–40; instructors blocked from editing `final_score`) |
| `PUT` | `/api/v1/grades/{grade}` | `jwt.auth`, `role:admin,instructor` | `GradebookController@update` | Updates existing grade |
| `POST` | `/api/v1/grades/{grade}/publish` | `jwt.auth`, `role:admin,instructor` | `GradebookController@publish` | Publishes grade to student & recalculates GPA |
| `POST` | `/api/v1/grades/{grade}/unpublish` | `jwt.auth`, `role:admin,instructor` | `GradebookController@unpublish` | Moves published grade back to `draft` & recalculates GPA |
| `GET` | `/api/v1/admin/dashboard` | `jwt.auth`, `role:admin` | `DashboardController@admin` | Live KPI counts (`users_count`, `courses_count`, `enrollments_count`, `announcements_count`, `events_count`) |
| `GET` | `/api/v1/admin/analytics` | `jwt.auth`, `role:admin` | `DashboardController@analytics` | Detailed institutional summary statistics |
| `GET/POST/PUT/DELETE` | `/api/v1/admin/users` | `jwt.auth`, `role:admin` | `UserController` | Manage users, block/unblock status, assign roles (`POST /admin/users/{user}/roles`) |
| `GET/POST/PUT/DELETE` | `/api/v1/admin/courses` | `jwt.auth`, `role:admin` | `CourseController` | Manage courses, soft-delete archive, and `POST /admin/courses/{course}/restore` |
| `GET/POST/DELETE` | `/api/v1/admin/enrollments` | `jwt.auth`, `role:admin` | `EnrollmentController` | Manage student enrollments across offerings |

---

## 3. Database

### Migration & Seeder Location
- **Grades Migration:** `Mobile-Project/database/migrations/2026_01_01_000004_create_timetable_and_grades_tables.php` (`grading_schemes`, `student_course_grades`)
- **Seeder:** `Mobile-Project/database/seeders/AcademicAndOperationsSeeder.php` (default 4.0 grading scheme + initial student grades).

### Tables & Key Columns

| Table | Key Columns | Constraints & Notes |
| --- | --- | --- |
| `grading_schemes` | `id`, `public_id`, `institution_id`, `name`, `scale_json` (JSON grade bands), `is_default` | Defines A+..F thresholds and GPA points |
| `student_course_grades` | `id`, `public_id`, `institution_id`, `enrollment_id` (unique FK → `enrollments.id`), `grading_scheme_id` (FK), `coursework_score` (0–40), `final_score` (0–60), `total_score` (0–100), `letter_grade`, `grade_points`, `status` (`draft`/`published`), `published_at`, `deleted_at` | 1:1 with `enrollments`; soft deletes enabled |

---

## 4. Testing & Documentation Deliverables

### Automated Tests
1. **Backend Feature Tests (`Mobile-Project/tests/Feature/CampusHubApiTest.php`):**
   - Run via `php artisan test` (**9 feature tests, 123 assertions — all passing**):
     - Member 1: Register, login, profile update, role access
     - Member 2: Announcements CRUD, course filter, publish & edit notifications
     - Member 3: Timetable & Events RSVP
     - Member 4: Courses, materials upload/download, and search
     - Member 5: Grades entry/publish/unpublish & Admin users/courses/analytics
     - Security & business rules: out-of-scope endpoints removed, faculty isolation, course archive/restore, timetable conflict checks.
2. **Mobile Unit Tests (`SGU-Mobile/app/src/test/java/com/sgu/app/`):**
   - Run via `./gradlew testDebugUnitTest` (**7 test suites — all passing**):
     - `AcademicGradingRulesTest.kt`
     - `DomainMappersTest.kt`
     - `EncryptedSnapshotStoreTest.kt`
     - `GuardedMutationExecutorTest.kt`
     - `SessionGenerationRaceTest.kt`
     - `UnifiedGradesAndScheduleTest.kt`
     - `UserSessionStoreGenerationTest.kt`

### Additional Project Docs
- Root overview & quick start: `README.md`
- Backend API documentation, test report, and user manual: `Mobile-Project/docs/`
- Per-member end-to-end guides: `docs/member-1-*.md` through `docs/member-5-*.md`
