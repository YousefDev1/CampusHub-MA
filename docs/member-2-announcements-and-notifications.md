# Member 2 — Announcements & Notifications

## Scope & Responsibilities
- **UI:** Announcements feed (with course filter & search), announcement detail screen, create/edit announcement screen (instructor/admin), and Notifications Center.
- **API:** `CRUD /api/v1/announcements`, `GET /api/v1/announcements?courseId=...`, publish/pin/mark-read endpoints, and `/api/v1/notifications/*`.
- **Database:** `announcements`, `announcement_audiences`, `announcement_reads`, `notifications`.
- **Extra:** Real-time in-app & Android system notifications (FCM + `CampusLocalNotifier` foreground sync) for both newly published **and** edited announcements.

---

## 1. Frontend (`SGU-Mobile/`)

### Files Owned

| Layer | File Path | Purpose |
| --- | --- | --- |
| **Feed UI** | `app/src/main/java/com/sgu/app/features/announcements/AnnouncementsFeedScreen.kt` | Top-level `Notices` tab (Student & Instructor): search bar, faculty-scoped course filter chips, pagination, `+` FAB for staff |
| **Detail UI** | `app/src/main/java/com/sgu/app/features/announcements/AnnouncementDetailScreen.kt` | Full announcement view, auto-marks read on open, edit/delete/pin actions for authorized author/admin |
| **Editor UI** | `app/src/main/java/com/sgu/app/features/announcements/AnnouncementEditorScreen.kt` | Create & edit announcement form with scope picker (University/Faculty/Department/Course), priority picker, and form validation |
| **Announcements VM** | `app/src/main/java/com/sgu/app/features/announcements/AnnouncementsViewModel.kt` | `AnnouncementsUiState`, create, update, publish, delete, togglePin, markRead, pagination |
| **Notifications UI** | `app/src/main/java/com/sgu/app/features/notifications/NotificationsCenterScreen.kt` | Categorized notifications list (`All`, `Notices`, `Grades`, `Schedule`), mark read, mark all read, delete, deep-link tap |
| **Notifications VM** | `app/src/main/java/com/sgu/app/features/notifications/NotificationsViewModel.kt` | `NotificationsUiState`, mark read, mark all read, delete, pagination |
| **Push & Local Notif** | `app/src/main/java/com/sgu/app/core/notifications/PushMessagingService.kt` | `SguFirebaseMessagingService`, `SguPushTokenManager`, `SguNotificationDeepLinkRouter`, `CampusLocalNotifier` |
| **Sync & Network** | `app/src/main/java/com/sgu/app/core/network/CommunicationApi.kt` | Retrofit endpoints for `/announcements/*` and `/notifications/*` |
| **DTOs & Mapper** | `app/src/main/java/com/sgu/app/core/network/CommunicationApiModels.kt` | `AnnouncementDto`, `NotificationDto`, create/update request payloads |
| **Sync Layer** | `app/src/main/java/com/sgu/app/core/data/sync/CommunicationSync.kt` | Calls Retrofit endpoints and maps DTOs via `CommunicationMapper.kt` |
| **Models** | `app/src/main/java/com/sgu/app/core/model/CommunicationModels.kt` & `DomainModels.kt` | `Announcement`, `AnnouncementScope`, `NotificationItem` |

### How the UI Is Built
1. **Announcements Feed (`AnnouncementsFeedScreen.kt`)**:
   - Accessible directly from the **Notices** bottom navigation tab for Students and Instructors (and from Quick Actions for Admin).
   - Includes a live search bar (`SguSearchBar`) and horizontal `FilterChip` course filters strictly isolated to the user's own faculty courses.
   - Displays pinned indicator, priority badge, course/scope tag, unread dot, and pagination footer (`PaginationFooter`).
   - Instructors and Admins get a clean `+` action button to launch `SguRoute.AnnouncementEditor(null)`.
2. **Announcement Detail (`AnnouncementDetailScreen.kt`)**:
   - Automatically triggers `markAnnouncementRead(id)` via `LaunchedEffect` when opened.
   - Displays full body, author name, timestamp, scope/course metadata, and Edit / Delete / Pin controls for authorized staff.
3. **Announcement Editor (`AnnouncementEditorScreen.kt`)**:
   - **Instructor Scope Enforcement:** Instructors only see their own assigned courses, department, and faculty (never university-wide or other faculties). Admins can target University, any Faculty, Department, or Course.
   - Validates title and body (minimum 2 characters) before saving & publishing.
4. **Notifications Center & System Alerts (`NotificationsCenterScreen.kt` + `PushMessagingService.kt`)**:
   - `MainActivity` requests Android 13+ `POST_NOTIFICATIONS` permission on launch and creates high-priority channel `sgu_campus_notifications`.
   - `CampusApp` silently syncs `/api/v1/notifications` every 25s while authenticated; `CampusLocalNotifier` detects new unread IDs and posts real Android status-bar notifications with deep-link tap navigation (`SguNotificationDeepLinkRouter`) directly to `AnnouncementDetail(id)`.

---

## 2. Backend (`Mobile-Project/`)

### Files Owned & Backend Structure Location

```text
Mobile-Project/app/Modules/Communications/
├── Application/
│   ├── Jobs/FanOutNotificationBatchJob.php        # Inserts notification rows + sends FCM pushes to active tokens
│   └── Services/
│       ├── AnnouncementService.php                # create(), publish(), notifyUpdated(), resolveTargetUserIds()
│       └── FcmPushService.php                     # Firebase HTTP v1 OAuth2 + push dispatcher
├── Domain/Models/
│   ├── Announcement.php
│   ├── AnnouncementAudience.php
│   ├── AnnouncementRead.php
│   └── Notification.php
└── Http/
    ├── Controllers/
    │   ├── AnnouncementController.php             # Full CRUD + faculty/instructor scope + markRead + togglePin
    │   └── NotificationController.php             # list, unreadCount, markRead, markAllRead, destroy
    ├── Requests/
    │   ├── StoreAnnouncementRequest.php
    │   └── UpdateAnnouncementRequest.php
    └── Resources/
        ├── AnnouncementResource.php
        └── NotificationResource.php
```

### API Endpoints

| Method | Endpoint | Role / Middleware | Controller Action | Description |
| --- | --- | --- | --- | --- |
| `GET` | `/api/v1/announcements` | `jwt.auth` | `AnnouncementController@index` | Paginated feed; supports `?courseId=`, `?facultyId=`, `?priority=`, `?q=`; enforces student faculty scope & instructor assigned scope |
| `GET` | `/api/v1/announcements/{id}` | `jwt.auth` | `AnnouncementController@show` | Single announcement with computed `is_read` |
| `POST` | `/api/v1/announcements/{id}/read` | `jwt.auth` | `AnnouncementController@markRead` | Upserts row in `announcement_reads` |
| `POST` | `/api/v1/announcements` | `jwt.auth`, `role:admin,instructor` | `AnnouncementController@store` | Creates draft announcement (validates instructor scope) |
| `PUT` / `PATCH` | `/api/v1/announcements/{id}` | `jwt.auth`, `role:admin,instructor` | `AnnouncementController@update` | Updates announcement; if `published`, calls `notifyUpdated()` to send fresh notifications & reset read status |
| `DELETE` | `/api/v1/announcements/{id}` | `jwt.auth`, `role:admin,instructor` | `AnnouncementController@destroy` | Deletes announcement (author or admin only) |
| `POST` | `/api/v1/announcements/{id}/publish` | `jwt.auth`, `role:admin,instructor` | `AnnouncementController@publish` | Publishes draft & synchronously fans out targeted notifications |
| `POST` | `/api/v1/announcements/{id}/pin` | `jwt.auth`, `role:admin,instructor` | `AnnouncementController@togglePin` | Admin-only pin/unpin toggle |
| `GET` | `/api/v1/notifications` | `jwt.auth` | `NotificationController@index` | Paginated notifications for current user |
| `GET` | `/api/v1/notifications/unread-count` | `jwt.auth` | `NotificationController@unreadCount` | Unread count badge |
| `POST` | `/api/v1/notifications/{id}/read` | `jwt.auth` | `NotificationController@markRead` | Marks single notification read |
| `POST` | `/api/v1/notifications/read-all` | `jwt.auth` | `NotificationController@markAllRead` | Marks all user notifications read |
| `DELETE` | `/api/v1/notifications/{id}` | `jwt.auth` | `NotificationController@destroy` | Deletes user notification |

---

## 3. Database

### Migration & Seeder Location
- **Migration:** `Mobile-Project/database/migrations/2026_01_01_000005_create_announcements_and_notifications_tables.php`
- **Seeder:** `Mobile-Project/database/seeders/CommunicationsSeeder.php` (seeds university, faculty, and course announcements + initial notifications).

### Tables & Key Columns

| Table | Key Columns | Constraints & Indexes |
| --- | --- | --- |
| `announcements` | `id`, `public_id` (ULID), `institution_id`, `author_id`, `course_offering_id` (nullable FK), `title`, `body`, `priority` (`low`/`normal`/`high`/`urgent`), `scope` (`university`/`faculty`/`department`/`course`), `status` (`draft`/`published`), `is_pinned`, `published_at` | Indexes on `(institution_id, status, published_at)` and `(institution_id, is_pinned, id)` |
| `announcement_audiences` | `id`, `announcement_id` (FK cascade), `target_type` (`faculty`/`department`), `target_id` | Index `(target_type, target_id)` |
| `announcement_reads` | `id`, `announcement_id` (FK cascade), `user_id`, `read_at` | Unique `(announcement_id, user_id)` |
| `notifications` | `id`, `public_id` (ULID), `institution_id`, `user_id`, `type`, `title`, `body`, `data_json` (JSON), `operation_key`, `read_at`, `created_at` | Index `(user_id, read_at)` |

---

## 4. End-to-End Flow (Publish / Edit Announcement → Notification)

```mermaid
sequenceDiagram
    participant STAFF as Instructor / Admin App
    participant CTRL as AnnouncementController
    participant SVC as AnnouncementService
    participant JOB as FanOutNotificationBatchJob
    participant DB as notifications & announcement_reads
    participant STU as Student App (CampusLocalNotifier / FCM)

    STAFF->>CTRL: POST /announcements/{id}/publish (or PUT /announcements/{id})
    CTRL->>SVC: publish() or notifyUpdated()
    SVC->>SVC: resolveTargetUserIds() (course / faculty / dept / all)
    SVC->>JOB: dispatchSync(title, body, data, targetUserIds)
    JOB->>DB: Bulk insert notifications + send FCM to active tokens
    STU->>DB: Foreground sync GET /api/v1/notifications (or FCM push)
    STU->>STU: CampusLocalNotifier posts Android status-bar notification
```
