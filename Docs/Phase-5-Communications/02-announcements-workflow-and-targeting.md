# Task 02: Announcements Workflow, Server-Side Audience Targeting & Endpoints

**Module:** `App\Modules\Announcements`  
**Endpoints (9):**  
- `GET /api/v1/announcements`  
- `POST /api/v1/announcements`  
- `GET /api/v1/announcements/{announcementId}`  
- `PATCH /api/v1/announcements/{announcementId}`  
- `POST /api/v1/announcements/{announcementId}/publish`  
- `POST /api/v1/announcements/{announcementId}/schedule`  
- `POST /api/v1/announcements/{announcementId}/archive`  
- `POST /api/v1/announcements/{announcementId}/cancel`  
- `POST /api/v1/announcements/{announcementId}/read`

**Dependencies:** Task 01, Phase 1 (`Identity`), Phase 2 (`OrganizationHierarchyContract`), Phase 3 (`EnrollmentContract`, `AcademicCatalogContract`)

---

## 1. Objective

Implement the complete Announcement lifecycle (`draft` → `scheduled` → `published` → `archived` | `cancelled`), strict **server-side** audience authorization and deduplicated SQL audience resolution, post-publish revision tracking, scheduled publication jobs, and all 9 REST endpoints.

---

## 2. Database & Model Alignment

Uses the 6 tables and models defined in Task 01 (`Announcement`, `AnnouncementAudience`, `AnnouncementAttachment`, `AnnouncementRevision`, `AnnouncementRead`, `AnnouncementDeliveryBatch`) with `AnnouncementStateMachine` (`extends StateMachine`).

---

## 3. Application Services (Step-by-Step Logic)

### 3.1 `AudienceTargetingService` (`App\Modules\Announcements\Application\Services\AudienceTargetingService`)
1. **`assertAuthorCanTarget(User $author, int $institutionId, array $audiences): array` (Authorization Gate):**
   - For each requested `{audience_type, audience_id?, audience_code?}`:
     - Resolve target entity within `$institutionId` (missing/cross-institution throws `422 INVALID_AUDIENCE_TARGET`).
     - Verify `$author` holds active publishing permission covering that scope:
       - `institution` or `role` → requires `announcements.publish.institution` (`university_admin`, `super_admin`).
       - `campus` → requires institution scope OR `campus` assignment matching `campus_id`.
       - `faculty` → requires institution scope OR `faculty` assignment matching `faculty_id`.
       - `department` / `program` → requires covering `faculty`/`department` scope.
       - `course_offering` → requires instructor/TA assignment on a section of that offering (`AcademicCatalogContract`) OR scoped academic staff.
       - `user` (selected users) → requires `announcements.publish.users` (prevents arbitrary students/unprivileged authors from spamming selected users!).
2. **`resolveUserAudiencesForFeed(User $viewer): array`:**
   - Computes `$viewer`'s exact `(audience_type, audience_id/code)` memberships from their `user_id`, active `role` codes, `student` (`campus_id`, `faculty_id`, `department_id`, `program_id`), `employee` (`campus_id`, `faculty_id`, `department_id`), and active `enrollments` (`course_offering_id`s) + taught sections (`course_offering_id`s).
   - Feeds `Announcement::scopeVisibleToUser()` using `EXISTS` subqueries so a user matching 3 different audience rows still gets **each announcement exactly once** in paginated feeds.
3. **`buildChunkedRecipientQuery(Announcement $announcement): Builder`:**
   - Constructs a `User::active()->forInstitution($announcement->institution_id)` query combining `OR EXISTS` clauses for every `announcement_audiences` row — ensuring SQL `DISTINCT` / primary-key deduplication so `chunkById(500)` never dispatches duplicate notifications to a user belonging to multiple targeted scopes!

### 3.2 `AnnouncementService`
1. **`createDraft(User $actor, CreateAnnouncementDTO $dto)`**:
   - Validates audience targets via `AudienceTargetingService::assertAuthorCanTarget()`.
   - Validates attached `media_ids` belong to `$actor` in same institution and `scan_status !== infected`.
   - Inserts `Announcement(status = draft)` + `announcement_audiences` + `announcement_attachments` + `AuditLog`.
2. **`update(User $actor, Announcement $announcement, UpdateAnnouncementDTO $dto)`**:
   - Locks row (`lockForUpdate()`). Rejects updates if `archived` or `cancelled` (`409 INVALID_STATE_TRANSITION`).
   - Re-validates audience permissions if `audiences` changed.
   - If `$announcement->status === Published` and `title`/`body`/`priority` changed:
     - Increments `current_revision`, writes immutable `AnnouncementRevision` snapshot of new state, writes `AuditLog` (`announcement.edited_after_publish`).
3. **`schedule(User $actor, Announcement $announcement, CarbonInterface $publishAt)`**:
   - Verify `$publishAt` is in the future (UTC) and `audiences()->exists()`.
   - Lock row, assert `draft -> scheduled`, set `publish_at`, record `AuditLog`.
4. **`publish(User $actor, Announcement $announcement)`**:
   - Inside `DB::transaction()`:
     - Lock `$announcement` (`lockForUpdate()`). Idempotent guard if already `published` (`409 ALREADY_PUBLISHED`).
     - Re-verify `AudienceTargetingService::assertAuthorCanTarget()` (critical edge case: author may have lost role/permission between scheduling and scheduled execution!). If permission was revoked, transition or abort and log `AuditLog(announcement.scheduled_publish_unauthorized)`.
     - Set `status = published`, `published_at = now('UTC')`.
     - Insert initial `AnnouncementRevision` (`revision_number = 1` or current).
     - Insert `OutboxEvent` (`announcement.published`, `payload_json: { announcement_public_id, priority }`).
     - Write `AuditLog` (`announcement.published`).
5. **`markRead(User $actor, Announcement $announcement)`**:
   - Authorizes `$actor` can view `$announcement`, performs idempotent `AnnouncementRead::firstOrCreate(...)` (safe against duplicate inserts via unique constraint).

### 3.3 Scheduler Jobs
- **`PublishScheduledAnnouncementsJob`** (runs every minute via Laravel Scheduler; uses `withoutOverlapping` & `lockForUpdate()->skipLocked()` on `status = scheduled AND publish_at <= now('UTC')` so parallel scheduler nodes never double-publish).
- **`ArchiveExpiredAnnouncementsJob`** (runs hourly; transitions `status = published AND expires_at <= now('UTC')` → `archived`).

---

## 4. Form Request Validation Rules

- **`ListAnnouncementsRequest`**: `status` (staff/own drafts only), `priority`, `audience_type`, `since` (ISO 8601 delta sync for Android Room), `unread_only` (`boolean`), `search`, `per_page` (`1..100`).
- **`StoreAnnouncementRequest`**: `title` (`required|string|min:3|max:255`), `body` (`required|string|min:5|max:50000`), `priority` (`sometimes|in:low,normal,high,urgent`), `is_pinned` (`sometimes|boolean`), `expires_at` (`nullable|date|after:now`), `audiences` (`required|array|min:1|max:50`), `audiences.*.type` (`required|in:institution,campus,faculty,department,program,course_offering,role,user`), `audiences.*.id` (`nullable|string|size:26`), `audiences.*.role_code` (`nullable|string|required_if:audiences.*.type,role`), `attachment_media_ids` (`sometimes|array|max:10`).
- **`ScheduleAnnouncementRequest`**: `publish_at` (`required|date|after:now`).

---

## 5. API Resource & Policies

- **`AnnouncementResource`**: `id` (`public_id`), `title`, `body`, `priority`, `status`, `is_pinned`, `is_read` (resolved via left join / eager loaded read row for current user — zero N+1!), `publish_at`, `published_at`, `expires_at`, `author` (`{id, name}`), `audiences`, `attachments` (signed URL metadata, never `object_key`), `updated_at` (for mobile cache/ETag).
- **`AnnouncementPolicy`**:
  - `view`: if `published` (and active), user must match resolved audience OR be author/scoped admin; if `draft`/`scheduled`/`archived`/`cancelled`, author OR scoped admin with `announcements.view_all`.
  - `create` / `update` / `publish` / `schedule` / `archive` / `cancel`: author/scoped publisher holding `announcements.manage` covering every audience target.

---

## 6. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `AUDIENCE_SCOPE_FORBIDDEN` | Author targets an institution/faculty/course outside their authorized scope |
| `409` | `ALREADY_PUBLISHED` | Duplicate publish call or concurrent scheduler execution |
| `422` | `ANNOUNCEMENT_AUDIENCE_REQUIRED` | Scheduling/publishing without at least one target audience |
| `422` | `INVALID_STATE_TRANSITION` | Editing an `archived` or `cancelled` announcement |
