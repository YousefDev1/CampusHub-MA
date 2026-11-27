# Task 05: User Blocking, Content Moderation & Phase 6 Test Matrix

**Module:** `App\Modules\Messaging` & Shared Moderation  
**Tables (2):** `user_blocks`, `content_reports`  
**Endpoints (6):**  
- `GET /api/v1/me/blocks`  
- `POST /api/v1/users/{userId}/block`  
- `DELETE /api/v1/users/{userId}/block`  
- `POST /api/v1/content-reports`  
- `GET /api/v1/moderation/content-reports`  
- `POST /api/v1/moderation/content-reports/{reportId}/review`

**Dependencies:** Phase 1 (`users`, `roles`), Task 04 (`conversations`, `messages`)

---

## 1. Database Migrations

### 1.1 `user_blocks`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `blocker_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE CASCADE`) |
| `blocked_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE CASCADE`) |
| `created_at` | `DATETIME` | NO | — | UTC |

**Constraints & Indexes:**
- `UNIQUE uq_user_blocks_pair (blocker_id, blocked_id)`
- `CHECK chk_no_self_block (blocker_id <> blocked_id)`
- `INDEX idx_user_blocks_reverse (blocked_id, blocker_id)`

### 1.2 `content_reports`
Supports reporting private messages (and later Phase 3/Release 3 community posts/comments) while preserving an immutable `target_snapshot_json` so offending users cannot destroy evidence by editing or deleting the message.

| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `reporter_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `target_type` | `VARCHAR(48)` | NO | — | Allowlisted enum: `message`, `user`, `social_post`, `social_comment` |
| `target_id` | `CHAR(26)` | NO | — | Target `public_id` (ULID) |
| `target_owner_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Reported author `users.id` (`ON DELETE RESTRICT`) |
| `target_snapshot_json` | `JSON` | NO | — | Frozen payload `{body, sender_public_id, conversation_public_id, attachments, captured_at}` |
| `reason` | `VARCHAR(48)` | NO | — | Enum: `spam`, `harassment`, `hate_speech`, `inappropriate_content`, `academic_dishonesty`, `impersonation`, `other` |
| `details` | `VARCHAR(1000)` | Yes | `NULL` | Reporter notes |
| `status` | `VARCHAR(24)` | NO | `'pending'` | Enum: `pending`, `under_review`, `action_taken`, `dismissed` |
| `moderation_action` | `VARCHAR(48)` | Yes | `NULL` | Enum: `none`, `content_removed`, `user_warned`, `user_suspended` |
| `reviewed_by` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `reviewed_at` | `DATETIME` | Yes | `NULL` | UTC |
| `review_note` | `VARCHAR(1000)` | Yes | `NULL` | Moderator justification |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_content_reports_dedup (reporter_id, target_type, target_id)` *(prevents duplicate report spam by same user for same target)*
- `INDEX idx_reports_inst_status_time (institution_id, status, created_at)`
- `INDEX idx_reports_target (target_type, target_id)`

---

## 2. Application Services (`UserBlockService` & `ContentModerationService`)

### 2.1 `UserBlockService`
1. **`block(User $actor, User $target): void`**:
   - Reject self-block (`$actor->id === $target->id` → `422 SELF_BLOCK_FORBIDDEN`).
   - Verify `$target->institution_id === $actor->institution_id`.
   - Idempotent `UserBlock::firstOrCreate(...)`; write `AuditLog` (`user.blocked`).
2. **`unblock(User $actor, User $target): void`**: deletes block row and records audit.
3. **`isBlockedEitherWay(int $userA, int $userB): bool`**: fast indexed check used by `ConversationService` and `MessagingService`.

### 2.2 `ContentModerationService`
1. **`submitReport(User $reporter, CreateContentReportDTO $dto): ContentReport`**:
   - Verify `$reporter` has permission to view the reported target (e.g. if `target_type = message`, `$reporter` MUST be an active member of that message's conversation — prevents blind probing of private message ULIDs!).
   - Freeze `target_snapshot_json` inside `DB::transaction()` (including message text, sender, attachment metadata, timestamp).
   - Prevent duplicate reports (`409 REPORT_ALREADY_SUBMITTED`).
   - Create `ContentReport(status = pending)`, emit `OutboxEvent` (`moderation.report_submitted`).
2. **`reviewReport(User $moderator, ContentReport $report, ReviewReportDTO $dto): ContentReport`**:
   - **Conflict-of-interest check:** `$moderator->id !== $report->reporter_id` and `$moderator->id !== $report->target_owner_id`.
   - Inside `DB::transaction()`:
     - Lock `$report` (`lockForUpdate()`). Assert valid transition (`pending|under_review -> action_taken | dismissed`).
     - If `$dto->moderationAction === ContentRemoved` and `target_type === message`: tombstone soft-delete the `Message` (`deleted_at = now('UTC')`).
     - If `UserSuspended`: invoke `UserManagementService::updateStatus()` with moderator reason.
     - Record `AuditLog` (`moderation.report_reviewed`) and `OutboxEvent`.
   - **Privacy Rule:** Ordinary moderators may view private messages **ONLY** via the frozen `target_snapshot_json` inside an authorized `content_reports` review, never via unrestricted `/conversations/{id}/messages` reads!

---

## 3. Form Requests, Resources & Policies

- **`CreateContentReportRequest`**: `target_type` (`required|in:message,user,social_post,social_comment`), `target_id` (`required|string|size:26`), `reason` (`required|in:spam,harassment,hate_speech,inappropriate_content,academic_dishonesty,impersonation,other`), `details` (`nullable|string|max:1000`).
- **`ReviewContentReportRequest`**: `status` (`required|in:action_taken,dismissed`), `moderation_action` (`required_if:status,action_taken|in:none,content_removed,user_warned,user_suspended`), `review_note` (`required|string|min:10|max:1000`).
- **`ContentReportPolicy`**: `create` → any active authenticated user who can see target; `viewQueue` / `review` → `moderation.reports.view` / `moderation.reports.review` scoped to institution.

---

## 4. Comprehensive Phase 6 Test Matrix

1. **Service Request State Machine & Concurrency (`ServiceRequestWorkflowTest`)**:
   - Rejects invalid transitions (`draft -> approved`, `completed -> cancelled`, generic `PATCH status`) with `409 INVALID_STATE_TRANSITION`.
   - Concurrent `POST /service-requests` submissions generate sequential unique `reference_number`s with zero collisions, and `Idempotency-Key` prevents duplicates.
   - Officer cannot approve own service request (`403 CONFLICT_OF_INTEREST`).
   - Department officer A cannot view/approve Dept B's request (`403`/`404`).
2. **Complaint Anonymity (`ComplaintAnonymityTest`)**:
   - `anonymous` complaint API response to staff handler contains `requester: null`, `is_anonymous: true`, and zero PII in `audit_logs` or app logs.
3. **Support Tickets (`SupportTicketTest`)**:
   - Student cannot post `is_internal_note = true` (`403`), and internal agent notes never serialize in student responses.
   - Reopening after reopen window expires returns `422 REOPEN_WINDOW_EXPIRED`.
4. **Private Messaging, Cursor Pagination & Blocking (`MessagingSecurityTest`)**:
   - Non-member or removed member (`left_at != null`) requesting `GET /conversations/{id}/messages` or broadcasting auth fails with `403`.
   - Cursor pagination fetches pages cleanly without duplicates or misses when new messages arrive concurrently.
   - Concurrent DM creation between User A and User B creates strictly **1** `conversations` row via `direct_pair_hash`.
   - Blocking prevents DM creation and sending (`403 USER_BLOCKED`), and self-block fails (`422 SELF_BLOCK_FORBIDDEN`).
   - Reporting a message captures `target_snapshot_json` before author deletes message; moderator still sees frozen evidence.
