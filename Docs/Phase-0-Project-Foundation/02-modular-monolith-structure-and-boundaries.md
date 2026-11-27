# Task 02 — Modular Monolith Structure & Module Boundaries

> **Phase:** 0 — Project Foundation & Scaffolding  
> **Dependencies:** Task 01 (Laravel Environment & Packages)  
> **Estimated Effort:** 0.5 day

---

## 1. Objective

Establish the **19-module Modular Monolith** directory structure (`app/Modules/*`) and shared kernel (`app/Shared/*`), implement the `ModuleServiceProvider` loader pattern, define cross-module communication contracts (`app/Shared/Contracts/*`), and enforce architectural dependency rules through automated PHPUnit Architecture Tests.

---

## 2. Directory Layout

### 2.1 `app/Modules/` (All 19 Domain Modules)
Each module follows an identical internal layering:

```text
app/
  Modules/
    <ModuleName>/
      Domain/
        Models/          # Eloquent models owned exclusively by this module
        Enums/           # PHP 8.3 backed enums (statuses, types, error subcodes)
        Events/          # Domain events emitted inside DB::transaction via Outbox
        Exceptions/      # Module-specific DomainException subclasses
        StateMachines/   # Allowed status transition tables & guards
        ValueObjects/    # Immutable domain value objects
      Application/
        Services/        # Use-case / transactional business services
        DTOs/            # Readonly typed input/output data transfer objects
        Jobs/            # Queued async jobs owned by this module
        Listeners/       # Listeners reacting to external domain events
      Infrastructure/
        Repositories/    # Only when complex queries/locks warrant abstraction
        Adapters/        # External gateways (FCM/APNs, S3, Payment, WebSocket)
      Http/
        Controllers/     # Thin controllers (authorize -> service -> ApiResource)
        Requests/        # FormRequest subclasses (100% of validation lives here)
        Resources/       # JsonResource subclasses (never return raw Eloquent)
      Policies/          # Scoped authorization policies (institution->campus->faculty->dept)
      Providers/
        <ModuleName>ServiceProvider.php
      routes.php         # Module routes mounted under /api/v1
```

#### Canonical 19 Module Names & Ownership
| # | Module Directory | Phase | Core Responsibility |
| :--- | :--- | :--- | :--- |
| 1 | `Identity` | 1 | Users, profiles, JWT auth, roles, permissions, org-scoped assignments, devices, login audits |
| 2 | `Organization` | 2 | Institutions, campuses, faculties, departments, programs, academic levels, cohorts, years, terms |
| 3 | `Academic` | 2–3 | Courses, prerequisites, curriculum mapping, course offerings, sections, instructor assignments |
| 4 | `Enrollment` | 3 | Capacity-locked registration, waitlist promotion, overrides, enrollment history |
| 5 | `Scheduling` | 2–3 | Rooms, class sessions, conflict detection, schedule change history, exam sessions & seating |
| 6 | `Learning` | 4 | Course materials, assignments, attachments, submissions, grading |
| 7 | `Attendance` | 4 | Class attendance records, bulk marking, lock rules, excuse requests |
| 8 | `Grades` | 4 | Grading schemes/components, gradebook lifecycle, immutable published grades, amendments, GPA |
| 9 | `Announcements` | 5 | Targeted announcements, audience resolution, scheduling, revisions, read tracking |
| 10 | `Notifications` | 5 | Notification center, user preferences, quiet hours, queued/chunked multi-channel delivery |
| 11 | `Events` | 5 | Campus events, transactional capacity/waitlist registration, signed check-in |
| 12 | `StudentAffairs` | 6 | Service catalogue, versioned workflows, requests, documents, comments, complaints |
| 13 | `Support` | 6 | Support tickets, agent assignment, messages, resolution & ratings |
| 14 | `Messaging` | 6 | Direct/group conversations, members, cursor-paginated messages, receipts, reactions, blocks |
| 15 | `Community` | 6 | Social posts, comments, reactions, groups, content moderation & reports |
| 16 | `Library` | Future / Rel 3 | Books, authors, copies, loans, reservations |
| 17 | `Finance` | Future / Rel 3 | Fee types, assessments, payment intents, webhook verification, refunds |
| 18 | `Files` | 0 / 4 | Private media uploads, MIME/size/checksum validation, malware scan hook, signed download URLs |
| 19 | `Reporting` | 0 / 7 | Health probes, audit logs, outbox events, platform settings, dashboards, unified search |

### 2.2 `app/Shared/` (Cross-Cutting Kernel)
```text
app/
  Shared/
    Auth/
      Contracts/         # JwtTokenServiceInterface, TokenBlacklistInterface, AuthContextInterface
      JwtClaims.php
      JwtTokenService.php
      DatabaseTokenBlacklist.php
    Contracts/
      AuditLoggerInterface.php
      DomainEventInterface.php
      FileStorageInterface.php
      IdempotencyStoreInterface.php
      InstitutionContextInterface.php
      OutboxDispatcherInterface.php
      PermissionEvaluatorInterface.php
    Enums/
      OrgScopeType.php
      HttpErrorCode.php
    Exceptions/
      ApiExceptionHandler.php
      DomainException.php
      ConcurrencyConflictException.php
      InvalidStateTransitionException.php
      TenantContextMissingException.php
    Http/
      Controllers/
        BaseApiController.php
      Middleware/
        AssignRequestId.php
        ForceJsonResponse.php
        IdempotencyMiddleware.php
        JwtAuthenticate.php
        SecurityHeaders.php
        SetInstitutionContext.php
      Requests/
        BaseFormRequest.php
      Resources/
        ApiResponse.php
        BaseResource.php
    Logging/
      RedactSensitiveDataTap.php
    Policies/
      BasePolicy.php
    Support/
      StateMachine.php
      Money.php
      GradeScore.php
    Traits/
      HasActiveScope.php
      HasPublicId.php
      HasRoleScope.php
      ScopedToInstitution.php
```

---

## 3. Module Dependency Rules (Acyclic Graph)

To prevent circular dependencies and tangled cross-module coupling:

1. **All 19 modules MAY depend on `App\Shared\*`.**
2. **`App\Shared\*` MUST NEVER import any `App\Modules\*` class.** (Communication from Shared into Modules uses interfaces bound in ServiceProviders.)
3. **Cross-module synchronous reads:** A module MUST call a published **Shared Contract** (e.g., `PermissionEvaluatorInterface`, `InstitutionContextInterface`, `FileStorageInterface`) rather than directly importing another module's internal Eloquent Model or Service.
4. **Cross-module writes / side effects:** A module MUST NOT `INSERT`/`UPDATE`/`DELETE` another module's database tables directly. It MUST emit a `DomainEventInterface` via `OutboxDispatcherInterface` inside the same `DB::transaction()`.
5. **Allowed direct foreign-key references in migrations:** Migrations MAY define SQL `FOREIGN KEY` constraints referencing parent module tables (e.g. `enrollments.student_id -> students.id`), while application code interacts via public IDs / read contracts.

---

## 4. Database Migration Details

No new domain tables are introduced in Task 02. Migrations remain centralized in `database/migrations/` in strict chronological/dependency order so `php artisan migrate:fresh` executes deterministically across all 19 modules without cross-folder path ordering issues.

---

## 5. Model Details

No domain models are introduced in Task 02. Architecture tests enforce that every Model placed under `app/Modules/*/Domain/Models/*.php`:
- Extends `Illuminate\Database\Eloquent\Model`.
- Defines explicit `$fillable` (never `$guarded = []`).
- Defines `casts(): array`.
- Uses `HasPublicId` when externally addressable.

---

## 6. Service Provider Pattern (`ModuleServiceProvider`)

Create an abstract `App\Shared\Providers\ModuleServiceProvider` extended by each `<ModuleName>ServiceProvider`:

### Step-by-Step Lifecycle (`boot()` and `register()`)
1. **`register()`**:
   - Bind module contracts/interfaces to concrete services (e.g., `IdentityServiceProvider` binds `PermissionEvaluatorInterface`).
   - Merge module-specific config if present (`config/<module>.php`).
2. **`boot()`**:
   - Load module `routes.php` under `Route::prefix('api/v1')->middleware(['api'])`.
   - Register module Policies via `Gate::policy(Model::class, ModelPolicy::class)`.
   - Register event listeners / outbox event handlers for domain events consumed by this module.
3. **`bootstrap/providers.php`**:
   - Register `AppServiceProvider` + all active `App\Modules\<Name>\Providers\<Name>ServiceProvider` classes (in Phase 0, register `ReportingServiceProvider`, `FilesServiceProvider`, and `SharedServiceProvider` so health/audit/outbox/settings routes load immediately; remaining module providers are uncommented/registered as Phases 1–6 are implemented).

---

## 7. Form Request Validation Rules

No endpoints are added in Task 02. Architecture test verifies:
- Every controller action accepting input type-hints a `BaseFormRequest` subclass (never raw `Illuminate\Http\Request::validate()`).

---

## 8. API Resource Response Shapes

No endpoints are added in Task 02. Architecture test verifies:
- No controller method returns an `Illuminate\Database\Eloquent\Model` or `Collection` directly; all responses return `JsonResponse` produced via `ApiResponse` + `BaseResource` (or `AnonymousResourceCollection`).

---

## 9. Policy Authorization Rules

Architecture test verifies:
- Every mutating controller method (`store`, `update`, `destroy`, state transitions) invokes `$this->authorize(...)` or a Form Request `authorize()` backed by a `BasePolicy` subclass.

---

## 10. Error Codes & Edge Cases

### Error Codes (Shared Foundation)
| Code | HTTP | Meaning |
| :--- | :--- | :--- |
| `MODULE_CONTRACT_UNBOUND` | `500` | A required `App\Shared\Contracts\*` interface was not bound in `SharedServiceProvider` or a module provider (caught early in boot/tests) |

### Edge Cases
1. **Circular event loops:** Outbox listeners MUST NOT re-emit the exact same event type for the same `aggregate_id` without idempotency check; `OutboxService` tracks `event_id` (ULID) uniquely.
2. **Route caching (`php artisan route:cache`):** All module `routes.php` files MUST use controller tuple syntax (`[Controller::class, 'method']`), NEVER closures, so `route:cache` succeeds in production.
3. **Unimplemented module directories:** Empty module placeholders in Phase 0 include `.gitkeep` files or skeleton `*ServiceProvider` stubs without fake/placeholder endpoints so no unauthenticated/stubbed routes exist.
