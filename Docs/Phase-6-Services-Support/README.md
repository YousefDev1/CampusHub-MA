# Phase 6: Services & Support

**Modules:** `StudentAffairs`, `Support`, `Messaging`  
**Release Alignment:** Release 2 (University Operations) & Release 3 Foundations (Safety & Moderation)  
**Base API Prefix:** `/api/v1`  
**Database Engine:** MySQL 8.x (`InnoDB`, `utf8mb4_unicode_ci`)  
**Message / Queue Broker:** RabbitMQ 3.13+ (`AMQP 0-9-1`) · **Cache / Locking / Blacklist:** MySQL (`CACHE_STORE=database`, `cache_locks`, `jwt_revoked_tokens`)

---

## 1. Phase Objective

Phase 6 implements the operational student services, complaints, helpdesk support, and real-time private messaging capabilities of Campus Hub. Rather than isolated CRUD endpoints, every feature in this phase models an auditable, state-machine-driven lifecycle with strict tenant/organizational isolation, idempotent writes, transactional outbox event emission, private file authorization, and cursor-paginated real-time chat.

By the end of Phase 6, the platform supports:
1. **Student Affairs Service Catalogue & Dynamic Workflows** — Institution-scoped service definitions with versioned workflow state machines, JSON form schemas, eligibility rules, fee definitions (`DECIMAL(10,2)`), and SLA targets.
2. **Administrative Service Requests** — End-to-end request lifecycle (`draft` → `submitted` → `under_review` → `waiting_for_user` → `approved` → `completed`, plus `rejected` / `cancelled`) with unique reference numbers, immutable transition history, document attachments, visibility-scoped comments, and SLA reminders.
3. **Complaints & Suggestions** — Structured feedback/grievance tracking supporting `identified`, `confidential`, and `anonymous` submission modes without leaking requester PII when anonymity is enabled.
4. **Support Tickets** — Helpdesk ticketing (`open` → `assigned` → `in_progress` → `waiting_for_user` → `resolved` → `closed`, plus `reopen`) with threaded messages, agent assignment, SLA priorities, and post-resolution satisfaction ratings.
5. **Private Messaging (1:1, Group, Department Support)** — Cursor-paginated chat history, idempotent message sending, message edits/tombstone deletions, reactions, `last_read_message_id` pointer + receipt aggregation, private WebSocket channel broadcasting, and queued/chunked offline push notifications.
6. **Safety, Blocking & Moderation** — Bidirectional user blocking enforcement and content reporting with immutable evidence snapshots and moderator review workflows.

---

## 2. Prerequisites (Prior Phases)

Phase 6 depends on completed deliverables from Phases 0–5:

| Phase | Required Components |
|---|---|
| **Phase 0** | Modular monolith structure (`app/Modules/*`, `app/Shared/*`), `HasPublicId` (ULID) trait, `ScopedToInstitution` global scope, standard JSON success/error envelopes, `RequestIdMiddleware`, `IdempotencyService`, `OutboxService`, `AuditLogService` |
| **Phase 1** | Stateless JWT authentication (`access` + `refresh` rotation, reuse detection, `jwt_revoked_tokens` JTI blacklist), `institutions`, `campuses`, `users`, `profiles`, `students`, `employees`, `roles`, `permissions`, `user_role_assignments` with organizational scoping (`institution` → `campus` → `faculty` → `department`), `user_devices` (push tokens), `auth:api` middleware |
| **Phase 2** | `faculties`, `departments`, `programs`, `academic_levels`, `academic_cohorts`, `academic_years`, `terms` (used for service eligibility rules and department-scoped support/requests) |
| **Phase 3 & 4** | `enrollments`, `academic_standing_records` (used by eligibility evaluators, e.g., active enrollment or minimum GPA checks) |
| **Phase 5** | `notifications`, `notification_preferences`, `notification_deliveries`, queued & chunked notification dispatch pipeline, `media_files` private object storage & signed download URL generation (Files & Media shared service) |

---

## 3. Scope Summary

### 3.1 Database Tables (17 Tables)

Phase 6 introduces **15 core service, support, and messaging tables** plus **2 safety & moderation tables** (17 total migrations):

| # | Table Name | Module | Purpose | Task Doc |
|---|---|---|---|---|
| 1 | `service_catalogue` | `StudentAffairs` | Service definitions, JSON form schema, eligibility rules, fees, SLA | [01-service-catalogue-and-workflows.md](./01-service-catalogue-and-workflows.md) |
| 2 | `service_workflows` | `StudentAffairs` | Versioned workflow state-machine & approval role definitions | [01-service-catalogue-and-workflows.md](./01-service-catalogue-and-workflows.md) |
| 3 | `service_requests` | `StudentAffairs` | Student/staff administrative requests pinned to workflow version | [02-service-requests-and-lifecycle.md](./02-service-requests-and-lifecycle.md) |
| 4 | `service_request_documents` | `StudentAffairs` | Private media attachments linked to service requests | [02-service-requests-and-lifecycle.md](./02-service-requests-and-lifecycle.md) |
| 5 | `request_status_history` | `StudentAffairs` | Immutable audit trail of every request state transition | [02-service-requests-and-lifecycle.md](./02-service-requests-and-lifecycle.md) |
| 6 | `request_comments` | `StudentAffairs` | Public (requester-visible) and internal staff-only comments | [02-service-requests-and-lifecycle.md](./02-service-requests-and-lifecycle.md) |
| 7 | `complaints` | `StudentAffairs` | Formal complaints & suggestions with anonymity controls | [03-complaints-and-support-tickets.md](./03-complaints-and-support-tickets.md) |
| 8 | `support_tickets` | `Support` | Technical and operational helpdesk tickets | [03-complaints-and-support-tickets.md](./03-complaints-and-support-tickets.md) |
| 9 | `support_ticket_messages` | `Support` | Threaded replies & internal notes on support tickets | [03-complaints-and-support-tickets.md](./03-complaints-and-support-tickets.md) |
| 10 | `conversations` | `Messaging` | Direct, group, and department-support chat threads | [04-conversations-and-messaging.md](./04-conversations-and-messaging.md) |
| 11 | `conversation_members` | `Messaging` | Active/left membership, member roles, mute & `last_read_message_id` | [04-conversations-and-messaging.md](./04-conversations-and-messaging.md) |
| 12 | `messages` | `Messaging` | Cursor-paginated messages (`text`, `media`, `system`) | [04-conversations-and-messaging.md](./04-conversations-and-messaging.md) |
| 13 | `message_attachments` | `Messaging` | Private media files attached to chat messages | [04-conversations-and-messaging.md](./04-conversations-and-messaging.md) |
| 14 | `message_receipts` | `Messaging` | Per-message delivery/read receipts (1:1 & small groups) | [04-conversations-and-messaging.md](./04-conversations-and-messaging.md) |
| 15 | `message_reactions` | `Messaging` | Emoji/reaction codes per message and user | [04-conversations-and-messaging.md](./04-conversations-and-messaging.md) |
| 16 | `content_reports` | `Messaging` | Abuse/policy violation reports with frozen content snapshots | [05-safety-blocks-and-moderation.md](./05-safety-blocks-and-moderation.md) |
| 17 | `user_blocks` | `Messaging` | User-to-user block pairs preventing DMs and interactions | [05-safety-blocks-and-moderation.md](./05-safety-blocks-and-moderation.md) |

> **Schema Naming Note:** The Master Specification §9.9 refers to the catalogue table conceptually as `service_catalogue_items`. Per the Phase 6 implementation plan, the physical MySQL table name is `service_catalogue` and the Eloquent model is `ServiceCatalogueItem` (`protected $table = 'service_catalogue';`). All foreign keys referencing it use `service_catalogue_id` (or `service_catalogue_item_id` aliased consistently — this Phase 6 spec standardizes on `service_catalogue_id` across migrations and models).

### 3.2 API Endpoints Inventory

Phase 6 covers the **30+ core endpoints** from Master Specification §11.13–§11.15 plus the operational queue, complaint, and moderation endpoints required to execute every workflow end-to-end:

#### A. Service Catalogue & Workflows (`StudentAffairs`)
| Method | Path | Summary | Permission / Actor |
|---|---|---|---|
| `GET` | `/api/v1/service-catalogue` | List active eligible services | Authenticated user |
| `GET` | `/api/v1/service-catalogue/{serviceId}` | Get service detail, form schema & active workflow | Authenticated user |
| `POST` | `/api/v1/admin/service-catalogue` | Create a service catalogue item | `service_catalogue.manage` |
| `PATCH` | `/api/v1/admin/service-catalogue/{serviceId}` | Update a service catalogue item | `service_catalogue.manage` |
| `POST` | `/api/v1/admin/service-catalogue/{serviceId}/workflows` | Publish a new workflow version | `service_catalogue.manage` |

#### B. Service Requests (`StudentAffairs`)
| Method | Path | Summary | Permission / Actor |
|---|---|---|---|
| `POST` | `/api/v1/service-requests` | Create draft or submit request (supports `Idempotency-Key`) | `service_requests.create` |
| `GET` | `/api/v1/me/service-requests` | List authenticated user's service requests | Authenticated requester |
| `GET` | `/api/v1/service-requests` | Staff queue: list scoped service requests | `service_requests.view_queue` |
| `GET` | `/api/v1/service-requests/{requestId}` | View request detail, history & authorized comments | Owner or scoped officer |
| `POST` | `/api/v1/service-requests/{requestId}/documents` | Attach private `media_files` document to request | Owner or assigned officer |
| `POST` | `/api/v1/service-requests/{requestId}/comments` | Add public or internal comment | Owner (public only) or officer |
| `POST` | `/api/v1/service-requests/{requestId}/submit` | Transition `draft` / `waiting_for_user` → `submitted` | Owner |
| `POST` | `/api/v1/service-requests/{requestId}/assign` | Assign request to an officer & move to `under_review` | `service_requests.assign` |
| `POST` | `/api/v1/service-requests/{requestId}/request-information` | Transition `under_review` → `waiting_for_user` with due date | Assigned / scoped officer |
| `POST` | `/api/v1/service-requests/{requestId}/approve` | Transition `under_review` → `approved` | `service_requests.approve` |
| `POST` | `/api/v1/service-requests/{requestId}/reject` | Transition to `rejected` (requires reason) | `service_requests.reject` |
| `POST` | `/api/v1/service-requests/{requestId}/complete` | Transition `approved` → `completed` | `service_requests.complete` |
| `POST` | `/api/v1/service-requests/{requestId}/cancel` | Transition eligible state → `cancelled` | Owner (pre-approval) or admin |

#### C. Complaints (`StudentAffairs`)
| Method | Path | Summary | Permission / Actor |
|---|---|---|---|
| `POST` | `/api/v1/complaints` | Submit a complaint or suggestion | Authenticated user |
| `GET` | `/api/v1/me/complaints` | List user's non-anonymous / tracked complaints | Authenticated user |
| `GET` | `/api/v1/complaints` | Staff queue of scoped complaints | `complaints.view_queue` |
| `GET` | `/api/v1/complaints/{complaintId}` | View complaint detail (identity redacted if anonymous) | Owner or authorized handler |
| `POST` | `/api/v1/complaints/{complaintId}/assign` | Assign complaint to a handler | `complaints.assign` |
| `POST` | `/api/v1/complaints/{complaintId}/transition` | Advance complaint status (`under_review`, `resolved`, `dismissed`) | `complaints.resolve` |

#### D. Support Tickets (`Support`)
| Method | Path | Summary | Permission / Actor |
|---|---|---|---|
| `POST` | `/api/v1/support/tickets` | Create a support ticket (supports `Idempotency-Key`) | Authenticated user |
| `GET` | `/api/v1/me/support/tickets` | List authenticated user's tickets | Authenticated user |
| `GET` | `/api/v1/support/tickets` | Agent queue: list scoped support tickets | `support_tickets.view_queue` |
| `GET` | `/api/v1/support/tickets/{ticketId}` | Get ticket detail & message thread | Requester or support agent |
| `POST` | `/api/v1/support/tickets/{ticketId}/messages` | Post reply (or internal agent note) | Requester or assigned/scoped agent |
| `POST` | `/api/v1/support/tickets/{ticketId}/assign` | Assign ticket to a support agent | `support_tickets.assign` |
| `POST` | `/api/v1/support/tickets/{ticketId}/resolve` | Transition to `resolved` with resolution note | `support_tickets.resolve` |
| `POST` | `/api/v1/support/tickets/{ticketId}/reopen` | Reopen a `resolved` ticket within reopen window | Requester or support agent |
| `POST` | `/api/v1/support/tickets/{ticketId}/rating` | Submit satisfaction rating (`1`–`5`) on resolved/closed ticket | Requester only |

#### E. Conversations & Messaging (`Messaging`)
| Method | Path | Summary | Permission / Actor |
|---|---|---|---|
| `GET` | `/api/v1/conversations` | List user's active conversations with unread counts | Authenticated member |
| `POST` | `/api/v1/conversations` | Create or retrieve 1:1 DM, group, or department support chat | Authenticated user |
| `GET` | `/api/v1/conversations/{conversationId}` | Get conversation metadata and active members | Active member |
| `GET` | `/api/v1/conversations/{conversationId}/messages` | Fetch messages via cursor pagination (`?cursor=...&limit=...`) | Active member |
| `POST` | `/api/v1/conversations/{conversationId}/messages` | Send message (supports `Idempotency-Key` / `client_message_id`) | Active member |
| `PATCH` | `/api/v1/messages/{messageId}` | Edit own message within edit window | Message sender |
| `DELETE` | `/api/v1/messages/{messageId}` | Soft-delete message (tombstone retention) | Sender or group admin |
| `POST` | `/api/v1/messages/{messageId}/reactions` | Add/toggle reaction on a message | Active conversation member |
| `DELETE` | `/api/v1/messages/{messageId}/reactions/{reactionCode}` | Remove own reaction from a message | Reaction owner |
| `POST` | `/api/v1/conversations/{conversationId}/read` | Update `last_read_message_id` pointer & receipts | Active member |
| `POST` | `/api/v1/conversations/{conversationId}/members` | Add member(s) to group conversation | Group `owner` / `admin` |
| `DELETE` | `/api/v1/conversations/{conversationId}/members/{userId}` | Remove member or leave conversation | Group `owner`/`admin` or self |

#### F. Safety, Blocking & Moderation (`Messaging`)
| Method | Path | Summary | Permission / Actor |
|---|---|---|---|
| `GET` | `/api/v1/me/blocks` | List users blocked by authenticated user | Authenticated user |
| `POST` | `/api/v1/users/{userId}/block` | Block another user (self-block prohibited) | Authenticated user |
| `DELETE` | `/api/v1/users/{userId}/block` | Unblock a previously blocked user | Authenticated user |
| `POST` | `/api/v1/content-reports` | Report message, user, post, or comment | Authenticated user |
| `GET` | `/api/v1/moderation/content-reports` | List moderation queue with filters | `moderation.reports.view` |
| `POST` | `/api/v1/moderation/content-reports/{reportId}/review` | Resolve or dismiss report with action & audit log | `moderation.reports.review` |

---

## 4. Core Business Rules

1. **Single State-Machine Authority**
   - Clients MUST NEVER set `status` directly via generic `PATCH` endpoints on `service_requests`, `complaints`, `support_tickets`, or `content_reports`.
   - Every transition passes through a dedicated Transition Service (`ServiceRequestTransitionService`, `SupportTicketTransitionService`, etc.) inside `DB::transaction()`, locking the parent row (`SELECT ... FOR UPDATE`), validating role/scope/workflow rules, recording history/audit rows, and writing an `outbox_events` record.
2. **Workflow Version Pinning**
   - Each `service_requests` row pins `service_workflow_id` at creation/submission time. Updating a service's workflow creates a new `service_workflows` version without mutating in-flight requests.
3. **Conflict-of-Interest & Scope Isolation**
   - An officer cannot approve or reject their own service request.
   - Department/faculty officers can only access requests, complaints, and support tickets within their `user_role_assignments` organizational scope (`institution` → `campus` → `faculty` → `department`).
4. **Fee & Financial Precision**
   - `service_catalogue.fee_amount` uses `DECIMAL(10, 2)` and ISO 4217 `currency`. Paid services require `fee_status = 'paid'` (or `'waived'`) verified server-side before moving past `approved` into `completed` (unless configured as `pay_on_pickup` / `free`).
5. **Anonymity Protection for Complaints**
   - When `anonymity_mode = 'anonymous'`, API resources and logs for handlers MUST omit `requester` identity (`requester: null`, `is_anonymous: true`), while still enforcing institution isolation (`institution_id`). Note: if `requester_id` is stored internally for anti-abuse/rate-limiting, it must NEVER be serialized to handlers; alternatively, `confidential` reveals identity only to designated escalation roles.
6. **Private Chat Isolation & Cursor Pagination**
   - Only current active members (`conversation_members.left_at IS NULL`) can read, send, react, or subscribe to WebSocket channel `private-conversation.{conversationPublicId}`.
   - Message history uses monotonic keyset/cursor pagination (`id` + `created_at`), returning `next_cursor` and `has_more` — never `OFFSET` pagination or `COUNT(*)`.
7. **Receipt Scaling Strategy**
   - `conversation_members.last_read_message_id` is the primary read-state pointer for all conversations.
   - Per-message `message_receipts` rows are created only for `direct` conversations and small groups (`<= 25` active members) to avoid write amplification in large cohorts.
8. **User Blocking & Moderation Integrity**
   - Blocking is enforced server-side when opening/creating 1:1 DMs and sending messages in DMs. Self-blocking returns `422`.
   - Reporting content captures an immutable `target_snapshot_json` so subsequent edits or soft-deletions by the author do not destroy moderation evidence.

---

## 5. Cross-Cutting Technical Requirements

All Phase 6 components MUST adhere to these project-wide engineering standards:

- **Authentication:** Stateless JWT (`auth:api` middleware from Phase 1) with short-lived access tokens, refresh token rotation & reuse detection, and `DatabaseTokenBlacklist` (`jwt_revoked_tokens`). WebSocket channel authorization (`POST /api/v1/broadcasting/auth`) validates the JWT bearer token statelessly.
- **Validation:** Every write and filtered query endpoint uses a dedicated Laravel `FormRequest` class. Zero inline `$request->validate()` calls in controllers.
- **Serialization:** Every endpoint returns explicit `JsonResource` / `ResourceCollection` classes inside the standard envelope (`data`, `meta.request_id`, `meta.timestamp`, and `links` for offset/cursor pagination). Never return raw Eloquent models.
- **Authorization:** Every domain action authorizes via Laravel `Policy` classes incorporating RBAC permissions AND organizational scoping (`institution` → `campus` → `faculty` → `department`).
- **Model Traits & Scopes:**
  - `HasPublicId`: auto-generates ULID (`CHAR(26)`) on `creating` and uses `public_id` for route model binding (`getRouteKeyName()`).
  - `ScopedToInstitution`: applies global scope filtering by active `institution_id` from the authenticated context.
  - Standard query scopes implemented across models: `scopeActive()`, `scopeWithRole()`, `scopeForInstitution()`.
- **Database Integrity:**
  - `ON DELETE RESTRICT` on all core entity, user, and historical audit/history foreign keys.
  - `ON DELETE CASCADE` only on strictly owned child tables (`service_request_documents`, `request_status_history`, `request_comments`, `support_ticket_messages`, `conversation_members`, `message_attachments`, `message_receipts`, `message_reactions`).
  - Explicit composite indexes matching every query pattern (`WHERE` + `ORDER BY`).
- **Concurrency & Idempotency:**
  - `SELECT ... FOR UPDATE` inside `DB::transaction()` for state transitions, sequence/reference number generation, and DM pair deduplication.
  - `Idempotency-Key` header support via `idempotency_keys` table on `POST /service-requests`, `POST /complaints`, `POST /support/tickets`, and `POST /conversations/{id}/messages`.
- **Async Processing & Notifications:**
  - Critical domain events write to `outbox_events` inside the DB transaction.
  - Push/email/in-app notifications are queued and chunked (e.g., chunks of 100 members) through Phase 5's `NotificationDispatcher` honoring `notification_preferences` and quiet hours.
- **Dates & Money:**
  - All database timestamps stored in UTC; all API responses output ISO 8601 UTC strings (`2026-11-27T01:44:25Z`).
  - All monetary amounts use `DECIMAL(10, 2)`; never `float`/`double`.

---

## 6. Task Breakdown

| File | Scope |
|---|---|
| [01-service-catalogue-and-workflows.md](./01-service-catalogue-and-workflows.md) | `service_catalogue`, `service_workflows`, eligibility & form-schema validators, catalogue endpoints |
| [02-service-requests-and-lifecycle.md](./02-service-requests-and-lifecycle.md) | `service_requests`, `service_request_documents`, `request_status_history`, `request_comments`, transition state machine, SLA jobs |
| [03-complaints-and-support-tickets.md](./03-complaints-and-support-tickets.md) | `complaints`, `support_tickets`, `support_ticket_messages`, anonymity rules, ticket SLA & rating workflow |
| [04-conversations-and-messaging.md](./04-conversations-and-messaging.md) | `conversations`, `conversation_members`, `messages`, `message_attachments`, `message_receipts`, `message_reactions`, cursor pagination, WebSockets & push |
| [05-safety-blocks-and-moderation.md](./05-safety-blocks-and-moderation.md) | `user_blocks`, `content_reports`, moderation workflow, abuse enforcement, Phase 6 test matrix |
| [PROGRESS.md](./PROGRESS.md) | Granular implementation checklist, milestones, notes & blockers |

---

## 7. Phase 6 Definition of Done

Phase 6 is considered complete ONLY when every item below is verified:

- [ ] All 17 migrations run cleanly on a fresh MySQL 8 database and roll back cleanly (`migrate:fresh` & `migrate:rollback`).
- [ ] All 17 Eloquent models implement `HasPublicId` (where applicable), `ScopedToInstitution` (where applicable), strict `$fillable`, `$casts` (backed PHP 8.3 enums & `decimal:2`), relationships, and `scopeActive()` / `scopeWithRole()` / `scopeForInstitution()`.
- [ ] All state machines (`ServiceRequestStatus`, `ComplaintStatus`, `SupportTicketStatus`, `ContentReportStatus`) reject invalid transitions with `409 Conflict` (`INVALID_STATE_TRANSITION`) and record audit/history entries inside transactions.
- [ ] Zero controllers contain validation rules, business logic, or raw Eloquent returns; all use Form Requests, Services, Policies, and API Resources.
- [ ] Organizational scope (`institution` → `campus` → `faculty` → `department`) and membership isolation are enforced in all Policies and verified by negative authorization tests.
- [ ] Anonymous complaints never expose `requester_id` or user profile details in handler API responses or application logs.
- [ ] Chat message endpoints use keyset cursor pagination (`next_cursor`, `has_more`) and never expose messages to non-members or removed members.
- [ ] Concurrent request submission, reference-number generation, DM creation, and message delivery pass concurrency & idempotency tests.
- [ ] Private attachments on service requests and chat messages use Phase 5 `media_files` with authorized short-lived signed download URLs.
- [ ] `outbox_events` and queued/chunked notification jobs fire only after DB transaction commit (`afterCommit()`).
- [ ] OpenAPI 3.1 specification and `API_ENDPOINT_MATRIX.md` are updated for all Phase 6 endpoints.
- [ ] All Unit, Feature, Policy/Scope, Concurrency, and Broadcasting tests pass with zero skipped assertions.
