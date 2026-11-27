# Task 02: Administrative Service Requests & Lifecycle State Machine

**Module:** `App\Modules\StudentAffairs`  
**Tables:** `service_requests`, `service_request_documents`, `request_status_history`, `request_comments`  
**Endpoints (13):**  
- `POST /api/v1/service-requests`  
- `GET /api/v1/me/service-requests`  
- `GET /api/v1/service-requests` (staff queue)  
- `GET /api/v1/service-requests/{requestId}`  
- `POST /api/v1/service-requests/{requestId}/documents`  
- `POST /api/v1/service-requests/{requestId}/comments`  
- `POST /api/v1/service-requests/{requestId}/submit`  
- `POST /api/v1/service-requests/{requestId}/assign`  
- `POST /api/v1/service-requests/{requestId}/request-information`  
- `POST /api/v1/service-requests/{requestId}/approve`  
- `POST /api/v1/service-requests/{requestId}/reject`  
- `POST /api/v1/service-requests/{requestId}/complete`  
- `POST /api/v1/service-requests/{requestId}/cancel`

---

## 1. Purpose & Lifecycle State Machine

A **Service Request** tracks a student or staff member's administrative request from draft through fulfillment. Every state change MUST go through `ServiceRequestTransitionService` — there is NO generic `PATCH /service-requests/{id}` status field.

```
                  ┌──────────────────────────────────────┐
                  │                                      ▼
 [draft] ──submit──► [submitted] ──assign──► [under_review] ──approve──► [approved] ──complete──► [completed]
    │                    │                     │        ▲                    │
    │                    │                     │        │ resubmit           │
    │                    │             request_info     │                    │
    │                    │                     ▼        │                    │
    │                    │             [waiting_for_user]                    │
    │                    │                     │                             │
    └────cancel──────────┴─────────cancel──────┴───────cancel────────────────┘──► [cancelled]
                                               │
                                             reject
                                               ▼
                                           [rejected]
```

**Terminal States (Immutable):** `completed`, `rejected`, `cancelled` (reopen requires a separate audited appeal/new request per policy).

---

## 2. Database Migrations

### 2.1 `service_requests`

```php
// database/migrations/2026_06_01_000003_create_service_requests_table.php
Schema::create('service_requests', function (Blueprint $table) {
    $table->id();
    $table->char('public_id', 26)->unique();
    $table->string('reference_number', 32);
    $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
    $table->foreignId('campus_id')->nullable()->constrained('campuses')->restrictOnDelete();
    $table->foreignId('faculty_id')->nullable()->constrained('faculties')->restrictOnDelete();
    $table->foreignId('department_id')->nullable()->constrained('departments')->restrictOnDelete();
    $table->foreignId('service_catalogue_id')->constrained('service_catalogue')->restrictOnDelete();
    $table->foreignId('service_workflow_id')->constrained('service_workflows')->restrictOnDelete();
    $table->foreignId('requester_id')->constrained('users')->restrictOnDelete();
    $table->foreignId('assigned_to')->nullable()->constrained('users')->restrictOnDelete();
    $table->string('status', 32)->default('draft');
    $table->string('priority', 24)->default('normal'); // low, normal, high, urgent
    $table->json('form_data_json');
    $table->decimal('fee_amount_snapshot', 10, 2)->nullable();
    $table->char('currency_snapshot', 3)->nullable();
    $table->string('fee_status', 24)->default('not_required'); // not_required, pending, paid, waived, refunded
    $table->timestamp('submitted_at')->nullable();
    $table->timestamp('sla_due_at')->nullable();
    $table->timestamp('info_requested_due_at')->nullable();
    $table->timestamp('info_reminder_sent_at')->nullable();
    $table->timestamp('completed_at')->nullable();
    $table->timestamps();

    // Constraints & Indexes
    $table->unique(['institution_id', 'reference_number'], 'uq_service_requests_ref');
    $table->index(['institution_id', 'requester_id', 'status', 'created_at'], 'idx_service_requests_requester');
    $table->index(['institution_id', 'status', 'assigned_to', 'sla_due_at'], 'idx_service_requests_queue');
    $table->index(['institution_id', 'faculty_id', 'department_id', 'status'], 'idx_service_requests_org_scope');
    $table->index(['status', 'info_requested_due_at', 'info_reminder_sent_at'], 'idx_service_requests_reminders');
});
```

**Design Notes:**
- `campus_id`, `faculty_id`, `department_id` are snapshotted from the requester's `Student` or `Employee` record at creation time so organizational scoping works efficiently via index `idx_service_requests_org_scope` even if a student transfers later.
- No `deleted_at`: service requests are auditable administrative records and are cancelled (`status = 'cancelled'`), never deleted.

### 2.2 `service_request_documents`

```php
// database/migrations/2026_06_01_000004_create_service_request_documents_table.php
Schema::create('service_request_documents', function (Blueprint $table) {
    $table->id();
    $table->foreignId('service_request_id')->constrained('service_requests')->cascadeOnDelete();
    $table->foreignId('media_id')->constrained('media_files')->restrictOnDelete();
    $table->string('document_type', 64); // e.g., national_id_copy, medical_excuse, completion_certificate
    $table->string('direction', 24)->default('inbound'); // inbound (requester upload), outbound (staff deliverable)
    $table->foreignId('uploaded_by')->constrained('users')->restrictOnDelete();
    $table->timestamp('created_at')->useCurrent();

    $table->unique(['service_request_id', 'media_id'], 'uq_sr_docs_request_media');
    $table->index(['service_request_id', 'document_type'], 'idx_sr_docs_type');
});
```

### 2.3 `request_status_history`

```php
// database/migrations/2026_06_01_000005_create_request_status_history_table.php
Schema::create('request_status_history', function (Blueprint $table) {
    $table->id();
    $table->foreignId('service_request_id')->constrained('service_requests')->cascadeOnDelete();
    $table->string('from_status', 32)->nullable();
    $table->string('to_status', 32);
    $table->foreignId('actor_id')->constrained('users')->restrictOnDelete();
    $table->text('note')->nullable();
    $table->json('metadata_json')->nullable(); // e.g., assignee_id, due_at, rejection_code
    $table->timestamp('created_at')->useCurrent();

    $table->index(['service_request_id', 'created_at'], 'idx_request_history_timeline');
});
```

### 2.4 `request_comments`

```php
// database/migrations/2026_06_01_000006_create_request_comments_table.php
Schema::create('request_comments', function (Blueprint $table) {
    $table->id();
    $table->char('public_id', 26)->unique();
    $table->foreignId('service_request_id')->constrained('service_requests')->cascadeOnDelete();
    $table->foreignId('author_id')->constrained('users')->restrictOnDelete();
    $table->text('body');
    $table->string('visibility', 24)->default('public'); // public (requester + staff), internal (staff only)
    $table->timestamp('created_at')->useCurrent();

    $table->index(['service_request_id', 'visibility', 'created_at'], 'idx_request_comments_lookup');
});
```

---

## 3. Models & Enums

### 3.1 Enums
- **`ServiceRequestStatus`**: `draft`, `submitted`, `under_review`, `waiting_for_user`, `approved`, `rejected`, `completed`, `cancelled`
- **`ServiceRequestPriority`**: `low`, `normal`, `high`, `urgent`
- **`FeeStatus`**: `not_required`, `pending`, `paid`, `waived`, `refunded`
- **`RequestCommentVisibility`**: `public`, `internal`
- **`DocumentDirection`**: `inbound`, `outbound`

### 3.2 `ServiceRequest` (`App\Modules\StudentAffairs\Domain\Models\ServiceRequest`)
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **Fillable:** `institution_id`, `campus_id`, `faculty_id`, `department_id`, `service_catalogue_id`, `service_workflow_id`, `requester_id`, `assigned_to`, `reference_number`, `status`, `priority`, `form_data_json`, `fee_amount_snapshot`, `currency_snapshot`, `fee_status`, `submitted_at`, `sla_due_at`, `info_requested_due_at`, `info_reminder_sent_at`, `completed_at`
- **Casts:**
  - `status` => `ServiceRequestStatus::class`
  - `priority` => `ServiceRequestPriority::class`
  - `fee_status` => `FeeStatus::class`
  - `form_data_json` => `'array'`
  - `fee_amount_snapshot` => `'decimal:2'`
  - `submitted_at`, `sla_due_at`, `info_requested_due_at`, `info_reminder_sent_at`, `completed_at` => `'immutable_datetime'`
- **Relationships:** `institution()`, `campus()`, `faculty()`, `department()`, `serviceCatalogueItem()`, `workflow()`, `requester()`, `assignee()`, `documents()`, `statusHistory()`, `comments()`
- **Scopes:**
  - `scopeActive(Builder $query)`: excludes terminal statuses (`whereNotIn('status', [Completed, Rejected, Cancelled])`)
  - `scopeForInstitution(Builder $query, int $institutionId)`
  - `scopeAssignedTo(Builder $query, int $userId)`
  - `scopeOverdueSla(Builder $query)`: active requests where `sla_due_at < now()`

### 3.3 `ServiceRequestDocument`, `RequestStatusHistory`, `RequestComment`
- `RequestStatusHistory` and `RequestComment` set `public $timestamps = false;` (`created_at` only — append-only).
- `RequestComment` uses `HasPublicId` and `scopePublicOnly(Builder $q)` for requester responses.

---

## 4. Application Services (Step-by-Step Logic)

### 4.1 `ReferenceNumberGenerator`
Generates collision-free human-readable reference numbers per institution & year, e.g., `SR-2026-000142`:
1. Acquire a short distributed lock via `Cache::lock("sr_ref:{$institutionId}:{$year}", 5)` (`cache_locks` table) or an atomic DB sequence row (`SELECT ... FOR UPDATE` on a counter row).
2. Format: `sprintf('SR-%s-%06d', $year, $nextSeq)`.
3. Unique constraint `uq_service_requests_ref` acts as the final DB safety net.

### 4.2 `ServiceRequestService::create(User $actor, array $payload, ?string $idempotencyKey)`
1. **Idempotency Check:** If `$idempotencyKey` is provided, query `IdempotencyService::resolve($actor->id, 'POST /service-requests', $payload, $idempotencyKey)`. Return cached response on replay; throw `409 IDEMPOTENCY_CONFLICT` if payload fingerprint differs.
2. **Resolve Catalogue & Workflow:** Load active `ServiceCatalogueItem` by `service_id` (`public_id`) and its active `ServiceWorkflow`. If inactive or missing active workflow, throw `422 SERVICE_UNAVAILABLE`.
3. **Eligibility Check:** Run `EligibilityEvaluator::evaluate($actor, $item)`. Throw `422 SERVICE_ELIGIBILITY_FAILED` with reasons if ineligible.
4. **Form Validation:** Run `DynamicFormValidator::validate($payload['form_data'], $item->required_fields_json, strict: true)` when `submit_immediately = true` (or partial validation for `draft`).
5. **Transaction (`DB::transaction`):**
   - Generate `reference_number`.
   - Snapshot `campus_id`, `faculty_id`, `department_id` from `$actor->student` or `$actor->employee`.
   - Snapshot `fee_amount_snapshot`, `currency_snapshot`, and set `fee_status` (`not_required` if `fee_amount <= 0`, else `pending`).
   - Create `ServiceRequest` in `draft`.
   - Attach initial `media_ids` (verifying `$media->owner_id === $actor->id` and `scan_status !== 'infected'`).
   - Insert initial `RequestStatusHistory` (`from_status: null`, `to_status: 'draft'`).
   - If `submit_immediately === true`, invoke `ServiceRequestTransitionService::submit($request, $actor)` inside the same transaction.
   - Store idempotency record.
6. Return loaded `ServiceRequestResource`.

### 4.3 `ServiceRequestTransitionService` (Single Transition Authority)

All transition methods follow the exact same pipeline inside `DB::transaction()`:
1. **Lock Row:** `$request = ServiceRequest::query()->whereKey($requestId)->lockForUpdate()->firstOrFail();`
2. **Load Pinned Workflow:** `$workflow = $request->workflow;`
3. **Validate State Machine:** Verify `$toStatus` is listed in `$workflow->definition_json['transitions'][$request->status->value]`. If not, throw `409 INVALID_STATE_TRANSITION`.
4. **Enforce Domain Preconditions:**
   - **`submit` (`draft` / `waiting_for_user` -> `submitted`):**
     - Re-run `EligibilityEvaluator` (handles edge case where student became inactive while in draft).
     - Validate all `required_fields_json` and `required_documents_json` (`inbound` docs attached).
     - Set `submitted_at = $request->submitted_at ?? now()`, compute `sla_due_at = now()->addHours($item->sla_hours)` (if configured), clear `info_requested_due_at`.
   - **`assign` (`submitted` / `under_review` -> `under_review`):**
     - Verify target assignee (`assigned_to`) is an active employee/officer holding an allowed role in `$workflow->definition_json['transition_roles']['submitted->under_review']` AND whose organizational scope covers `$request`'s (`institution_id`, `campus_id`, `faculty_id`, `department_id`).
     - Conflict-of-interest check: `$assignee->id !== $request->requester_id` (`422 CONFLICT_OF_INTEREST`).
   - **`requestInformation` (`under_review` -> `waiting_for_user`):**
     - Require non-empty `note` explaining missing info.
     - Set `info_requested_due_at` (from request input or workflow default `waiting_for_user_due_hours`), reset `info_reminder_sent_at = null`.
     - Also append a `public` `RequestComment` or record note in history.
   - **`approve` (`under_review` -> `approved`):**
     - Conflict-of-interest check: `$actor->id !== $request->requester_id`.
     - Verify `$actor` holds one of `transition_roles['under_review->approved']` within `$request` scope.
   - **`reject` (`under_review` / `waiting_for_user` -> `rejected`):**
     - Conflict-of-interest check: `$actor->id !== $request->requester_id`.
     - Require non-empty `reason` (`422 REJECTION_REASON_REQUIRED`).
   - **`complete` (`approved` -> `completed`):**
     - If `$item->requires_payment_before_completion && !in_array($request->fee_status, [FeeStatus::Paid, FeeStatus::Waived])`, throw `422 PAYMENT_REQUIRED`.
     - Set `completed_at = now()`.
   - **`cancel` (`draft` / `submitted` / `waiting_for_user` / `under_review` / `approved` -> `cancelled`):**
     - If actor is the requester (`$actor->id === $request->requester_id`), allow ONLY if current status is in `$workflow->definition_json['allow_requester_cancel_statuses']` (cannot cancel after `approved` without staff/admin role).
     - Admin/authorized officer cancelling post-approval requires `reason`.
5. **Persist:** Update `$request`, insert `RequestStatusHistory`, write `AuditLogService::record(...)`, write `OutboxEvent` (`service_request.status_changed`).
6. **Post-Commit Side Effect (`DB::afterCommit`):** Dispatch `DispatchServiceRequestNotificationJob` to notify requester (on staff transitions) or assigned officer (on submit/resubmit).

### 4.4 Scheduled SLA & Reminder Jobs
- **`SendWaitingForUserReminderJob`** (hourly cron): queries `status = 'waiting_for_user'` where `info_reminder_sent_at IS NULL` and `info_requested_due_at <= now()->addHours(24)`. Marks `info_reminder_sent_at = now()` inside transaction and queues reminder notification. Auto-cancels expired `waiting_for_user` requests only if workflow explicitly configures `auto_cancel_on_due = true`.
- **`EscalateOverdueServiceRequestsJob`** (hourly cron): flags active requests past `sla_due_at` and notifies supervisor role without mutating request status.

---

## 5. Form Requests & Validation Rules

| Form Request | Rules Summary |
|---|---|
| `CreateServiceRequestRequest` | `service_id` (`required|ulid`), `form_data` (`required|array`), `priority` (`sometimes|in:low,normal,high,urgent`), `submit_immediately` (`sometimes|boolean`), `documents` (`sometimes|array|max:10`), `documents.*.media_id` (`required|ulid`), `documents.*.document_type` (`required|string|max:64`) |
| `ListServiceRequestsRequest` | `status` (`nullable|string|in:...`), `category` (`nullable|string`), `service_id` (`nullable|ulid`), `priority` (`nullable|in:low,normal,high,urgent`), `assigned_to_me` (`nullable|boolean`), `unassigned_only` (`nullable|boolean`), `overdue_only` (`nullable|boolean`), `search` (`nullable|string|max:64`), `per_page` (`nullable|integer|min:1|max:50`) |
| `AttachServiceDocumentRequest` | `media_id` (`required|ulid`), `document_type` (`required|string|max:64`), `direction` (`sometimes|in:inbound,outbound` — `outbound` restricted to staff) |
| `CreateRequestCommentRequest` | `body` (`required|string|min:1|max:3000`), `visibility` (`sometimes|in:public,internal` — `internal` forbidden for requester) |
| `AssignServiceRequestRequest` | `assignee_id` (`required|ulid`) |
| `RequestInformationRequest` | `note` (`required|string|min:5|max:2000`), `due_at` (`nullable|date|after:now`) |
| `ApproveServiceRequestRequest` | `note` (`nullable|string|max:2000`) |
| `RejectServiceRequestRequest` | `reason` (`required|string|min:5|max:2000`) |
| `CompleteServiceRequestRequest` | `note` (`nullable|string|max:2000`), `deliverable_media_ids` (`sometimes|array|max:5`), `deliverable_media_ids.*` (`ulid`) |
| `CancelServiceRequestRequest` | `reason` (`nullable|string|max:2000` — required if staff or post-approval) |

---

## 6. API Resources

### `ServiceRequestResource`
```json
{
  "data": {
    "id": "01JDM9Z1A1B2C3D4E5F6G7H8J9",
    "reference_number": "SR-2026-000142",
    "status": "under_review",
    "priority": "normal",
    "service": {
      "id": "01JDM9X8...",
      "code": "OFFICIAL_TRANSCRIPT",
      "title": "Official Academic Transcript",
      "category": "academic_records"
    },
    "workflow_version": 2,
    "requester": {
      "id": "01JD001...",
      "name": "Amina Hassan",
      "student_number": "20231045"
    },
    "assignee": {
      "id": "01JD009...",
      "name": "Omar Khaled"
    },
    "form_data": {
      "delivery_method": "pickup"
    },
    "fee": {
      "amount": "50.00",
      "currency": "USD",
      "status": "paid"
    },
    "documents": [
      {
        "document_type": "national_id_copy",
        "direction": "inbound",
        "media": {
          "id": "01JDM8...",
          "original_name": "id_front.pdf",
          "mime_type": "application/pdf",
          "size_bytes": 245120
        },
        "created_at": "2026-11-27T01:10:00Z"
      }
    ],
    "history": [
      {
        "from_status": "submitted",
        "to_status": "under_review",
        "actor_name": "Omar Khaled",
        "note": "Assigned for registrar verification.",
        "created_at": "2026-11-27T01:25:00Z"
      }
    ],
    "comments": [],
    "submitted_at": "2026-11-27T01:12:00Z",
    "sla_due_at": "2026-11-29T01:12:00Z",
    "info_requested_due_at": null,
    "completed_at": null,
    "created_at": "2026-11-27T01:10:00Z",
    "updated_at": "2026-11-27T01:25:00Z"
  },
  "meta": {
    "request_id": "01JDM9Z2...",
    "timestamp": "2026-11-27T01:44:25Z"
  }
}
```
> **Security Rule:** `comments` inside `ServiceRequestResource` MUST filter out `visibility === 'internal'` when the authenticated user is the requester (and not an authorized staff handler). Private documents never include raw S3 keys; the client calls `POST /api/v1/media/{mediaId}/download-url`, which delegates authorization back to `ServiceRequestPolicy::view`.

---

## 7. Policy Authorization (`ServiceRequestPolicy`)

- **`view(User $user, ServiceRequest $sr)`**:
  - Must satisfy `$user->institution_id === $sr->institution_id`.
  - Allowed if `$user->id === $sr->requester_id`, OR `$user->id === $sr->assigned_to`, OR user holds `service_requests.view_queue` with organizational scope covering `$sr` (`institution` -> `campus` -> `faculty` -> `department` matching `handler_scope_type`).
- **`attachDocument(User $user, ServiceRequest $sr)`**:
  - Requester allowed only when `status IN (draft, waiting_for_user)`.
  - Assigned/scoped officer allowed when `status IN (under_review, approved)` (for `outbound` deliverables).
- **`addComment(User $user, ServiceRequest $sr, string $visibility)`**:
  - Requester allowed only with `visibility === 'public'` and non-terminal status.
  - Scoped officer allowed with `public` or `internal`.
- **`submit(User $user, ServiceRequest $sr)`**: `$user->id === $sr->requester_id`.
- **`assign` / `requestInformation` / `approve` / `reject` / `complete`**:
  - Requires matching permission (`service_requests.assign`, `service_requests.approve`, etc.) + org scope check + workflow role allowlist + `$user->id !== $sr->requester_id` (anti-self-approval).
- **`cancel(User $user, ServiceRequest $sr)`**:
  - Requester (in allowed pre-approval statuses) OR user with `service_requests.cancel_any` in scope.

---

## 8. Error Codes & Edge Cases

| HTTP | Code | Trigger |
|---|---|---|
| `403` | `FORBIDDEN` | Out-of-scope officer, another student accessing request, or requester posting `internal` comment |
| `409` | `INVALID_STATE_TRANSITION` | Attempting `approve` on `draft`, `submit` on `completed`, etc. |
| `409` | `IDEMPOTENCY_CONFLICT` | Same `Idempotency-Key` reused with a different payload |
| `422` | `SERVICE_ELIGIBILITY_FAILED` | Student inactive, wrong program, or `max_open_requests` exceeded |
| `422` | `MISSING_REQUIRED_DOCUMENTS` | Submitting without all mandatory `required_documents_json` types |
| `422` | `CONFLICT_OF_INTEREST` | Staff member attempts to assign/approve/reject their own request |
| `422` | `PAYMENT_REQUIRED` | Completing a fee-bearing request while `fee_status` is `pending` |
| `422` | `REJECTION_REASON_REQUIRED` | Calling `/reject` without a `reason` |

**Edge Cases Handled:**
- **Duplicate submit on retry:** `Idempotency-Key` on `POST /service-requests` returns cached `201` response; concurrent `/submit` calls serialize on `lockForUpdate()`, second call sees `submitted` and fails cleanly with `409 INVALID_STATE_TRANSITION`.
- **Workflow version drift:** Request stores `service_workflow_id`; admin publishing v3 never breaks v2 requests mid-flight.
- **Reassignment:** Calling `/assign` on an already `under_review` request transfers `assigned_to` and appends a `RequestStatusHistory` audit entry (`from_status: under_review`, `to_status: under_review`) with `old_assignee` -> `new_assignee`.
