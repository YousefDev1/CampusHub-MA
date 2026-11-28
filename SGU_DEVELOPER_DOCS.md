# SGU Mobile — Complete Developer Documentation

> **Application:** El Saleheya El Gadida University (SGU) Mobile Client  
> **Platform:** Android (Kotlin `2.3.20`, Jetpack Compose BOM `2026.03.01`, Material 3, Haze `2.1.0`)  
> **SDK Targets:** `minSdk = 24` · `targetSdk = 36` · `compileSdk = 37` · `AGP = 9.1.0` · `Gradle = 9.3.1`  
> **Backend API:** Campus Hub REST API v1 (`https://ro2ya-tech.com/api/v1`)

---

## 1. Architecture Overview & SOLID Principles

SGU Mobile follows a unidirectional data-flow (UDF) architecture organized around strict **SOLID** separation of concerns:

```
┌────────────────────────────────────────────────────────────────────────────┐
│  UI Layer (Jetpack Compose — Light/Dark + Arabic RTL/English LTR)          │
│  ui/screens/*  ◄──  ui/components/* (80/20 Glassmorphism + RemoteImageLoader)│
└───────────────────────────────────┬────────────────────────────────────────┘
                                    │ observes StateFlow<CampusUiState>
                                    │ dispatches intent methods
┌───────────────────────────────────▼────────────────────────────────────────┐
│  State & Coordinator Layer (state/)                                        │
│  CampusAppState (Core Navigation, RBAC, Auth Lifecycle, Delegates)         │
│   ├── CampusUiState.kt                                                     │
│   ├── ProfileAndSettingsActions.kt          (Module C)                     │
│   ├── AcademicAndFinanceActions.kt          (Modules D–E)                  │
│   ├── CommunicationAndCommunityActions.kt   (Modules G–I, L–N)             │
│   └── ServicesAndAdminActions.kt            (Modules J–K, P)               │
└───────────────────────────────────┬────────────────────────────────────────┘
                                    │ delegates async IO & state hydration
┌───────────────────────────────────▼────────────────────────────────────────┐
│  Data & Mapping Layer (data/)                                              │
│  RemoteCampusSyncService (Throttled Multi-Page Hydration + Write-Through)  │
│  CampusRepository (In-Memory Snapshot + Academic GPA/Grade State Machine)  │
│  BackendMapper + data/mapper/MapperUtils (ULID + Integer FK Resolution)    │
└───────────────────────────────────┬────────────────────────────────────────┘
                                    │ typed ApiResult<T>
┌───────────────────────────────────▼────────────────────────────────────────┐
│  Network & Security Layer (network/)                                       │
│  CampusApiClient (OkHttp Engine, Single-Flight 401 Refresh, ETag Sync, R2) │
│   ├── ApiResult.kt / ApiSerializers.kt / BackendConfig.kt                  │
│   ├── AuthAndUserApi.kt / AuthApiModels.kt                                 │
│   ├── AcademicApi.kt / AcademicApiModels.kt                                │
│   ├── CampusServicesApi.kt / ApiModels.kt                                  │
│   └── TokenStorage.kt (EncryptedTokenStorage + Write-Through Cache)        │
└────────────────────────────────────────────────────────────────────────────┘
```

### How SOLID Is Applied
* **Single Responsibility (SRP):** Oversized monoliths are split into cohesive domain modules — HTTP core (`CampusApiClient`) is separate from domain endpoint catalogs (`AuthAndUserApi`, `AcademicApi`, `CampusServicesApi`); UI state (`CampusUiState`) and domain actions (`*Actions.kt`) are decoupled from the ViewModel shell (`CampusAppState`); reusable glass surfaces, modifiers, and overlays live in separate files under `ui/components/`.
* **Open/Closed (OCP):** New endpoints or domain actions are added as modular Kotlin extensions/coordinators without modifying the core HTTP transport or UI shells.
* **Liskov Substitution (LSP):** `TokenStorage` is abstracted so `EncryptedTokenStorage` (production Android Keystore) and `InMemoryTokenStorage` (pure-JVM JUnit tests) are 100% interchangeable.
* **Interface Segregation (ISP):** Network results use a sealed `ApiResult<T>` (`Success`, `HttpError`, `NetworkError`) rather than untyped exceptions; each UI screen receives only the state slices and callbacks it needs.
* **Dependency Inversion (DIP):** `CampusAppState` depends on `RemoteCampusSyncService` and `CampusRepository`; `RemoteCampusSyncService` depends on `CampusApiClient` and the `TokenStorage` interface, enabling deterministic `MockWebServer` integration tests with zero Android framework dependencies.

---

## 2. Project Directory & Package Structure

```text
app/src/main/java/com/example/sgumobile/
├── MainActivity.kt                  # Native animated splash (AnimatedImageDrawable) + font pre-warming
├── MainComposeHost.kt               # ViewModelProvider.Factory wiring EncryptedTokenStorage -> CampusApiClient -> RemoteCampusSyncService -> CampusAppState
├── navigation/
│   ├── CampusRoute.kt               # Sealed route graph (Modules A–P) + CampusRbac role guards
│   └── SguApp.kt                    # Root Compose shell, edge-to-edge system bars, Crossfade routing, floating GlassNavigationBar, SnackbarHost
├── model/
│   ├── UserModels.kt                # User, UserRole (7 app roles mapping 13 backend slugs), ActiveSession, PrivacySettings, NotificationPreferences
│   ├── AcademicModels.kt            # Course, CourseMaterial, EnrollmentRecord, Assignment, GradeItem, TranscriptEntry, TimetableEntry, ExamItem, AttendanceRecord
│   ├── CommunicationModels.kt       # Announcement, CampusEvent, ChatConversation, ChatMessage, NotificationItem, SupportTicket, AdminRequest, ComplaintItem, FaqItem
│   ├── SocialModels.kt              # SocialPost, PostComment, StudentGroup, UniversityClub
│   ├── CampusModels.kt              # LibraryBook, LibraryLoanHistoryItem, RoomBuildingInfo, UniversityService, PaymentTransactionItem
│   └── AdminModels.kt               # FacultyItem, DepartmentItem, RolePermissionItem, AuditLogEntry, AnalyticsSummary, SystemSettingItem
├── network/
│   ├── BackendConfig.kt             # Production BASE_URL (https://ro2ya-tech.com/api/v1) & OkHttp timeouts
│   ├── ApiResult.kt                 # Sealed ApiResult<out T> (Success / HttpError / NetworkError)
│   ├── ApiSerializers.kt            # Lenient campusApiJson, FlexibleId/Double/Int serializers, ApiResponse, PaginatedApiResponse (Variants B/C/D), ApiErrorResponse
│   ├── TokenStorage.kt              # TokenStorage interface, InMemoryTokenStorage, EncryptedTokenStorage (AES-256 GCM + in-memory write-through cache + fallback)
│   ├── CampusApiClient.kt           # Core OkHttp client (maxRequestsPerHost=4), sessionGeneration guard, single-flight 401 refresh lock, ETag /sync/delta, R2 binary PUT
│   ├── AuthAndUserApi.kt            # /auth/*, /devices/*, /users/*, /roles/matrix
│   ├── AuthApiModels.kt             # Auth, 2FA, Session, Device, User, RBAC DTOs
│   ├── AcademicApi.kt               # /courses, /offerings, /materials, /enrollments, /class-sessions, /exam-sessions, /attendance, /grades, /assignments
│   ├── AcademicApiModels.kt         # Academic request/response DTOs
│   ├── CampusServicesApi.kt         # /notifications, /announcements, /events, /library, /community, /conversations, /messages, /finance, /media, /service-*, /complaints, /support-tickets, /faqs, /faculties, /departments, /rooms, /programs, /terms, /audit-logs, /search, /analytics, /dashboard, /system-settings, /health
│   └── ApiModels.kt                 # Remaining campus, communication, finance, media, organization & delta sync DTOs
├── data/
│   ├── CampusRepository.kt          # Immutable CampusDataSnapshot holder + GPA calculator + grade transition rules
│   ├── RemoteCampusSyncService.kt   # Throttled (Semaphore=4) multi-page initial hydration, student scoping, device registration, R2 3-step upload, write-through mutations
│   ├── BackendMapper.kt             # Pure DTO -> Domain model mappers across all 12 backend modules
│   └── mapper/
│       └── MapperUtils.kt           # buildIndexedMap (ULID + 1-based integer FK resolution), HH:mm:ss extractTime, computeDurationMinutes, payload formatting, upsertById
├── state/
│   ├── CampusUiState.kt             # Immutable reactive UI state snapshot
│   ├── CampusAppState.kt            # Core ViewModel: navigation, RBAC, theme/locale, login/register/restore/logout, media upload, 90 domain delegates
│   ├── ProfileAndSettingsActions.kt # Profile update, avatar upload, password change (auto re-auth), 2FA, privacy, notification prefs, session revocation
│   ├── AcademicAndFinanceActions.kt # Course enroll/drop, materials, assignments, attendance/excuses, gradebook workflow, Stripe payment intents & refunds
│   ├── CommunicationAndCommunityActions.kt # Announcements, events, chat messaging/reactions/blocks, community posts/groups/clubs, library loans/reservations, notifications
│   └── ServicesAndAdminActions.kt   # Service requests, complaints, support tickets, admin user/faculty/department/course/enrollment/settings CRUD
└── ui/
    ├── theme/                       # Color, GlassSystem, Shape, Spacing, Theme, Type (Thmanyah Sans Arabic/Latin)
    ├── components/
    │   ├── GlassModifiersAndBackdrop.kt # buildSmoothGlassStyle, innerFrostedGlow, outwardAmbientShadow, AmbientGlow, GradientBackground
    │   ├── GlassComponents.kt       # GlassSurface, GlassHeroBackdropCard, GlassCard, GlassContainer
    │   ├── GlassOverlaysAndControls.kt  # GlassBottomSheet, GlassDialog, GlassButton, GlassIconButton, GlassNavigationBar
    │   ├── CampusCards.kt           # High-contrast 80% list surface cards (CampusCard)
    │   ├── CampusDomainCards.kt     # CampusAvatar (local + remote URL), CourseCard, domain summary cards
    │   ├── RemoteImageLoader.kt     # Reusable OkHttp + BitmapFactory LRU memory & disk cache (normalized across rotating R2 presigned URLs)
    │   ├── CampusButtons.kt / CampusInputs.kt / StatusBadges.kt / TimelineComponents.kt / ChatComponents.kt / NavigationComponents.kt / SalheyaLoaders.kt / UiStates.kt
    └── screens/                     # 13 feature packages: auth, student, academic, timetable, announcements, events, chat, social, library, services, support, notifications, instructor, staff, admin
```

---

## 3. UI Design System & Reusable Component Architecture

### 80/20 Glassmorphism Performance Rule
* **~20% Frosted Glass (`GlassHeroBackdropCard`, `GlassNavigationBar`, `CampusTopBar`, `GlassSurface`):** Uses Haze `2.1.0` (`haze`, `haze-blur`, `haze-glass`) with sibling `LocalHazeState` and `LocalChromeHazeState` layers, Gaussian blur, inward white specular rim, and multi-point radial mesh gradients.
* **~80% High-Contrast Surfaces (`CampusCard`):** Used inside `LazyColumn` feeds (courses, grades, timetable, chat, notifications, forms) to maintain smooth 60/120fps scrolling and WCAG 2.2 AA contrast.

### Remote & Local Avatar Pipeline (`RemoteImageLoader` + `CampusAvatar`)
1. On upload (`ProfileHubScreens.kt` → `CampusAppState.updateProfileAvatar`):
   * Image bytes are saved locally under `filesDir/avatars/` for instant preview.
   * `POST /api/v1/media/upload-init` (`category = "avatars"`) returns `{ id, upload_url }`.
   * Raw binary `PUT` uploads directly to Cloudflare R2 presigned URL (using dedicated `r2UploadClient` without leaking `Authorization` headers to R2).
   * `POST /api/v1/media/confirm` transitions `scan_status` to `"clean"`.
   * `PATCH /api/v1/auth/me` persists `avatar_media_id` on the user record.
   * `GET /api/v1/media/{id}/download` resolves a short-lived (120s) presigned download URL stored in `user.avatarUrl`.
2. On login / session restore:
   * `CampusAppState` resolves `user.avatarUrl` from `user.avatarMediaId`.
   * `CampusAvatar` renders `avatarLocalPath` → `avatarUrl` (via `RemoteImageLoader.loadBitmap`) → `avatarRes` → `initials`.
   * `RemoteImageLoader` normalizes cache keys by stripping volatile query strings (`url.substringBefore('?')`) so avatars stay cached on disk and in RAM even after the 120-second presigned signature rotates.

---

## 4. Network, Authentication & Session Lifecycle

### RS256 JWT & Single-Flight Refresh Engine (`CampusApiClient.kt`)
* **Headers:** Every API call sends `Accept: application/json`, `X-Request-Id: <UUID>`, `Authorization: Bearer <JWT>` (on protected routes), and `Idempotency-Key: <UUID>` on transactional POSTs (`POST /enrollments`, `POST /finance/payment-intents`, etc.).
* **Concurrency Protection:** Default OkHttp `Dispatcher` is capped at `maxRequests = 16`, `maxRequestsPerHost = 4`, and `RemoteCampusSyncService` throttles hydration with `Semaphore(permits = 4)`. This prevents bursting 40+ concurrent authenticated requests against the server (which previously caused concurrent `401` rejections and wiped tokens during login).
* **Single-Flight Refresh Lock (`refreshLock`):** Refresh tokens are single-use rotating (`{jti}.{64_hex_secret}`). Replaying a refresh token triggers server-side **family revocation (`AUTH_TOKEN_REUSED`)**. `CampusApiClient` synchronizes all 401 recoveries inside `synchronized(refreshLock)` and reuses any token already rotated by an earlier thread.
* **Session Generation Guard (`sessionGeneration`):** Incremented on every `login`, `register`, `logout`, and terminal expiry. A stale 401 from an old session can never clear tokens belonging to a newly established session.
* **Terminal vs. Transient Refresh Errors:** Only `401`, `403`, `422`, and `500` (malformed token `RuntimeException` per backend spec §5.1) from `POST /auth/refresh` clear tokens and invoke `onSessionExpired()`. Transient `429` / `502` / `503` / `504` responses preserve the session.
* **Password Change Continuity:** Because `POST /auth/change-password` revokes all active tokens server-side (`tokens_invalid_before = now()`), `ProfileAndSettingsActions` automatically re-authenticates with the new password so the user stays signed in seamlessly.
* **Secure Storage (`EncryptedTokenStorage`):** Uses Android Keystore AES-256 GCM `EncryptedSharedPreferences` backed by a synchronized in-memory write-through cache and safe fallback to private `SharedPreferences`. Both prefs files are explicitly excluded in `backup_rules.xml` and `data_extraction_rules.xml` so Android Auto Backup never corrupts the Keystore keyset.

---

## 5. Data Hydration, Pagination & Foreign-Key Resolution

### Live Backend Schema Challenges Solved
1. **Multi-Page Hydration (`fetchAllPages`):** Several Laravel endpoints return fixed 15-item pages (`/courses`: 20 items / 2 pages; `/offerings`: 21 items / 2 pages; `/enrollments`: 83 items / 6 pages; `/class-sessions`: 32 items / 3 pages; `/exam-sessions`: 32 items / 3 pages). `RemoteCampusSyncService` automatically paginates through pages `1..last_page` (bounded by safe caps and `Semaphore(4)`).
2. **ULID vs. Integer Foreign-Key Bridge (`MapperUtils.buildIndexedMap`):** Public resources return 26-char ULIDs as `"id"`, while relational foreign keys (`course_id`, `department_id`, `term_id`, `room_id`, `course_offering_id`, `course_section_id`, `author_id`) are emitted as integer DB IDs (`1`, `5`, etc.). `buildIndexedMap` indexes each resource by its exact `id`, `public_id`, and 1-based positional integer key so courses, enrollments, grades, timetable rooms, exam halls, and community authors resolve accurately.
3. **Student-Scoped Data & Accurate Home Page GPA / Credits / Schedule:**
   * `resolvedStudentNumericId` is derived first from `/sync/delta` (`entities.enrollments` is strictly scoped to the logged-in student) and `/finance/assessments`.
   * For `UserRole.STUDENT`, `RemoteCampusSyncService` calls `GET /grades?student_id=<id>&per_page=100` directly so all student grades (even on later pages of the global `/grades` table) are retrieved in one call.
   * **GPA** is computed using the backend's exact `grade_points` across `PUBLISHED` grades weighted by course credits.
   * **Completed Credits** sums credits from completed enrollments or, when enrollment statuses remain `"enrolled"`, from passing `PUBLISHED` grades (`letterGrade != "F"`).
   * **Transcript (`transcriptEntries`)** is automatically hydrated from `PUBLISHED` grades.
   * **Timetable (`class-sessions`):** Resolves `course_section_id → course_offering_id` using the enrollment table, filters student timetables to the student's actively enrolled sections, parses time-only `HH:mm:ss` strings (`"09:00:00"` → `"09:00"`), maps `room_id` to real room codes/buildings (`HALL-101 · Main Building`), and derives `"Lecture"` / `"Lab"` tags from `room_type`.
   * **Home Page Today's Schedule (`StudentDashboardScreen`):** Matches the real current day of week (`Saturday = 0 .. Friday = 6`) with clean fallback to the student's next scheduled classes.

---

## 6. Complete Backend Endpoint Audit — Missing, Incomplete & Mismatched Endpoints

The table below documents every gap discovered by auditing all 136 backend endpoints (`MOBILE_API_INTEGRATION_GUIDE.md` & live `https://ro2ya-tech.com/api/v1`) against every screen and workflow in **SGU Mobile**.

### A. Missing Backend Endpoints (Currently Blocked in Mobile UI)

| # | Feature / Mobile Screen | Missing Endpoint Needed | Current Mobile Behavior | Priority |
| :--- | :--- | :--- | :--- | :--- |
| 1 | **Staff Service Request Review** (`StaffRequestReviewScreen`) | `PATCH /api/v1/service-requests/{id}/status` (accepting `status`, `staff_note`) | Shows banner: *"Staff status workflow mutation for service requests is not exposed in the backend API yet."* | **High** |
| 2 | **Staff Complaint Status & Resolution** (`ComplaintsListScreen`) | `PATCH /api/v1/complaints/{id}/status` (accepting `status`, `resolution_note`) | Shows banner: *"Updating complaint status is not exposed in the backend API yet."* | **High** |
| 3 | **Support Ticket Status Transition** (`SupportTicketsScreens`) | `PATCH /api/v1/support-tickets/{ticket}/status` (`open`, `in_progress`, `resolved`, `closed`) | Shows banner: *"Ticket status transition endpoint is not exposed in the backend API yet."* | **High** |
| 4 | **Support Ticket Satisfaction Rating** (`TicketDetailScreen`) | `POST /api/v1/support-tickets/{ticket}/rate` (`rating: 1..5`, `feedback`) | Shows banner: *"Ticket rating endpoint is not exposed in the backend API yet."* | **Medium** |
| 5 | **FAQ Helpful Vote** (`FaqListScreen`) | `POST /api/v1/faqs/{faq}/helpful` | Shows banner: *"FAQ helpful vote endpoint is not exposed in the backend API yet."* | **Low** |
| 6 | **Delete Notification** (`NotificationsCenterScreen`) | `DELETE /api/v1/notifications/{notification}` | Shows banner advising user to mark as read instead. | **Low** |
| 7 | **Edit Role Permission Matrix** (`RolesPermissionsScreen`) | `PUT /api/v1/roles/{role}/permissions` | Read-only via `GET /roles/matrix`; toggling permissions shows read-only notice. | **Medium** |
| 8 | **Department Contacts Directory** (`DepartmentDirectoryScreen`) | `GET /api/v1/departments/contacts` (or `phone`, `email`, `office_location`, `head_name` fields on `GET /departments`) | `DepartmentResource` only returns `id`, `name`, `code`, `faculty_id`, `is_active` — no contact phone/email/office. | **Medium** |
| 9 | **Course Roster (Enrolled Students per Offering)** (`CourseRosterScreen`) | `GET /api/v1/offerings/{offering}/roster` (returning student names, university IDs, attendance summary) | `GET /enrollments` only returns integer `student_id` without student profile details. | **High** |
| 10 | **Course Sections Directory** (`TimetableScreen` / `CourseRegistrationScreen`) | `GET /api/v1/course-sections` (or embedding `course_offering_id`, `course_code`, `instructor_name`, `room` inside `GET /class-sessions`) | `ClassSessionResource` only returns integer `course_section_id`, `room_id`, `instructor_employee_id` — requiring client-side inference via `/enrollments`. | **High** |
| 11 | **Student Academic Profile Metadata** (`AcademicProfileScreen`, `StudentDashboardScreen`) | Embed `student_id`, `university_id`, `academic_level`, `gpa`, `completed_credits`, `total_required_credits`, `advisor_name`, `faculty_name`, `department_name` on `GET /auth/me` (or `GET /me/academic-profile`) | App currently computes GPA & credits client-side from `/grades` + `/programs`; `advisorName` and `academicLevel` remain empty. | **High** |
| 12 | **Event Registration State per User** (`EventsListScreen`, `EventDetailScreen`) | Embed `is_registered: bool`, `my_registration_id`, `is_checked_in: bool` in `EventResource` (or `GET /me/events`) | `GET /events` does not indicate whether the logged-in user already RSVP'd, so registration state resets after app restart. | **Medium** |
| 13 | **Community Post `is_liked` & Author Profile** (`CommunityFeedScreen`) | Embed `is_liked: bool`, `author: { id, name, name_ar, avatar_media_id, role }` in `SocialPostResource` and `SocialCommentResource` | `author_id` is an integer FK and `is_liked` is omitted, so liked state resets after restart. | **Medium** |
| 14 | **Real-Time WebSocket Client Integration** (`ChatRoomScreen`) | Server exposes `POST /api/v1/broadcasting/auth` (Pusher Channels), but mobile uses REST pull/refresh | Add Pusher Android SDK subscription to `private-conversation.{id}` (`message.sent`) for instant live chat without refresh. | **Medium** |
| 15 | **Login by University ID** (`WelcomeLoginScreen`) | `POST /api/v1/auth/login` strictly validates `email` (`required|email`) | UI allows entering university ID or email, but backend rejects non-email identifiers with `422`. Backend should accept `identifier` (email OR `students.student_number`). | **High** |

### B. Backend Bugs & Contract Mismatches to Fix Server-Side

| # | Endpoint(s) | Observed Backend Issue | Mobile Mitigation Applied | Recommended Backend Fix |
| :--- | :--- | :--- | :--- | :--- |
| 1 | **All `jwt.auth` endpoints** (`ro2ya-tech.com`) | Firing 20+ concurrent requests causes ~50% to fail with `401 UNAUTHENTICATED ("Invalid or expired token.")`. | Throttled to `maxRequestsPerHost = 4` + `Semaphore(4)` + `sessionGeneration` guard. | Investigate PHP-FPM / SQLite or cache lock contention in `JwtAuthenticate` middleware (`jwt_revoked_tokens` / `jwt_user_watermark`). |
| 2 | `POST /enrollments`, `POST /courses`, `POST /offerings`, `POST /grades`, `POST /assignments`, `POST /attendance`, `POST /faculties`, `POST /departments` | `FormRequest` strictly requires **integer DB PKs** (`integer|exists:...,id`), while all `GET` JSON resources only expose **26-char ULIDs** as `"id"`. | `MapperUtils.buildIndexedMap` + positional integer ID tracking on client. | Accept **both** 26-char ULID (`public_id`) and integer `id` in all `FormRequest`s (matching `GradeController` & `CourseController::materials`), or include `numeric_id` in resources. |
| 3 | `GET /enrollments`, `GET /attendance`, `GET /class-sessions`, `GET /exam-sessions` | Return institution-wide records for students (ignoring `per_page=100`, capped at 15/page) instead of scoping to the authenticated student. | Multi-page `fetchAllPages` + client-side filtering by `studentNumericId` and `activeStudentSectionIds`. | Scope `GET /enrollments`, `GET /grades`, `GET /attendance`, `GET /class-sessions` automatically to `$user->student->id` when caller has only the `student` role, and honor `?per_page` up to 100. |
| 4 | `GET /service-requests` | Omits `title`, `notes`, and embedded `service_catalogue` name. | Client resolves `service_catalogue_id` against `/service-catalogue` and formats `payload`. | Eager-load `serviceCatalogue` and include `service_name` & `notes` in `ServiceRequestResource`. |
| 5 | `POST /auth/refresh` | Throws unhandled `RuntimeException('AUTH_TOKEN_INVALID')` returning `500` instead of `401` on malformed refresh tokens. | Client treats both `401` and `500` on `/auth/refresh` as terminal session expiry. | Throw `AuthenticationException` so `ApiExceptionHandler` returns `401 UNAUTHENTICATED`. |
| 6 | `POST /auth/login` with 2FA enabled | `POST /auth/login` currently issues tokens directly without enforcing a TOTP verification challenge when `two_factor_enabled = true`. | 2FA setup/verify/disable endpoints are fully integrated in Security Settings. | Add optional `two_factor_required` challenge response on `/auth/login` when `two_factor_enabled = true`. |
| 7 | `UserController` / `ServiceRequestController` role slug | `RolesAndPermissionsSeeder` seeds `student_affairs_staff`, while `ServiceRequestController` checks slug `student_affairs`. | Client maps both slugs cleanly. | Align `ServiceRequestController` to check `student_affairs_staff`. |

---

## 7. Testing & Verification Guide

### Running the Full Automated Test Suite
```bash
# Linux / macOS
./gradlew testDebugUnitTest

# Windows PowerShell
.\gradlew testDebugUnitTest
```

### Test Suites Included (`app/src/test/java/com/example/sgumobile/`)
* **`FullBackendIntegrationTest.kt` (8 tests):** End-to-end `MockWebServer` tests covering student login → throttled hydration (`<= 4` concurrent) → `PATCH /auth/me` profile update (regression test for `"Authentication required"`), transient `503` vs terminal `500` refresh handling, `422` validation message extraction, automatic re-auth on `POST /auth/change-password`, 1:1 conversation participant mapping, multi-module mutations, and live DB schema hydration (integer FKs, `HH:mm:ss` timetable times, exam duration, service request payload, student scoping, remote R2 `avatarUrl`).
* **`NetworkAndApiClientTest.kt` (17 tests):** JSON deserialization for all 5 backend envelope variants, `InMemoryTokenStorage`, required headers + `Idempotency-Key`, single-flight concurrent 401 token rotation, R2 presigned upload fail-closed & happy path.
* **`FoundationAndDesignAuditTest.kt` (14 tests):** Design system tokens, GPA/grade workflow state machine, and audit invariants.
* **`WorkflowAndLocalizationTest.kt` (4 tests):** Unauthenticated fail-closed guards, RBAC route enforcement, bilingual EN/AR switching, and logout state cleanup.

### Building & Verifying the APK
```bash
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Verify launcher activity & manifest integrity:
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | grep launchable-activity
# Expected: launchable-activity: name='com.sgu.app.MainActivity'  label='SGU' icon=''
```

---

## 13. Responsive Architecture, Action-Level RBAC, `user_code` Auth & E2E Audit

### 13.1 Adaptive Phone & Tablet Layout System (`ui/theme/ResponsiveSystem.kt`)
- Introduced Material 3 window-width breakpoints (`WindowWidthClass`):
  - **Compact (`< 600dp` — Phones):** `contentMaxWidth = Dp.Unspecified`, `navBarMaxWidth = Dp.Unspecified`, `gridColumns = 2` — preserves 100% native pixel-for-pixel phone geometry.
  - **Medium (`600dp..839dp` — Foldables & Small Tablets):** `contentMaxWidth = 680.dp`, `authMaxWidth = 520.dp`, `navBarMaxWidth = 560.dp`, `gridColumns = 3`.
  - **Expanded (`>= 840dp` — Large Tablets & Landscape):** `contentMaxWidth = 840.dp`, `authMaxWidth = 560.dp`, `navBarMaxWidth = 620.dp`, `gridColumns = 4`.
- `SguApp.kt` wraps the root shell in `ProvideResponsiveMetrics`, keeping `GradientBackground` full-bleed edge-to-edge while centering route content via `Modifier.responsiveContainerWidth(...)` and constraining `GlassNavigationBar` via `Modifier.responsiveNavBarWidth(...)`.
- `AndroidManifest.xml` declares `android:resizeableActivity="true"` and `<supports-screens small/normal/large/xlarge/anyDensity="true" />`.

### 13.2 Action-Level RBAC & Complete 14+ Role Mapping
- `CampusPermission` (`navigation/CampusRoute.kt`) + `CampusRbac.canPerform(role, permission)` + `CampusAppState.requirePermission(permission)` enforce role checks before any privileged server mutation is dispatched, displaying an explicit bilingual permission-denied banner when blocked.
- `BackendMapper.mapRoleSlug` now maps all 14+ backend roles:
  - `super_admin`, `university_admin`, `campus_admin`, `faculty_admin`, `dean`, `faculty_dean` → `UserRole.ADMIN`
  - `department_head`, `dept_head`, `head_of_department` → `UserRole.STAFF_DEPT_HEAD`
  - `instructor`, `teaching_assistant`, `ta`, `lecturer`, `professor`, `doctor` → `UserRole.TEACHING_ASSISTANT`
  - `registrar`, `finance_officer`, `academic_affairs`, `academic_advisor` → `UserRole.STAFF_ACADEMIC_AFFAIRS`
  - `student_affairs_staff`, `student_affairs` → `UserRole.STAFF_STUDENT_AFFAIRS`
  - `support_agent`, `it_support`, `technical_support`, `helpdesk` → `UserRole.STAFF_SUPPORT`
  - `student` → `UserRole.STUDENT`

### 13.3 Zero-Optimistic Server-Authoritative Mutations & Suspended/Inactive Guards
- Every mutating action in `state/*Actions.kt` calls the backend first and only updates `CampusRepository` / `_uiState` on `ApiResult.Success`. Unsupported backend endpoints (`deleteNotification`, `updateRequestStatus`, `updateComplaintStatus`, `updateTicketStatus`, `rateSupportTicket`, `toggleFaqHelpful`, `adminToggleRolePermission`) never mutate local state and show an honest bilingual banner.
- `RemoteCampusSyncService.login()` and `restoreSession()` enforce an active-status check on `/auth/me`: any account whose `status` is `suspended`, `inactive`, `disabled`, or `pending` has its tokens cleared immediately and receives `ApiResult.HttpError(403, "ACCOUNT_<STATUS>")`.

### 13.4 `user_code` + `email` Login Contract & Live Server Probe Findings (`https://ro2ya-tech.com/api/v1/auth/login`)
- `LoginRequest` (`AuthApiModels.kt`) + `CampusApiClient.login` (`AuthAndUserApi.kt`) now automatically detect 4–12 digit `user_code` inputs (e.g., `260001`, `269002`, `268003`) and send `{"user_code": "...", "password": "..."}` without null `email` keys, while email inputs send `{"email": "...", "password": "..."}`.
- `ApiErrorResponse` (`ApiSerializers.kt`) and `CampusApiClient.parseResponse` now parse both Campus Hub's `{"error": {"code", "message", "details"}}` and Laravel's top-level `{"message", "errors": {"field": [...]}}`.
- **Live Server Probe Findings:**
  - `POST /api/v1/auth/login` with `{"email": "student@cu.edu.eg", "password": "Secret123!"}` → **HTTP 422** (`The user code field is required.`).
  - `POST /api/v1/auth/login` with `{"user_code": "student@cu.edu.eg", "password": "Secret123!"}` → **HTTP 422** (`The user code field format is invalid.`).
  - `POST /api/v1/auth/login` with `{"user_code": "260001" | "269001" | "269002" | "260029" | "260030" | "268003", "password": "Secret123!"}` → passes validation and returns **HTTP 401** (`Invalid credentials.`), indicating the live database on `ro2ya-tech.com` either has not been seeded with the `26xxxx` / `Secret123!` dataset yet or uses different seeded passwords.
  - Rate limit observed on `/auth/login`: `x-ratelimit-limit: 10` requests per minute.

### 13.5 Automated Test Verification (52 / 52 Passed)
- `AuthRbacResponsiveE2ETest` (9 tests): `user_code` vs `email` login, Laravel 422 error parsing, suspended (`260029`) & inactive (`260030`) rejection, 14+ role mappings, RBAC route & action matrix, ANU (`268003`) tenant isolation, server-authoritative mutation failure, and responsive phone/tablet breakpoints.
- `NetworkAndApiClientTest` (17 tests), `FoundationAndDesignAuditTest` (14 tests), `FullBackendIntegrationTest` (8 tests), `WorkflowAndLocalizationTest` (4 tests) — **52/52 passing, 0 failures, 0 errors**.


---

## 14. SGU Rebrand (`com.sgu.app`), Beta Release Configuration, Categorized Components & Caching

### 14.1 Project Identity & Beta Build Configuration
- **Project Name:** `SGU` (`settings.gradle.kts`, clean `SGU/` root folder, zero `example` or `sgumobile` references).
- **Package / Application ID / Namespace:** `com.sgu.app` (`Theme.SGU`).
- **Beta Release Metadata:** `versionName = "1.0.0-beta.1"`, `versionCode = 1`, `BuildConfig.IS_BETA = true`, `BuildConfig.APP_CHANNEL = "beta"`, `BuildConfig.API_BASE_URL = "https://ro2ya-tech.com/api/v1"`.
- **Android Permissions & Security:**
  - `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, optional `CAMERA` (`android:required="false"`), `READ_MEDIA_IMAGES` (API 33+), `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`).
  - `res/xml/network_security_config.xml`: strict HTTPS-only (`cleartextTrafficPermitted="false"`) in production with loopback-only exception (`localhost`, `127.0.0.1`, `10.0.2.2`) for local testing.
  - `app/proguard-rules.pro`: R8/ProGuard keep rules for Kotlinx Serialization DTOs/serializers, OkHttp, and Tink.
  - `android:enableOnBackInvokedCallback="true"`, `android:resizeableActivity="true"`, `<supports-screens small/normal/large/xlarge/anyDensity="true" />`.

### 14.2 Categorized Component Architecture (`com.sgu.app.ui.components.*`)
- `buttons/` — `CampusButtons.kt`
- `cards/` — `CampusCards.kt`, `CampusDomainCards.kt`, `TimelineComponents.kt`
- `inputs/` — `CampusInputs.kt`
- `navigation/` — `NavigationComponents.kt`
- `glass/` — `GlassComponents.kt`, `GlassModifiersAndBackdrop.kt`, `GlassOverlaysAndControls.kt`
- `feedback/` — `SalheyaLoaders.kt`, `StatusBadges.kt`, `UiStates.kt`
- `media/` — `RemoteImageLoader.kt`
- `chat/` — `ChatComponents.kt`

### 14.3 Smart Request Caching, Deduplication & Initial Loading State
- **10 MB OkHttp Disk Cache** (`sgu_http_cache` in `appContext.cacheDir`) + **30-second Session-Isolated In-Memory GET Cache** (keyed by `sessionGeneration|url`, max 96 entries) + **In-Flight GET Deduplication** (`inFlightGetLocks`) to save mobile data and prevent burst duplicate requests.
- **Automatic Cache Invalidation:** Any `POST`, `PUT`, `PATCH`, or `DELETE` request, pull-to-refresh (`refreshFromBackend()`), or `logout()` immediately clears the GET cache so screens never show stale data.
- **Guaranteed Loading State:** `SguApp.kt` renders `LoadingStateView` whenever `isPostLoginRoute && uiState.isLoading` so screens never flash empty states before backend hydration completes.

### 14.4 Live Server Login Schema Verification (`POST /api/v1/auth/login`)
- Probed `POST https://ro2ya-tech.com/api/v1/auth/login` with `{}` → **HTTP 422**:
  - `errors.user_code`: `"The user code field is required."`
  - `errors.password`: `"The password field is required."`
- Probed `POST https://ro2ya-tech.com/api/v1/auth/register` with `{}` → **HTTP 422**: requires `name`, `email`, `password`.
- **Total Verified Automated Tests:** **54 / 54 passed** (`AuthRbacResponsiveE2ETest` 11, `NetworkAndApiClientTest` 17, `FoundationAndDesignAuditTest` 14, `FullBackendIntegrationTest` 8, `WorkflowAndLocalizationTest` 4).

---

## 15. Library Upgrades, Real-Time Offline Mode & Performance Optimization

### 15.1 Upgraded Dependencies (`gradle/libs.versions.toml`)
- `com.squareup.okhttp3:okhttp` / `logging-interceptor` / `mockwebserver`: **`4.12.1`** (latest 4.12.x security patch)
- `org.jetbrains.kotlinx:kotlinx-serialization-json`: **`1.9.0`**
- `androidx.security:security-crypto`: **`1.1.0`** (stable release, replaced `1.1.0-alpha06`)
- Core stack already current: AGP `9.1.0`, Kotlin `2.3.20`, Compose BOM `2026.03.01`, Core KTX `1.18.0`, Lifecycle `2.10.0`, Activity `1.13.0`, Coroutines `1.10.2`, Navigation 3 `1.0.1`, Haze `2.1.0`.

### 15.2 Real-Time Offline Mode (`network/NetworkMonitor.kt`, `CampusApiClient.kt`, `CampusAppState.kt`, `SguApp.kt`)
- `NetworkMonitor` uses Android `ConnectivityManager.registerDefaultNetworkCallback` (`NET_CAPABILITY_INTERNET` + `NET_CAPABILITY_VALIDATED`) to emit instant online/offline transitions without polling.
- **Instant Offline Fast-Fail & Cache Survival:** When offline, `CampusApiClient` still serves valid in-memory/disk cached GET responses, while uncached writes/reads fail in `0ms` with `NetworkError("No internet connection.")` instead of hanging for a 15-second socket timeout.
- **Offline UX:** Shows a floating animated bilingual Offline status pill at the top without breaking layouts, displays `OfflineStateView` with Retry when no cached data is available yet, blocks offline login attempts with an immediate bilingual message, and automatically runs `syncDelta()` when connectivity returns.

### 15.3 Performance Optimizations
- Added explicit OkHttp `ConnectionPool(5, 5, TimeUnit.MINUTES)` + `retryOnConnectionFailure(true)` in `CampusApiClient` and `RemoteImageLoader` for warm TLS/HTTP2 socket reuse.
- Added power-of-2 `BitmapFactory` downsampling (`max 512px`, `RGB_565`) in `RemoteImageLoader` to prevent memory spikes and keep 60/120fps scrolling smooth.
- **Verified Automated Suite:** **55 / 55 tests passing** (including `offlineMode_servesCachedGetAndFastFailsUncachedCalls`).

---

## 16. Real-Time Chat Integration, Session Restore UX & Persistent Language Preferences

### 16.1 100% Real Chat Integration (Zero Demo/Static Data)
- `ChatListScreen` automatically fetches live conversations from `GET /conversations` on open (`appState.refreshConversations`) and keeps the **New Message** action accessible even when the inbox is empty.
- `ChatRoomScreen` runs a live 5-second polling loop while open and online (`appState.loadConversationMessages(conversationId, silent = true)`), automatically pausing offline and stopping on exit.
- `CampusApiClient` explicitly bypasses the 30-second GET memory cache for `/conversations*` and `/messages*` so incoming messages are never stale.
- `CommunicationAndCommunityActions.execLoadConversationMessages` extracts real message attachments into `sharedMediaItems` for `SharedMediaScreen`, and `BackendMapper.mapConversation` prioritizes real group `title` over member names.

### 16.2 Eliminating the "Signing in..." Login Screen Flash on App Reopen
- `RemoteCampusSyncService.hasSavedSession()` checks synchronously whether a persisted access/refresh token exists.
- `CampusAppState` initializes `isRestoringSession = syncService?.hasSavedSession() == true` before the first frame; `SguApp` renders a clean branded `LoadingStateView` (`Restoring your SGU session...`) until hydration completes and lands directly on the user's Home screen without flashing `WelcomeLoginScreen`.

### 16.3 Persistent Language & Theme Preferences (`network/AppPreferencesStorage.kt`)
- `SharedPreferencesAppPreferences` (`sgu_app_preferences`) persists `isArabic` and `isDarkTheme` across app restarts and logouts.
- `CampusAppState` reads persisted preferences synchronously on cold start (zero English-to-Arabic flicker) and syncs `preferred_locale` (`"ar"` / `"en"`) to `PATCH /auth/me` when authenticated.
- **Verified Automated Suite:** **58 / 58 tests passing**.
