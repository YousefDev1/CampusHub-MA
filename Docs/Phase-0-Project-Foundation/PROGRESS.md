# Phase 0 — Progress Tracker

**Phase:** 0 — Project Foundation & Scaffolding  
**Overall Status:** 🔴 Not Started (`0 / 8` Tasks Completed)

---

## Task Checklist

### Task 00 — Stage 0: Repository & Android Frontend Discovery
- [ ] Inspect Android repository Retrofit services, Kotlin DTOs, Room entities, and Compose navigation (if present)
- [ ] Verify Android OkHttp `TokenAuthenticator` mutex design for stateless JWT refresh rotation
- [ ] Create `docs/FRONTEND_BACKEND_GAP_ANALYSIS.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/ARCHITECTURE_DECISIONS.md` (ADRs), and `docs/ASSUMPTIONS.md`
- [ ] Create baseline `docs/ERD.md` and `docs/DATA_DICTIONARY.md`

### Task 01 — Laravel Environment, Configuration & Packages
- [ ] Install `lcobucci/jwt:^5.3`, `vladimir-yuldashev/laravel-queue-rabbitmq:^14.0`, `dedoc/scramble:^0.12`, and `--dev larastan/larastan:^3.0`
- [ ] Document all environment keys in `.env.example` (MySQL 8, RabbitMQ AMQP, `CACHE_STORE=database`, `private` disk, RS256 JWT, Campus Hub defaults)
- [ ] Configure `config/database.php` for MySQL 8 (`utf8mb4`, `utf8mb4_unicode_ci`, `InnoDB`, `strict: true`, `timezone: '+00:00'`, `ATTR_EMULATE_PREPARES => false`)
- [ ] Configure `config/filesystems.php` with private local disk (`private`) and `s3_private`
- [ ] Create `config/campus_hub.php` operational constants
- [ ] Configure structured JSON logging + `RedactSensitiveDataTap` in `config/logging.php`
- [ ] Configure `bootstrap/app.php` (`/api/v1` prefix, global middleware, exception delegation)
- [ ] Implement `HealthCheckService`, `HealthCheckRequest`, `HealthResource`, `HealthController` (`GET /health`, `GET /health/ready`)
- [ ] Enforce `Model::shouldBeStrict(! app()->isProduction())` in `AppServiceProvider`

### Task 02 — Modular Monolith Structure & Module Boundaries
- [ ] Create all 19 module directories under `app/Modules/` (`Identity`, `Organization`, `Academic`, `Enrollment`, `Scheduling`, `Learning`, `Attendance`, `Grades`, `Announcements`, `Notifications`, `Events`, `StudentAffairs`, `Support`, `Messaging`, `Community`, `Library`, `Finance`, `Files`, `Reporting`)
- [ ] Create `app/Shared/` kernel directories (`Auth`, `Contracts`, `Enums`, `Exceptions`, `Http`, `Logging`, `Policies`, `Support`, `Traits`)
- [ ] Implement `App\Shared\Providers\ModuleServiceProvider` base class
- [ ] Register active module providers in `bootstrap/providers.php`
- [ ] Define `app/Shared/Contracts/*` cross-module interfaces (`AuditLoggerInterface`, `OutboxDispatcherInterface`, `IdempotencyStoreInterface`, `InstitutionContextInterface`, `PermissionEvaluatorInterface`, `FileStorageInterface`)

### Task 03 — Shared Traits, Base Classes, Middleware & API Envelopes
- [ ] Implement traits: `HasPublicId`, `ScopedToInstitution` (fail-closed `InstitutionScope` + `scopeForInstitution`), `HasActiveScope`, `HasRoleScope`
- [ ] Implement `StateMachine` base class + `Money` & `GradeScore` BCMath value objects
- [ ] Implement `BaseApiController`, `BaseFormRequest` (fail-closed + allowlisted sort/pagination), `BaseResource` (UTC ISO 8601 + decimal formatting), `BasePolicy` (hierarchical org scope helper)
- [ ] Implement `ApiResponse` envelope helpers (`success`, `created`, `accepted`, `noContent`, `paginated`, `cursorPaginated`, `error`)
- [ ] Implement middleware: `AssignRequestId`, `ForceJsonResponse`, `SecurityHeaders`, `SetInstitutionContext`
- [ ] Implement `ApiExceptionHandler` mapping domain & framework exceptions to standard error envelopes

### Task 04 — Shared Infrastructure Tables & Core Services
- [ ] Create migration & model for `idempotency_keys` + `IdempotencyService` + `IdempotencyMiddleware`
- [ ] Create migration & model for `outbox_events` + `OutboxService` + `PublishOutboxEventsJob` (`SKIP LOCKED`)
- [ ] Create migration & model for `audit_logs` (immutable append-only) + `AuditLogService` + `AuditRedactor`
- [ ] Create migration & model for `platform_settings` + `PlatformSettingService` + `GET /api/v1/platform/settings`
- [ ] Create migration & model for `media_files` (private disk metadata, checksum, scan status)

### Task 05 — Stateless JWT Architecture & Security Scaffolding
- [ ] Create `config/jwt.php` (`RS256`, `kid` rotation map, 15m access TTL, 14d refresh TTL)
- [ ] Create `php artisan campus:jwt-keys` command and gitignore `storage/keys/*.pem`
- [ ] Create `jwt_revoked_tokens` migration and implement `JwtClaims`, `JwtTokenService` (`lcobucci/jwt`), and `DatabaseTokenBlacklist` (JTI + `user_invalid_before` watermark)
- [ ] Implement `JwtAuthenticate` middleware
- [ ] Register named rate limiters (`health`, `login`, `password-reset`, `token-refresh`, `api`, `search`, `messaging`)

### Task 06 — Testing, Static Analysis & CI Setup
- [ ] Configure `phpunit.xml` for MySQL 8 test DB + modular test discovery
- [ ] Implement `tests/ApiTestCase.php` (`actingAsJwt`, `actingAsRole`, envelope assertions) + concurrency helpers
- [ ] Write Architecture Tests (`ModuleBoundaryTest`, `ControllerHygieneTest`, `ModelDisciplineTest`, `DatabaseSchemaAuditTest`)
- [ ] Configure `phpstan.neon` (Larastan level 8) and `pint.json` + Composer `check` script
- [ ] Create `.github/workflows/ci.yml` verifying migrations, Pint, Larastan, PHPUnit, and `route:cache`

### Task 07 — Files, Media & Search Endpoints
- [ ] Implement `MediaUploadService`, `ScanUploadedMediaJob`, `MediaFilePolicy`, `MediaFileResource`, `UploadMediaRequest`
- [ ] Wire `POST /api/v1/media`, `GET /api/v1/media/{mediaId}`, `DELETE /api/v1/media/{mediaId}`, `POST /api/v1/media/{mediaId}/download-url` (with `finfo` MIME sniffing & signed URLs)
- [ ] Implement `UnifiedSearchService`, `UnifiedSearchRequest`, and wire `GET /api/v1/search?q=...&types=...` (with `throttle:search` and scope/permission filtering)

---

## Notes & Decisions Log
- **JWT Library & Broker:** Standardized on `lcobucci/jwt` (`^5.3`) with asymmetric `RS256` keys + `kid` rotation + `DatabaseTokenBlacklist` (`jwt_revoked_tokens`) + `refresh_tokens` family rotation (superseding Sanctum/Redis), paired with **RabbitMQ** (`QUEUE_CONNECTION=rabbitmq`) and shared MySQL database cache (`CACHE_STORE=database`).
- **Phase 0 -> Phase 1 FK Order:** Foreign keys from `audit_logs`, `platform_settings`, `idempotency_keys`, and `media_files` referencing `institutions` and `users` are linked once Phase 1 creates `institutions` and `users` so `migrate:fresh` runs deterministically.

## Blockers
_None._
