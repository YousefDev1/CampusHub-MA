# Task 00 — Stage 0: Repository Discovery, Android Frontend Audit & Contract Alignment

> **Phase:** 0 — Pre-Implementation Gate (Master Spec §25, §29 Stage 0, §30)  
> **Dependencies:** None (Executed BEFORE writing any domain module code)  
> **Estimated Effort:** 0.5–1.0 day

---

## 1. Objective

Enforce the Master Specification's mandatory pre-coding rule: **inspect the existing Android client and repository before writing backend endpoints**, document every Retrofit interface, DTO, Room entity, and Compose screen expectation, produce an explicit gap/discrepancy analysis, and lock Architecture Decision Records (ADRs) — including the explicit decision to run **Stateless RS256 JWT** rather than Sanctum sessions.

---

## 2. Discovery Checklist (Step-by-Step)

### 2.1 Backend Repository Audit
1. Inspect installed Laravel version (`13.x`), PHP extensions (`bcmath`, `pdo_mysql`, `sockets`, `openssl`, `fileinfo`), existing `composer.json`, `bootstrap/app.php`, `config/*`, `database/migrations/*`, and `routes/*`.
2. Confirm whether any legacy code, migrations, or routes exist and avoid blind overwrites.

### 2.2 Android Frontend Inspection (Kotlin / Jetpack Compose)
*(Execute if the Android repository/folder is available in the workspace or linked repo.)*
1. Locate all **Retrofit service interfaces** (`@GET`, `@POST`, `@PATCH`, `@PUT`, `@DELETE`) and extract exact paths, query parameters, path variables, and headers.
2. Inspect all **Kotlin DTOs / Data Classes** (`@SerializedName` / `@SerialName`) for Auth, Dashboard, Courses, Timetable, Announcements, Notifications, Materials, Grades, Events, Requests, Chat, and Profile.
3. Inspect **Jetpack Compose Navigation routes & ViewModels** to map every screen and user action to backend APIs.
4. Inspect **Room database entities** & **OkHttp Interceptors / Authenticator**:
   - Verify whether OkHttp implements a mutex/lock inside `TokenAuthenticator` during `401` -> `POST /api/v1/auth/refresh` (critical so parallel mobile requests do not trigger refresh-token reuse detection!).
   - Verify how Room handles `updated_at` / `ETag` / `/sync/delta` stale-data metadata.
5. **Discrepancy Resolution Rule:**
   - Prefer adapting backend `ApiResource` field aliases or shapes to safe Android DTO expectations when backward-compatible.
   - If the frontend contains an **insecure** contract (e.g., sending `user_id` / `role` / `status` in request body, trusting client payment success, or calling unpaginated endpoints), document the security risk and update **both** sides explicitly.

---

## 3. Required Stage 0 & Stage 1 Documentation Artifacts (`docs/`)

Create the baseline documents inside `campus-hub-backend/docs/` before coding Phase 1:

1. **`docs/FRONTEND_BACKEND_GAP_ANALYSIS.md`**:
   - Complete matrix of Android screens, Retrofit calls, expected DTO JSON keys vs. backend API Resource keys, missing endpoints, and backward-compatible resolution plan.
   - *(If the Android repository is not yet present locally, record `"Android repository not yet attached"` and lock the canonical backend DTO contract for the Android team to consume.)*
2. **`docs/IMPLEMENTATION_PLAN.md`**:
   - Maps Phases 0–8 execution milestones, release boundaries (Release 1, 2, 3, 4), and acceptance gates.
3. **`docs/ARCHITECTURE_DECISIONS.md` (ADRs)**:
   - **ADR-001:** Modular Monolith (`19` domain modules under `app/Modules`) over premature microservices.
   - **ADR-002:** **Stateless JWT (`lcobucci/jwt`, `RS256` + `kid` rotation, 15m access + rotating SHA-256 `refresh_tokens` with reuse detection + MySQL-backed `DatabaseTokenBlacklist` / `jwt_revoked_tokens`)** over Laravel Sanctum personal access tokens (explicitly honoring architecture requirement for stateless JWT).
   - **ADR-007:** **RabbitMQ (`AMQP 0-9-1`, `vladimir-yuldashev/laravel-queue-rabbitmq`) + Transactional Outbox + MySQL Shared Cache (`CACHE_STORE=database`)** over Redis — eliminating Redis dependency while providing durable exchanges, Dead-Letter Exchanges (`DLX`/`DLQ`), and horizontally shared locks/rate-limits via MySQL `cache`/`cache_locks`.
   - **ADR-003:** ULID `public_id` (`CHAR(26)`) external identifiers + internal `BIGINT UNSIGNED` relational FKs.
   - **ADR-004:** `SELECT ... FOR UPDATE` + `Idempotency-Key` + Transactional `outbox_events` for concurrency & reliability.
   - **ADR-005:** Keyset cursor pagination for high-volume chat messages and notification feeds.
   - **ADR-006:** Private S3/local disk with short-lived signed URLs (`media_files`) instead of permanent public URLs or MySQL BLOBs.
4. **`docs/ASSUMPTIONS.md`**:
   - Records safe engineering defaults chosen for the 17 university policy decisions listed in Master Spec §31 (student number format, self-registration disabled by default, grading/GPA policy versioning, attendance 48h lock, chat edit window, etc.) pending stakeholder sign-off.
5. **`docs/ERD.md` & `docs/DATA_DICTIONARY.md` (Skeleton → Updated per Phase)**:
   - Initial Mermaid ER diagram and data dictionary updated incrementally at the end of every phase.

---

## 4. Validation Criteria
- [ ] Android repository inspected (or absence formally documented) before coding API resources.
- [ ] `docs/FRONTEND_BACKEND_GAP_ANALYSIS.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/ARCHITECTURE_DECISIONS.md`, and `docs/ASSUMPTIONS.md` created and reviewed.
- [ ] Stateless RS256 JWT contract (`Authorization: Bearer`, `POST /auth/refresh` rotation, OkHttp mutex requirement) documented for mobile integration.
