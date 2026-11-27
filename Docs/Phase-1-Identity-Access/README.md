# Phase 1 — Identity & Access

**Module:** `App\Modules\Identity`  
**Base API Path:** `/api/v1`  
**Target Stack:** Laravel 13 (PHP 8.3+) · MySQL 8.x (`InnoDB`, `utf8mb4`) · RabbitMQ 3.13+ (AMQP) · Stateless JWT (`RS256`)

---

## 1. Phase Objective

Build the complete **Identity, Authentication, Multi-Tenancy, and Scoped RBAC** foundation for Campus Hub. Every subsequent phase depends on Phase 1 for:

1. **Tenant isolation** via `institutions` and `campuses`, enforced automatically through `ScopedToInstitution` and `TenantContext`.
2. **Stateless mobile-first JWT authentication** with asymmetric signing (`RS256` + `kid` rotation), short-lived access tokens, opaque hashed refresh tokens with strict rotation and reuse detection, and MySQL-backed revocation/blacklisting (`jwt_revoked_tokens`).
3. **Multi-persona user model** supporting `users`, `profiles`, `students`, and `employees` without hard-coded `user_type` columns.
4. **Scoped RBAC** supporting 13 university actor roles, granular permissions, temporal validity windows, and hierarchical organizational scoping (`global` → `institution` → `campus` → `faculty` → `department`).
5. **Device registration & security observability** via `user_devices`, append-only `login_audits`, and scoped `audit_logs` queries.

---

## 2. Prerequisites (From Phase 0)

Phase 1 assumes the following Phase 0 scaffolding is already in place:

- **Modular Monolith Directory Layout:** `app/Modules/Identity/{Domain,Application,Infrastructure,Http/{Controllers,Requests,Resources},Policies,routes.php}` registered via `ModuleServiceProvider`.
- **Shared Traits & Contracts (`app/Shared`):**
  - `HasPublicId` trait (generates 26-char ULID `public_id`, binds `getRouteKeyName()` to `'public_id'`).
  - `ScopedToInstitution` trait + `InstitutionScope` global scope + `TenantContext` binding.
  - `AuditLogger` contract + `audit_logs` table (append-only).
  - `DomainEvent` / `OutboxWriter` contract + `outbox_events` table.
  - `MediaStorageContract` (for avatar upload delegation to `Files` module or temporary local/S3 disk abstraction).
- **HTTP Infrastructure:**
  - `RequestIdMiddleware` attaching `X-Request-Id` (ULID) to every request/response and log context.
  - Standard API JSON success envelope (`data`, `meta.request_id`, `meta.timestamp`) and error envelope (`error.code`, `error.message`, `error.details`, `error.request_id`).
  - Global exception handler rendering JSON errors for `/api/*` with stack traces suppressed when `APP_DEBUG=false`.
- **Runtime Services:**
  - MySQL 8.x running with `utf8mb4_unicode_ci` (including `cache`, `cache_locks`, and `jwt_revoked_tokens`).
  - RabbitMQ 3.13+ configured as `QUEUE_CONNECTION=rabbitmq` for async user-import jobs & verification emails (`CACHE_STORE=database`).
  - `lcobucci/jwt` (or approved JWT package) installed and RSA keypair (`storage/oauth/` or KMS-injected env vars) generated.

---

## 3. Phase 1 Scope

### 3.1 Database Tables (13 Core Tables + Supporting Operational Tables)

| # | Table | Owner Module | Primary Key | Soft Deletes | Delete Policy / Notes |
|---:|---|---|---|---|---|
| 1 | `institutions` | Identity / Org | `BIGINT UNSIGNED` + `public_id` (`CHAR(26)`) | No | `RESTRICT` on child references; status lifecycle (`active`, `suspended`, `archived`) |
| 2 | `campuses` | Identity / Org | `BIGINT UNSIGNED` + `public_id` (`CHAR(26)`) | No | FK `institution_id` `RESTRICT` |
| 3 | `users` | Identity | `BIGINT UNSIGNED` + `public_id` (`CHAR(26)`) | No | Status-driven (`pending_verification`, `active`, `suspended`, `deactivated`); never hard-delete academic users |
| 4 | `profiles` | Identity | `user_id` (`BIGINT UNSIGNED` PK/FK) | No | FK `user_id` `CASCADE`; stores locale, timezone, bio, privacy settings |
| 5 | `students` | Identity | `BIGINT UNSIGNED` + `public_id` (`CHAR(26)`) | No | FK `user_id` `RESTRICT`; Phase 2 org columns (`faculty_id`, `department_id`, `program_id`, `academic_cohort_id`, `current_level_id`) indexed in Phase 1, FKs added in Phase 2 |
| 6 | `employees` | Identity | `BIGINT UNSIGNED` + `public_id` (`CHAR(26)`) | No | FK `user_id` `RESTRICT`; Phase 2 org columns (`faculty_id`, `department_id`) indexed in Phase 1, FKs added in Phase 2 |
| 7 | `roles` | Identity | `BIGINT UNSIGNED` + `public_id` (`CHAR(26)`) | No | System roles protected from deletion (`is_system = true`) |
| 8 | `permissions` | Identity | `BIGINT UNSIGNED` | No | Seeded canonical permission codes (`module.resource.action`) |
| 9 | `role_permissions` | Identity | Composite `(role_id, permission_id)` | No | FK `role_id` `CASCADE`, `permission_id` `CASCADE` |
| 10 | `user_role_assignments` | Identity | `BIGINT UNSIGNED` + `public_id` (`CHAR(26)`) | No | Scoped role assignment with `starts_at`, `ends_at`, `revoked_at` |
| 11 | `refresh_tokens` | Identity | `BIGINT UNSIGNED` + `public_id` (`CHAR(26)`) | No | Replaces Sanctum `personal_access_tokens`; tracks `family_id`, `token_hash` (SHA-256), rotation & reuse detection |
| 12 | `user_devices` | Identity | `BIGINT UNSIGNED` + `public_id` (`CHAR(26)`) | No | FK `user_id` `CASCADE`; push token & device metadata |
| 13 | `login_audits` | Identity | `BIGINT UNSIGNED` | No | Append-only immutable table; `user_id` `SET NULL`; never stores secrets |

> **Supporting Operational Tables:**
> - `password_reset_tokens` (Laravel built-in from Phase 0 / base migration; email + hashed token + `created_at`).
> - `user_imports` (tracks asynchronous CSV bulk import jobs for `POST /users/imports` and `GET /users/imports/{importId}`).
> - `audit_logs` (owned by Phase 0/Reporting; written by Phase 1 services and queried via `GET /audit-logs`).
>
> *Note on naming alignment:* The Master Specification (§9.1) refers conceptually to `user_profiles`; Phase 1 implements this table as `profiles` (`user_id` PK/FK) with model `App\Modules\Identity\Domain\Models\Profile`.

---

### 3.2 API Endpoints (33 Core Phase 1 Endpoints)

#### A. Authentication, Sessions & Self-Service (12 Endpoints)

| # | Method | Path | Auth | Permission / Rule | Task Doc |
|---:|---|---|---|---|---|
| 1 | `POST` | `/api/v1/auth/register` | Public (config-gated) | Self-registration enabled in institution settings | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 2 | `POST` | `/api/v1/auth/login` | Public | Rate-limited by IP + normalized email | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 3 | `POST` | `/api/v1/auth/logout` | JWT | Authenticated user (revokes current session + blacklists `jti`) | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 4 | `POST` | `/api/v1/auth/logout-all` | JWT | Authenticated user (revokes all families + sets `user_invalid_before`) | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 5 | `POST` | `/api/v1/auth/refresh` | Public (Refresh Token) | Validates hashed refresh token; rotates & enforces reuse detection | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 6 | `POST` | `/api/v1/auth/forgot-password` | Public | Rate-limited; constant-time generic `200` response | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 7 | `POST` | `/api/v1/auth/reset-password` | Public | Validates reset token; revokes all active tokens/sessions | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 8 | `POST` | `/api/v1/auth/email/verification-notification` | JWT | Authenticated unverified user; throttled | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 9 | `GET` | `/api/v1/auth/me` | JWT | Authenticated user; returns user, roles, scopes, permissions, personas | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 10 | `GET` | `/api/v1/auth/sessions` | JWT | Lists active refresh token sessions for current user | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 11 | `DELETE` | `/api/v1/auth/sessions/{sessionId}` | JWT | Owner only (`RefreshTokenPolicy@delete`) | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |
| 12 | `PATCH` | `/api/v1/me/password` | JWT | Authenticated user; verifies current password & invalidates sessions | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) |

*(Task 03 also documents `POST /api/v1/auth/email/verify` as the verification link/OTP completion handler paired with endpoint #8.)*

#### B. Self-Service Profile & User Management (10 Endpoints)

| # | Method | Path | Auth | Permission / Rule | Task Doc |
|---:|---|---|---|---|---|
| 13 | `PATCH` | `/api/v1/me/profile` | JWT | Authenticated user (`ProfilePolicy@updateSelf`) | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |
| 14 | `POST` | `/api/v1/me/avatar` | JWT | Authenticated user; MIME-sniffed image upload | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |
| 15 | `PATCH` | `/api/v1/me/preferences` | JWT | Authenticated user; locale, timezone, privacy flags | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |
| 16 | `GET` | `/api/v1/users` | JWT | `identity.users.view` + org scope filter | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |
| 17 | `POST` | `/api/v1/users` | JWT | `identity.users.create` + org scope check | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |
| 18 | `GET` | `/api/v1/users/{userId}` | JWT | `UserPolicy@view` (`identity.users.view` in scope) | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |
| 19 | `PATCH` | `/api/v1/users/{userId}` | JWT | `UserPolicy@update` (`identity.users.update` in scope) | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |
| 20 | `PATCH` | `/api/v1/users/{userId}/status` | JWT | `UserPolicy@updateStatus` (`identity.users.manage_status` in scope) | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |
| 21 | `POST` | `/api/v1/users/imports` | JWT | `identity.users.import` (async CSV bulk job) | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |
| 22 | `GET` | `/api/v1/users/imports/{importId}` | JWT | `identity.users.import` + institution scope | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) |

#### C. RBAC & Scoped Role Assignments (7 Endpoints)

| # | Method | Path | Auth | Permission / Rule | Task Doc |
|---:|---|---|---|---|---|
| 23 | `GET` | `/api/v1/roles` | JWT | `identity.roles.view` | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/04-rbac-and-organizational-scoping.md) |
| 24 | `POST` | `/api/v1/roles` | JWT | `identity.roles.manage` | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/04-rbac-and-organizational-scoping.md) |
| 25 | `PATCH` | `/api/v1/roles/{roleId}` | JWT | `identity.roles.manage` (system role code immutable) | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/04-rbac-and-organizational-scoping.md) |
| 26 | `GET` | `/api/v1/permissions` | JWT | `identity.roles.view` | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/04-rbac-and-organizational-scoping.md) |
| 27 | `PUT` | `/api/v1/roles/{roleId}/permissions` | JWT | `identity.roles.manage` | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/04-rbac-and-organizational-scoping.md) |
| 28 | `POST` | `/api/v1/users/{userId}/role-assignments` | JWT | `identity.role_assignments.manage` + anti-escalation | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/04-rbac-and-organizational-scoping.md) |
| 29 | `DELETE` | `/api/v1/users/{userId}/role-assignments/{assignmentId}` | JWT | `identity.role_assignments.manage` + anti-lockout | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/04-rbac-and-organizational-scoping.md) |

#### D. Devices & Audit Logs (4 Endpoints)

| # | Method | Path | Auth | Permission / Rule | Task Doc |
|---:|---|---|---|---|---|
| 30 | `GET` | `/api/v1/me/devices` | JWT | Authenticated user (own devices only) | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/05-devices-and-login-audits.md) |
| 31 | `POST` | `/api/v1/me/devices` | JWT | Authenticated user (registers/refreshes device & push token) | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/05-devices-and-login-audits.md) |
| 32 | `DELETE` | `/api/v1/me/devices/{deviceId}` | JWT | `UserDevicePolicy@delete` (owner only) | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/05-devices-and-login-audits.md) |
| 33 | `GET` | `/api/v1/audit-logs` | JWT | `reporting.audit_logs.view` + org scope filter | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/05-devices-and-login-audits.md) |

*(Note: Institution and Campus CRUD routes `/campuses` are formally catalogued in Phase 2's 12 organizational endpoints per the Master Spec §11.5, while Task 01 provides the underlying tables, models, services, policies, and optional internal/bootstrap endpoints for `institutions` and `campuses`.)*

---

## 4. Phase 1 Entity Relationship Diagram

```mermaid
erDiagram
    institutions ||--o{ campuses : has
    institutions ||--o{ users : contains
    institutions ||--o{ roles : defines
    institutions ||--o{ students : enrolls
    institutions ||--o{ employees : employs

    users ||--|| profiles : has
    users ||--o| students : "may be"
    users ||--o| employees : "may be"
    users ||--o{ user_role_assignments : holds
    users ||--o{ refresh_tokens : owns
    users ||--o{ user_devices : registers
    users ||--o{ login_audits : generates

    campuses ||--o{ students : "assigned to"
    campuses ||--o{ employees : "assigned to"

    roles ||--o{ role_permissions : grants
    permissions ||--o{ role_permissions : "granted to"
    roles ||--o{ user_role_assignments : assigned
    users ||--o{ user_role_assignments : "assigned_by"

    user_devices ||--o{ refresh_tokens : "bound to"
    refresh_tokens ||--o| refresh_tokens : "rotated from (parent_id)"
```

---

## 5. Module Directory Structure

```text
app/
  Modules/
    Identity/
      Domain/
        Enums/
          InstitutionStatus.php
          CampusStatus.php
          UserStatus.php
          StudentStatus.php
          EmploymentStatus.php
          Gender.php
          ImportStatus.php
          SystemRole.php
          ScopeType.php
          TokenRevocationReason.php
          DevicePlatform.php
          LoginAuditEventType.php
        Models/
          Institution.php
          Campus.php
          User.php
          Profile.php
          Student.php
          Employee.php
          Role.php
          Permission.php
          UserRoleAssignment.php
          RefreshToken.php
          UserDevice.php
          LoginAudit.php
          UserImport.php
        Events/
          UserRegistered.php
          UserStatusChanged.php
          UserRoleAssigned.php
          UserRoleRevoked.php
          TokenReuseDetected.php
          PasswordChanged.php
      Application/
        DTOs/
          AccessContext.php
          TokenPair.php
        Services/
          InstitutionService.php
          CampusService.php
          UserManagementService.php
          ProfileService.php
          UserImportService.php
          JwtTokenService.php
          JwtBlacklistService.php
          AuthService.php
          RbacService.php
          OrganizationalScopeService.php
          DeviceService.php
          LoginAuditService.php
          AuditLogQueryService.php
        Jobs/
          ProcessUserImportJob.php
      Infrastructure/
        Persistence/
          TenantContext.php
          InstitutionScope.php
        Middleware/
          AuthenticateJwt.php
          ResolveTenantContext.php
      Http/
        Controllers/
          AuthController.php
          ProfileController.php
          UserController.php
          UserImportController.php
          RoleController.php
          PermissionController.php
          UserRoleAssignmentController.php
          DeviceController.php
          AuditLogController.php
        Requests/
          ...
        Resources/
          ...
      Policies/
        InstitutionPolicy.php
        CampusPolicy.php
        UserPolicy.php
        ProfilePolicy.php
        RolePolicy.php
        UserRoleAssignmentPolicy.php
        RefreshTokenPolicy.php
        UserDevicePolicy.php
        AuditLogPolicy.php
      routes.php
```

---

## 6. Foundational Business Rules

1. **Multi-Tenancy & Isolation:** Every user, student, employee, role assignment, and audit record belongs to an `institution_id` (except global `super_admin` assignments where `scope_type = 'global'` and `scope_id = null`). Cross-institution data access is denied at both the `InstitutionScope` query layer and Policy layer.
2. **Email Normalization:** Login and uniqueness checks use `normalized_email` (lowercased, trimmed; domain lowercased). Unique constraint is `(institution_id, normalized_email)`.
3. **No Hard-Coded `user_type`:** A user's capabilities derive strictly from active `user_role_assignments` (`starts_at <= now()`, `ends_at IS NULL OR ends_at > now()`, `revoked_at IS NULL`). A single user may hold multiple roles (e.g., `instructor` + `department_head`).
4. **Active Role Context:** Protected requests evaluate permissions across the user's active roles, or if the client sends `X-Active-Role` (matching a `public_id` of an active `user_role_assignments` row belonging to the authenticated user), scope checks narrow to that selected assignment. Client-supplied role/faculty/department IDs are never trusted without DB verification.
5. **JWT Security Invariants:**
   - Access tokens expire in 15 minutes (`900s`); refresh tokens expire in 30 days (configurable).
   - Refresh tokens are single-use, cryptographically random, and stored as SHA-256 hashes.
   - Presenting an already-used or revoked refresh token revokes the entire `family_id`, blacklists active access tokens via `jwt:user_invalid_before:{userId}`, logs `TOKEN_REUSE_DETECTED`, and returns `401`.
6. **Self-Registration Gating:** `POST /auth/register` checks `institutions.settings_json['auth']['self_registration_enabled']` (default `false`). When disabled, returns `403 SELF_REGISTRATION_DISABLED`.
7. **Account Status Enforcement:** Only `active` users may authenticate (exception: `pending_verification` may be permitted limited login/verification depending on institution setting `require_email_verification`). Suspended or deactivated accounts immediately fail login and fail `AuthenticateJwt` middleware on subsequent requests.
8. **Credential & PII Protection:** Passwords (`Argon2id`), refresh token hashes, and raw bearer tokens are never returned in API Resources, never written to `login_audits` or `audit_logs`, and never logged.
9. **Immutable Audit Trail:** `login_audits` and `audit_logs` are append-only (`UPDATED_AT = null`). No endpoint or service may update or delete audit records.
10. **Standard Formats:** All public IDs in URLs and JSON payloads are 26-character ULIDs; all timestamps are ISO 8601 UTC (`YYYY-MM-DDTHH:MM:SSZ`); all responses use the Phase 0 standard envelopes.

---

## 7. Task Breakdown

| Task File | Title | Tables Covered | Endpoints Covered |
|---|---|---|---|
| [01-institutions-and-campuses.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/01-institutions-and-campuses.md) | Institutions, Campuses & Shared Scoping | `institutions`, `campuses` | Supporting foundation / seeders |
| [02-users-profiles-and-personas.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/02-users-profiles-and-personas.md) | Users, Profiles, Students & Employees | `users`, `profiles`, `students`, `employees`, `user_imports` | 10 endpoints (`/me/profile`, `/me/avatar`, `/me/preferences`, `/users*`) |
| [03-jwt-authentication-and-sessions.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/03-jwt-authentication-and-sessions.md) | Stateless JWT Auth, Refresh Rotation & Sessions | `refresh_tokens`, `password_reset_tokens` | 12 endpoints (`/auth/*`, `/me/password`) |
| [04-rbac-and-organizational-scoping.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/04-rbac-and-organizational-scoping.md) | Roles, Permissions & Organizational Scoping | `roles`, `permissions`, `role_permissions`, `user_role_assignments` | 7 endpoints (`/roles*`, `/permissions`, `/users/{id}/role-assignments*`) |
| [05-devices-and-login-audits.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/05-devices-and-login-audits.md) | User Devices, Login Audits & Audit Logs | `user_devices`, `login_audits` | 4 endpoints (`/me/devices*`, `/audit-logs`) |
| [06-testing-and-verification.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/06-testing-and-verification.md) | Phase 1 Test Suite & Verification Plan | All 13+ tables | All 33 endpoints |
| [PROGRESS.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-1-Identity-Access/PROGRESS.md) | Phase 1 Implementation Progress Tracker | Checklist tracker | Checklist tracker |

---

## 8. Phase 1 Definition of Done

Phase 1 is complete only when **every** item below is verified:

- [ ] All 13 core migrations + `user_imports` run cleanly on a fresh MySQL 8.x database and roll back without orphan constraints (`php artisan migrate:fresh && php artisan migrate:rollback && php artisan migrate`).
- [ ] All models implement `HasPublicId` (where externally addressable), `ScopedToInstitution` (where tenant-owned), `scopeActive()`, `scopeForInstitution()`, and `User::scopeWithRole()`.
- [ ] `RolesAndPermissionsSeeder` seeds all 13 system roles and canonical permission matrix idempotently.
- [ ] Stateless JWT (`RS256`, `kid`) issues 15-min access + 30-day rotating refresh tokens; refresh token reuse revokes the entire token family and blacklists access tokens in `jwt_revoked_tokens`.
- [ ] All 33 REST endpoints under `/api/v1` validate via dedicated Form Requests, authorize via Policies + org scope, and serialize via API Resources wrapped in standard envelopes.
- [ ] Zero raw Eloquent models returned; zero passwords/tokens/secrets in JSON responses or logs.
- [ ] Bulk user import (`POST /users/imports`) executes asynchronously via queued chunked job and produces a downloadable/accessible row-level error report.
- [ ] Rate limiters active on `/auth/login`, `/auth/register`, `/auth/forgot-password`, `/auth/reset-password`, `/auth/refresh`, and `/auth/email/verification-notification`.
- [ ] Automated Unit, Feature, Concurrency (token rotation race), and Authorization Matrix (cross-institution, cross-department, IDOR) tests pass 100% (`php artisan test`).
- [ ] OpenAPI 3.1 spec entries and `ERROR_CODES.md` updated for all 33 endpoints.
