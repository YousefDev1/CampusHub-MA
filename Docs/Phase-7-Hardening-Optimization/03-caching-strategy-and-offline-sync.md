# Task 03: Multi-Tier Shared Caching, Role Dashboards, Mobile Offline Sync & RabbitMQ Queue Tuning

**Module(s):** `Reporting`, `Identity`, `Organization`, `Academic`, `Notifications`, `Shared/Cache`  
**Endpoints:**  
- `GET /api/v1/me/dashboard`  
- `GET /api/v1/instructor/dashboard`  
- `GET /api/v1/staff/dashboard`  
- `GET /api/v1/admin/dashboard`  
- `GET /api/v1/sync/delta`

**Dependencies:** Phases 0–6, Task 02 (N+1 & Index Tuning)

---

## 1. Objective

Implement tenant-safe shared MySQL caching (`CACHE_STORE=database` using `cache` and `cache_locks`, zero Redis) with stampede protection (`Cache::lock`), event-driven key-version invalidation on `DB::afterCommit()`, purpose-built role-aware mobile dashboard aggregates (replacing dozens of cascading client HTTP calls), conditional `ETag` / `If-None-Match` (`304 Not Modified`) responses + `/sync/delta` offline mobile contract for Android Room, and tuned **RabbitMQ (`AMQP 0-9-1`)** queue/worker topologies managed by Supervisor.

---

## 2. Database & Infrastructure Notes

No new schema tables are required; Task 03 verifies `cache` / `cache_locks` performance and optimizes `updated_at` indexes used by delta sync queries (`announcements`, `events`, `class_sessions`, `enrollments`, `course_materials`, `notifications`).

### Cache Safety Rules (NON-NEGOTIABLE)
1. Every cache key holding domain data **MUST** include `inst:{institutionId}:` (and `user:{userId}:` or `scope:{scopeHash}:` for personalized data).
2. **NEVER** call `Cache::tags()` (unsupported by `CACHE_STORE=database`) — always use **versioned keys** (`v{ver}`) stored per institution/user.
3. **NEVER** cache unpublished grades, private chat messages, or temporary signed media URLs in shared or long-lived cache keys.
4. All invalidation triggers execute via `DB::afterCommit(...)` or Outbox listeners so rolled-back transactions never poison or evict cache prematurely.

---

## 3. Caching Architecture & TTL Matrix (`CACHE_STORE=database`)

| Data Domain | Cache Key Pattern | TTL | Stampede Guard | Invalidation Trigger |
|---|---|---|---|---|
| User Permissions & Org Scopes | `inst:{instId}:rbac:user:{userId}:v{ver}` | 3600s | `Cache::lock` (5s) | Role assignment create/revoke, role permission sync |
| Institution Platform Settings | `inst:{instId}:settings` | 3600s | `Cache::lock` (5s) | `PlatformSettingService::updateSetting()` |
| Org Hierarchy & Academic Calendar | `inst:{instId}:org:v{ver}:...` | 86400s | Version token bump | Faculty/Dept/Program/Level/Term/Room mutation |
| Course Catalog & Offerings List | `inst:{instId}:catalog:term:{termId}:v{ver}` | 1800s | Version token bump | Course/Offering/Section create/update |
| Unread Notification Count | `inst:{instId}:notif:user:{userId}:unread` | 300s | Direct atomic clear | Notification insert chunk, `markRead`, `markAllRead` |
| Student Dashboard Aggregate | `inst:{instId}:dash:student:{userId}:v{ver}` | 180s | `Cache::lock` (3s) | Enrollment, grade publication, session reschedule, notification |
| Instructor Dashboard Aggregate | `inst:{instId}:dash:inst:{userId}` | 180s | `Cache::lock` (3s) | Section assignment, session change, submission received |
| Admin / Staff Dashboard Aggregate | `inst:{instId}:dash:admin:{instId}:{scopeKey}` | 300s | `Cache::lock` (5s) | Scheduled refresh / explicit bust |

---

## 4. Application Services (`DashboardAggregatorService` & `DeltaSyncService`)

### 4.1 `DashboardAggregatorService`
Builds purpose-specific aggregate payloads in 2–4 indexed eager-loaded queries (never 30+ serial calls) and attaches `ETag` + `last_synced_at` metadata:
1. **`studentDashboard(User $user)` (`/me/dashboard`)**:
   - Current/active term summary + timezone.
   - Today's & next-48h `class_sessions` for student's active enrollments (with room & course code).
   - Upcoming `assignments` due within 7 days (excluding already submitted).
   - Unread notification count + top 5 recent unread/urgent `announcements`.
   - Next 3 registered/upcoming `events`.
   - Latest published `academic_standing` summary (`term_gpa`, `cumulative_gpa`, `earned_credits`) — strictly published only!
2. **`instructorDashboard(User $user)` (`/instructor/dashboard`)**:
   - Assigned active sections for current term + `enrolled_count`.
   - Today's teaching `class_sessions` + pending `attendance_excuse_requests` count.
   - Ungraded `submissions` count + gradebook status per offering (`draft`, `submitted`, `published`).
3. **`staffDashboard(User $user)` (`/staff/dashboard`)**:
   - Counts & top urgent items within actor's organizational scope: `service_requests` assigned / pending SLA, open `support_tickets`, pending `grade_amendments` / `complaints` (if authorized).
4. **`adminDashboard(User $user)` (`/admin/dashboard`)**:
   - Scoped counts: active students, enrollment fill rates per offering, overdue service requests, recent `security_incidents` / dead-letter outbox alerts (for `university_admin`/`super_admin`).

### 4.2 Mobile Offline Caching Contract (`ETag` & `/sync/delta`)
Per Master Spec §24:
- **Authoritative Mutations Stay Online:** Enrollment, grade submission/publication, payments, and request approvals NEVER execute through a blind offline mutation queue.
- **Conditional Reads (`ETag` / `If-None-Match`):** Read-only cacheable endpoints (`/me/timetable`, `/announcements`, `/courses`, `/me/grades`, `/me/dashboard`, `/sync/delta`) compute deterministic weak/strong `ETag` headers and return `304 Not Modified` when `If-None-Match` matches.
- **`GET /api/v1/sync/delta?since={iso8601}&types=timetable,announcements,courses,grades,events`**:
  - Validates `since` (`max 90 days ago`) and allowlisted `types`.
  - Returns per-entity delta `{ updated: [...], archived_or_removed_ids: [...], server_time: "2026-11-27T01:45:00Z" }` + `Cache-Control: private, max-age=60` so Android Room updates deterministically and displays `last_synced_at` accurately.

---

## 5. Form Requests, Resources & Policies

- **`DeltaSyncRequest`**: `since` (`required|date|after:-90 days`), `types` (`required|array|min:1`), `types.*` (`in:timetable,announcements,courses,grades,events`).
- **`DashboardResource` & `DeltaSyncResource`**: strict schema separation per role (no generic polymorphic blob shared across Student/Instructor/Admin), UTC ISO 8601 dates, ULID `id`s, `last_synced_at` metadata.
- **`DashboardPolicy`**: enforces role matching (`/instructor/dashboard` requires `instructor`/`teaching_assistant`, `/staff/dashboard` requires staff role, `/admin/dashboard` requires scoped admin role; `/sync/delta` filters each requested `type` through that entity's own Policy/scope!).

---

## 6. RabbitMQ Queue & Supervisor Worker Tuning (`config/queue.php`)

Exchange: `campus_hub.events` (`topic`, `durable = true`) with Dead-Letter Exchange `campus_hub.dlx` → `campus_hub.dlq`. Managed via **Supervisor** + **RabbitMQ Management UI** (zero Horizon/Redis):

| Supervisor Program | RabbitMQ Queue | Workers (Prod) | Prefetch / Timeout / Tries | Purpose |
|---|---|---|---|---|
| `worker-critical` | `critical,outbox` | 4–8 | `prefetch=1`, `timeout=30s`, `tries=5` | Outbox relay, password resets, security alerts |
| `worker-notifications` | `notifications` | 4–10 | `prefetch=5`, `timeout=60s`, `tries=4` | Chunked 500-user fan-out, FCM/APNs push, email |
| `worker-media` | `media` | 2–4 | `prefetch=1`, `timeout=120s`, `tries=3` | ClamAV malware scanning, image thumbnailing |
| `worker-default` | `default,exports` | 2 | `prefetch=2`, `timeout=300s`, `tries=3` | CSV user imports, audit log exports, GPA batch jobs |

---

## 7. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `304` | *(Not Modified)* | `If-None-Match` matches current `ETag` (empty body) |
| `422` | `SYNC_WINDOW_TOO_OLD` | `since` older than 90 days; Android client must execute full bootstrap sync |
| `403` | `FORBIDDEN` | Student calls `/instructor/dashboard` or `/admin/dashboard` |
