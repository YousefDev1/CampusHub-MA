# Campus Hub Backend — Engineering Build Phases & Progress Hub

**Repository:** `campus-hub-backend`  
**Stack:** Laravel 13 (PHP 8.3+) · MySQL 8.x (`InnoDB`, `utf8mb4_unicode_ci`) · RabbitMQ 3.13+ (`AMQP 0-9-1`) · `CACHE_STORE=database` · Stateless JWT (`RS256` + Refresh Rotation) · Modular Monolith · REST API (`/api/v1`)  
**Client:** Android Kotlin / Jetpack Compose (Material 3 · MVVM · Retrofit · Room)

---

## 1. Phase Roadmap & Progress Index

Execute phases sequentially in dependency order (Phase 5 can run in parallel with Phase 4 once Phase 3 Contracts are complete). Every phase folder contains a `README.md` overview, granular task documents, and a `PROGRESS.md` tracker.

| Phase | Folder & Overview | Scope | Core Tables | Core Endpoints | Progress Tracker | Status |
|---|---|---|---|---|---|---|
| **Phase 0** | [Phase-0-Project-Foundation](./Phase-0-Project-Foundation/README.md) | Stage 0 Android/Repo discovery, Laravel 13 config, 19-module Modular Monolith layout, traits (`HasPublicId`, `ScopedToInstitution`, `HasActiveScope`, `HasRoleScope`), JSON envelopes, `idempotency_keys`, `outbox_events`, `audit_logs`, `platform_settings`, `media_files` (`/media*`), `/search`, JWT core, CI | 5 infra + system | 8 (`/health`, `/health/ready`, `/platform/settings`, `/media*`, `/search`) | [PROGRESS.md](./Phase-0-Project-Foundation/PROGRESS.md) | 🔴 Not Started |
| **Phase 1** | [Phase-1-Identity-Access](./Phase-1-Identity-Access/README.md) | `institutions`, `campuses`, `users`, `profiles`, `students`, `employees`, `roles` (13 actors), `permissions`, scoped `user_role_assignments`, RS256 JWT + `refresh_tokens` reuse detection, `user_devices`, `login_audits`, async `user_imports` | 13+ | 33 | [PROGRESS.md](./Phase-1-Identity-Access/PROGRESS.md) | 🔴 Not Started |
| **Phase 2** | [Phase-2-Organization-Academic-Structure](./Phase-2-Organization-Academic-Structure/README.md) | `faculties`, `departments`, `programs`, `academic_levels`, `academic_cohorts`, `academic_years`, `terms` (registration/add-drop UTC windows), `campuses` routes & `rooms`, org hierarchy contracts & ETag cache | 8 | 16+ | [PROGRESS.md](./Phase-2-Organization-Academic-Structure/PROGRESS.md) | 🔴 Not Started |
| **Phase 3** | [Phase-3-Academic-Core](./Phase-3-Academic-Core/README.md) | `courses`, prerequisite DAG, curriculum, `course_offerings`, `course_sections`, `course_instructors`, concurrency-locked `enrollments` + FIFO waitlist + `Idempotency-Key`, `class_sessions`, interval conflict detection, `exam_sessions` | 11+ | 25+ | [PROGRESS.md](./Phase-3-Academic-Core/PROGRESS.md) | 🔴 Not Started |
| **Phase 4** | [Phase-4-Academic-Operations](./Phase-4-Academic-Operations/README.md) | `grading_schemes`, `grading_components`, BCMath gradebook (`draft -> submitted -> approved -> published`), immutable published grades, `grade_amendments`, versioned `gpa_policy_versions`, `academic_standing`, transcripts, `course_materials` (private signed URLs), `assignments` & `submissions`, `attendance_records` + excuses | 15 | 20+ (38 total) | [PROGRESS.md](./Phase-4-Academic-Operations/PROGRESS.md) | 🔴 Not Started |
| **Phase 5** | [Phase-5-Communications](./Phase-5-Communications/README.md) | Targeted `announcements` (revisions, lazy reads, scheduler), `notifications` + preferences + quiet hours + `chunkById(500)` queued fan-out, `events` + `FOR UPDATE` registration + waitlist + signed anti-replay QR check-in | 12 | 25 | [PROGRESS.md](./Phase-5-Communications/PROGRESS.md) | 🔴 Not Started |
| **Phase 6** | [Phase-6-Services-Support](./Phase-6-Services-Support/README.md) | `service_catalogue`, versioned `service_workflows`, `service_requests` state machine, `complaints` (with anonymity PII protection), `support_tickets`, cursor-paginated `conversations` & `messages` + private WebSockets, `user_blocks`, `content_reports` | 17 | 30+ | [PROGRESS.md](./Phase-6-Services-Support/PROGRESS.md) | 🔴 Not Started |
| **Phase 7** | [Phase-7-Hardening-Optimization](./Phase-7-Hardening-Optimization/README.md) | OWASP API Top 10 audit, composite index tuning, N+1 prevention (`preventLazyLoading`), database caching (`CACHE_STORE=database`) + role dashboards + `/sync/delta` ETag offline contract, Prometheus/health/PITR restore, k6 load testing & concurrency verification, deployment runbook, 18-doc suite & OpenAPI 3.1 | 1+ hardening | 17 ops/dash | [PROGRESS.md](./Phase-7-Hardening-Optimization/PROGRESS.md) | 🔴 Not Started |
| **Phase 8** | [Phase-8-Release3-Campus-Ecosystem](./Phase-8-Release3-Campus-Ecosystem/README.md) | **Release 3 (Post-R1/R2):** `Community` (posts, comments, reactions, groups), `Library` (books, authors, copies, loans, reservations), `Finance` (assessments, payment intents, PCI-safe HMAC idempotent webhooks, refunds) & Release 4 readiness | 18 | 35 | [PROGRESS.md](./Phase-8-Release3-Campus-Ecosystem/PROGRESS.md) | ⏸️ Deferred (R3) |

---

## 2. Dependency Graph

```mermaid
flowchart LR
    P0["Phase 0<br/>Foundation & Shared"] --> P1["Phase 1<br/>Identity & JWT RBAC"]
    P1 --> P2["Phase 2<br/>Org & Calendar"]
    P2 --> P3["Phase 3<br/>Academic Core"]
    P3 --> P4["Phase 4<br/>Academic Operations"]
    P3 --> P5["Phase 5<br/>Communications"]
    P4 --> P6["Phase 6<br/>Services & Messaging"]
    P5 --> P6
    P4 --> P7["Phase 7<br/>Hardening & Docs"]
    P6 --> P7
```

---

## 3. Non-Negotiable Architecture & Quality Standards

1. **Modular Monolith & Separation of Concerns:**
   - 19 domain modules under `app/Modules/` communicate exclusively via `App\Shared\Contracts\*` or transactional `outbox_events` — zero cross-module direct table writes or model coupling.
   - **Thin Controllers:** `FormRequest` validation → `Policy` authorization → Application `Service` → `ApiResource` in standard JSON envelope (`data`, `meta.request_id`, `meta.timestamp`). Zero inline `$request->validate()`, zero raw Eloquent responses.
2. **Stateless JWT & Scoped RBAC:**
   - Asymmetric `RS256` JWTs (`lcobucci/jwt`) with `kid` key rotation, 15-min access TTL, single-use rotating `refresh_tokens` with `family_id` reuse detection, MySQL `jwt_revoked_tokens` JTI blacklist + `user_invalid_before` watermark.
   - 13 actor roles with hierarchical organizational scoping (`global → institution → campus → faculty → department`) evaluated server-side.
3. **Model Traits & Scopes:**
   - `HasPublicId` (`CHAR(26)` ULID opaque identifiers, route key `public_id`, never expose auto-increment integer `id`).
   - `ScopedToInstitution` (fail-closed tenant global scope + `scopeForInstitution()`).
   - `HasActiveScope` (`scopeActive()`) & `HasRoleScope` (`scopeWithRole()`) to eliminate repeated query/role boilerplate.
4. **Database Integrity & Performance:**
   - MySQL 8 `InnoDB`, `utf8mb4_unicode_ci`, UTC timestamps (ISO 8601 output), `DECIMAL` via `bcmath` for grades/credits/money (never `FLOAT`/`DOUBLE`).
   - `ON DELETE RESTRICT` for academic/financial/audit history; `ON DELETE CASCADE` only for strictly owned dependent child rows.
   - Composite indexes aligned to `WHERE`/`JOIN`/`ORDER BY` patterns, `SELECT ... FOR UPDATE` deterministic lock ordering for enrollment/event capacity, `Idempotency-Key` middleware, and keyset cursor pagination for chat messages & notifications.
5. **Release 3 & Release 4 Readiness (Incremental Delivery):**
   - `Community`, `Library`, and `Finance` modules (Release 3) and `Analytics` / `AI Assistant` (Release 4) have reserved module boundaries under `app/Modules/` and documented integration hooks (e.g., `content_reports`, `user_blocks`, `service_requests.fee_status`), without building speculative unused implementations ahead of Release 1 & 2 completion.

---

## 4. Complete File Inventory Across All Phases

### Phase 0 — Project Foundation
- [README.md](./Phase-0-Project-Foundation/README.md)
- [00-stage0-repository-and-frontend-discovery.md](./Phase-0-Project-Foundation/00-stage0-repository-and-frontend-discovery.md)
- [01-laravel-environment-and-packages.md](./Phase-0-Project-Foundation/01-laravel-environment-and-packages.md)
- [02-modular-monolith-structure-and-boundaries.md](./Phase-0-Project-Foundation/02-modular-monolith-structure-and-boundaries.md)
- [03-shared-traits-base-classes-and-api-envelopes.md](./Phase-0-Project-Foundation/03-shared-traits-base-classes-and-api-envelopes.md)
- [04-shared-infrastructure-tables-and-services.md](./Phase-0-Project-Foundation/04-shared-infrastructure-tables-and-services.md)
- [05-jwt-stateless-auth-architecture-and-scaffolding.md](./Phase-0-Project-Foundation/05-jwt-stateless-auth-architecture-and-scaffolding.md)
- [06-testing-ci-and-quality-assurance-setup.md](./Phase-0-Project-Foundation/06-testing-ci-and-quality-assurance-setup.md)
- [07-files-media-and-search-endpoints.md](./Phase-0-Project-Foundation/07-files-media-and-search-endpoints.md)
- [PROGRESS.md](./Phase-0-Project-Foundation/PROGRESS.md)

### Phase 1 — Identity & Access
- [README.md](./Phase-1-Identity-Access/README.md)
- [01-institutions-and-campuses.md](./Phase-1-Identity-Access/01-institutions-and-campuses.md)
- [02-users-profiles-and-personas.md](./Phase-1-Identity-Access/02-users-profiles-and-personas.md)
- [03-jwt-authentication-and-sessions.md](./Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md)
- [04-rbac-and-organizational-scoping.md](./Phase-1-Identity-Access/04-rbac-and-organizational-scoping.md)
- [05-devices-and-login-audits.md](./Phase-1-Identity-Access/05-devices-and-login-audits.md)
- [06-testing-and-verification.md](./Phase-1-Identity-Access/06-testing-and-verification.md)
- [PROGRESS.md](./Phase-1-Identity-Access/PROGRESS.md)

### Phase 2 — Organization & Academic Structure
- [README.md](./Phase-2-Organization-Academic-Structure/README.md)
- [01-faculties-and-departments.md](./Phase-2-Organization-Academic-Structure/01-faculties-and-departments.md)
- [02-programs-levels-and-cohorts.md](./Phase-2-Organization-Academic-Structure/02-programs-levels-and-cohorts.md)
- [03-academic-years-and-terms.md](./Phase-2-Organization-Academic-Structure/03-academic-years-and-terms.md)
- [04-rooms-and-facilities.md](./Phase-2-Organization-Academic-Structure/04-rooms-and-facilities.md)
- [05-cross-module-contracts-caching-and-testing.md](./Phase-2-Organization-Academic-Structure/05-cross-module-contracts-caching-and-testing.md)
- [PROGRESS.md](./Phase-2-Organization-Academic-Structure/PROGRESS.md)

### Phase 3 — Academic Core
- [README.md](./Phase-3-Academic-Core/README.md)
- [01-course-catalog-prerequisites-curriculum.md](./Phase-3-Academic-Core/01-course-catalog-prerequisites-curriculum.md)
- [02-offerings-sections-instructors.md](./Phase-3-Academic-Core/02-offerings-sections-instructors.md)
- [03-enrollment-capacity-waitlist-idempotency.md](./Phase-3-Academic-Core/03-enrollment-capacity-waitlist-idempotency.md)
- [04-timetable-class-sessions-conflict-detection.md](./Phase-3-Academic-Core/04-timetable-class-sessions-conflict-detection.md)
- [05-exam-sessions-scheduling.md](./Phase-3-Academic-Core/05-exam-sessions-scheduling.md)
- [06-testing-events-seeders-contracts.md](./Phase-3-Academic-Core/06-testing-events-seeders-contracts.md)
- [PROGRESS.md](./Phase-3-Academic-Core/PROGRESS.md)

### Phase 4 — Academic Operations
- [README.md](./Phase-4-Academic-Operations/README.md)
- [01-grading-schemes-and-components.md](./Phase-4-Academic-Operations/01-grading-schemes-and-components.md)
- [02-gradebook-and-publication-workflow.md](./Phase-4-Academic-Operations/02-gradebook-and-publication-workflow.md)
- [03-grade-amendments-gpa-and-academic-standing.md](./Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md)
- [04-course-materials-and-secure-files.md](./Phase-4-Academic-Operations/04-course-materials-and-secure-files.md)
- [05-assignments-and-submissions.md](./Phase-4-Academic-Operations/05-assignments-and-submissions.md)
- [06-attendance-and-excuse-requests.md](./Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md)
- [PROGRESS.md](./Phase-4-Academic-Operations/PROGRESS.md)

### Phase 5 — Communications
- [README.md](./Phase-5-Communications/README.md)
- [01-announcements-schema-and-models.md](./Phase-5-Communications/01-announcements-schema-and-models.md)
- [02-announcements-workflow-and-targeting.md](./Phase-5-Communications/02-announcements-workflow-and-targeting.md)
- [03-notifications-schema-and-preferences.md](./Phase-5-Communications/03-notifications-schema-and-preferences.md)
- [04-queued-notification-fanout-and-delivery.md](./Phase-5-Communications/04-queued-notification-fanout-and-delivery.md)
- [05-events-schema-capacity-and-checkin.md](./Phase-5-Communications/05-events-schema-capacity-and-checkin.md)
- [PROGRESS.md](./Phase-5-Communications/PROGRESS.md)

### Phase 6 — Services & Support
- [README.md](./Phase-6-Services-Support/README.md)
- [01-service-catalogue-and-workflows.md](./Phase-6-Services-Support/01-service-catalogue-and-workflows.md)
- [02-service-requests-and-lifecycle.md](./Phase-6-Services-Support/02-service-requests-and-lifecycle.md)
- [03-complaints-and-support-tickets.md](./Phase-6-Services-Support/03-complaints-and-support-tickets.md)
- [04-conversations-and-messaging.md](./Phase-6-Services-Support/04-conversations-and-messaging.md)
- [05-safety-blocks-and-moderation.md](./Phase-6-Services-Support/05-safety-blocks-and-moderation.md)
- [PROGRESS.md](./Phase-6-Services-Support/PROGRESS.md)

### Phase 7 — Hardening & Optimization
- [README.md](./Phase-7-Hardening-Optimization/README.md)
- [01-owasp-security-audit-and-jwt-hardening.md](./Phase-7-Hardening-Optimization/01-owasp-security-audit-and-jwt-hardening.md)
- [02-query-optimization-and-index-tuning.md](./Phase-7-Hardening-Optimization/02-query-optimization-and-index-tuning.md)
- [03-caching-strategy-and-offline-sync.md](./Phase-7-Hardening-Optimization/03-caching-strategy-and-offline-sync.md)
- [04-observability-health-and-reliability.md](./Phase-7-Hardening-Optimization/04-observability-health-and-reliability.md)
- [05-load-testing-and-concurrency-verification.md](./Phase-7-Hardening-Optimization/05-load-testing-and-concurrency-verification.md)
- [06-deployment-checklist-and-runbook.md](./Phase-7-Hardening-Optimization/06-deployment-checklist-and-runbook.md)
- [07-master-documentation-suite.md](./Phase-7-Hardening-Optimization/07-master-documentation-suite.md)
- [PROGRESS.md](./Phase-7-Hardening-Optimization/PROGRESS.md)

### Phase 8 — Release 3 Campus Ecosystem & Release 4 Readiness (Post-R1/R2)
- [README.md](./Phase-8-Release3-Campus-Ecosystem/README.md)
- [01-community-feed-groups-and-moderation.md](./Phase-8-Release3-Campus-Ecosystem/01-community-feed-groups-and-moderation.md)
- [02-digital-library-and-borrowing.md](./Phase-8-Release3-Campus-Ecosystem/02-digital-library-and-borrowing.md)
- [03-finance-assessments-payments-and-webhooks.md](./Phase-8-Release3-Campus-Ecosystem/03-finance-assessments-payments-and-webhooks.md)
- [04-release4-expansion-readiness.md](./Phase-8-Release3-Campus-Ecosystem/04-release4-expansion-readiness.md)
- [PROGRESS.md](./Phase-8-Release3-Campus-Ecosystem/PROGRESS.md)
