# System Architecture Overview

Campus Hub Backend is a **modular monolith** built on Laravel, designed to serve multi-institution university operations with strict tenant isolation, immutable event auditing, and reliable asynchronous processing.

## Modular Monolith Structure

Application code is organized into self-contained domain modules under `app/Modules/` and cross-cutting infrastructure under `app/Shared/`:

### Domain Modules (`app/Modules/`)
- **Academic** — Courses, course sections, offerings, enrollments, exam sessions, timetables
- **AcademicOperations** — Assignments, attendance, gradebooks
- **Communications** — Announcements, events, notifications
- **Community** — Campus community features
- **Files** — Media upload initialization, content upload, confirmation, and download
- **Finance** — Billing, holds, and HMAC-signed payment webhooks
- **Identity** — RS256 JWT authentication, 2FA, refresh tokens, sessions, users, roles, permissions, institutions, devices, student dossiers
- **Library** — Library catalog and overdue loan management
- **Organization** — Faculties, departments, programs, academic years, terms, rooms
- **Platform** — Health/readiness checks, platform settings, dashboards, observability, sync
- **Search** — Tenant-scoped global search
- **ServicesSupport** — Service requests, support tickets, complaints, FAQs, messaging, conversations, moderation, user blocks

### Shared Kernel (`app/Shared/`)
- `EventSourcing/` — `DomainEvent`, `EventRecorder`, `RecordsDomainEvents`
- `Http/Middleware/` — `RequestIdMiddleware`, `JwtAuthenticate`, `RequireRole`, `RequirePermission`, `SecurityHeadersMiddleware`, `DomainEventAuditMiddleware`, `IdempotencyMiddleware`
- `Outbox/` — `OutboxPublisher`, `PublishOutboxEventsJob`, `EventDeliveryDispatcher`, `IdempotentEventConsumer`
- `Auth/` — `DatabaseTokenBlacklist`
- `Domain/Context/` — `InstitutionContext`
- `Exceptions/` — `ApiExceptionHandler`

## Request Lifecycle

1. **Routing & Prefix** (`bootstrap/app.php`):
   - API routes are loaded from `routes/api.php` under `apiPrefix` (defaults to `api/v1`, configurable via `API_PREFIX` in `.env`).
   - Health endpoints (`/health`, `/health/ready`) and public platform settings (`/platform/settings`) are exposed without authentication.
2. **Global API Middleware Pipeline** (`bootstrap/app.php`):
   - `RequestIdMiddleware` (prepended): Attaches a correlation `request_id` to the request.
   - `throttleApi()`: Applies the `api` rate limiter (300 req/min per authenticated user or IP).
   - `SecurityHeadersMiddleware` (appended): Sets baseline security headers (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, and `Strict-Transport-Security` in production/HTTPS).
   - `DomainEventAuditMiddleware` (appended): Records all mutating HTTP requests (`POST`, `PUT`, `PATCH`, `DELETE`) and all error responses (`status >= 400`) into `domain_events`.
3. **Route-Level Middleware**:
   - `jwt.auth` (`JwtAuthenticate`): Validates RS256 JWTs, checks `DatabaseTokenBlacklist` and user watermarks, loads the active `User`, and binds `InstitutionContext`.
   - `role:...` (`RequireRole`): Enforces role slugs and prevents cross-institution `institution_id` spoofing.
   - `permission:...` (`RequirePermission`): Evaluates scoped permissions via `OrganizationScopeEvaluator`.
   - `idempotency` (`IdempotencyMiddleware`): Deduplicates retried mutating requests.
4. **Exception Handling** (`bootstrap/app.php`):
   - Requests matching `api/*`, `apiPrefix/*`, or `expectsJson()` are rendered as structured JSON via `ApiExceptionHandler::render()`.
5. **Worker / Octane Cleanup** (`AppServiceProvider::boot()`):
   - `app()->terminating()` clears `InstitutionContext` so tenant state never leaks across requests in long-lived workers (Octane/Swoole/FrankenPHP).
   - `Model::preventLazyLoading(! app()->isProduction())` guards against N+1 queries in non-production environments.
