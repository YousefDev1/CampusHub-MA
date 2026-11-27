# Task 02: Database Query Optimization, Index Tuning & N+1 Elimination

**Module(s):** All 19 Domain Modules (`Shared/Database`, `Academic`, `Enrollment`, `Grades`, `Messaging`, `Notifications`, `StudentAffairs`)  
**Objective:** Eliminate N+1 queries across every endpoint, add missing composite/covering indexes across all 74+ MySQL 8.x InnoDB tables, verify cursor pagination on high-volume timelines (`messages`, `notifications`, `audit_logs`), tune `SELECT ... FOR UPDATE` row-level lock ordering to prevent deadlocks, and programmatically audit FK `ON DELETE` rules and `DECIMAL` precision.

---

## 1. Database Migration Details

### 1.1 Phase 7 Composite & Covering Index Migration
Creates targeted composite indexes matched to real query `WHERE`, `JOIN`, and `ORDER BY` clauses across Phases 1–6.

```php
// database/migrations/2026_07_01_000004_phase7_performance_indexes.php
// Uses defensive Schema::hasIndex(...) checks so indexes already created in Phases 1–6 never collide.
return new class extends Migration
{
    public function up(): void
    {
        $ensureIndex = function (string $table, array $columns, string $name): void {
            if (! Schema::hasIndex($table, $name)) {
                Schema::table($table, fn (Blueprint $t) => $t->index($columns, $name));
            }
        };

        // 1. Identity & RBAC hot path (evaluated on every authenticated request)
        $ensureIndex('user_role_assignments', ['user_id', 'starts_at', 'ends_at'], 'idx_ura_user_validity');
        $ensureIndex('user_role_assignments', ['scope_type', 'scope_id', 'role_id'], 'idx_ura_scope_role');
        $ensureIndex('login_audits', ['institution_id', 'event_type', 'occurred_at'], 'idx_login_audits_inst_evt');
        $ensureIndex('login_audits', ['ip_address', 'occurred_at'], 'idx_login_audits_ip_time');

        // 2. Enrollment & Timetable hot path (registration peak + conflict detection)
        $ensureIndex('course_offerings', ['institution_id', 'term_id', 'status', 'program_id'], 'idx_offerings_catalog_filter');
        $ensureIndex('enrollments', ['student_id', 'status', 'course_offering_id'], 'idx_enroll_student_status_off');
        $ensureIndex('enrollments', ['course_offering_id', 'status', 'enrolled_at'], 'idx_enroll_offering_roster');
        $ensureIndex('enrollments', ['course_section_id', 'status'], 'idx_enroll_section_status');
        $ensureIndex('class_sessions', ['course_section_id', 'status', 'starts_at', 'ends_at'], 'idx_sessions_sec_range');
        $ensureIndex('class_sessions', ['room_id', 'status', 'starts_at', 'ends_at'], 'idx_sessions_room_conflict');
        $ensureIndex('class_sessions', ['instructor_employee_id', 'status', 'starts_at', 'ends_at'], 'idx_sessions_inst_conflict');

        // 3. Grades & Academic Progress (aligned to physical Phase 4 table names)
        $ensureIndex('student_course_grades', ['status', 'published_at'], 'idx_grades_status_pub');
        $ensureIndex('grade_amendments', ['status', 'created_at'], 'idx_amendments_status_time');

        // 4. Communications & Cursor Pagination
        $ensureIndex('announcements', ['institution_id', 'status', 'publish_at', 'expires_at'], 'idx_ann_feed_window');
        $ensureIndex('notifications', ['user_id', 'read_at', 'id'], 'idx_notif_user_unread_id');

        // 5. Messaging (strict cursor pagination: WHERE conversation_id = ? AND id < ? ORDER BY id DESC)
        $ensureIndex('messages', ['conversation_id', 'deleted_at', 'id'], 'idx_msg_conv_del_cursor');
        $ensureIndex('conversation_members', ['user_id', 'left_at', 'conversation_id'], 'idx_conv_member_active');

        // 6. Student Affairs & Support SLA Queries
        $ensureIndex('service_requests', ['institution_id', 'status', 'assigned_to', 'submitted_at'], 'idx_sr_queue_sla');
        $ensureIndex('service_requests', ['requester_id', 'status', 'created_at'], 'idx_sr_requester');
        $ensureIndex('support_tickets', ['institution_id', 'status', 'priority', 'assigned_agent_id'], 'idx_tickets_triage');

        // 7. Platform Outbox & Idempotency
        $ensureIndex('outbox_events', ['published_at', 'attempts', 'id'], 'idx_outbox_pending_poll');
        $ensureIndex('idempotency_keys', ['expires_at'], 'idx_idem_cleanup_expires');
    }

    public function down(): void
    {
        // Drop indexes created by this migration safely via Schema::hasIndex check
    }
};
```

### 1.2 Foreign Key `ON DELETE` & `DECIMAL` Schema Audit Rules
Automated schema verification test (`tests/Architecture/DatabaseSchemaAuditTest.php`) inspects `INFORMATION_SCHEMA` after running all migrations:
- **DECIMAL Enforcement:** Asserts **zero** `FLOAT` or `DOUBLE` columns exist in `grading_components`, `student_course_grades`, `student_component_grades`, `academic_standing`, `service_catalogue`, `fee_types`, `student_fee_assessments`, `payment_intents`, `payment_transactions`, `refunds`.
  - Grades: `DECIMAL(6,2)` for scores/weights, `DECIMAL(4,3)` for GPA/grade points.
  - Money: `DECIMAL(12,2)` (or `DECIMAL(10,2)`) + `CHAR(3)` ISO 4217 currency code.
- **FK `ON DELETE` Audit:**
  - `RESTRICT` (mandatory): `institutions`, `students`, `employees`, `courses`, `course_offerings`, `enrollments`, `student_course_grades`, `audit_logs`, `service_requests`, `media_files` (when referenced by submissions/requests).
  - `CASCADE` (dependent child/pivot rows): `role_permissions`, `user_devices`, `refresh_tokens`, `enrollment_status_history`, `student_component_grades`, `assignment_attachments`, `submission_attachments`, `announcement_audiences`, `announcement_attachments`, `notification_deliveries`, `message_attachments`, `message_reactions`.
- **No Soft Deletes on Immutable History:** Asserts `deleted_at` does **not** exist on `audit_logs`, `login_audits`, `enrollment_status_history`, `schedule_change_history`, `student_course_grades`, `grade_amendments`, `request_status_history`, `payment_transactions`.

---

## 2. Model Details & Query Standards

### 2.1 Global Traits & Required Scopes
Every tenant-owned model uses:
- `App\Shared\Support\Traits\HasPublicId` — Auto-generates 26-char ULID (`Str::ulid()`) on `creating`, sets `getRouteKeyName(): string => 'public_id'`, hides internal integer `id` from API serialization.
- `App\Shared\Support\Traits\ScopedToInstitution` — Registers `InstitutionGlobalScope` reading `app(InstitutionContext::class)->id()`.
- Required query scopes across domain models:
  - `scopeActive(Builder $q): Builder` — Filters active status + validity dates (`starts_at`/`ends_at` where applicable).
  - `scopeWithRole(Builder $q, string $roleCode): Builder` — Filters users/assignments having an active role matching `$roleCode`.
  - `scopeForInstitution(Builder $q, int $institutionId): Builder` — Explicit scope for console commands / queue jobs running outside HTTP context.

### 2.2 Strict Eloquent Guardrails (`AppServiceProvider::boot()`)
```php
Model::preventLazyLoading(! app()->isProduction());
Model::preventSilentlyDiscardingAttributes(! app()->isProduction());
Model::preventAccessingMissingAttributes(! app()->isProduction());
```
- In staging/local/CI, any N+1 lazy load throws `Illuminate\Database\LazyLoadingViolationException`, failing the test immediately.
- In production, register `Model::handleLazyLoadingViolationUsing(...)` to emit a structured `WARNING` log + Prometheus counter (`campus_hub_lazy_loading_violations_total`) without crashing live user requests.

---

## 3. Service Methods & Step-by-Step Optimization Logic

### 3.1 N+1 Elimination Checklist Across Modules
| Endpoint / Service | Root Cause Found | Optimized Query Pattern |
|---|---|---|
| `GET /me/dashboard` | Separate queries per enrolled course for instructors, rooms, grades, announcements | Single `with(['courseOffering.course', 'courseOffering.term', 'courseSection.instructors.employee.user', 'courseSection.classSessions.room'])` + `withCount` aggregates. |
| `GET /course-offerings` | Checking `enrolled_count` in loop (`$offering->enrollments()->active()->count()`) | `CourseOffering::withCount(['enrollments as active_enrollments_count' => fn ($q) => $q->where('status', 'enrolled')])`. |
| `GET /conversations` | Loading `lastMessage` + `unreadCount` per conversation in PHP loop | Subquery `addSelect(['last_message_id' => Message::select('id')->whereColumn('conversation_id', 'conversations.id')->latest('id')->limit(1)])` + eager load `lastMessage.sender` + single `GROUP BY` unread count query. |
| `GET /conversations/{id}/messages` | Offset pagination (`OFFSET 50000`) degrades linearly | Keyset cursor pagination on `(conversation_id, deleted_at, id)` using `WHERE id < ? ORDER BY id DESC LIMIT ?`. |
| `GET /course-offerings/{id}/gradebook` | Looping over students to fetch component grades | Single `StudentCourseGrade::with(['enrollment.student.user', 'componentGrades.gradingComponent'])->whereHas(...)`. |
| `GET /me/notifications` | Checking `announcement` or `event` polymorphic details per row | Pre-serialized summary in `data_json` at dispatch time + keyset cursor pagination on `(user_id, id)`. |

### 3.2 `ConversationMessageService::listMessages()` (Cursor Pagination)
1. Authorize via `ConversationPolicy::view($user, $conversation)` (verifies active `conversation_members` row where `left_at IS NULL`).
2. Extract validated `$limit` (default `30`, max `100`) and `$cursorId` (decoded opaque base64 JSON `{"id": 98421}` or ULID resolved to internal `id`).
3. Execute indexed query:
   ```php
   $messages = Message::query()
       ->where('conversation_id', $conversation->id)
       ->whereNull('deleted_at')
       ->when($cursorId, fn ($q) => $q->where('id', '<', $cursorId))
       ->with(['sender:id,public_id,name,avatar_media_id', 'attachments.mediaFile', 'reactions'])
       ->orderByDesc('id')
       ->limit($limit + 1)
       ->get();
   ```
4. Check `$hasMore = $messages->count() > $limit`. If true, pop the extra `(limit + 1)`-th row and encode its predecessor's `id` into `next_cursor`.
5. Aggregate reaction counts in memory per message (`reaction_code => count`, `reacted_by_me`) with zero extra queries.
6. Return cursor envelope (`data`, `meta.next_cursor`, `meta.has_more`, `meta.per_page`, `meta.request_id`).

### 3.3 `EnrollmentService::enroll()` Lock-Order Hardening (Deadlock Prevention)
1. Perform all **read-only** pre-checks outside or at start of transaction: student active status, term registration window, prerequisites, credit limits.
2. Acquire locks in a **strict deterministic order** across all transactions to prevent AB-BA deadlocks:
   - Lock 1: `Student` row (`SELECT ... FOR UPDATE` on `students.id`) — serializes concurrent requests by the same student (prevents parallel duplicate/credit-limit/schedule-conflict races).
   - Lock 2: `CourseOffering` row (`SELECT ... FOR UPDATE` on `course_offerings.id`).
   - Lock 3: `CourseSection` row (`SELECT ... FOR UPDATE` on `course_sections.id`, if section-level capacity applies).
3. Recheck active enrollment uniqueness, seat count (`COUNT(*) WHERE status = 'enrolled'` or atomic `enrolled_count` column), and timetable conflict inside the locked transaction.
4. Set `innodb_lock_wait_timeout = 5` for enrollment connection/session; catch MySQL error `1213` (Deadlock) and `1205` (Lock wait timeout) with up to 2 short jittered retries (`50ms`, `150ms`) before returning `409 CONCURRENCY_CONFLICT`.

---

## 4. Form Request Validation Rules (Allowlisted Filters & Sorting)

Every list endpoint enforces a strict `FilterSortFormRequest` pattern to prevent arbitrary column sorting / SQL errors:

```php
// Example: CourseOfferingIndexRequest
public function rules(): array
{
    return [
        'term_id'    => ['sometimes', 'string', 'size:26'],
        'program_id' => ['sometimes', 'string', 'size:26'],
        'campus_id'  => ['sometimes', 'string', 'size:26'],
        'status'     => ['sometimes', Rule::in(['draft', 'open', 'closed', 'cancelled'])],
        'search'     => ['sometimes', 'string', 'min:2', 'max:100'],
        'sort'       => ['sometimes', Rule::in(['course_code', '-course_code', 'title', '-title', 'created_at', '-created_at'])],
        'per_page'   => ['sometimes', 'integer', 'min:1', 'max:100'],
        'page'       => ['sometimes', 'integer', 'min:1', 'max:1000'],
    ];
}
```
- **Rule:** Mapping from external `sort` token (`course_code`) to actual SQL column (`courses.code`) MUST use an explicit PHP `match` / array map; never pass `$request->input('sort')` into `orderBy()`.
- **Rule:** Maximum `per_page` is capped at `100` globally across all endpoints (`max_per_page = 100`).

---

## 5. API Resource Response Shapes

### 5.1 Cursor-Paginated Response (`GET /api/v1/conversations/{id}/messages`)
```json
{
  "data": [
    {
      "id": "01JDF9M1111111111111111111",
      "conversation_id": "01JDF8C0000000000000000001",
      "sender": {
        "id": "01JDF1A0B2C3D4E5F6G7H8J9K0",
        "name": "Tariq Mansour"
      },
      "message_type": "text",
      "body": "Did Dr. Amina upload the Week 6 slides?",
      "reply_to_message_id": null,
      "attachments": [],
      "reactions": [
        { "code": "thumbs_up", "count": 2, "reacted_by_me": true }
      ],
      "edited_at": null,
      "created_at": "2026-11-27T01:22:10Z"
    }
  ],
  "meta": {
    "next_cursor": "eyJpZCI6OTg0MjB9",
    "has_more": true,
    "per_page": 30,
    "request_id": "01JDF9M2000000000000000002",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```

---

## 6. Policy Authorization Rules

- **Query Isolation:** `ScopedToInstitution` global scope guarantees no optimized join/subquery accidentally leaks records across `institutions`. Any raw `DB::table(...)` or `whereIn` subquery used for performance (e.g., dashboard aggregates) MUST explicitly include `->where('institution_id', $institutionId)`.
- **Unpublished Grade Guard:** Optimized gradebook/transcript queries MUST explicitly filter `where('status', GradeStatus::Published)` whenever the caller is a `student` (enforced inside `StudentGradeQueryService`, not only in the controller).

---

## 7. Error Codes & Edge Cases

| HTTP | Error Code | Trigger / Edge Case |
|---|---|---|
| `400` | `INVALID_CURSOR` | Malformed, tampered, or non-base64 `cursor` parameter on cursor-paginated endpoints. |
| `409` | `CONCURRENCY_CONFLICT` | MySQL deadlock (`1213`) or lock wait timeout (`1205`) exhausted retries during high-contention seat reservation. |
| `422` | `VALIDATION_ERROR` | Non-allowlisted `sort` column, `per_page > 100`, or `page > 1000`. |

### Edge Cases Verified
- **Deleted Middle Message in Cursor Pagination:** Filtering `whereNull('deleted_at')` with `WHERE id < $cursorId` uses `idx_msg_conv_del_cursor` cleanly and never skips or duplicates rows when earlier messages are soft-deleted.
- **Zero-Row `whereIn` Optimization:** Before running batched `whereIn` lookups, short-circuit empty arrays to avoid generating `WHERE id IN ()` or unnecessary DB round trips.
- **Large Institution Rosters:** Roster exports (> 2,000 rows) use `cursor()` / `chunkById(500)` in queued export jobs rather than `get()` to keep worker memory under 64 MB.
