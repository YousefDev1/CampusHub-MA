# Task 03: Complaints & Support Ticketing System

**Modules:** `App\Modules\StudentAffairs` (`complaints`), `App\Modules\Support` (`support_tickets`, `support_ticket_messages`)  
**Endpoints (15):**  
- **Complaints (6):** `POST /api/v1/complaints`, `GET /api/v1/me/complaints`, `GET /api/v1/complaints`, `GET /api/v1/complaints/{complaintId}`, `POST /api/v1/complaints/{complaintId}/assign`, `POST /api/v1/complaints/{complaintId}/transition`  
- **Support Tickets (9):** `POST /api/v1/support/tickets`, `GET /api/v1/me/support/tickets`, `GET /api/v1/support/tickets`, `GET /api/v1/support/tickets/{ticketId}`, `POST /api/v1/support/tickets/{ticketId}/messages`, `POST /api/v1/support/tickets/{ticketId}/assign`, `POST /api/v1/support/tickets/{ticketId}/resolve`, `POST /api/v1/support/tickets/{ticketId}/reopen`, `POST /api/v1/support/tickets/{ticketId}/rating`

**Dependencies:** Phase 0 (`IdempotencyService`, `OutboxService`, `AuditLogService`), Phase 1 (`users`, `roles`), Phase 2 (`campuses`, `faculties`, `departments`)

---

## 1. Database Migrations

### 1.1 `complaints`
Migration: `2026_06_01_000007_create_complaints_table.php`

| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE` (`uq_complaints_public_id`); ULID |
| `reference_number` | `VARCHAR(32)` | NO | — | `CMP-2026-000001` |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `campus_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `campuses.id` (`ON DELETE RESTRICT`) |
| `faculty_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `faculties.id` (`ON DELETE RESTRICT`) |
| `department_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `departments.id` (`ON DELETE RESTRICT`) |
| `requester_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`); nullable or strictly suppressed in API/logs when `anonymity_mode = anonymous` |
| `requester_hash` | `CHAR(64)` | Yes | `NULL` | HMAC-SHA256 of `requester_id` with app key for rate-limiting/anti-abuse even when `anonymous` |
| `category` | `VARCHAR(48)` | NO | — | Enum: `academic`, `administrative`, `facilities`, `harassment_safety`, `financial`, `other` |
| `subject` | `VARCHAR(255)` | NO | — | Summary |
| `description` | `TEXT` | NO | — | Detailed complaint or suggestion |
| `anonymity_mode` | `VARCHAR(24)` | NO | `'identified'` | Enum: `identified`, `confidential`, `anonymous` |
| `status` | `VARCHAR(24)` | NO | `'submitted'` | Enum: `submitted`, `under_review`, `resolved`, `dismissed` |
| `assigned_to` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `resolution_note` | `TEXT` | Yes | `NULL` | Handler resolution summary |
| `resolved_at` | `DATETIME` | Yes | `NULL` | UTC |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC (**No `deleted_at`**) |

**Indexes:**
- `UNIQUE uq_complaints_inst_ref (institution_id, reference_number)`
- `INDEX idx_complaints_inst_status_time (institution_id, status, created_at)`
- `INDEX idx_complaints_scope (institution_id, faculty_id, department_id, status)`
- `INDEX idx_complaints_requester (requester_id, created_at)`

### 1.2 `support_tickets`
Migration: `2026_06_01_000008_create_support_tickets_table.php`

| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `reference_number` | `VARCHAR(32)` | NO | — | `TKT-2026-000001` |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `campus_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `campuses.id` (`ON DELETE RESTRICT`) |
| `requester_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `assigned_agent_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `subject` | `VARCHAR(255)` | NO | — | Ticket subject |
| `category` | `VARCHAR(48)` | NO | — | Enum: `account_access`, `enrollment_issue`, `grades_transcript`, `mobile_app_bug`, `network_it`, `facilities`, `other` |
| `priority` | `VARCHAR(24)` | NO | `'normal'` | Enum: `low`, `normal`, `high`, `urgent` |
| `status` | `VARCHAR(24)` | NO | `'open'` | Enum: `open`, `assigned`, `in_progress`, `waiting_for_user`, `resolved`, `closed` |
| `resolution_note` | `TEXT` | Yes | `NULL` | Mandatory on resolve |
| `sla_due_at` | `DATETIME` | Yes | `NULL` | UTC SLA target computed from priority |
| `resolved_at` | `DATETIME` | Yes | `NULL` | UTC |
| `closed_at` | `DATETIME` | Yes | `NULL` | UTC |
| `reopen_count` | `SMALLINT UNSIGNED` | NO | `0` | Tracks reopens |
| `satisfaction_rating` | `TINYINT UNSIGNED` | Yes | `NULL` | `1..5` (`CHECK (satisfaction_rating IS NULL OR (satisfaction_rating >= 1 AND satisfaction_rating <= 5))`) |
| `satisfaction_comment` | `VARCHAR(1000)` | Yes | `NULL` | Optional feedback |
| `rated_at` | `DATETIME` | Yes | `NULL` | UTC |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_tickets_inst_ref (institution_id, reference_number)`
- `INDEX idx_tickets_requester (requester_id, status, created_at)`
- `INDEX idx_tickets_agent_queue (institution_id, status, priority, assigned_agent_id, sla_due_at)`

### 1.3 `support_ticket_messages`
- `id`, `public_id` (ULID), `institution_id` (`RESTRICT`), `support_ticket_id` (FK `CASCADE`), `sender_id` (`RESTRICT`), `body` (`TEXT`), `is_internal_note` (`BOOLEAN DEFAULT false`), `attachment_media_id` (`BIGINT UNSIGNED NULL`, FK `media_files.id` `RESTRICT`), `created_at` (UTC).
- `INDEX idx_ticket_msgs_lookup (support_ticket_id, is_internal_note, created_at)`

---

## 2. Enums, State Machines & Models

- **`ComplaintAnonymityMode`**: `Identified`, `Confidential`, `Anonymous`
- **`ComplaintStatus`**: `Submitted -> UnderReview -> Resolved | Dismissed`
- **`SupportTicketStatus`**: `Open -> Assigned -> InProgress -> WaitingForUser -> Resolved -> Closed`, plus `Resolved -> Open | InProgress` (within configurable reopen window, default 7 days).
- **`Complaint`** & **`SupportTicket`**: Traits `HasFactory`, `HasPublicId`, `ScopedToInstitution`. Scopes: `scopeActive()`, `scopeForInstitution()`, `scopeAssignedTo(int $userId)`.

---

## 3. Application Services

### 3.1 `ComplaintService`
1. **`submit(User $actor, CreateComplaintDTO $dto)`**:
   - Generates unique institution-scoped `reference_number` (`CMP-YYYY-NNNNNN`) under locked sequence.
   - **Strict Anonymity Enforcement:** If `$dto->anonymityMode === Anonymous`:
     - Stores `requester_id = null` (or if tracked internally for owner `/me/complaints`, never exposed in handler queries/logs — per spec §6: when `anonymous`, `requester_id` is omitted or anonymized; if user wants `/me/complaints` tracking without handler visibility, store encrypted/hashed token or omit `requester` in handler `ComplaintResource`!). Specifically: store `requester_id = $dto->anonymityMode === Anonymous ? null : $actor->id` OR store `requester_id` and guarantee `ComplaintResource` outputs `requester: null, is_anonymous: true` whenever `anonymity_mode === 'anonymous'` (and never writes `requester_id` to handler `AuditLog`). Using `requester_id = null` for true `anonymous` (returning an optional one-time lookup secret or using `confidential` when requester tracking is wanted) guarantees zero DB PII linkage! Let's support `anonymous` with `requester_id = null` (cannot leak via SQL dump either!) and `confidential` with `requester_id` visible only to `complaints.view_confidential` escalations.
2. **`transition(User $actor, Complaint $complaint, ComplaintStatus $to, ?string $note)`**:
   - Validates `ComplaintStateMachine`, sets `resolution_note` & `resolved_at`, writes `AuditLog`, emits `OutboxEvent`.

### 3.2 `SupportTicketService` (Idempotency-Key supported on creation)
1. **`createTicket`**: Computes `sla_due_at` based on `priority` (`urgent: +4h`, `high: +12h`, `normal: +48h`, `low: +72h`), generates `TKT-YYYY-NNNNNN`, posts initial body into `support_ticket_messages`, emits `OutboxEvent` (`support_ticket.created`).
2. **`assign`**: Verifies assignee holds `support_agent` role in the same institution; transitions `open -> assigned`.
3. **`postMessage`**:
   - Verifies `$actor` is requester OR assigned/scoped `support_agent`.
   - Students/requesters **cannot** post `is_internal_note = true` (`403 FORBIDDEN`).
   - If requester replies while ticket is `waiting_for_user`, automatically transitions ticket back to `in_progress`!
4. **`resolve` / `reopen` / `rate`**:
   - `resolve`: requires `resolution_note`, sets `resolved_at = now('UTC')`, notifies requester.
   - `reopen`: allowed only when `status === Resolved` and `now('UTC') <= resolved_at->addDays($reopenWindowDays)` (`422 REOPEN_WINDOW_EXPIRED`).
   - `rate`: allowed **only** by `$ticket->requester_id` when `status IN ('resolved', 'closed')` and `rated_at === null` (`409 TICKET_ALREADY_RATED`).

---

## 4. Form Requests, Resources & Policies

- **`StoreComplaintRequest`**: `category`, `subject` (`min:5|max:255`), `description` (`min:10|max:10000`), `anonymity_mode` (`in:identified,confidential,anonymous`), `campus_id`/`faculty_id`/`department_id` (nullable ULIDs).
- **`StoreSupportTicketRequest`**: `subject`, `category`, `priority` (`sometimes|in:low,normal,high,urgent`), `message` (`required|string|min:10|max:10000`), `attachment_media_id` (`nullable|string|size:26`).
- **`RateSupportTicketRequest`**: `rating` (`required|integer|min:1|max:5`), `comment` (`nullable|string|max:1000`).
- **`ComplaintResource`**: hides `requester` when `anonymity_mode === anonymous`, and restricts `requester` on `confidential` to escalation roles only.
- **`SupportTicketResource`**: strips `is_internal_note = true` messages when `$viewer->id === $ticket->requester_id` (unless viewer is also the assigned support agent).
- **`SupportTicketPolicy`**: requester sees/messages/reopens/rates **own** ticket; `support_agent` accesses scoped queue.

---

## 5. Error Codes

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `INTERNAL_NOTE_FORBIDDEN` | Requester attempts to post an internal agent note |
| `409` | `TICKET_ALREADY_RATED` | Duplicate rating submission |
| `422` | `REOPEN_WINDOW_EXPIRED` | Attempt to reopen ticket after allowed post-resolution window |
| `422` | `RATING_NOT_ALLOWED_BEFORE_RESOLUTION` | Rating submitted on open/in-progress ticket |
