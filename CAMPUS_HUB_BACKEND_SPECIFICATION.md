# Campus Hub Backend — Complete Architecture, Security & Mobile Integration Specification

> **Document Scope:** Authoritative engineering specification for integrating mobile clients (**Android Kotlin/Jetpack Compose**, **Flutter**, **React Native**, or **iOS Swift**) with the **Campus Hub Backend REST API (`api/v1`)**. Every architectural pattern, security rule, header, envelope variation, error contract, state machine, concurrency lock, and integration pitfall in this document is verified directly against the implemented Laravel backend codebase.
>
> **Companion Document:** See [MOBILE_API_INTEGRATION_GUIDE.md](./MOBILE_API_INTEGRATION_GUIDE.md) for the complete endpoint-by-endpoint request/response catalog covering all **136 API endpoints** across all 12 domain modules.

---

## 1. Platform Stack & High-Level Architecture

Campus Hub is a **multi-tenant, event-driven modular monolith** built on **PHP `^8.3`** and **Laravel `^13.17`**. It exposes a stateless REST API under `/api/v1` and real-time WebSocket channels via Pusher Channels / Laravel Broadcasting.

```mermaid
flowchart TD
    Mobile["Mobile Client (Android / Flutter / React Native / iOS)"]
    Edge["Nginx / Cloudflare Edge (HTTPS TLS 1.2/1.3)"]
    ReqId["RequestIdMiddleware (X-Request-Id ULID)"]
    Auth["JwtAuthenticate Middleware (Stateless RS256 + Blacklist + Watermark)"]
    Idemp["IdempotencyMiddleware (SHA-256 Fingerprint Cache, 24h TTL)"]
    Scope["Fail-Closed Multi-Tenancy (InstitutionContext + ScopedToInstitution)"]
    Modules["12 Domain Modules (app/Modules/*)"]
    DB[("MySQL 8 / SQLite Dev (InnoDB Row Locks)")]
    Outbox["Transactional Outbox (outbox_events)"]
    Queue["Queue Workers (RabbitMQ / Database: default, notifications, outbox)"]
    Push["Push / Email / Broadcast (FCM/APNs, SMTP, Pusher Channels)"]
    R2["Cloudflare R2 / S3 Private Storage (Presigned URLs + Local Fallback)"]
    Stripe["Payment Gateway (Stripe / StripeLike + HMAC Webhooks)"]

    Mobile -->|HTTPS /api/v1/*| Edge
    Edge --> ReqId
    ReqId --> Auth
    Auth --> Idemp
    Idemp --> Scope
    Scope --> Modules
    Modules --> DB
    Modules --> Outbox
    Outbox -->|outbox:relay| Queue
    Queue --> Push
    Mobile -.->|"Direct Binary PUT/GET (Presigned S3/R2)"| R2
    Modules --> Stripe
    Stripe -->|POST /webhooks/payments/{provider}| Modules
```

### 1.1 The 12 Domain Modules (`app/Modules/`)

| Module | Namespace | Core Responsibilities |
| :--- | :--- | :--- |
| **Identity** | `App\Modules\Identity` | RS256 JWT issuance & refresh rotation, registration, OTP password reset, TOTP 2FA, sessions, privacy/export/deactivation, users, institutions, 13-role RBAC, push devices |
| **Organization** | `App\Modules\Organization` | University hierarchy (`Faculty` → `Department` → `Program`), `AcademicYear`, `Term` (registration & add/drop windows), `Room` facilities |
| **Academic** | `App\Modules\Academic` | Course catalog, prerequisites, offerings, sections, course materials, concurrency-locked enrollments (`enrolled` / `waitlisted` / `dropped`), weekly timetable (`class_sessions`), `exam_sessions` |
| **AcademicOperations** | `App\Modules\AcademicOperations` | Weighted grading schemes, gradebook (`draft`/`submitted`/`approved`/`published`), immutable published grades, grade amendments, assignments & submissions, attendance & excuse workflows |
| **Communications** | `App\Modules\Communications` | Announcements (draft/publish/pin/read tracking), in-app notifications & preferences (`quiet_hours`), campus events, capacity-locked RSVP/waitlist, QR/ID check-in, feedback |
| **ServicesSupport** | `App\Modules\ServicesSupport` | Service catalogue, administrative service requests (`/service-requests` & `/requests`), document attachments, complaints, support tickets & replies, FAQs, real-time 1:1/group chat, user blocking, content moderation |
| **Community** | `App\Modules\Community` | Campus social feed, posts, likes/reactions, bookmarks/saved posts, comments, clubs & social groups (public/private, join/leave) |
| **Library** | `App\Modules\Library` | Book catalog, author metadata, ISBN/title search, copy-level inventory locking (`BookCopy`), 14-day borrowing, returns, 3-day reservations |
| **Finance** | `App\Modules\Finance` | Fee assessments (`unpaid`/`partially_paid`/`paid`), server-authoritative `PaymentIntent` creation, HMAC-verified payment webhooks, transaction ledger, refunds, overdue financial holds |
| **Files** | `App\Modules\Files` | Presigned S3/R2 upload initiation (`upload-init`), local binary upload fallback, scan confirmation (`pending` → `clean`), short-lived download URLs (120s) |
| **Search** | `App\Modules\Search` | Cross-entity institutional search across courses, announcements, events, and library books |
| **Platform** | `App\Modules\Platform` | Health probes (`/health`, `/health/ready`), ETag role dashboards, ETag offline `/sync/delta`, platform/system settings, analytics, Prometheus `/metrics`, immutable audit logs, outbox dead-letter replay, security incidents |

---

## 2. Environments, Base URLs & Demo Credentials

### 2.1 Environment Matrix

| Environment | Base REST URL | WebSocket Auth URL | Storage Driver | Queue / Cache |
| :--- | :--- | :--- | :--- | :--- |
| **Production** | `https://ro2ya-tech.com/api/v1` | `https://ro2ya-tech.com/api/v1/broadcasting/auth` | `s3` (Cloudflare R2 bucket `campus-hub-backend-sgu`) | `rabbitmq` / `database` |
| **Local (Android Emulator)** | `http://10.0.2.2:8000/api/v1` | `http://10.0.2.2:8000/api/v1/broadcasting/auth` | `local` or `s3` | `database` / `rabbitmq` |
| **Local (iOS Simulator / Web)** | `http://localhost:8000/api/v1` | `http://localhost:8000/api/v1/broadcasting/auth` | `local` or `s3` | `database` / `rabbitmq` |

> **Routing Prefix Configuration:** Configured in `bootstrap/app.php` via `.env` variable `API_PREFIX` (defaults to `api/v1`). Non-API framework endpoints outside `/api/v1` include `GET /` (welcome view), `GET /up` (Laravel framework health check), `POST /broadcasting/auth` (web middleware; **mobile clients MUST use `POST /api/v1/broadcasting/auth`** which runs with `jwt.auth`), and `GET|PUT /storage/{path}` (local signed storage driver route).

### 2.2 Seeded Demo Accounts (`DemoDatabaseSeeder`)

When seeded via `php artisan db:seed --class=DemoDatabaseSeeder`, the database contains **Cairo University (`CU`)** with the following accounts (all passwords: `Secret123!`):

| Role | Email | Password | Seeded Profile & Records |
| :--- | :--- | :--- | :--- |
| `university_admin` | `admin@cu.edu.eg` | `Secret123!` | Dr. Khaled Mansour (`CU` institution scope) |
| `instructor` | `instructor@cu.edu.eg` | `Secret123!` | Dr. Sara Hassan (`EMP-1001`, Associate Professor) |
| `student` | `student@cu.edu.eg` | `Secret123!` | Omar Ahmed (`20260001`), enrolled in `CS101` (`FALL26`), published grade `A` (`93.50` / `4.000`), unpaid tuition assessment (`2500.00 EGP` for `TUITION_FALL26`), conversation `"Academic Advising"` |

Additional seeded data:
- **Organization:** Campus `MAIN`, Faculty `FCAI`, Department `CS`, Program `BSC-CS` (132.00 credits), Academic Year `2026-2027`, Term `FALL26`, Room `HALL-101` (capacity 150).
- **Academics & Library:** Course `CS101` (*Introduction to Computer Science*, 3.00 credits, offering capacity 60), Book *Clean Architecture* (ISBN `978-0134494166`, 3 copies, barcode `CU-LIB-001`).
- **Comms & Community:** Announcement *"Welcome to Fall 2026"*, Event *"Annual Tech Summit"*, Service `TRANSCRIPT` (`100.00`), Group `fcai-students` (*FCAI Students Club*).

---

## 3. Multi-Tenancy, Identifiers & Type Rules (Critical for Mobile Clients)

### 3.1 Fail-Closed Multi-Tenancy (`ScopedToInstitution`)
1. Every authenticated JWT carries the `inst` claim (`user.institution_id`).
2. `JwtAuthenticate` binds `$user->institution_id` into `InstitutionContext` for the entire request lifecycle.
3. Domain models using the `ScopedToInstitution` trait automatically inject `WHERE institution_id = ?` on all Eloquent queries.
4. **Cross-Tenant Behavior:** Attempting to access a resource belonging to another institution returns **`404 NOT_FOUND`** (preventing resource enumeration across tenants), while unauthorized actions within the same institution return **`403 FORBIDDEN`** or **`403 PERMISSION_DENIED`**.

### 3.2 Identifier Strategy: 26-Char ULIDs vs. Internal Integer IDs
Every public-facing domain model uses `HasPublicId`, generating a 26-character Crockford Base32 **ULID** (e.g., `01ARZ3NDEKTSV4RRFFQ69G5FAV`) stored in `public_id` and returned as `"id"` in JSON resources.

> [!IMPORTANT]
> **Critical Mobile Integration Contract — ULID vs. Integer Foreign Keys:**
> While almost all JSON resources return `"id": "<26-char-ULID>"`, several **Academic & Operations endpoints still validate and store internal auto-increment integer primary keys** (`integer`, `exists:table,id`), and several JSON resources emit integer foreign keys (e.g., `institution_id`, `student_id`, `course_offering_id`, `enrollment_id`). Mobile teams MUST inspect the exact parameter type per endpoint in [MOBILE_API_INTEGRATION_GUIDE.md](./MOBILE_API_INTEGRATION_GUIDE.md):
>
> - **Endpoints accepting BOTH ULID (`public_id`) and numeric `id`:**
>   - `POST /courses/{course}/materials`, `GET /courses/{course}/materials`, `GET .../download`, `DELETE .../materials/{material}` (also accepts `course` OR `offering` ID in `{course}`)
>   - `DELETE /enrollments/{id}`
>   - `GET /grades` filters (`course_offering_id`, `student_id`), `POST /grades/batch` (`course_offering_id`, `grade_ids[]`), `PUT /grades/{grade}`, `POST /grades/{grade}/publish`, `POST /grades/{grade}/amendments`
>   - `GET /assignments/{assignment}`, `GET .../submissions`, `POST .../submit`, `POST .../grade`
>   - `POST /attendance/sessions` (`class_session_id`, `records[].student_id`), `POST /attendance/excuses` (`attendance_record_id`, `student_id`), `POST .../approve`, `POST .../reject`
>   - `POST /events/{event}/check-in` (`user_id`, `student_id`)
>   - `POST /community/posts` & `GET /community/posts` (`group_id`)
>   - `POST /library/loans/{id}/return` & `POST /library/returns` (`loan_id` / `id`)
>   - `POST /finance/payment-intents` (`assessment_id`), `POST /finance/refunds` (`payment_transaction_id`, `payment_intent_id`)
>   - `POST /service-requests/{serviceRequest}/documents` (`media_file_id`)
>   - `DELETE /conversations/{conversation}/members/{user}`, `PATCH|DELETE /messages/{message}`, `POST|DELETE /users/{user}/block`, `POST /content-reports` (`target_id`)
> - **Endpoints STRICTLY requiring integer DB IDs (currently enforced by `FormRequest` `integer` + `exists:...,id`):**
>   - `POST /enrollments` (`institution_id`, `student_id`, `course_offering_id`, `course_section_id`)
>   - `POST /class-sessions` (`institution_id`, `course_section_id`, `room_id`, `instructor_employee_id`)
>   - `POST /exam-sessions` (`institution_id`, `course_offering_id`, `room_id`)
>   - `POST /courses` (`institution_id`, `department_id`)
>   - `POST /offerings` (`institution_id`, `course_id`, `term_id`)
>   - `POST /faculties`, `/departments`, `/programs`, `/academic-years`, `/terms`, `/rooms` (`institution_id`, `faculty_id`, `department_id`, `academic_year_id`, `campus_id`)
>   - `POST /grades` (`enrollment_id`, `course_offering_id`, `student_id`, `grading_scheme_id`)
>   - `POST /assignments` (`course_offering_id`)
>   - `POST /assignments/{assignment}/submit` (`student_id`, `attachment_media_id`)
>   - `POST /attendance` (`class_session_id`, `student_id`)
>   - `POST /users` (`institution_id`), `POST /users/{user}/roles` (`institution_id`, `campus_id`)
> - **Endpoints STRICTLY requiring 26-char ULID (`public_id`):**
>   - `POST /media/confirm` (`media_id` or `media_public_id` — `size:26`)
>   - `POST /conversations` (`recipient_id`, `member_ids[]`, `department_id` — `size:26`)
>   - `POST /conversations/{conversation}/members` (`user_id` — `size:26`)
>   - `POST /conversations/{conversation}/messages` (`media_ids[]` — `size:26`)
>   - `POST /library/loans` (`book_id` — `size:26`)
>   - `POST /service-requests` / `POST /requests` (`service_catalogue_id` — matched against `public_id`)
>   - `GET/PUT/DELETE/POST` route model bindings on `/institutions/{institution}`, `/users/{user}`, `/devices/{device}`, `/faculties/{faculty}`, `/departments/{department}`, `/programs/{program}`, `/academic-years/{academic_year}`, `/terms/{term}`, `/rooms/{room}`, `/courses/{course}`, `/offerings/{offering}`, `/announcements/{announcement}`, `/notifications/{notification}`, `/events/{event}`, `/community/posts/{post}`, `/community/groups/{group}`, `/library/books/{book}`, `/library/reservations/{reservation}`, `/service-requests/{serviceRequest}`, `/support-tickets/{ticket}`, `/conversations/{conversation}`.

---

## 4. Network Transport, Headers, Idempotency & Envelopes

### 4.1 Request Headers

| Header | Required | Description |
| :--- | :--- | :--- |
| `Accept` | **Always** | Must be `application/json` so Laravel always formats validation/HTTP exceptions as JSON error envelopes. |
| `Content-Type` | On JSON writes | `application/json` for all JSON POST/PUT/PATCH bodies. For `PUT /api/v1/media/{mediaId}/upload`, send raw binary bytes (`application/octet-stream` or file MIME type). |
| `Authorization` | Protected routes | `Bearer <RS256-JWT-Access-Token>`. Also accepted as optional on `/media/*` routes to bind `institution_id` and `uploaded_by`. |
| `X-Request-Id` | Recommended | Client-generated UUID v4 or ULID correlation ID. If omitted, `RequestIdMiddleware` generates a ULID and echoes `X-Request-Id` in every response header and JSON `meta.request_id` / `error.request_id`. |
| `Idempotency-Key` | Recommended on `POST /enrollments`, `POST /finance/payment-intents` | Client-generated UUID v4 / ULID. **CRITICAL:** `IdempotencyMiddleware` ONLY inspects `Idempotency-Key` (NOT `X-Idempotency-Key`). `FinanceController::createIntent()` checks `Idempotency-Key` first and falls back to `X-Idempotency-Key` only for the database column, bypassing middleware response caching if `Idempotency-Key` is absent! Always send `Idempotency-Key`. |
| `If-None-Match` | Optional caching | ETag returned from `GET /sync/delta` or `GET /*/dashboard`. Server returns `304 Not Modified` with empty body when unchanged. |
| `X-Webhook-Signature` | Payment webhooks | HMAC-SHA256 hex digest of raw webhook payload body (`X-Signature` also accepted). |

### 4.2 Idempotency Middleware Behavior (`IdempotencyMiddleware`)
Applied to `POST /api/v1/enrollments` and `POST /api/v1/finance/payment-intents`:
1. Only intercepts `POST`, `PUT`, and `PATCH` when the `Idempotency-Key` header is non-empty.
2. Computes `keyHash = sha256(Idempotency-Key)` and `requestFingerprint = sha256(METHOD + "|" + path + "|" + rawBody)`.
3. If `keyHash` exists in `idempotency_keys`:
   - Different `requestFingerprint` → **`409 Conflict`** with `error.code = "IDEMPOTENCY_CONFLICT"`.
   - Same `requestFingerprint` & cached response exists → replays exact cached HTTP status and JSON body without re-executing the controller.
4. Otherwise executes the controller and caches the response for **24 hours** (pruned every 2 hours by `idempotency:prune`).

### 4.3 Response Envelope Formats (All 5 Codebase Variants)

Because the codebase uses `BaseApiController` in 10 modules and Laravel's base `Controller` / raw `JsonResponse` in `Communications` and a few specific actions, mobile HTTP parsers **must handle these exact shapes**:

#### Variant A: Standard `BaseApiController` Single / Action Response
Used by `AuthController`, `UserController`, `DeviceController`, `InstitutionController`, `Organization/*`, `Academic/*`, `AcademicOperations/*`, `ServicesSupport/*`, `Community/*`, `Library/*`, `Finance/*`, `Files/*`, `Search/*`, `Platform/*`:
```json
{
  "data": {
    "id": "01ARZ3NDEKTSV4RRFFQ69G5FAV",
    "name": "Computer Science"
  },
  "meta": {
    "request_id": "01M8ES1SMTZ9J36147MC3PX06T",
    "timestamp": "2026-11-27T20:00:00Z"
  }
}
```

#### Variant B: Standard `BaseApiController` Paginated Response
Used by all `BaseApiController::paginated(...)` endpoints (plus `AttendanceController::excuses` and `LibraryController::reservations` via `$this->success($items, 200, ['pagination' => ...])`):
```json
{
  "data": [
    { "id": "01ARZ3NDEKTSV4RRFFQ69G5FAV", "...": "..." }
  ],
  "meta": {
    "pagination": {
      "current_page": 1,
      "per_page": 20,
      "total": 95,
      "last_page": 5
    },
    "request_id": "01M8ES1SMTZ9J36147MC3PX06T",
    "timestamp": "2026-11-27T20:00:00Z"
  }
}
```
> **Note:** There is **no** top-level `links` object in Variant B!

#### Variant C: Laravel `JsonResource` / `AnonymousResourceCollection` (`Communications` Module)
Used by `AnnouncementController::index/show/store/publish`, `EventController::index/show/store/register`, and `NotificationController::index/markRead`:
- **Paginated list (`index`):** Returns standard Laravel ResourceCollection format with `links` and flat `meta` (without `meta.pagination`, `meta.request_id`, or `meta.timestamp`):
```json
{
  "data": [ ... ],
  "links": {
    "first": "https://ro2ya-tech.com/api/v1/announcements?page=1",
    "last": "https://ro2ya-tech.com/api/v1/announcements?page=3",
    "prev": null,
    "next": "https://ro2ya-tech.com/api/v1/announcements?page=2"
  },
  "meta": {
    "current_page": 1,
    "from": 1,
    "last_page": 3,
    "links": [ ... ],
    "path": "https://ro2ya-tech.com/api/v1/announcements",
    "per_page": 20,
    "to": 20,
    "total": 45
  }
}
```
- **Single resource (`show`/`store`/`publish`/`register`/`markRead`):** Returns `{"data": { ... }}` with **no `meta` key**.
- **Raw `response()->json(['data' => ...])` endpoints:** `AnnouncementController::update/destroy/markRead/togglePin`, `EventController::cancelRegistration/checkIn/feedback`, `NotificationController::unreadCount/preferences/updatePreferences/markAllRead`, `FacultyController::destroy`, `DepartmentController::destroy` return `{"data": ...}` without `meta.request_id`/`timestamp` (except `EventController::attendees`, which returns `{"data": [...], "meta": {"pagination": {...}}}`).

#### Variant D: Cursor-Paginated Messaging Response (`GET /conversations/{conversation}/messages`)
```json
{
  "data": [ ... ],
  "meta": {
    "next_cursor": "01M8EX9Z000000000000000001",
    "has_more": true,
    "request_id": "01M8ES1SMTZ9J36147MC3PX06T",
    "timestamp": "2026-11-27T20:00:00Z"
  }
}
```

#### Variant E: Non-Standard / Plain Responses
- `GET /health`: `200 {"status": "ok"}`
- `GET /health/ready`: `200|503 {"status": "ok"|"degraded", "checks": {"database": "ok"|"error", "cache": "ok"|"error"}}`
- `GET /metrics`: `200 text/plain; version=0.0.4; charset=utf-8` (Prometheus gauges/counters)
- `204 No Content` (empty body): `POST /auth/logout`, `POST /auth/logout-all`, `DELETE /auth/sessions/{sessionId}`, `DELETE /devices/{device}`, `DELETE /media/{mediaId}`
- `304 Not Modified` (empty body + `ETag` header): `GET /sync/delta`, `GET /*/dashboard` when `If-None-Match` matches

---

## 5. Error Envelope & Exhaustive Rejection Matrix

All non-2xx API exceptions rendered by `ApiExceptionHandler` or `BaseApiController::error()` follow this structure (with one legacy exception in `PaymentWebhookController` noted below):

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "The given data was invalid.",
    "details": {
      "email": ["The email field is required."]
    },
    "request_id": "01M8ES1SMTZ9J36147MC3PX06T"
  }
}
```

### 5.1 Complete Error Code Catalog

| HTTP | `error.code` | Trigger Source | Exact `error.message` / `details` Examples | Client Action |
| :--- | :--- | :--- | :--- | :--- |
| `400` | `BAD_REQUEST` | `HttpException(400)` | Custom HTTP message | Inspect request parameters |
| `401` | `UNAUTHENTICATED` | `JwtAuthenticate`, `AuthService`, `JwtTokenService`, `MediaController::destroy`, `ApiExceptionHandler` | `"Missing bearer token."`, `"Invalid token format."`, `"Missing key identifier."`, `"Unknown key identifier."`, `"Token signature or validity check failed."`, `"Invalid token type."`, `"Missing required token claims."`, `"Token has been revoked."`, `"Token invalidated by user watermark."`, `"Authenticated user not found."`, `"User account is not active."`, `"Invalid or expired token."`, `"Invalid credentials."`, `"Account is not active."`, `"AUTH_TOKEN_REUSED"`, `"AUTH_TOKEN_EXPIRED"`, `"USER_INACTIVE"`, `"AUTH_TOKEN_REVOKED"`, `"Authentication required."` | Run single-flight `/auth/refresh`; if refresh returns 401 (`AUTH_TOKEN_REUSED` / `AUTH_TOKEN_EXPIRED` / `USER_INACTIVE`), clear secure storage & redirect to login |
| `401` | *(raw `{"message": ...}`)* | `PaymentWebhookController::handle` | `"Invalid webhook signature."` (no `error` wrapper) | Server-to-server webhook secret mismatch |
| `403` | `FORBIDDEN` | `RequirePermission`, `AuthorizationException`, `abort(403)`, `ConversationService`, `MessagingService`, `ModerationService`, `UserBlockService` | `"Insufficient permissions for this action."`, `"You are not a member of this conversation."`, `"You are not an active member of this conversation."`, `"Cross-institution message access is forbidden."`, `"USER_BLOCKED"`, `"Only conversation owners or admins can add/remove members."`, `"The conversation owner cannot be removed."`, `"You are not the author of this message."`, `"You do not have permission to delete this message."`, `"You do not have access to report this message."`, `"Cross-institution access denied."` | Display permission denied / blocked state; do not retry automatically |
| `403` | `PERMISSION_DENIED` | `MediaController::destroy`, `CommunityController::destroy`, `ServiceRequestController::show/update/uploadDocument`, `SupportTicketController::show/reply` | `"Forbidden."` | Disable admin/owner action in UI |
| `404` | `NOT_FOUND` | `ModelNotFoundException` (`firstOrFail()`, route model binding, cross-tenant `ScopedToInstitution`), `HttpException(404)` | `"Resource not found."`, `"User not found in your institution."`, `"Message not found."` | Remove stale item from local cache |
| `404` | `MEDIA_NOT_FOUND` | `MediaController`, `ServiceRequestController::uploadDocument` | `"Media file not found."` | Re-upload media before referencing |
| `404` | `MATERIAL_NOT_FOUND` | `CourseController::downloadMaterial` | `"Material not found."` | Refresh course materials list |
| `404` | `SESSION_NOT_FOUND` | `AttendanceController::saveSession` | `"Class session not found."` | Refresh timetable sessions |
| `404` | `STUDENT_NOT_FOUND` | `AttendanceController::submitExcuse` | `"Student not found."` | Verify `student_id` |
| `404` | `TRANSACTION_NOT_FOUND` | `FinanceController::requestRefund` | `"Payment transaction not found for refund."` | Payment has not settled yet |
| `405` | `METHOD_NOT_ALLOWED` | Wrong HTTP verb | `"The <METHOD> method is not supported..."` | Fix client HTTP method |
| `409` | `IDEMPOTENCY_CONFLICT` | `IdempotencyMiddleware` | `"Idempotency-Key was already used with a different request payload."` | Generate a fresh UUID/ULID for distinct payloads |
| `409` | `CONFLICT` | `HttpException(409)` in `ContentModerationService` | `"REPORT_ALREADY_SUBMITTED"` | Inform user report is already pending |
| `409` | `MEDIA_SCAN_PENDING` | `MediaController::download` | `"Media file is not cleared for download."` | Call `POST /media/confirm` or wait for scan completion |
| `422` | `VALIDATION_ERROR` | `FormRequest`, `ValidationException::withMessages` | `"The given data was invalid."` with `details: { field: [msg] }` | Highlight invalid fields in mobile form |
| `422` | `OFFERING_NOT_FOUND` | `CourseController::storeMaterial` | `"No course offering found for this course."` | Provide valid `course_offering_id` |
| `422` | `INVALID_TYPE` | `ConversationController::store` | `"Unsupported conversation type."` | Only `"direct"` or `"group"` are supported |
| `422` | *(HttpException 422 -> `VALIDATION_ERROR`)* | `ConversationService`, `MessagingService`, `UserBlockService` | `"Cannot start a direct conversation with yourself."`, `"Members can only be added to/removed from group conversations."`, `"INVALID_REPLY_TARGET"`, `"Cannot edit a deleted message."`, `"MESSAGE_EDIT_WINDOW_EXPIRED"`, `"SELF_BLOCK_FORBIDDEN"` | Show domain-specific message in UI |
| `429` | `TOO_MANY_REQUESTS` | Throttle exceptions | Rate limit exceeded | Exponential backoff with jitter |
| `500` | `INTERNAL_SERVER_ERROR` | Unhandled `Throwable` / `RuntimeException` / `InvalidArgumentException` | `"An unexpected error occurred."` (or exception message when `APP_DEBUG=true`) | Retry safely with `Idempotency-Key` if idempotent; log `request_id` |
| `503` | *(Health readiness)* | `HealthController::readiness` | `{"status": "degraded", "checks": {...}}` | Show offline/maintenance state |

> [!WARNING]
> **Unhandled `RuntimeException` / `InvalidArgumentException` Note:**
> Five service methods throw raw `RuntimeException` or `InvalidArgumentException` instead of `HttpException` or `AuthenticationException`:
> 1. `JwtTokenService::rotateRefreshToken()` throws `RuntimeException('AUTH_TOKEN_INVALID', 401)` when `refresh_token` is malformed (missing `.`), unknown `jti`, or wrong secret hash. Because `RuntimeException` does not implement `HttpExceptionInterface`, `ApiExceptionHandler` maps it to **`500 INTERNAL_SERVER_ERROR`** (whereas token reuse, expiry, revocation, or inactive user throw `AuthenticationException` -> **`401`**!). Mobile clients should treat **both `401` and `500` on `POST /auth/refresh`** as terminal refresh failures requiring re-login if retries fail.
> 2. `GradebookService::recordGrade()` / `publishGrade()` throw `RuntimeException` when attempting to modify or re-publish an already `published` grade (`500` in current handler).
> 3. `LibraryLoanService::borrowCopy()` throws `InvalidArgumentException` if a copy is not `available`.
> 4. `PaymentService::createPaymentIntent()` throws `InvalidArgumentException` if the assessment has `remainingAmount <= 0` (`"Assessment is already fully paid."`) or if `provider` is unsupported; `requestRefund()` throws `InvalidArgumentException` if refund amount `<= 0` or `> transaction.amount`.
> 5. `IdempotencyMiddleware` only skips caching when `Idempotency-Key` is absent — if a request errors with `500` while carrying an `Idempotency-Key`, do **not** reuse that exact key after fixing client data!

---

## 6. Security Architecture, JWT Lifecycle & Client Auth Engine

### 6.1 Asymmetric RS256 Access Tokens
- **Signing Algorithm:** `RS256` (`lcobucci/jwt ^5.7`).
- **Header:** `kid` (currently `'k1'`, supporting zero-downtime multi-key rotation via `config('jwt.keys.{kid}.public')`).
- **TTL:** `900` seconds (**15 minutes**), with `5` seconds clock-skew leeway (`LooseValidAt`).
- **Payload Claims:**
  - `iss`: Issuer (`config('jwt.issuer')`, e.g., `http://localhost` or `https://ro2ya-tech.com`)
  - `aud`: Audience (same as `iss`)
  - `sub`: User's 26-char ULID (`user.public_id`)
  - `jti`: Unique 26-char ULID per access token
  - `iat`, `nbf`, `exp`: Issued-at, not-before, expiration timestamps (UTC)
  - `inst`: Integer `institution_id`
  - `fam`: 26-char ULID session family identifier
  - `typ`: `"access"` (tokens without `typ === "access"` are rejected)

### 6.2 Single-Use Refresh Token Rotation & Replay Detection
- **Format:** `"{refreshJti}.{64_hex_chars}"` (e.g., `01JABCDEF1234567890ABCDEFG.9f8e7d6c...`).
- **Storage:** Only `sha256(secret)` is persisted in `refresh_tokens.token_hash`; `refresh_tokens.expires_at` is **14 days**.
- **Rotation (`POST /api/v1/auth/refresh`):**
  1. Locks the `refresh_tokens` row using `SELECT ... FOR UPDATE`.
  2. Verifies `hash_equals(token_hash, sha256(secret))`.
  3. **Reuse Detection:** If `last_used_at !== null` OR `revoked_at !== null`, the server revokes **all active tokens in the same `family_id`** (`revoked_reason = 'token_reuse'`), blacklists the latest access token `jti` stored in cache (`jwt:family_latest:{familyId}`), and rejects with **`401 UNAUTHENTICATED` (`AUTH_TOKEN_REUSED`)**.
  4. Checks `expires_at` (`AUTH_TOKEN_EXPIRED`), `user.status === 'active'` (`USER_INACTIVE`), and `token.created_at > user.tokens_invalid_before` (`AUTH_TOKEN_REVOKED`).
  5. Marks `last_used_at = now()` and issues a fresh access + refresh pair sharing the same `family_id`.

### 6.3 Mandatory Client-Side Single-Flight Token Refresh Pattern
Because refresh tokens are **strictly single-use**, firing two simultaneous API requests when an access token expires will cause Request #1 to rotate the refresh token and Request #2 to trigger **Token Reuse Detection**, logging the user out! Mobile HTTP clients **must** synchronize refresh calls with a mutex/lock:

```kotlin
// Android OkHttp Authenticator Pattern (Mutex-Protected Single-Flight Refresh)
class JwtAuthenticator(
    private val tokenStore: SecureTokenStore,
    private val authApi: AuthRefreshService
) : Authenticator {
    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= 2) return null // Prevent infinite 401 loops

        val failedToken = response.request.header("Authorization")?.removePrefix("Bearer ")
        synchronized(lock) {
            val currentAccessToken = tokenStore.getAccessToken()
            // Another thread already refreshed the token while we waited for the lock
            if (currentAccessToken != null && currentAccessToken != failedToken) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $currentAccessToken")
                    .build()
            }

            val refreshToken = tokenStore.getRefreshToken() ?: return null
            val refreshCall = authApi.refreshSync(RefreshRequest(refreshToken)).execute()
            if (!refreshCall.isSuccessful) {
                tokenStore.clearAll() // Redirect user to Login screen
                return null
            }

            val tokens = refreshCall.body()?.data ?: return null
            tokenStore.saveTokens(tokens.accessToken, tokens.refreshToken)
            return response.request.newBuilder()
                .header("Authorization", "Bearer ${tokens.accessToken}")
                .build()
        }
    }
}
```

### 6.4 Token Revocation & Session Management
- **Single Logout (`POST /auth/logout`):** Reads the `Authorization: Bearer` token (no body required), blacklists its `jti` in `jwt_revoked_tokens` + cache (`jwt_blacklist:{jti}`), and revokes all refresh tokens matching its `fam` claim. Returns `204`.
- **Logout All Devices (`POST /auth/logout-all`), Password Reset, Password Change, Account Deactivation, Admin Soft-Delete/Suspend:** Sets `user.tokens_invalid_before = now()`, sets cache watermark (`jwt_user_watermark:{user.public_id}`), and revokes all `refresh_tokens` for that user. Every existing access and refresh token becomes invalid immediately.
- **Per-Session Revocation:** Mobile apps can list active sessions via `GET /auth/sessions` (grouped by unique `family_id`) and revoke an individual device session via `DELETE /auth/sessions/{sessionId}` (`204`).
- **Secure Storage:** Persist tokens strictly in **Android Keystore (`EncryptedSharedPreferences` / DataStore + Tink)** or **iOS Keychain (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`)**. Never store tokens in plain `SharedPreferences`, `UserDefaults`, or unencrypted SQLite.

### 6.5 TOTP Two-Factor Authentication & Password Reset OTP
- **2FA Setup & Verification:**
  - `GET /auth/2fa` returns `{ two_factor_enabled, has_secret }`.
  - `POST /auth/2fa` (or `/auth/2fa/setup`) generates a 16-char Base32 secret and returns `otpauth://totp/...` QR URI (`status: "pending_verification"`).
  - `POST /auth/2fa/verify` verifies a 6-digit RFC 6238 SHA-1 TOTP code (30s interval, `±1` step drift allowed) and activates `two_factor_enabled = true`.
  - `POST /auth/2fa/disable` requires the user's current `password`.
  - *Implementation Note:* `POST /auth/login` currently authenticates email/password directly and does not prompt for a TOTP step during login.
- **Password Reset OTP Flow:**
  1. `POST /auth/forgot-password` (`{ email }`) → caches 6-digit OTP (`100000`–`999999`) for **10 minutes** (always returns `200` to prevent email enumeration).
  2. `POST /auth/verify-otp` (`{ email, otp }`) → validates OTP, clears it, caches a 48-char `reset_token` for **15 minutes**, and returns `{ reset_token }`.
  3. `POST /auth/reset-password` (`{ reset_token, password }`) → updates password, sets `tokens_invalid_before = now()`, revokes all sessions, and clears `reset_token`.

---

## 7. RBAC, Roles Matrix & Enforcement Model

### 7.1 The 13 System Roles (`RolesAndPermissionsSeeder`)

| Role Slug | Display Name | Scope Level | Primary Mobile / Admin Capabilities |
| :--- | :--- | :--- | :--- |
| `super_admin` | Super Admin | `platform` | Full platform user/role/media/service/ticket/community moderation bypass |
| `university_admin` | University Admin | `institution` | Manage institution users, assign roles, delete media/posts, manage tickets/requests |
| `campus_admin` | Campus Admin | `campus` | Create/view/update/delete users within institution |
| `faculty_admin` | Faculty Admin | `faculty` | Scoped faculty administration |
| `department_head` | Department Head | `department` | View all student attendance excuses (`AttendanceController::excuses`) |
| `instructor` | Instructor | `section` | Record attendance/grades, view excuses, instructor dashboard |
| `teaching_assistant` | Teaching Assistant | `section` | Instructional support |
| `academic_advisor` | Academic Advisor | `department` | Advising conversations & academic guidance |
| `student` | Student | `self` | Default role assigned on `POST /auth/register`; enrollments, grades, assignments, library, finance, community, chat |
| `registrar` | Registrar | `institution` | Create/view/update/delete users (`UserController`) |
| `finance_officer` | Finance Officer | `institution` | Financial oversight & fee operations |
| `student_affairs_staff` | Student Affairs Staff | `campus` | Student affairs operations *(note: `ServiceRequestController` checks slug `student_affairs`)* |
| `support_agent` | Support Agent | `institution` | View & reply to any user's support tickets within institution |

### 7.2 Enforcement Architecture
1. **Authentication Gate:** Protected routes run `jwt.auth` (`JwtAuthenticate`).
2. **Scoped Permission Engine (`OrganizationScopeEvaluator` + `RequirePermission`):** Evaluates hierarchical containment `global (0) > institution (1) > campus (2) > faculty (3) > department (4)` across `user_role_assignments`.
3. **Explicit Controller Role & Ownership Checks Currently Enforced:**
   - **Users & Roles (`UserController`):** `POST /users`, `GET /users/{user}` (non-self), `PUT|PATCH /users/{user}` (non-self or editing `status`), `DELETE /users/{user}` require `super_admin`, `university_admin`, `campus_admin`, or `registrar`. `POST /users/{user}/roles` requires `super_admin` or `university_admin`.
   - **Devices (`DeviceController`):** `DELETE /devices/{device}` verifies `device.user_id === user.id`.
   - **Media (`MediaController`):** `DELETE /media/{mediaId}` requires authentication and `uploaded_by === user.id` OR `super_admin` / `university_admin`.
   - **Community (`CommunityController`):** `DELETE /community/posts/{post}` requires `author_id === user.id` OR `super_admin` / `university_admin`.
   - **Library (`LibraryController`):** `POST /library/loans/{id}/return` & `/library/returns` require `loan.user_id === user.id` OR `super_admin` / `university_admin` / `librarian`. Reservations are filtered by `user_id === user.id`.
   - **Service Requests (`ServiceRequestController`):** `GET .../show` & `POST .../documents` require `requester_user_id === user.id` OR `super_admin` / `university_admin` / `student_affairs`. `PUT|PATCH` strictly requires `requester_user_id === user.id`.
   - **Support Tickets (`SupportTicketController`):** `GET .../show` & `POST .../reply` require `ticket.user_id === user.id` OR `super_admin` / `university_admin` / `support_agent`.
   - **Chat & Moderation (`ConversationController`, `MessagingController`, `ContentModerationService`):** Requires active membership (`left_at IS NULL`); adding/kicking group members requires `owner` or `admin` conversation role (owners cannot be kicked); editing a message requires `sender_id === user.id`; deleting a message requires author OR `owner`/`admin`; blocking checks enforced in direct & group creation, member add, and direct sends.
   - **Cross-Institution Guards:** `CourseController::store` and `EnrollmentController::store` explicitly abort `403` if payload `institution_id !== user.institution_id`.
   - **Unrestricted Authenticated Endpoints:** Note that `Organization/*` (`faculties`, `departments`, `programs`, `academic-years`, `terms`, `rooms`), `Academic/*` (`courses`, `offerings`, `class-sessions`, `exam-sessions`), `AcademicOperations/*` (`grades`, `assignments`, `attendance`), `Communications/*`, `Platform/*` (`system-settings`, `analytics`, `metrics`, `audit-logs`, `outbox-events`, `security/incidents`) currently enforce `jwt.auth` + `ScopedToInstitution` without explicit controller role middleware — mobile UIs must still gate admin/instructor screens based on `user.roles[].slug` returned by `GET /auth/me`!

---

## 8. Core Integration Protocols & End-to-End Workflows

### 8.1 Presigned Media Upload & Download Pipeline (`/media`)

```mermaid
sequenceDiagram
    autonumber
    participant App as Mobile Client
    participant API as Laravel API (/api/v1/media)
    participant S3 as Cloudflare R2 / S3 (or Local Fallback)

    App->>API: POST /media/upload-init {filename, mime_type, size_bytes, category}
    API-->>App: 201 {id, media_public_id, upload_url, expires_in_seconds: 900, scan_status: "pending"}

    alt Cloud S3/R2 Presigned URL
        App->>S3: PUT upload_url (raw binary file bytes)
        S3-->>App: 200 OK
        App->>API: POST /media/confirm {media_public_id}
        API-->>App: 200 {id, scan_status: "clean", ...}
    else Local Fallback URL (/api/v1/media/{id}/upload)
        App->>API: PUT /media/{mediaId}/upload (raw binary body)
        API-->>App: 200 {id, scan_status: "clean", ...} (auto-marked clean)
    end

    Note over App,API: Attach media_public_id (or integer id for assignments) to target domain API
    App->>API: GET /media/{mediaId}/download (or POST .../download-url)
    API-->>App: 200 {download_url, expires_at (+120s)} (or 409 MEDIA_SCAN_PENDING if not clean)
```

**Accepted Categories (`InitMediaUploadRequest`):**
`users`, `avatars`, `profile`, `courses`, `assignments`, `assignment_submission`, `announcements`, `events`, `administrative-documents`, `community`, `support`, `general`.

### 8.2 Concurrency-Safe Enrollment & Waitlist (`EnrollmentService`)
1. Client sends `POST /api/v1/enrollments` with `Idempotency-Key` header and integer IDs (`institution_id`, `student_id`, `course_offering_id`, optional `course_section_id`).
2. `EnrollmentService::enroll()` opens a DB transaction and executes `CourseOffering::whereKey($offeringId)->lockForUpdate()->firstOrFail()`.
3. **Capacity Check:**
   - If `enrolled_count < capacity`: creates `Enrollment` with `status = 'enrolled'`, `enrolled_at = now()`, increments `enrolled_count`, inserts `EnrollmentStatusHistory`, and writes `enrollment.confirmed` to `outbox_events`.
   - If `enrolled_count >= capacity`: creates `Enrollment` with `status = 'waitlisted'`, `enrolled_at = null` (does not increment `enrolled_count` or record `enrollment.confirmed`).
4. **Drop (`DELETE /api/v1/enrollments/{id}`):** Decrements `enrolled_count` under `lockForUpdate()` if previous status was `'enrolled'`, sets `status = 'dropped'`, logs history, and writes `enrollment.dropped` to `outbox_events`.
5. *Uniqueness Constraint:* `(student_id, course_offering_id)` has a DB unique index — attempting duplicate enrollment for the same student & offering causes a SQL integrity error (`500`).

### 8.3 Gradebook State Machine & Immutability (`GradebookService`)
- **Statuses:** `draft` → `submitted` → `approved` → `published`.
- **Two Mutation Paths (Important Distinction):**
  - `POST /api/v1/grades` (`GradebookService::recordGrade`) and `POST /api/v1/grades/{grade}/publish` (`GradebookService::publishGrade`) **strictly reject** modifying or re-publishing an already `published` grade (`RuntimeException`) and record `GradeStatusHistory` + outbox event `grades.published` on publish.
  - `PUT /api/v1/grades/{grade}` and `POST /api/v1/grades/batch` perform direct updates (`published_at` is set when `status === 'published'`).
- **Post-Publication Corrections:** Call `POST /api/v1/grades/{grade}/amendments` to create a `pending` `GradeAmendment` tracking `previous_score`, `new_score`, `reason`, and `requested_by`.

### 8.4 Real-Time Chat & WebSocket Integration (`ServicesSupport`)
- **Broadcaster:** `pusher` (`config/broadcasting.php`, `routes/channels.php`).
- **Private Channel Authorization:**
  - Endpoint: `POST /api/v1/broadcasting/auth` (protected by `jwt.auth`).
  - Channel naming: `private-conversation.{conversationPublicId}` (Laravel `PrivateChannel('conversation.' . $conversation->public_id)`).
  - Authorization rule (`routes/channels.php`): User must be an active member (`left_at IS NULL`) of that conversation inside the user's `institution_id`.
- **Incoming Real-Time Event:**
  - Event name (`broadcastAs`): `message.sent`
  - Payload:
    ```json
    {
      "id": "01J...",
      "conversation_id": "01J...",
      "sender_id": "01J...",
      "body": "Hello!",
      "message_type": "text",
      "created_at": "2026-11-27T20:00:00+00:00"
    }
    ```
- **Messaging Rules & Edge Cases:**
  - **Idempotent Sending:** Pass a client-generated `client_message_id` (max 128 chars). Duplicate `(conversation_id, sender_id, client_message_id)` returns the existing message instead of creating duplicates.
  - **Attachments:** Upload via `/media/*` first, then pass `media_ids` (array of up to 10 26-char ULIDs uploaded by the sender and not `infected`). Presence of valid `media_ids` overrides `message_type` to `'media'`.
  - **Replies:** `reply_to_message_id` must belong to the same conversation; otherwise `422 INVALID_REPLY_TARGET`.
  - **Edit Window:** Only the sender can edit within **15 minutes** (`CHAT_MESSAGE_EDIT_WINDOW_MINUTES=15`) of `created_at` and only if not deleted (`422 MESSAGE_EDIT_WINDOW_EXPIRED`).
  - **Soft Delete:** Sets `deleted_at = now()`, clears `body = null`, returns `is_deleted: true` and `attachments: []`.
  - **Read Receipts:** `POST /conversations/{conversation}/read` updates `last_read_message_id` and creates/updates `message_receipts` when `type === 'direct'` or active members `<= 25`.
  - **Safety:** User blocks (`POST /users/{user}/block`) block direct conversation creation, group creation, member addition, and direct message sending (`403 USER_BLOCKED`).

### 8.5 Finance, PaymentIntents & HMAC Webhooks (`Finance`)
1. Mobile fetches owed fees via `GET /api/v1/finance/assessments` (`status`: `unpaid`, `partially_paid`, `paid`).
2. Mobile creates a payment intent via `POST /api/v1/finance/payment-intents` with `Idempotency-Key` header and `assessment_id` (ULID or numeric id).
   - **Server-Authoritative Pricing:** The backend **ignores** any client-supplied `amount` or `currency`; it locks the `StudentFeeAssessment` row and calculates `remaining_amount = total_amount - paid_amount` using `bcmath` and `assessment.currency` (default `'EGP'` in DB, fallback `'USD'` in service).
   - Supported `provider` values: `'stripe'` (default) or `'stripe_like'`.
   - Response returns `client_secret`, `provider_intent_id`, `amount`, `amount_cents`, `currency`, `status: 'requires_payment_method'`.
3. Payment provider invokes `POST /api/v1/webhooks/payments/{provider}`:
   - Verifies `X-Webhook-Signature` (or `X-Signature`) via `hash_hmac('sha256', rawBody, secret)`. Invalid/missing signature returns `401`.
   - Inserts `(provider, provider_event_id)` into `payment_webhook_events` (`insertOrIgnore`). Duplicate events return `200 {"status": "duplicate"}`.
   - Credits `PaymentTransaction`, marks `PaymentIntent` as `'succeeded'`, updates `assessment.paid_amount` and `assessment.status` (`'paid'` vs `'partially_paid'`), and emits `payment.succeeded` to `outbox_events`.

### 8.6 Offline Delta Sync & ETag Caching (`SyncController`, `DashboardController`)
- **Delta Sync (`GET /api/v1/sync/delta?since=<ISO-8601>`):**
  - If `since` is omitted, defaults to `now()->subDay()` (last 24 hours).
  - Returns up to **200 raw DB rows per entity** modified/created at `>= since`:
    - `entities.enrollments` (`enrollments` table where `student_id = current student`, filtered by `updated_at >= since`)
    - `entities.timetable_events` (`class_sessions` table where `institution_id`, filtered by `updated_at >= since`)
    - `entities.assignments` (`assignments` table where `institution_id`, filtered by `updated_at >= since`)
    - `entities.announcements` (`announcements` table where `institution_id`, filtered by `updated_at >= since`)
    - `entities.notifications` (`notifications` table where `user_id`, filtered by `created_at >= since`)
  - Computes strong ETag `"sha1(json_encode($payload))"`; returns **`304 Not Modified`** when `If-None-Match` matches.
  - Persist `data.server_time` locally and pass it as `?since=...` on the next sync cycle.
- **Role Dashboards (`GET /me/dashboard`, `/instructor/dashboard`, `/staff/dashboard`, `/admin/dashboard`):**
  - Cached server-side for **60 seconds** (`dashboard:v2:*`) with `ETag` / `If-None-Match` `304` support.

### 8.7 Background Outbox, Queue Workers & Scheduled Tasks (`routes/console.php`)

| Schedule | Command | Purpose / Mobile Impact |
| :--- | :--- | :--- |
| Every minute | `outbox:relay` | Relays pending `outbox_events` (`enrollment.confirmed`, `grades.published`, `announcement.published`, `payment.succeeded`, `message.sent`, etc.) |
| Every minute | `queue:work --queue=default,notifications,outbox` | Processes notification fanout (`FanOutNotificationBatchJob` chunks 500 users) & async jobs |
| Every minute | `announcements:publish-scheduled` | Publishes scheduled announcements |
| Hourly | `events:send-reminders` | Sends event reminder notifications |
| Hourly | `tokens:prune-blacklist` | Purges expired JTIs from `jwt_revoked_tokens` |
| Every 2 hours | `idempotency:prune` | Purges expired 24h `idempotency_keys` |
| Daily `00:01` | `finance:apply-overdue-holds` | Applies `financial_holds` for overdue student balances |
| Daily `03:00` | `db:backup` | Automated database backup |
| Daily `08:00` | `library:check-overdue-loans` | Flags overdue book loans & alerts borrowers |
| Daily | `tokens:prune-refresh` | Cleans expired refresh token records |
| Weekly | `audit:prune` | Prunes aged audit logs per retention policy |
| Periodic | `exec:*`, `dean:*`, `dept:*`, `ops:*` | Scheduled leadership, dean, advisor, and ops KPI/compliance digests |

---

## 9. Mobile Integration Engineering Checklist (Pitfalls & Best Practices)

1. **Always implement an HTTP 401 Single-Flight Refresh Mutex:** Never let concurrent requests call `POST /auth/refresh` with the same refresh token — doing so triggers `AUTH_TOKEN_REUSED` and invalidates the entire session family.
2. **Send `Idempotency-Key` (NOT `X-Idempotency-Key`)** on `POST /enrollments` and `POST /finance/payment-intents`. Generate a new UUID v4 / ULID per user intent, keep the same key across retries of the identical payload, and rotate on payload change (`409 IDEMPOTENCY_CONFLICT`).
3. **Handle all Response Envelope Shapes:** Expect `meta.pagination` on `BaseApiController` endpoints, `links` + flat `meta` on `/announcements`, `/events`, `/notifications`, `meta.next_cursor` + `meta.has_more` on `/conversations/{id}/messages`, and raw `{"data": ...}` without `meta` on resource-only endpoints.
4. **Distinguish ULIDs vs. Integer Foreign Keys:** Store both `id` (ULID `public_id`) and integer foreign keys (`institution_id`, `student_id`, `course_offering_id`, `enrollment_id`) when caching Organization/Academic/Gradebook models locally. Note that `GET /auth/me` does **not** currently embed `student.id` — look up the student ID from enrollments or profile/academic endpoints if invoking integer-keyed academic mutations.
5. **Account for Unpersisted Validated Fields:**
   - `POST /auth/login`: `device_id` is not in `LoginRequest::rules()` — always register push tokens via `POST /devices`.
   - `POST /assignments`: `weight` (`0..100`) is **required** by validation (`StoreAssignmentRequest`) even though `AssignmentController::store()` only persists `course_offering_id`, `title`, `max_score`, `due_at`.
   - `POST /library/loans`: Server assigns `due_at = now() + 14 days` regardless of client `due_at`.
   - `POST /finance/payment-intents`: Server overrides `amount` & `currency` with the remaining assessment balance.
   - `POST /conversations`: Only `type: "direct"` and `type: "group"` are implemented (`"department_support"` passes validation but returns `422 INVALID_TYPE`).
6. **Support Both Media Upload Paths:** Always `PUT` raw bytes to the returned `upload_url` **and** call `POST /media/confirm` when using S3/R2 presigned URLs (local fallback `PUT /media/{id}/upload` marks `scan_status: 'clean'` automatically, and calling `/media/confirm` afterward is idempotent).
7. **Always Pass `Accept: application/json`:** Without it, non-`/api/*` requests or unexpected framework responses could fall back to HTML error redirects instead of JSON.
8. **Enforce Role-Based UI Guards Client-Side:** Read `user.roles[].slug` from `POST /auth/login` or `GET /auth/me` and restrict admin/instructor/staff views appropriately, as several organization/academic/platform endpoints rely on `jwt.auth` + `ScopedToInstitution` without controller-level role checks.
