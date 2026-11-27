# Phase 0 — Project Foundation & Scaffolding

> **Project:** Campus Hub Backend (`campus-hub-backend`)  
> **Architecture:** Laravel 13 Modular Monolith · MySQL 8.x (InnoDB, `utf8mb4`) · RabbitMQ 3.13+ (AMQP Broker) · Stateless JWT · REST `/api/v1`  
> **Phase Status:** Ready for Implementation  
> **Target Audience:** Backend Engineers, AI Coding Agents, QA & DevOps Engineers

---

## 1. Phase Objective

Phase 0 establishes the non-negotiable engineering, architectural, security, and testing foundation for the Campus Hub Backend before any domain module (Phases 1–8) is implemented.

By the end of Phase 0, the repository has:
1. A clean **19-module Modular Monolith** directory layout (`app/Modules/*`) and shared kernel (`app/Shared/*`) with enforced dependency boundaries.
2. Standardized **REST `/api/v1` contracts**: JSON success/error envelopes, ULID `public_id` route keys, ISO 8601 UTC timestamps, `X-Request-Id` correlation propagation, and centralized exception-to-error-code mapping.
3. Core **shared traits and base classes**: `HasPublicId`, `ScopedToInstitution`, `HasActiveScope`, `HasRoleScope`, `BaseApiController`, `BaseFormRequest`, `BaseResource`, `BasePolicy`, and `StateMachine`.
4. **Foundational infrastructure tables and services**: `idempotency_keys`, `outbox_events`, `audit_logs`, `platform_settings`, and `media_files`.
5. **Stateless JWT infrastructure**: access/refresh token contracts, token family reuse detection, MySQL-backed JTI blacklist (`jwt_revoked_tokens`), user-level revocation watermark, and key-rotation configuration ready for Phase 1 Identity & Access.
6. **Operational & QA tooling**: health/readiness endpoints (MySQL + RabbitMQ + Storage), structured JSON logging with PII redaction, PHPUnit 12 test harnesses (including real MySQL 8 concurrency test support), Laravel Pint, PHPStan/Larastan, and CI workflow.

---

## 2. Prerequisites

### 2.1 Runtime & Infrastructure Requirements
| Component | Required Version | Purpose |
| :--- | :--- | :--- |
| PHP | `^8.3` (with `bcmath`, `ctype`, `fileinfo`, `json`, `mbstring`, `openssl`, `pdo_mysql`, `sockets`) | Runtime, AMQP sockets, & exact `DECIMAL` math via `bcmath` |
| Laravel Framework | `^13.17` (already installed in `composer.json`) | Application core |
| MySQL | `8.0+` / `8.4 LTS` (InnoDB, `utf8mb4_unicode_ci`) | Authoritative transactional DB, shared cache (`cache`/`cache_locks`), JWT revocation ledger, rate limits |
| RabbitMQ | `3.13+` / `4.x` (AMQP 0-9-1 + Management + Prometheus plugins) | Durable asynchronous queue & message broker (`campus_hub.events` exchange, `DLX`/`DLQ`) |
| Composer | `2.7+` | Dependency & PSR-4 autoload management |
| Object Storage | Local private disk (dev) / S3-compatible (MinIO / AWS S3 in staging/prod) | Private media & signed temporary URLs |

### 2.2 Composer Packages to Install in Phase 0
- **JWT:** `lcobucci/jwt` (`^5.3`) — strongly typed RS256/HS256 JWT parsing, signing, and strict claim validation (wrapped by our `JwtTokenService` so refresh rotation & `DatabaseTokenBlacklist` are first-class).
- **RabbitMQ Queue Driver:** `vladimir-yuldashev/laravel-queue-rabbitmq` (`^14.0`) — connects Laravel's queue system directly to RabbitMQ exchanges, durable queues, and dead-letter exchanges.
- **OpenAPI 3.1 Generation:** `dedoc/scramble` (or `zircote/swagger-php` for contract generation/validation).
- **Static Analysis & Code Style:** `larastan/larastan` (`^3.0`, PHPStan level 8) and `laravel/pint` (already installed).
- **ULID Support:** `symfony/uid` (already present via Laravel `Illuminate\Support\Str::ulid()`).

---

## 3. Scope

### 3.1 Phase 0 Foundation Tables (5 Infrastructure Tables + Laravel System Tables)
Phase 0 creates the shared cross-cutting database tables used by all 19 domain modules:

| Table | Purpose | Migration Owner |
| :--- | :--- | :--- |
| `idempotency_keys` | Atomic deduplication for retryable writes (`POST /enrollments`, `POST /messages`, payments) | Task `04` |
| `outbox_events` | Transactional outbox for guaranteed post-commit domain event dispatch | Task `04` |
| `audit_logs` | Immutable, append-only security & compliance audit trail with PII redaction | Task `04` |
| `platform_settings` | Institution-scoped allowlisted configuration registry (`timezone`, `gpa_scale`, etc.) | Task `04` |
| `media_files` | Private object storage metadata, SHA-256 checksum, scan status, visibility | Task `04` |
| `jobs`, `job_batches`, `failed_jobs` | Laravel queue and dead-letter infrastructure (existing `0001_01_01_000002_create_jobs_table.php`) | Task `01` |
| `cache`, `cache_locks` | Shared multi-node database cache, stampede locks, and rate-limiter storage (existing `0001_01_01_000001_create_cache_table.php`) | Task `01` |

> **Note on `users` default migration:** Laravel's default `0001_01_01_000000_create_users_table.php` will be replaced/upgraded in **Phase 1** to add `public_id` (ULID), `institution_id`, `normalized_email`, `status`, and remove unused session-centric assumptions where appropriate.

### 3.2 Phase 0 Endpoints (3 Endpoints)
| Method | Path | Auth | Purpose |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/health` | Public | Liveness probe (process up, app version, request ID) |
| `GET` | `/api/v1/health/ready` | Public (IP/internal rate-limited) | Readiness probe (MySQL `SELECT 1`, RabbitMQ AMQP heartbeat, storage disk check) |
| `GET` | `/api/v1/platform/settings` | JWT + `platform.settings.view` | Read institution-scoped public/admin platform settings (foundation for `PATCH` in Phase 1/Admin) |

### 3.3 Full Platform Roadmap Reference (Phases 0–7)
| Phase | Domain Scope | Tables | Endpoints |
| :--- | :--- | :--- | :--- |
| **Phase 0 (This Phase)** | Project Foundation, Modular Structure, Shared Infrastructure, JWT Core, CI/Testing | 5 shared + system | 3 |
| **Phase 1** | Identity & Access (`institutions`, `campuses`, `users`, `profiles`, `students`, `employees`, `roles`, `permissions`, `role_permissions`, `user_role_assignments`, `refresh_tokens`, `jwt_revoked_tokens`, `user_devices`, `login_audits`) | 14 | 33 |
| **Phase 2** | Organization & Academic Structure (`faculties`, `departments`, `programs`, `academic_levels`, `academic_cohorts`, `academic_years`, `terms`, `rooms`) | 8 | 12 |
| **Phase 3** | Academic Core (`courses`, `course_prerequisites`, `program_curriculum_courses`, `course_offerings`, `course_sections`, `course_instructors`, `enrollments`, `enrollment_status_history`, `class_sessions`, `schedule_change_history`, `exam_sessions` + `exam_student_assignments`) | 11+ | 25 |
| **Phase 4** | Academic Operations (`grading_schemes`, `grading_components`, `student_course_grades`, `student_component_grades`, `grade_status_history`, `grade_amendments`, `gpa_policy_versions`, `academic_standing`, `course_materials`, `assignments`, `assignment_attachments`, `submissions`, `submission_attachments`, `attendance_records`, `attendance_excuse_requests`) | 15 | 20 |
| **Phase 5** | Communications (`announcements`, `announcement_audiences`, `announcement_attachments`, `announcement_revisions`, `announcement_reads`, `notifications`, `notification_preferences`, `notification_deliveries`, `events`, `event_registrations`, `event_waitlist`) | 12 | 25 |
| **Phase 6** | Services & Support (`service_catalogue_items`, `service_workflows`, `service_requests`, `service_request_documents`, `request_status_history`, `request_comments`, `complaints`, `support_tickets`, `support_ticket_messages`, `conversations`, `conversation_members`, `messages`, `message_attachments`, `message_receipts`, `message_reactions`, `content_reports`, `user_blocks`) | 15+ | 30 |
| **Phase 7** | Hardening & Optimization (OWASP audit, N+1 elimination, caching, load test plan, deployment checklist, all 18 required docs) | — | — |

### 3.4 19 Domain Modules Mapped to `app/Modules/`
1. `Identity` (Auth, Users, Profiles, Roles, Permissions, Devices)
2. `Organization` (Institutions, Campuses, Faculties, Departments, Programs, Academic Levels, Cohorts, Years, Terms)
3. `Academic` (Courses, Prerequisites, Curriculum, Offerings, Sections, Instructors)
4. `Enrollment` (Registration, Waitlist, Overrides, History)
5. `Scheduling` (Rooms, Class Sessions, Schedule History, Exam Sessions)
6. `Learning` (Course Materials, Assignments, Submissions)
7. `Attendance` (Attendance Records, Excuse Requests)
8. `Grades` (Grading Schemes, Component/Course Grades, Publication, Amendments, GPA Policies, Academic Standing)
9. `Announcements` (Announcements, Audiences, Revisions, Reads)
10. `Notifications` (Notifications, Preferences, Deliveries, Queued Fan-out)
11. `Events` (Events, Registrations, Waitlist, Check-in)
12. `StudentAffairs` (Service Catalogue, Workflows, Service Requests, Complaints)
13. `Support` (Support Tickets, Ticket Messages)
14. `Messaging` (Conversations, Members, Cursor-Paginated Messages, Receipts, Reactions, Blocks)
15. `Community` (Social Feed, Comments, Reactions, Groups, Content Reports)
16. `Library` (Books, Authors, Copies, Loans, Reservations)
17. `Finance` (Fee Types, Assessments, Payment Intents, Transactions, Webhooks, Refunds)
18. `Files` (Private Media Upload, Checksum, Malware Scan, Signed URLs)
19. `Reporting` (Audit Logs, Outbox, Dashboards, Search, Platform Configuration)

---

## 4. Non-Negotiable Architectural & Business Rules

1. **Modular Monolith Boundaries:** Modules communicate ONLY through `app/Shared/Contracts/*` service interfaces or domain events (`outbox_events`). Direct cross-module Eloquent writes or model imports are forbidden and enforced by Architecture Tests.
2. **Thin Controllers:** Controllers accept a typed `FormRequest`, call a Policy via `$this->authorize(...)`, delegate to a single Application Service method, and return an `ApiResource` wrapped by `ApiResponse`. Zero validation or business logic in controllers.
3. **Form Request Validation:** Every endpoint with input MUST use a dedicated `FormRequest` subclass extending `BaseFormRequest`.
4. **API Resources Only:** Raw Eloquent models MUST NEVER be returned directly from any route or controller. Sensitive/internal fields (`id` auto-increment PK unless internal admin debug, `password`, raw `object_key`, tokens) are excluded.
5. **ULID Public IDs:** Every externally addressable entity uses `HasPublicId` (`public_id CHAR(26)` ULID) as its route key and JSON `id` field.
6. **Multi-Tenant Institution Scoping:** Every domain entity scoped to an institution uses `ScopedToInstitution` (global scope + `scopeForInstitution()`) which **fails closed** (returns zero rows or throws `TenantContextMissingException`) when an authenticated request lacks institution context, unless explicitly bypassed via `withoutInstitutionScope()` in CLI/system jobs.
7. **Organizational Scoped Policies:** Every `BasePolicy` evaluates `institution -> campus -> faculty -> department` hierarchy alongside active RBAC permissions.
8. **Stateless JWT Authentication:** Access tokens (15-min TTL) are verified statelessly via signature + MySQL-backed JTI blacklist (`jwt_revoked_tokens`) + user revocation watermark; Refresh tokens (14-day TTL) use one-time rotation with reuse detection that revokes the entire token family.
9. **Database Integrity:**
   - MySQL 8 InnoDB, `utf8mb4_unicode_ci`.
   - `DECIMAL(p, s)` for money and grades (never `FLOAT`/`DOUBLE`).
   - `ON DELETE RESTRICT` for important historical/financial/academic data; `ON DELETE CASCADE` only for strictly owned dependent child rows (e.g., `role_permissions`, `assignment_attachments`).
   - Explicit composite indexes matching every filter/sort/FK query pattern.
10. **Standard JSON Envelopes & ISO 8601 Dates:** Every API timestamp is formatted in UTC ISO 8601 (`Y-m-d\TH:i:s\Z`). Every response includes `meta.request_id` (`X-Request-Id`).
11. **State Machines & Transactional Safety:** All lifecycle entities validate transitions through a dedicated `StateMachine` inside `DB::transaction()`, writing history + `outbox_events` atomically.
12. **Idempotency & Concurrency:** Critical mutations accept `Idempotency-Key` header (backed by `idempotency_keys`), and capacity-sensitive writes use `SELECT ... FOR UPDATE` inside transactions.

---

## 5. Task Index

| File | Sub-Task | Key Deliverables |
| :--- | :--- | :--- |
| [00-stage0-repository-and-frontend-discovery.md](./00-stage0-repository-and-frontend-discovery.md) | Stage 0 Discovery & ADRs | Android Kotlin/Retrofit/DTO inspection, Gap Analysis, `IMPLEMENTATION_PLAN.md`, `ARCHITECTURE_DECISIONS.md`, `ASSUMPTIONS.md` |
| [01-laravel-environment-and-packages.md](./01-laravel-environment-and-packages.md) | Environment, Config & Packages | Laravel 13 config, MySQL/RabbitMQ/Queue/Logging configs, JWT/AMQP & OpenAPI packages, `/health` & `/health/ready` endpoints |
| [02-modular-monolith-structure-and-boundaries.md](./02-modular-monolith-structure-and-boundaries.md) | Modular Structure & Contracts | 19 `app/Modules/*` trees, `ModuleServiceProvider`, `app/Shared/Contracts/*`, dependency rules, Architecture Tests |
| [03-shared-traits-base-classes-and-api-envelopes.md](./03-shared-traits-base-classes-and-api-envelopes.md) | Traits, Base Classes & Envelopes | `HasPublicId`, `ScopedToInstitution`, `HasActiveScope`, `HasRoleScope`, `BaseApiController`, `ApiResponse`, `BaseFormRequest`, `BaseResource`, `BasePolicy`, `StateMachine`, Middleware, Exception Handler |
| [04-shared-infrastructure-tables-and-services.md](./04-shared-infrastructure-tables-and-services.md) | Shared Tables & Core Services | Migrations, Models, Services, Requests, Resources, Policies & Error Codes for `idempotency_keys`, `outbox_events`, `audit_logs`, `platform_settings`, `media_files` |
| [05-jwt-stateless-auth-architecture-and-scaffolding.md](./05-jwt-stateless-auth-architecture-and-scaffolding.md) | Stateless JWT Architecture | Access/Refresh JWT spec, rotation & reuse detection, `DatabaseTokenBlacklist` (`jwt_revoked_tokens`), key rotation, `JwtAuthenticate` middleware, Rate limiters |
| [06-testing-ci-and-quality-assurance-setup.md](./06-testing-ci-and-quality-assurance-setup.md) | Testing, Static Analysis & CI | PHPUnit 12 MySQL/RabbitMQ test config, `ApiTestCase`, concurrency test helpers, Pint, PHPStan level 8, GitHub Actions CI |
| [07-files-media-and-search-endpoints.md](./07-files-media-and-search-endpoints.md) | Files, Media & Search API | `POST/GET/DELETE /media`, `POST /media/{id}/download-url`, MIME sniffing, malware scan hook, `GET /search?q=...&types=...` |
| [PROGRESS.md](./PROGRESS.md) | Phase 0 Progress Tracker | Granular checklist across all tasks, notes, and blockers |

---

## 6. Phase 0 Definition of Done Checklist

Phase 0 is complete **only** when every item below is verified:

- [ ] All 19 module directories and `app/Shared` structure created and PSR-4 autoloaded.
- [ ] `composer.json` includes `lcobucci/jwt`, `dedoc/scramble` (or OpenAPI generator), and `larastan/larastan`; `composer validate` passes.
- [ ] `bootstrap/app.php` registers `/api/v1` modular routing, `AssignRequestId`, `ForceJsonResponse`, `SecurityHeaders`, and global JSON `DomainException` / framework exception handler.
- [ ] All 5 Phase 0 migrations (`idempotency_keys`, `outbox_events`, `audit_logs`, `platform_settings`, `media_files`) run cleanly forward (`php artisan migrate`) and backward (`php artisan migrate:rollback`) on MySQL 8.
- [ ] `HasPublicId`, `ScopedToInstitution`, `HasActiveScope`, and `HasRoleScope` traits are implemented and unit-tested (including fail-closed tenant isolation tests).
- [ ] `BaseApiController`, `BaseFormRequest`, `BaseResource`, `BasePolicy`, `ApiResponse`, and `StateMachine` are implemented and verified.
- [ ] `IdempotencyService`, `OutboxService` (+ `PublishOutboxEventsJob`), `AuditLogService` (with PII redaction), and `PlatformSettingService` are implemented with unit and feature tests.
- [ ] Stateless JWT signing/verification, `DatabaseTokenBlacklist` (`jwt_revoked_tokens`), user revocation watermark, and refresh-token rotation contract are implemented and unit-tested.
- [ ] `GET /api/v1/health`, `GET /api/v1/health/ready`, and `GET /api/v1/platform/settings` pass feature tests.
- [ ] `php artisan test` (Unit, Feature, Architecture), `./vendor/bin/pint --test`, and `./vendor/bin/phpstan analyse` all exit with code `0` in CI.
