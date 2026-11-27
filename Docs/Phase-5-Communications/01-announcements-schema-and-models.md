# Task 01: Announcements Schema, Enums & Models

**Module:** `App\Modules\Announcements`  
**Tables (6):** `announcements`, `announcement_audiences`, `announcement_attachments`, `announcement_revisions`, `announcement_reads`, `announcement_delivery_batches`  
**Dependencies:** Phase 0 (`media_files`, `outbox_events`, `audit_logs`), Phase 1 (`institutions`, `campuses`, `users`), Phase 2 (`faculties`, `departments`, `programs`), Phase 3 (`course_offerings`)

---

## 1. Purpose

Establish the database schema, enums, and domain models for scoped university communications (`Announcements`), supporting multi-level targeting, scheduled publication, lazy scalable read receipts (never eagerly fanned out across thousands of users at publish time), immutable revision snapshots after publication, and idempotent delivery batch tracking.

---

## 2. Database Migrations

### 2.1 `announcements`
Migration: `2026_05_01_000001_create_announcements_table.php`

| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE` (`uq_announcements_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `author_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `title` | `VARCHAR(255)` | NO | — | Headline |
| `body` | `MEDIUMTEXT` | NO | — | Rich/markdown body (sanitized at rendering boundaries) |
| `priority` | `VARCHAR(16)` | NO | `'normal'` | Enum: `low`, `normal`, `high`, `urgent` |
| `status` | `VARCHAR(24)` | NO | `'draft'` | Enum: `draft`, `scheduled`, `published`, `archived`, `cancelled` |
| `is_pinned` | `BOOLEAN` | NO | `false` | Optional feed pin |
| `publish_at` | `DATETIME` | Yes | `NULL` | Scheduled UTC publish time |
| `published_at` | `DATETIME` | Yes | `NULL` | Actual UTC publication timestamp |
| `expires_at` | `DATETIME` | Yes | `NULL` | Auto-archive / hide timestamp (UTC) |
| `cancelled_at` | `DATETIME` | Yes | `NULL` | UTC |
| `cancellation_reason` | `VARCHAR(500)` | Yes | `NULL` | Reason if cancelled |
| `current_revision` | `SMALLINT UNSIGNED` | NO | `1` | Monotonic revision counter |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC (**No `deleted_at`**; uses `archived`/`cancelled` states) |

**Indexes:**
- `UNIQUE uq_announcements_public_id (public_id)`
- `INDEX idx_ann_inst_status_pub (institution_id, status, published_at, id)`
- `INDEX idx_ann_scheduler_due (status, publish_at)` (used by `PublishScheduledAnnouncementsJob`)
- `INDEX idx_ann_expiry_due (status, expires_at)` (used by `ArchiveExpiredAnnouncementsJob`)
- `INDEX idx_ann_author (institution_id, author_id, status)`

### 2.2 `announcement_audiences`
Stores validated targeting scopes without comma-separated ID arrays or fragile unrestricted polymorphic links.

| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `announcement_id` | `BIGINT UNSIGNED` | NO | — | FK → `announcements.id` (`ON DELETE CASCADE`) |
| `audience_type` | `VARCHAR(32)` | NO | — | Enum: `institution`, `campus`, `faculty`, `department`, `program`, `course_offering`, `role`, `user` |
| `audience_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Target entity internal ID (`NULL` only when `audience_type = role` without specific entity, or `institution_id` when `institution`) |
| `audience_code` | `VARCHAR(64)` | Yes | `NULL` | Used when `audience_type = role` (e.g. `student`, `instructor`) |
| `target_key` | `VARCHAR(100)` | No | — | Deterministic deduplication key `"{audience_type}:{audience_id ?? audience_code}"` |
| `created_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_ann_aud_target (announcement_id, target_key)`
- `INDEX idx_ann_aud_lookup (institution_id, audience_type, audience_id, announcement_id)`

### 2.3 `announcement_attachments`
- `id`, `announcement_id` (FK `CASCADE`), `media_id` (FK `RESTRICT`), `sort_order` (`SMALLINT UNSIGNED`), `created_at`.
- `UNIQUE uq_ann_att (announcement_id, media_id)`

### 2.4 `announcement_revisions`
Immutable snapshot table (`UPDATED_AT = null`):
- `id`, `institution_id` (`RESTRICT`), `announcement_id` (`CASCADE`), `revision_number` (`SMALLINT UNSIGNED`), `title`, `body`, `priority`, `changed_by` (`RESTRICT`), `change_note` (`VARCHAR(500)` nullable), `created_at`.
- `UNIQUE uq_ann_rev (announcement_id, revision_number)`

### 2.5 `announcement_reads`
Scalable **lazy** read receipt table — rows are inserted **only** when a user explicitly reads/opens an announcement (`INSERT IGNORE` / `firstOrCreate`), never eagerly generated for 20,000 students at publish time.
- `id`, `institution_id` (`RESTRICT`), `announcement_id` (`CASCADE`), `user_id` (`CASCADE`), `read_at` (`DATETIME` UTC).
- `UNIQUE uq_ann_read_user (announcement_id, user_id)`
- `INDEX idx_ann_read_user_time (user_id, read_at)`

### 2.6 `announcement_delivery_batches`
Tracks asynchronous notification fan-out idempotency and completion observability.
- `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `announcement_id` (`CASCADE`), `outbox_event_id` (`CHAR(26)` `UNIQUE`), `total_target_users` (`INT UNSIGNED`), `dispatched_chunks` (`INT UNSIGNED`), `completed_chunks` (`INT UNSIGNED`), `status` (`pending|processing|completed|failed`), `started_at`, `finished_at`, timestamps.

---

## 3. Enums & Models (`App\Modules\Announcements\Domain`)

- **`AnnouncementStatus: string`**: `Draft`, `Scheduled`, `Published`, `Archived`, `Cancelled`
  - Valid transitions: `draft -> scheduled | published | cancelled`, `scheduled -> published | cancelled | draft`, `published -> archived | cancelled`, `archived -> []`, `cancelled -> []`.
- **`AnnouncementPriority: string`**: `Low`, `Normal`, `High`, `Urgent`
- **`AudienceType: string`**: `Institution`, `Campus`, `Faculty`, `Department`, `Program`, `CourseOffering`, `Role`, `User`
- **`DeliveryBatchStatus: string`**: `Pending`, `Processing`, `Completed`, `Failed`

### Model Design Rules
- **`Announcement`**: Traits `HasFactory`, `HasPublicId`, `ScopedToInstitution`, `HasActiveScope`.
  - `$fillable`: `['institution_id', 'author_id', 'title', 'body', 'priority', 'status', 'is_pinned', 'publish_at', 'published_at', 'expires_at', 'cancelled_at', 'cancellation_reason', 'current_revision']`
  - `$casts`: enums + `immutable_datetime` for all timestamps + `'is_pinned' => 'boolean'`.
  - Scopes:
    - `scopeActive(Builder $q)`: `where('status', AnnouncementStatus::Published)->where(fn ($sub) => $sub->whereNull('expires_at')->orWhere('expires_at', '>', now('UTC')))`
    - `scopeForInstitution(Builder $q, int $institutionId)`
    - `scopeVisibleToUser(Builder $q, User $user, array $resolvedAudienceClauses)`: filters published active announcements matching at least one `(audience_type, audience_id/code)` membership of `$user` without duplicate rows (`WHERE EXISTS (...)`).

---

## 4. Error Codes & Integrity Notes

- `ANNOUNCEMENT_AUDIENCE_REQUIRED`: cannot schedule or publish an announcement with zero `announcement_audiences` rows (`422`).
- `EMPTY_RESOLVED_AUDIENCE`: warning/error when target scope matches 0 active users (`422` unless explicitly flagged).
- All FKs referencing `media_files`, `users`, and `institutions` use `ON DELETE RESTRICT` so historical communications remain intact.
