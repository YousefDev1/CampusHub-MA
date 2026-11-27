# Phase 7: Hardening & Optimization

**Project:** Campus Hub Backend (`campus-hub-backend`)  
**Stack:** Laravel 13 (PHP 8.3+) · Modular Monolith · MySQL 8.x (InnoDB, `utf8mb4`) · RabbitMQ 3.13+ (`AMQP 0-9-1`) · `CACHE_STORE=database` · Stateless JWT · REST API (`/api/v1`)  
**Phase Status:** Specification Ready for Implementation  
**Depends On:** Phases 0–6 (Foundation, Identity & Access, Organization, Academic Core, Academic Operations, Communications, Services & Support)

---

## 1. Phase Objective

Phase 7 transitions the Campus Hub Backend from a functionally complete Modular Monolith (Phases 0–6) into a **production-hardened, observable, load-tested, and fully documented university platform**.

Specifically, Phase 7 accomplishes seven core objectives:
1. **OWASP API Security Top 10 Audit & Auth Hardening:** Verify and enforce stateless JWT access/refresh token rotation with family reuse detection and MySQL-backed `jwt_revoked_tokens` `jti` blacklisting + `users.tokens_invalid_before`, organizational policy scoping (`institution → campus → faculty → department`), IDOR prevention, mass-assignment protection, rate limiting, PII redaction, and private signed media URLs.
2. **Database Query Optimization & N+1 Elimination:** Audit all 74+ tables for missing composite/covering indexes, enforce `Model::preventLazyLoading()` in non-production, eliminate N+1 queries across all 19 modules, verify `SELECT ... FOR UPDATE` row-locking and cursor pagination, and validate `ON DELETE RESTRICT` / `CASCADE` integrity and `DECIMAL` precision.
3. **Multi-Tier Shared Caching & Mobile Offline Sync:** Implement institution-scoped versioned MySQL caching (`CACHE_STORE=database`, `cache` & `cache_locks`) with stampede protection and event-driven invalidation, aggregated dashboard endpoints, `ETag` / `If-None-Match` conditional responses, delta sync cursors, and tuned RabbitMQ (`campus_hub.events` topic exchange + DLQ) queued+chunked notification/outbox workers.
4. **Observability, Health & Disaster Recovery:** Expose liveness/readiness probes (MySQL, RabbitMQ AMQP, S3, WebSocket, Queue), structured JSON logging with `X-Request-Id` correlation, Prometheus/OpenTelemetry metrics (including `rabbitmq_prometheus`), transactional `outbox_events` relay reliability, append-only `audit_logs` querying, and tested MySQL/RabbitMQ backup & PITR restore procedures.
5. **Load Testing & Concurrency Verification:** Execute reproducible k6/Locust load, spike, soak, and concurrency tests verifying `SELECT FOR UPDATE` enrollment capacity safety, idempotency key deduplication, waitlist promotion, and cursor-paginated chat under peak university registration load.
6. **Production Deployment & Runbook:** Finalize zero-downtime CI/CD deployment, Nginx/PHP-FPM/MySQL/RabbitMQ/Supervisor production configurations, secrets management, smoke testing, and rollback playbooks.
7. **Complete 18-Document Engineering Suite:** Produce and validate all 18 required repository documentation deliverables (OpenAPI 3.1, ERD, Data Dictionary, Authorization Matrix, Frontend API Mapping, Error Codes, etc.).

---

## 2. Prerequisites

Before starting Phase 7, the following deliverables from Phases 0–6 must be implemented and passing:

| Phase | Required Baseline |
|---|---|
| **Phase 0** | Modular Monolith structure (`app/Modules/*`, `app/Shared/*`), `HasPublicId` (ULID) trait, `ScopedToInstitution` trait, standard JSON success/error envelopes, `RequestIdMiddleware`, `IdempotencyMiddleware`, exception handler. |
| **Phase 1** | 13 Identity & Access tables, stateless JWT auth + refresh tokens, RBAC (`roles`, `permissions`, `role_permissions`, `user_role_assignments`) with org scope, `user_devices`, `login_audits`, 33 endpoints. |
| **Phase 2** | 8 Organization & Academic Structure tables (`faculties`, `departments`, `programs`, `academic_levels`, `academic_cohorts`, `academic_years`, `terms`, `rooms`), 12 endpoints. |
| **Phase 3** | 11 Academic Core tables (`courses`, `course_prerequisites`, `program_curriculum_courses`, `course_offerings`, `course_sections`, `course_instructors`, `enrollments`, `enrollment_status_history`, `class_sessions`, `schedule_change_history`, `exam_sessions`), `SELECT FOR UPDATE` enrollment locking, waitlist, conflict detection, 25 endpoints. |
| **Phase 4** | 15 Academic Operations tables (`grading_schemes`, `grading_components`, `student_course_grades`, `student_component_grades`, `grade_status_history`, `grade_amendments`, `gpa_policy_versions`, `academic_standing`, `course_materials`, `assignments`, `assignment_attachments`, `submissions`, `submission_attachments`, `attendance_records`, `attendance_excuse_requests`), immutable published grades + amendment workflow, 20+ endpoints. |
| **Phase 5** | 12 Communications tables (`announcements`, `announcement_audiences`, `announcement_attachments`, `announcement_revisions`, `announcement_reads`, `announcement_delivery_batches`, `notifications`, `notification_preferences`, `notification_deliveries`, `events`, `event_registrations`, `event_waitlist`), queued+chunked fan-out, 25 endpoints. |
| **Phase 6** | 17 Services & Support tables (`service_catalogue`, `service_workflows`, `service_requests`, `service_request_documents`, `request_status_history`, `request_comments`, `complaints`, `support_tickets`, `support_ticket_messages`, `conversations`, `conversation_members`, `messages`, `message_attachments`, `message_receipts`, `message_reactions`, `content_reports`, `user_blocks`), cursor-paginated chat, 30+ endpoints. |

---

## 3. Phase 7 Scope

### 3.1 Infrastructure, Cross-Cutting Tables & Index Hardening

Phase 7 owns the hardening, indexing, retention, and operational verification of the cross-cutting infrastructure tables and adds performance/security tables and index migrations across existing modules:

| Table | Module / Scope | Phase 7 Role |
|---|---|---|
| `refresh_tokens` | Identity & Access | Audit & harden existing Phase 1 token family tracking (`family_id`, rotation `parent_id`/`replaced_by_id`, reuse detection `last_used_at`/`revoked_at`, `revoked_reason`, device binding). |
| `audit_logs` | Reporting & Audit | Append-only audit stream verification, partitioning/retention index tuning, admin query endpoints, PII redaction audit. |
| `outbox_events` | Shared / Platform | Composite polling index `(published_at, failed_at, available_at, id)`, dead-letter threshold, idempotent relay worker. |
| `idempotency_keys` | Shared / Platform | Fingerprint hash enforcement, TTL cleanup scheduler (`expires_at`), concurrent lock handling (`409 REQUEST_IN_PROGRESS`). |
| `platform_settings` | Platform Configuration | Allowlisted key/schema validation, shared database cache-aside (`CACHE_STORE=database`) with instant invalidation, institution scoping. |
| `media_files` | Files & Media | Malware scan status gate (`clean` before download), signed URL TTL enforcement, private disk isolation. |
| `login_audits` | Identity & Access | Brute-force & anomaly query indexes `(institution_id, event_type, occurred_at)`, retention pruning. |
| `security_incidents` *(new audit table)* | Reporting & Audit | Records JWT refresh reuse detections, privilege escalation attempts, and rate-limit lockouts for SOC alerting. |
| **Phase 1–6 Tables (Index Migration)** | All Modules | `2026_07_01_000004_phase7_performance_indexes.php` adding missing composite/covering indexes identified by `EXPLAIN ANALYZE` without duplicating Phase 1–6 indexes. |

### 3.2 Phase 7 API Endpoints (Hardening, Platform Operations, Health, Dashboards & Audit)

All endpoints live under `/api/v1` and return standard JSON envelopes with `X-Request-Id`.

| Method | Endpoint | Purpose | Auth / Role |
|---|---|---|---|
| `GET` | `/api/v1/health` | Shallow liveness probe for load balancer (`200 OK`). | Public (IP/internal rate-limited) |
| `GET` | `/api/v1/health/ready` | Deep readiness probe (MySQL, RabbitMQ AMQP, S3, Broadcasting, Queue lag). | Internal / Ops token or `super_admin` |
| `GET` | `/api/v1/metrics` | Prometheus text exposition (guarded by internal CIDR / bearer token). | Ops / Prometheus scraper |
| `GET` | `/api/v1/audit-logs` | Filterable, cursor/page-paginated audit log viewer (institution-scoped). | `university_admin`, `super_admin` |
| `GET` | `/api/v1/audit-logs/{auditLogId}` | Single redacted audit log entry detail. | `university_admin`, `super_admin` |
| `POST` | `/api/v1/audit-logs/exports` | Queue async CSV/JSON audit export (returns `202 Accepted` + job ID). | `university_admin`, `super_admin` |
| `GET` | `/api/v1/platform-settings` | List institution platform settings (cached via `CACHE_STORE=database`). | `university_admin`, `super_admin` |
| `PUT` | `/api/v1/platform-settings/{settingKey}` | Update allowlisted platform setting with schema validation + audit + cache bust. | `university_admin`, `super_admin` |
| `GET` | `/api/v1/outbox-events/dead-letter` | Inspect failed outbox events (`attempts >= max_attempts`). | `super_admin` |
| `POST` | `/api/v1/outbox-events/{eventId}/replay` | Safely replay a dead-lettered outbox event. | `super_admin` |
| `GET` | `/api/v1/security/incidents` | List JWT reuse / brute-force / policy violation incidents. | `university_admin`, `super_admin` |
| `POST` | `/api/v1/security/tokens/revoke-user/{userId}` | Emergency revocation of all JWT access & refresh families for a user. | `university_admin`, `super_admin` |
| `GET` | `/api/v1/me/dashboard` | Role-aware cached student/user dashboard aggregate (`ETag` supported). | Authenticated (`student` etc.) |
| `GET` | `/api/v1/instructor/dashboard` | Cached instructor dashboard aggregate (sections, pending grading, sessions). | `instructor`, `teaching_assistant` |
| `GET` | `/api/v1/staff/dashboard` | Cached staff dashboard aggregate (assigned requests, tickets, SLA alerts). | Staff roles |
| `GET` | `/api/v1/admin/dashboard` | Cached institution/faculty admin aggregate (enrollment, capacity, health). | `university_admin`, `faculty_admin`, `department_head` |
| `GET` | `/api/v1/sync/delta` | Mobile offline delta sync endpoint (`?since=...&types=...`) with ETag. | Authenticated |

### 3.3 Task Breakdown

| Task File | Focus Area |
|---|---|
| [01-owasp-security-audit-and-jwt-hardening.md](./01-owasp-security-audit-and-jwt-hardening.md) | OWASP API Top 10 audit, JWT access/refresh rotation & reuse detection, MySQL `jwt_revoked_tokens` blacklist, RBAC/org-scope verification, IDOR/mass-assignment, security headers, private file & webhook security. |
| [02-query-optimization-and-index-tuning.md](./02-query-optimization-and-index-tuning.md) | Composite index migration across 74+ tables, N+1 elimination (`preventLazyLoading`), cursor pagination, `SELECT FOR UPDATE` lock tuning, `DECIMAL` & FK `RESTRICT`/`CASCADE` audit. |
| [03-caching-strategy-and-offline-sync.md](./03-caching-strategy-and-offline-sync.md) | Shared versioned database caching (`CACHE_STORE=database`), `cache_locks` stampede locks, event-driven invalidation, role-aware dashboard aggregates, `ETag` / `If-None-Match`, mobile delta sync, RabbitMQ/Supervisor fan-out tuning. |
| [04-observability-health-and-reliability.md](./04-observability-health-and-reliability.md) | Health/readiness probes, structured JSON logging + PII redaction, Prometheus metrics, `outbox_events` relay & replay, `audit_logs` API, backup & PITR restore runbook. |
| [05-load-testing-and-concurrency-verification.md](./05-load-testing-and-concurrency-verification.md) | k6/Locust load test suite (normal, registration peak, notification burst, failure injection), concurrency proof tests (seat locking, idempotency, waitlist), SLO verification. |
| [06-deployment-checklist-and-runbook.md](./06-deployment-checklist-and-runbook.md) | Production deployment pipeline, Nginx/PHP-FPM/MySQL/RabbitMQ/Supervisor hardening, secrets & key rotation, zero-downtime release checklist, smoke tests, rollback & incident runbooks. |
| [07-master-documentation-suite.md](./07-master-documentation-suite.md) | Complete specification and deliverable blueprint for all 18 required documentation files (`README.md` + 17 `docs/*.md`/`OPENAPI.yaml`), OpenAPI contract testing, and Android DTO parity sign-off. |

---

## 4. Phase 7 Business & Engineering Rules

1. **Zero-Trust Authorization:** Every endpoint must enforce authentication (except `/health` and explicit public auth routes), a Laravel Policy, and organizational scoping (`institution → campus → faculty → department`). Client-supplied `institution_id`, `role`, `student_id`, or `status` values are never trusted.
2. **Stateless JWT & Reuse Detection:** Access tokens live 15 minutes (`typ: access`, `jti`, `sub`, `inst`, `roles`, `kid`). Refresh tokens live 14 days, are single-use rotated, and belong to a `family_id`. Presenting a previously rotated refresh token immediately revokes the entire `family_id`, inserts active `jti`s into MySQL `jwt_revoked_tokens`, and logs a `CRITICAL` `security_incidents` record.
3. **Immutable Academic & Audit History:** `audit_logs`, `enrollment_status_history`, `schedule_change_history`, `request_status_history`, and published `student_course_grades` are strictly append-only / immutable. Corrections occur only via `grade_amendments`. Soft deletes (`deleted_at`) are prohibited on audit, grade, and financial tables.
4. **No Raw Eloquent & No Controller Validation:** Every HTTP controller delegates input validation to a `FormRequest`, business logic to an Application `Service`, authorization to a `Policy`, and output formatting to an `ApiResource` wrapped in the standard envelope.
5. **Safe Multi-Tenant Caching:** Every shared cache key (`CACHE_STORE=database`) holding domain data MUST include `institution_id` (and `user_id` or `scope_key` where user-specific), using versioned keys (`Cache::increment(...)`) instead of tags. Unpublished grades, private chat messages, and private media URLs are **never** cached in shared keys.
6. **Measured Performance Claims:** No throughput or latency number may be documented as achieved unless backed by an executed k6/Locust benchmark report recorded under `storage/benchmarks/` or CI artifacts.
7. **State Machine Integrity:** All lifecycle entities (`enrollments`, `student_course_grades`, `grade_amendments`, `announcements`, `events`, `service_requests`, `support_tickets`, `attendance_excuse_requests`) only transition via dedicated Transition Services; generic `PATCH status` endpoints are forbidden.
8. **Precision & Identifiers:** Monetary amounts and grade scores/GPAs use `DECIMAL` (never `FLOAT`/`DOUBLE`). All external route IDs use ULID `public_id` via `HasPublicId`; all timestamps are UTC ISO 8601 (`2026-11-27T03:45:00Z`).

---

## 5. Critical Technical Requirements Matrix

| Requirement | Phase 7 Verification Mechanism |
|---|---|
| Stateless JWT (access + refresh rotation, reuse detection, JTI blacklist) | Verified in Task 01 (`JwtTokenService`, `refresh_tokens`, `DatabaseTokenBlacklist` / `jwt_revoked_tokens`, feature tests for reuse revocation). |
| Form Request validation (NEVER in controllers) | Enforced via Architecture Test (`tests/Architecture/ControllerRulesTest.php`) & Task 01 audit. |
| API Resources (NEVER expose raw Eloquent) | Enforced via Architecture Test & OpenAPI 3.1 contract tests (Task 07). |
| Policies with org scoping (`institution → campus → faculty → department`) | Cross-tenant, cross-faculty, cross-department feature test matrix (Task 01). |
| `HasPublicId` (ULID) & `ScopedToInstitution` traits | Audited across all tenant-owned models; bypasses allowed only via explicit `withoutGlobalScope` in system jobs (Task 01 & 02). |
| Model scopes: `scopeActive()`, `scopeWithRole()`, `scopeForInstitution()` | Verified across domain models and policy/query services (Task 02). |
| Enrollment: `SELECT FOR UPDATE`, idempotency keys, prereqs, conflict detection | Concurrency & k6 spike tests proving zero over-enrollment (Task 02 & 05). |
| Grades: `draft → submitted → approved → published`, immutable, amendments | Immutability tests + unpublished-grade leakage tests (Task 01 & 02). |
| Proper indexes for all query patterns | `EXPLAIN ANALYZE` audit + Phase 7 composite index migration (Task 02). |
| FK `ON DELETE`: `RESTRICT` for important data, `CASCADE` for dependent | Schema audit script verifying every foreign key constraint (Task 02). |
| Cursor pagination for chat messages | Verified on `GET /conversations/{id}/messages` & feed endpoints (Task 02 & 05). |
| Queued+chunked notification fan-out | Chunked batch jobs (`chunkById(500)`) routed through RabbitMQ + Supervisor throughput/lag test (Task 03 & 05). |
| State machines for all lifecycle entities | Transition table + invalid-transition `409`/`422` tests (Task 01 & 07). |
| `Grade amendments` & `Standing` immutability | Verified on `grade_amendments` + `academic_standing` + `student_course_grades` (Task 01 & 02). |
| `DECIMAL` for money/grades (never float) | Automated MySQL `INFORMATION_SCHEMA.COLUMNS` assertion test (Task 02). |
| ISO 8601 dates, ULID public IDs, standard JSON envelopes | OpenAPI 3.1 schema validator in CI (Task 07). |

---

## 6. Definition of Done (Phase 7 Exit Criteria)

Phase 7 is complete **only** when all items below are checked off and evidenced:

- [ ] OWASP API Security Top 10 audit completed with zero Critical/High open findings.
- [ ] JWT access/refresh rotation, reuse detection, MySQL `jwt_revoked_tokens` blacklist, and key rotation (`kid`) verified by automated tests.
- [ ] Cross-institution, cross-campus, cross-faculty, and cross-department authorization matrix tests pass 100%.
- [ ] Architecture tests confirm 0 controllers validate inline, 0 controllers return raw Eloquent models, and 0 `FLOAT`/`DOUBLE` columns exist for grades/money.
- [ ] `Model::preventLazyLoading()` enabled in local/testing environments with 0 N+1 violations across the full test suite.
- [ ] Phase 7 composite index migration applied; `EXPLAIN ANALYZE` shows index usage (no full table scans) on all top-20 high-traffic queries.
- [ ] Shared database caching (`CACHE_STORE=database`) active for RBAC permissions, institution settings, academic catalog, and role dashboards with verified event-driven invalidation and `ETag` support.
- [ ] `/api/v1/health` and `/api/v1/health/ready` probes, structured JSON logs with secret redaction, Prometheus metrics, and `outbox_events` relay verified.
- [ ] Backup and Point-in-Time Recovery (PITR) restore drill executed in staging with measured RTO/RPO recorded.
- [ ] k6/Locust load tests executed for normal, peak registration, notification burst, and dependency failure scenarios; Read p95 < 300 ms, Write p95 < 500 ms, 0 over-enrollments, 0 duplicate idempotent writes.
- [ ] Production deployment checklist, Nginx/PHP-FPM/MySQL/RabbitMQ/Supervisor configs, and rollback runbook signed off.
- [ ] All 18 required documentation files (`README.md` + 17 `docs/*`) generated, accurate against implemented code, and OpenAPI 3.1 validated against Android DTOs.
