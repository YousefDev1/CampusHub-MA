# Campus Hub Backend — Comprehensive System-Wide Verification Plan

## 1. Database, Schema, Relations, Indexes & Query Optimization
- **Schema Integrity:** 80+ tables across `2026_01_01_*` through `2026_07_15_*` using `InnoDB` / `utf8mb4_unicode_ci`, `DECIMAL` for all grades/GPAs/credits/fees (zero `FLOAT`/`DOUBLE`), and `ON DELETE RESTRICT` on historical academic/audit records.
- **Indexing & Performance:**
  - Composite indexes on hot paths: `outbox_events(published_at, failed_at, available_at, id)`, `class_sessions(room_id, day_of_week, starts_at, ends_at)`, `notifications(user_id, read_at, id)`, `messages(conversation_id, id)`.
  - Keyset cursor pagination on `messages` (`WHERE conversation_id = ? AND id < ?`).
  - `Model::preventLazyLoading(! app()->isProduction())` for N+1 elimination.

## 2. Business Logic, Modules & Event-Driven Flows
- **Modular Monolith Boundaries:** Isolated modules (`Identity`, `Organization`, `Academic`, `AcademicOperations`, `Communications`, `ServicesSupport`, `Platform`, `Files`, `Search`) communicating via `App\Shared\*` and `outbox_events` → RabbitMQ (`campus_hub.events`).
- **Concurrency & State Machines:**
  - `EnrollmentService`: `DB::transaction()` + `lockForUpdate()` capacity guard + FIFO `waitlisted` + `Idempotency-Key`.
  - `GradebookService`: `bcmath` arithmetic, `draft -> published` immutability, `GradeAmendment` workflow.
  - `EventRegistrationService`: `lockForUpdate()` capacity guard + `event_waitlist` ordering.

## 3. Request Validation, API Resources & Endpoints
- **100% `FormRequest` Validation:** Enforced automatically by `tests/Architecture/ControllerRulesTest.php` (zero inline `$request->validate()`).
- **Uniform Envelopes:** `BaseApiController` (`data`, `meta.request_id`, `meta.timestamp`) and `ApiExceptionHandler` (`error.code`, `error.message`, `error.details`, `error.request_id`).
- **ULID Public IDs:** `HasPublicId` (`CHAR(26)`) exposed via `BaseResource` (`id => $this->public_id`).

## 4. Security Levels, Stateless RS256 JWT & RBAC
- **Stateless RS256 JWT (`lcobucci/jwt`):** `kid` rotation, 15-min access TTL, `refresh_tokens` family rotation + reuse detection, MySQL `jwt_revoked_tokens` + `users.tokens_invalid_before` watermark.
- **RBAC & Tenant Isolation:** 13 actor roles, `OrganizationScopeEvaluator`, `ScopedToInstitution`, `RequirePermission` middleware, private media `scan_status === 'clean'` gate.

## 5. End-to-End (E2E) & Multi-Type Test Suite
- **Architecture Tests:** `ControllerRulesTest`
- **Module Feature Tests:** Phases 0–7 (`HealthAndEnvelopeTest`, `JwtAuthAndRbacTest`, `OrganizationStructureTest`, `EnrollmentAndWaitlistTest`, `GradebookAndOperationsTest`, `CommunicationsAndEventsTest`, `ServicesAndMessagingTest`, `HardeningAndDashboardsTest`)
- **Full University Lifecycle E2E Test:** `tests/Feature/E2E/FullUniversityLifecycleE2ETest.php`
