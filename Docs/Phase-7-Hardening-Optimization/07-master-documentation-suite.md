# Task 07: Master 18-Document Suite, OpenAPI 3.1 Contract & Android DTO Parity

**Module(s):** Cross-Project Documentation & API Contract Verification  
**Dependencies:** Phases 0–6 & Tasks 01–06  
**Goal:** Produce, validate, and verify all **18 required repository documents** from Master Specification §30, validate OpenAPI 3.1 contracts, verify Android Retrofit/DTO compatibility, and document clean Release 3/4 expansion seams.

---

## 1. Objective

Ensure documentation is a verified, machine-checkable artifact of the implemented codebase — not stale boilerplate — covering product scope, architecture decisions, full ERD & Data Dictionary across all 74+ tables, OpenAPI 3.1 specification, Android screen-to-endpoint mapping, authorization matrix, error catalog, security/operations guides, and testing/benchmark reports.

---

## 2. The Required 18-Document Repository Checklist (Master Spec §30)

*(Plus `docs/FRONTEND_BACKEND_GAP_ANALYSIS.md` and `docs/IMPLEMENTATION_PLAN.md` produced during Stage 0 discovery if an Android repo is present.)*

| # | File Path | Required Contents & Verification Gate |
|---|---|---|
| 1 | `README.md` | Project overview, Modular Monolith summary, local Docker/MySQL/RabbitMQ setup, env setup, running migrations/seeders/tests, JWT key generation |
| 2 | `docs/PRODUCT_SCOPE.md` | Release 1, 2, 3, 4 scope boundaries; confirms active vs deferred Release 3 modules (`Community`, `Library`, `Finance`) |
| 3 | `docs/ASSUMPTIONS.md` | Engineering defaults applied for the 17 open university policy items (§31) + pending stakeholder confirmations |
| 4 | `docs/ARCHITECTURE_DECISIONS.md` | ADRs covering Modular Monolith, Stateless `RS256` JWT + Refresh Rotation vs Sanctum, Transactional Outbox, Row Locking vs Optimistic Locking, Private S3 Signed URLs, Cursor vs Offset Pagination |
| 5 | `docs/MODULE_BOUNDARIES.md` | All 19 modules, ownership tables, allowed acyclic dependency graph, cross-module `Contracts/*` & `Outbox` events |
| 6 | `docs/ERD.md` | Complete Mermaid `erDiagram` covering all tables across Phases 1–6 (plus Release 3 schema placeholders) |
| 7 | `docs/DATA_DICTIONARY.md` | Every table, column, MySQL 8 type, nullability, default, unique/check constraint, FK `ON DELETE` rule, and index rationale |
| 8 | `docs/API_ENDPOINT_MATRIX.md` | Master table of all `/api/v1` endpoints: Method, Path, Auth, Permission, Scope, FormRequest, Resource, Pagination mode, Idempotency, Side effects |
| 9 | `docs/OPENAPI.yaml` | Valid OpenAPI 3.1 YAML specification (`dedoc/scramble` export + manual refinement) including standard success/error envelopes & concrete JSON examples |
| 10 | `docs/FRONTEND_API_MAPPING.md` | Maps every Android Jetpack Compose screen, ViewModel action, Retrofit interface, and Room entity to exact `/api/v1` endpoints + DTO field parity + OkHttp refresh-mutex guidance |
| 11 | `docs/BUSINESS_WORKFLOWS.md` | End-to-end state diagrams and invariants for Auth, Enrollment/Waitlist, Gradebook/Amendments, Announcements, Service Requests, Support Tickets, Messaging, Events, and Media Uploads |
| 12 | `docs/AUTHORIZATION_MATRIX.md` | Complete `13 Roles × Permissions × Organizational Scopes` matrix + resource policy rules |
| 13 | `docs/ERROR_CODES.md` | Exhaustive catalog of every HTTP status + machine-readable `error.code` + trigger + client recovery action |
| 14 | `docs/SECURITY.md` | OWASP API Top 10 controls, RS256 JWT rotation/reuse detection, `jwt_revoked_tokens` blacklist, rate limits, private file URLs, PII log redaction |
| 15 | `docs/DEPLOYMENT.md` | Zero-downtime deployment guide, Nginx/PHP-FPM/MySQL/RabbitMQ/Supervisor configs, key rotation & rollback runbook |
| 16 | `docs/BACKUP_AND_RECOVERY.md` | MySQL daily snapshots + binlog PITR restore commands, S3 replication, quarterly drill protocol, RPO/RTO targets |
| 17 | `docs/TESTING.md` | Running Unit, Feature, Concurrency, Policy Matrix, Architecture, Pint, and Larastan suites cleanly |
| 18 | `docs/LOAD_TEST_PLAN.md` | k6/Locust scenarios, seeded data size, SLO targets, and **actual measured benchmark tables** |

---

## 3. OpenAPI 3.1 & Android Client Verification Rules

1. **Automated OpenAPI Contract Testing:**
   - Export/validate `docs/OPENAPI.yaml` using an OpenAPI 3.1 linter (`redocly lint` / `openapi-spec-validator`) with **zero errors**.
   - Run contract tests asserting live Laravel JSON responses (`AuthTokenResource`, `EnrollmentResource`, `StudentGradeResource`, `AnnouncementResource`, `EventResource`, `ServiceRequestResource`, `MessageResource`) match documented OpenAPI 3.1 schemas (ULID `public_id`, ISO 8601 UTC timestamps, decimal string formats, standard `data`/`meta` & `error` envelopes).
2. **Android Compatibility Checklist (§25):**
   - Inspect existing Android Kotlin Retrofit services, DTO `@SerializedName` / `@SerialName` keys, Room offline entities, and Jetpack Compose navigation routes before finalizing DTOs.
   - Document any mismatch found between Android DTOs and Master Spec in `docs/FRONTEND_BACKEND_GAP_ANALYSIS.md` with explicit backward-compatible resolution.
   - Explicitly document Android OkHttp `Authenticator` synchronization (mutex around `POST /auth/refresh`) so parallel expired mobile calls never accidentally trigger server refresh-token reuse revocation!

---

## 4. Release 3 & Release 4 Expansion Readiness (No Speculative Code)

Per Master Spec §3, **do not implement speculative code for inactive Release 3/4 modules during Release 1/2 delivery**, while preserving clean architectural slots in `app/Modules/`:
- **`Community` (Release 3):** Uses Phase 6 `content_reports` & `user_blocks` directly; adds `social_posts`, `social_post_media`, `social_comments`, `social_reactions`, `social_groups`, `social_group_members` under `/api/v1/community/*`.
- **`Library` (Release 3):** Adds `library_books`, `library_authors`, `library_book_authors`, `library_copies`, `library_loans`, `library_reservations` under `/api/v1/library/*` using `library_staff` role.
- **`Finance` (Release 3):** Adds `fee_types`, `student_fee_assessments`, `payment_intents`, `payment_transactions`, `payment_webhook_events`, `refunds` (`DECIMAL(12,2)` + ISO 4217 currency, PCI-compliant provider tokens only, HMAC signature-verified idempotent webhooks, `finance_officer` role) — hooking cleanly into Phase 6 `service_requests.fee_status`!
