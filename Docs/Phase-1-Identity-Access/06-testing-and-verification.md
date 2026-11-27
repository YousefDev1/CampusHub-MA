# Task 06 — Phase 1 Test Suite, Seeders & Verification Matrix

**Module:** `App\Modules\Identity`  
**Scope:** All 13+ Identity tables and all 33 REST endpoints  
**Dependencies:** Phase 0 Task 06 (`ApiTestCase`, concurrency helpers) and Phase 1 Tasks 01–05

---

## 1. Objective

Define deterministic database seeders, model factories, and automated verification tests proving correctness, concurrency safety (token rotation race), tenant isolation, RBAC anti-escalation, and zero secret leakage across the Identity & Access module.

---

## 2. Database Seeders & Factories

### 2.1 `RolesAndPermissionsSeeder` (Idempotent)
Seeds all **13 system roles** (`student`, `instructor`, `teaching_assistant`, `university_admin`, `faculty_admin`, `department_head`, `student_affairs_officer`, `academic_affairs_officer`, `finance_officer`, `library_staff`, `event_coordinator`, `support_agent`, `super_admin`) with `is_system = true`, canonical `allowed_scope_types_json`, and default `role_permissions` mappings. Must be safely re-runnable via `firstOrCreate` / `syncWithoutDetaching`.

### 2.2 `IdentityDemoSeeder`
Creates 1 sample institution (`CAIRO_TECH`), 2 campuses (`MAIN`, `WEST`), 1 `super_admin`, 1 `university_admin`, sample `faculty_admin`/`department_head` users, instructors, and students (only for `local`/`staging`/`testing`, never production).

### 2.3 Factories (`app/Modules/Identity/Database/Factories/` or `database/factories/`)
`InstitutionFactory`, `CampusFactory`, `UserFactory` (states: `suspended()`, `deactivated()`, `pendingVerification()`), `ProfileFactory`, `StudentFactory`, `EmployeeFactory`, `RoleFactory`, `UserRoleAssignmentFactory`, `RefreshTokenFactory`, `UserDeviceFactory`, `UserImportFactory`.

---

## 3. Required Automated Test Matrix

### 3.1 Unit Tests (`app/Modules/Identity/Tests/Unit/`)
- **`EmailNormalizerTest`**: trims whitespace, lowercases local + domain consistently.
- **`JwtTokenServiceTest`**: verifies RS256 signature, `kid` header lookup, `exp`/`nbf`/`iss`/`aud` claims, rejects `alg=none` and HS256 key-confusion tokens.
- **`OrganizationalScopeServiceTest`**: proves `institution > campus > faculty > department` containment and verifies `X-Active-Role` narrows scope instead of widening it.
- **`ModelScopesTest`**: verifies `User::scopeActive()`, `User::scopeWithRole()`, `ScopedToInstitution::scopeForInstitution()`, and `UserRoleAssignment::scopeActive()` (respects `starts_at`, `ends_at`, `revoked_at`).

### 3.2 Feature & API Contract Tests (`app/Modules/Identity/Tests/Feature/`)
1. **Authentication Flow (`AuthFlowTest`)**:
   - Login success returns RS256 access token (`expires_in: 900`), refresh token, user + roles + permissions (no `password` or `token_hash`).
   - Invalid credentials return identical `401 INVALID_CREDENTIALS` whether email exists or not (no enumeration).
   - Login lockout triggers after `max_failed_login_attempts` (`5`), resets counter upon successful login.
   - `POST /auth/logout` blacklists `jti` in `jwt_revoked_tokens`; subsequent request with same access JWT returns `401 AUTH_TOKEN_REVOKED`.
   - `POST /auth/logout-all` and `POST /auth/reset-password` invalidate all existing access & refresh tokens immediately.
   - `POST /auth/register` returns `403 SELF_REGISTRATION_DISABLED` when institution disables self-registration.
2. **Refresh Rotation & Reuse Detection (`RefreshTokenRotationTest`)**:
   - Rotating a valid refresh token issues a new token pair and marks parent `last_used_at`.
   - Re-presenting the old (already rotated) refresh token triggers `401 AUTH_TOKEN_REUSED`, revokes the entire `family_id`, blacklists latest access JWT, and inserts `login_audits(token_reuse_detected)`.
   - Concurrent parallel `POST /auth/refresh` race test (2 parallel workers) proves `SELECT ... FOR UPDATE` prevents two valid child tokens from ever being minted from one parent.
3. **RBAC & Authorization Matrix (`RbacAuthorizationMatrixTest`)**:
   - Cross-institution access (`User` in Inst A fetching `GET /users/{instBUserId}`) returns `404 RESOURCE_NOT_FOUND`.
   - Student fetching `GET /users` or `GET /audit-logs` returns `403 FORBIDDEN`.
   - `department_head` of Dept A cannot view/update/assign roles to users in Dept B.
   - Non-`super_admin` cannot assign `super_admin` role (`403 PRIVILEGE_ESCALATION_DENIED`).
   - System role `code` mutation or deletion is rejected (`403 SYSTEM_ROLE_PROTECTED`).
   - Revoking the last `university_admin` is blocked (`409 LAST_ADMIN_CANNOT_BE_REVOKED`).
   - Expired `user_role_assignments` (`ends_at < now()`) automatically lose permissions.
4. **Profile, Devices & Async User Import (`UserOperationsTest`)**:
   - `PATCH /me/profile` and `PATCH /me/preferences` update `profiles` without modifying `users.status` or roles (mass assignment test).
   - `POST /me/avatar` validates true MIME via content sniffing (rejects `.php` renamed to `.jpg`).
   - `POST /me/devices` clears duplicate `push_token` from prior user on shared device.
   - `POST /users/imports` queues `ProcessUserImportJob`, processes valid rows idempotently, and builds downloadable error report for invalid rows.

---

## 4. Verification Commands

```bash
php artisan migrate:fresh --force
php artisan db:seed --class=RolesAndPermissionsSeeder
php artisan test app/Modules/Identity/Tests
```
Phase 1 is verified **only** when all Unit, Feature, Concurrency, Policy/Scope, Pint, and Larastan checks pass with zero skipped assertions.
