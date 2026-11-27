# Phase 1 — Progress Tracker

**Phase:** 1 — Identity & Access  
**Overall Status:** 🔴 Not Started (`0 / 6` Tasks Completed)

---

## Task Checklist

### Task 01 — Institutions, Campuses & Shared Tenant Scoping
- [ ] Create `2026_01_01_100001_create_institutions_table.php` (`public_id`, `code`, `domain`, `timezone`, `settings_json`)
- [ ] Create `2026_01_01_100002_create_campuses_table.php` (`institution_id` `RESTRICT`, unique `(institution_id, code)`)
- [ ] Link deferred Phase 0 FKs (`audit_logs`, `platform_settings`, `idempotency_keys`, `media_files` → `institutions`)
- [ ] Implement `InstitutionStatus`, `CampusStatus` enums and `Institution`, `Campus` models (`HasPublicId`, `ScopedToInstitution`, `scopeActive()`, `scopeForInstitution()`)
- [ ] Implement `TenantContext` + `InstitutionScope` fail-closed global scope + `ResolveTenantContext` middleware
- [ ] Implement `InstitutionService`, `CampusService`, Policies, Requests, and Resources

### Task 02 — Users, Profiles, Students, Employees & Bulk Imports
- [ ] Replace default `users` migration (`public_id`, `institution_id`, `normalized_email`, `status`, `failed_login_attempts`, `locked_until`)
- [ ] Create `profiles`, `students`, `employees`, and `user_imports` migrations with proper `RESTRICT` FKs and composite indexes
- [ ] Link deferred Phase 0 FKs referencing `users`
- [ ] Implement enums (`UserStatus`, `StudentStatus`, `EmploymentStatus`, `Gender`, `ImportStatus`) and models (`User`, `Profile`, `Student`, `Employee`, `UserImport`)
- [ ] Implement `User::scopeActive()`, `User::scopeWithRole()`, `User::scopeForInstitution()`, and `normalized_email` auto-normalization
- [ ] Implement `UserManagementService`, `ProfileService`, `UserImportService`, `ProcessUserImportJob`
- [ ] Wire 10 endpoints (`/me/profile`, `/me/avatar`, `/me/preferences`, `/users*`) with Form Requests, Policies, and API Resources

### Task 03 — Stateless JWT Authentication, Refresh Rotation & Sessions
- [ ] Create `refresh_tokens` migration (`family_id`, `jti`, SHA-256 `token_hash`, `parent_id`, `replaced_by_id`, `revoked_reason`) and institution-scoped `password_reset_tokens` migration
- [ ] Implement `RefreshToken` model (`scopeActive`, `scopeActiveSessions`) and `TokenRevocationReason` enum
- [ ] Implement `AuthService` (`register`, `login`, `refresh`, `logout`, `logoutAll`, `forgotPassword`, `resetPassword`, `changePassword`, `verifyEmail`)
- [ ] Enforce constant-time anti-enumeration, account lockout, RS256 rotation, reuse detection (revoke family + blacklist latest access JWT), and `DatabaseTokenBlacklist` (`jwt_revoked_tokens`)
- [ ] Wire 12 auth/session endpoints + `/auth/email/verify` with Form Requests, `RefreshTokenPolicy`, `AuthTokenResource`, `SessionResource`

### Task 04 — RBAC, Permissions & Hierarchical Organizational Scoping
- [ ] Create `roles`, `permissions`, `role_permissions`, `user_role_assignments` migrations
- [ ] Implement `SystemRole` (all 13 roles), `ScopeType` enums, and RBAC models (`Role`, `Permission`, `UserRoleAssignment`)
- [ ] Implement `RbacService` (system role protection, anti-escalation, anti-lockout, overlap validation, shared cache invalidation)
- [ ] Implement `OrganizationalScopeService` (`institution → campus → faculty → department` hierarchy + `X-Active-Role` narrowing)
- [ ] Wire 7 endpoints (`/roles*`, `/permissions`, `/users/{userId}/role-assignments*`) with Form Requests, Policies, and Resources

### Task 05 — User Devices, Login Audits & Audit Log Queries
- [ ] Create `user_devices` and append-only `login_audits` migrations
- [ ] Implement `DevicePlatform`, `LoginAuditEventType` enums and `UserDevice`, `LoginAudit` models
- [ ] Implement `DeviceService` (unique `(user_id, device_id)`, cross-user stale `push_token` cleanup) and `AuditLogQueryService`
- [ ] Wire 4 endpoints (`/me/devices*`, `/audit-logs`) with Policies (`UserDevicePolicy`, `AuditLogPolicy`) and Resources

### Task 06 — Phase 1 Test Suite, Seeders & Verification Matrix
- [ ] Implement idempotent `RolesAndPermissionsSeeder` (13 roles + full permission matrix) and `IdentityDemoSeeder`
- [ ] Implement all Identity factories
- [ ] Pass Unit tests (`EmailNormalizer`, `JwtTokenService`, `OrganizationalScopeService`, Model Scopes)
- [ ] Pass Feature & Concurrency tests (auth lifecycle, parallel refresh rotation race + reuse detection, bulk import, device push token transfer)
- [ ] Pass Authorization Matrix tests (cross-institution 404, cross-department 403, privilege escalation 403, system role protection, expired assignment revocation)

---

## Notes & Decisions Log
- **Table Alignment:** `profiles` (`user_id` PK/FK) implements the Master Spec §9.1 `user_profiles` concept cleanly.
- **Auth Standardization:** Uses `lcobucci/jwt` (`RS256` + `kid` + `refresh_tokens` table + MySQL `jwt_revoked_tokens` blacklist), never mixing Sanctum or Redis.

## Blockers
_None._
