# Member 3 — Timetable & Events

## Scope & Responsibilities
- **UI:** Weekly timetable view (with offline support + Admin timetable CRUD + faculty filter), campus events list, event details with RSVP (`Going` / `Not Going`), and create/edit event editor (instructor/admin).
- **API:** `GET /api/v1/timetable` (plus Admin `POST/PUT/DELETE /api/v1/timetable` with room/instructor/section conflict checks), `CRUD /api/v1/events`, `POST /api/v1/events/{id}/rsvp`, `GET /api/v1/me/events`.
- **Database:** `class_sessions` (timetable slots), `rooms`, `events`, `event_registrations` (RSVPs).
- **Extra:** Local **Room** database cache (`SguDatabase` → `timetable_slots` table) so the weekly timetable works seamlessly offline.

---

## 1. Frontend (`SGU-Mobile/`)

### Files Owned

| Layer | File Path | Purpose |
| --- | --- | --- |
| **Timetable UI** | `app/src/main/java/com/sgu/app/features/schedule/TimetableScreen.kt` | Top-level `Schedule` tab for students: day-of-week filter tabs, grouped daily lecture cards, offline banner, lecture detail bottom sheet, Admin add/edit/delete session dialog with faculty isolation |
| **Timetable Logic** | `app/src/main/java/com/sgu/app/features/schedule/TimetableHelpers.kt` | `GroupedDaySchedule`, `resolveTimetableDayOrder()`, `groupTimetableByDay()` |
| **Home Preview** | `app/src/main/java/com/sgu/app/features/dashboard/StudentDashboardHelpers.kt` | `resolveUpcomingClasses()`, `TodayLectureRowCard` for Home screen preview |
| **Room Offline Cache** | `app/src/main/java/com/sgu/app/core/data/local/TimetableLocalCache.kt` | `@Entity("timetable_slots") TimetableSlotEntity`, `TimetableSlotDao`, `SguDatabase`, `RoomTimetableCache` |
| **Events List UI** | `app/src/main/java/com/sgu/app/features/events/EventsListScreen.kt` | Accessible from Student Home Quick Access & Staff Dashboard: search, `All` / `My RSVPs` filter, pagination, `+` FAB for staff |
| **Event Detail UI** | `app/src/main/java/com/sgu/app/features/events/EventDetailScreen.kt` | Event metadata (date, time, location, capacity/attendees), one-tap **Going / Not Going** RSVP toggle, Edit/Delete for staff |
| **Event Editor UI** | `app/src/main/java/com/sgu/app/features/events/EventEditorScreen.kt` | Create/edit event form (title, description, location, capacity, start/end date & time) with validation |
| **Events VM** | `app/src/main/java/com/sgu/app/features/events/EventsViewModel.kt` | `EventsUiState`, `rsvpEvent()`, `createEvent()`, `updateEvent()`, `deleteEvent()` |
| **Timetable Mutations** | `app/src/main/java/com/sgu/app/features/academic/AcademicViewModel.kt` | `createTimetableSlot()`, `updateTimetableSlot()`, `deleteTimetableSlot()` |
| **Network & Sync** | `app/src/main/java/com/sgu/app/core/network/AcademicApi.kt`, `CommunicationApi.kt`, `AcademicSync.kt`, `CommunicationSync.kt` | Retrofit endpoints for `/timetable` and `/events/*` |
| **Models** | `app/src/main/java/com/sgu/app/core/model/DomainModels.kt`, `AcademicModels.kt` | `TimetableEntry`, `CampusEvent` |

### How the UI & Offline Room Cache Work
1. **Weekly Timetable (`TimetableScreen.kt`)**:
   - Directly reachable via the **Schedule** bottom navigation tab for Students.
   - Groups sessions by day (`Saturday`–`Friday`) with horizontal day chips and clean cards displaying time, course code/name, room/building, and instructor.
   - Tapping any session opens `SguBottomSheet` with full lecture details and a direct **Open course** button.
   - For **Admins**, includes faculty filtering + `+` add button and edit/delete actions per slot (validated against room, instructor, and section time overlaps on the backend).
2. **Offline Room Cache (`TimetableLocalCache.kt` + `AppState.kt` + `AppModule.kt`)**:
   - `SguDatabase` (`Room.databaseBuilder(..., SguDatabase::class.java, "sgu_local.db")`) stores `TimetableSlotEntity` rows in the local SQLite table `timetable_slots`.
   - On every successful timetable sync, `SguAppState.persistCachedSnapshot()` writes the latest timetable slots into Room (`RoomTimetableCache.replaceTimetable()`).
   - On cold start or when offline, `SguAppState` loads `RoomTimetableCache.loadTimetable()` immediately so the student's weekly timetable remains readable with zero internet connectivity.
3. **Campus Events & RSVP (`EventsListScreen.kt`, `EventDetailScreen.kt`, `EventEditorScreen.kt`)**:
   - Accessible from the **Campus Events** Quick Access card on the Student Home screen.
   - `EventDetailScreen` displays live capacity (`registeredCount / capacity`) and toggles RSVP status via `POST /api/v1/events/{id}/rsvp` (`going` / `not_going`).

---

## 2. Backend (`Mobile-Project/`)

### Files Owned & Backend Structure Location

```text
Mobile-Project/app/Modules/
├── Academic/
│   ├── Application/Services/TimetableScheduleService.php   # Room, instructor & section overlap validation
│   ├── Domain/Models/ClassSession.php                      # Maps to `class_sessions` table
│   └── Http/
│       ├── Controllers/TimetableController.php             # Faculty-isolated index + Admin CRUD
│       ├── Requests/StoreTimetableSlotRequest.php
│       ├── Requests/UpdateTimetableSlotRequest.php
│       └── Resources/ClassSessionResource.php
├── Organization/
│   ├── Domain/Models/Room.php
│   └── Http/Controllers/RoomController.php
└── Communications/
    ├── Application/Services/EventRegistrationService.php   # Atomic capacity check & RSVP toggle
    ├── Domain/Models/Event.php
    ├── Domain/Models/EventRegistration.php
    └── Http/
        ├── Controllers/EventController.php
        ├── Requests/StoreEventRequest.php
        ├── Requests/UpdateEventRequest.php
        └── Resources/
            ├── EventResource.php
            └── EventRegistrationResource.php
```

### API Endpoints

| Method | Endpoint | Role / Middleware | Controller Action | Description |
| --- | --- | --- | --- | --- |
| `GET` | `/api/v1/timetable` | `jwt.auth` | `TimetableController@index` | Returns weekly timetable slots (student: enrolled/faculty courses; instructor: assigned courses; admin: all or filtered by `?faculty_id=`) |
| `POST` | `/api/v1/timetable` | `jwt.auth`, `role:admin` | `TimetableController@store` | Creates class session after checking room, instructor, and section time conflicts (`422` on overlap) |
| `PUT` / `PATCH` | `/api/v1/timetable/{session}` | `jwt.auth`, `role:admin` | `TimetableController@update` | Updates session time/day/room/instructor with conflict re-validation |
| `DELETE` | `/api/v1/timetable/{session}` | `jwt.auth`, `role:admin` | `TimetableController@destroy` | Deletes timetable session |
| `GET` | `/api/v1/rooms` | `jwt.auth` | `RoomController@index` | Lists campus lecture halls, labs, and classrooms |
| `GET` | `/api/v1/events` | `jwt.auth` | `EventController@index` | Paginated campus events list with `is_registered` flag for current user |
| `GET` | `/api/v1/me/events` | `jwt.auth` | `EventController@myEvents` | Events the current user has RSVPed to |
| `GET` | `/api/v1/events/{event}` | `jwt.auth` | `EventController@show` | Single event detail |
| `POST` | `/api/v1/events/{event}/rsvp` | `jwt.auth` | `EventController@rsvp` | RSVP `going` or `not_going` with capacity check and `registered_count` update |
| `POST` | `/api/v1/events` | `jwt.auth`, `role:admin,instructor` | `EventController@store` | Creates campus event |
| `PUT` / `PATCH` | `/api/v1/events/{event}` | `jwt.auth`, `role:admin,instructor` | `EventController@update` | Updates campus event |
| `DELETE` | `/api/v1/events/{event}` | `jwt.auth`, `role:admin,instructor` | `EventController@destroy` | Deletes campus event |

---

## 3. Database

### Migration & Seeder Location
- **Timetable Migration:** `Mobile-Project/database/migrations/2026_01_01_000004_create_timetable_and_grades_tables.php` (`class_sessions`)
- **Rooms Migration:** `Mobile-Project/database/migrations/2026_01_01_000002_create_organization_tables.php` (`rooms`)
- **Events & RSVPs Migration:** `Mobile-Project/database/migrations/2026_01_01_000006_create_events_and_rsvps_tables.php` (`events`, `event_registrations`)
- **Seeders:** `AcademicAndOperationsSeeder.php` (class sessions), `OrganizationAndIdentitySeeder.php` (rooms), `CommunicationsSeeder.php` (5 campus events + sample RSVP).

### Tables & Key Columns

| Table | Key Columns | Constraints & Notes |
| --- | --- | --- |
| `class_sessions` | `id`, `public_id`, `institution_id`, `course_section_id` (FK), `room_id` (FK → `rooms.id`), `instructor_employee_id` (FK → `employees.id`), `day_of_week` (`0`–`6`), `starts_at` (TIME), `ends_at` (TIME) | Index `(institution_id, day_of_week, starts_at)` |
| `rooms` | `id`, `public_id`, `institution_id`, `campus_id`, `building`, `code`, `capacity`, `room_type` (`lecture_hall`/`lab`/`classroom`), `is_active` | Unique `(institution_id, code)` |
| `events` | `id`, `public_id`, `institution_id`, `title`, `description`, `location`, `capacity`, `registered_count`, `starts_at`, `ends_at`, `status` | Index `(institution_id, starts_at)` |
| `event_registrations` | `id`, `public_id`, `institution_id`, `event_id` (FK cascade), `user_id`, `status` (`confirmed`/`cancelled`) | Unique `(event_id, user_id)` |
| **Room Local Table:** `timetable_slots` | `id` (PK), `courseId`, `courseCode`, `courseNameEn`, `dayOfWeekEn`, `startTime`, `endTime`, `room`, `buildingEn`, `typeEn`, `instructorEn`, `dayIndex`, `offeringId` | Stored on Android device in `sgu_local.db` for offline access |

---

## 4. End-to-End Flow (Offline-Capable Timetable & Event RSVP)

```mermaid
flowchart TD
    A["TimetableScreen (Schedule Tab)"] --> B{"Online?"}
    B -- Yes --> C["GET /api/v1/timetable → TimetableController@index"]
    C --> D["class_sessions + rooms + course_sections"]
    D --> E["Save to Room DB (timetable_slots) + Update StateFlow"]
    B -- No --> F["RoomTimetableCache.loadTimetable()"]
    F --> A
    E --> A
```
