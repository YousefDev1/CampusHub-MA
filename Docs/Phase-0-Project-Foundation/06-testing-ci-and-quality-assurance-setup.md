# Task 06 — Testing, Static Analysis & CI Setup

> **Phase:** 0 — Project Foundation & Scaffolding  
> **Dependencies:** Tasks 01–05  
> **Estimated Effort:** 0.5 day

---

## 1. Objective

Establish the automated testing, architecture enforcement, static analysis, code formatting, and CI verification pipeline so every subsequent Phase (1–8) is verified against real MySQL 8 transactional semantics (`InnoDB`, `SELECT ... FOR UPDATE`), RabbitMQ queue dispatch, strict PHPStan rules, and zero-skip quality gates.

---

## 2. Database & Environment Testing Configuration

### 2.1 `phpunit.xml`
Configure dedicated test suites and MySQL 8 + RabbitMQ test environment variables (avoiding SQLite behavioral mismatches with `FOR UPDATE`, `CHECK` constraints, `JSON`, `FULLTEXT`, and `DECIMAL` strict mode):

```xml
<testsuites>
    <testsuite name="Unit">
        <directory>tests/Unit</directory>
        <directory>app/Modules/*/Tests/Unit</directory>
    </testsuite>
    <testsuite name="Feature">
        <directory>tests/Feature</directory>
        <directory>app/Modules/*/Tests/Feature</directory>
    </testsuite>
    <testsuite name="Architecture">
        <directory>tests/Architecture</directory>
    </testsuite>
</testsuites>

<php>
    <env name="APP_ENV" value="testing"/>
    <env name="APP_DEBUG" value="true"/>
    <env name="DB_CONNECTION" value="mysql"/>
    <env name="DB_HOST" value="127.0.0.1"/>
    <env name="DB_PORT" value="3306"/>
    <env name="DB_DATABASE" value="campus_hub_test"/>
    <env name="CACHE_STORE" value="array"/>
    <env name="QUEUE_CONNECTION" value="sync"/>
    <env name="FILESYSTEM_DISK" value="private"/>
</php>
```

> **Concurrency Test Rule:** Tests validating `SELECT ... FOR UPDATE`, `SKIP LOCKED`, or database deadlocks MUST use explicit committed transactions or parallel PHP processes (`DatabaseTransactions` cannot simulate cross-connection lock contention; use `RefreshDatabase` / `DatabaseTruncation` for concurrency test classes).

---

## 3. Model & Factory Conventions (`tests/Support`)

### 3.1 `tests/ApiTestCase.php`
Base test class providing deterministic helpers across Phases 1–7:
- **`actingAsJwt(User $user, ?array $extraClaims = null): static`**: issues real RS256 access token via `JwtTokenService` and sets `Authorization: Bearer <jwt>` + `Accept: application/json` headers (so tests actually exercise `JwtAuthenticate` + `SetInstitutionContext`!).
- **`actingAsRole(string $roleCode, array $scope = []): User`**: creates institution/user/role assignment and authenticates via JWT.
- **`withIdempotencyKey(?string $key = null): static`**: attaches `Idempotency-Key: <ULID>`.
- **Envelope Assertions:**
  - `assertSuccessEnvelope(TestResponse $res, int $status = 200)`
  - `assertCreatedEnvelope(TestResponse $res)`
  - `assertPaginatedEnvelope(TestResponse $res)`
  - `assertCursorPaginatedEnvelope(TestResponse $res)`
  - `assertErrorEnvelope(TestResponse $res, int $status, string $errorCode)`
  - `assertValidationError(TestResponse $res, string ...$fields)`

### 3.2 `tests/Support/InteractsWithOutbox.php` & `RunsConcurrentClosures.php`
- `assertOutboxRecorded(string $eventType, string $aggregateId)`: verifies outbox row created atomically.
- `assertAuditRecorded(string $action, string $subjectType, string $subjectId)`: verifies redacted audit row exists.
- `runConcurrently(array $callables)`: spawns parallel worker processes against MySQL test DB to assert deterministic seat/capacity/idempotency locking.

---

## 4. Automated Architecture Tests (`tests/Architecture/`)

Every PR and Phase gate executes structural tests protecting Modular Monolith quality:

1. **`ModuleBoundaryTest.php`**:
   - Modules under `app/Modules/<A>` MUST NOT directly import `App\Modules\<B>\Domain\Models\*` (cross-module communication uses `App\Shared\Contracts\*` or `OutboxEvent`).
   - `App\Shared\*` MUST NOT import anything from `App\Modules\*`.
2. **`ControllerHygieneTest.php`**:
   - Zero controller methods call `$request->validate(...)` or `Validator::make(...)` inline (100% `BaseFormRequest` subclasses).
   - Zero controller methods directly import `DB::table(...)` or return raw Eloquent `Model`/`Collection` instances.
   - Zero route definitions in `routes.php` use closures (ensures `php artisan route:cache` compatibility).
3. **`ModelDisciplineTest.php`**:
   - Every model in `app/Modules/*/Domain/Models/` defines `$fillable` (never `$guarded = []`) and `casts()`.
   - Tenant-scoped models implement `ScopedToInstitution`.
   - API-addressable models implement `HasPublicId`.
4. **`DatabaseSchemaAuditTest.php`**:
   - Runs `INFORMATION_SCHEMA` check after migrations: zero `FLOAT`/`DOUBLE` columns for grades/money; all migrations define reversible `down()` methods.

---

## 5. Static Analysis & Formatting (`phpstan.neon` & `pint.json`)

### 5.1 `phpstan.neon` (Larastan Level 8)
```neon
includes:
    - vendor/larastan/larastan/extension.neon

parameters:
    paths:
        - app/Shared
        - app/Modules
    level: 8
    checkOctaneCompatibility: true
    noUnnecessaryCollectionCall: true
```

### 5.2 `pint.json`
- Preset: `laravel`
- Enforced strict rules: `declare_strict_types: false` (or `true` consistently across `app/Shared` & `app/Modules`), `ordered_imports`, `no_unused_imports`, `strict_comparison`.

### 5.3 Composer Scripts (`composer.json`)
```json
"scripts": {
    "lint": "pint --test",
    "lint:fix": "pint",
    "analyse": "phpstan analyse --memory-limit=1G",
    "test": "php artisan test",
    "check": [
        "@lint",
        "@analyse",
        "@test"
    ]
}
```

---

## 6. GitHub Actions CI Pipeline (`.github/workflows/ci.yml`)

1. **Services:** MySQL `8.4` (`utf8mb4_unicode_ci`, database `campus_hub_test`) + RabbitMQ `3.13-management` (AMQP port `5672`).
2. **Steps:**
   - Checkout + PHP `8.3` setup (`bcmath`, `pdo_mysql`, `sockets`, `openssl`, `mbstring`).
   - `composer install --no-interaction --prefer-dist`
   - Generate ephemeral test RSA JWT keys (`php artisan campus:jwt-keys`).
   - `php artisan migrate:fresh --force` && `php artisan migrate:rollback --force` && `php artisan migrate --force` (verifies clean reversible migrations!).
   - `./vendor/bin/pint --test`
   - `./vendor/bin/phpstan analyse`
   - `php artisan test` (Unit + Feature + Architecture)
   - `php artisan route:cache` && `php artisan config:cache` (verifies zero closure routes or unserializable closures in config).

---

## 7. Form Requests, Resources & Policies (Task 06 Baseline)

- Task 06 adds no runtime HTTP endpoints. It validates that Phase 0's `/api/v1/health`, `/api/v1/health/ready`, and `/api/v1/platform/settings` endpoints pass:
  - Feature envelope tests (`200`, `401`, `403`, `429`, `503`).
  - Redaction tests confirming zero secrets/tokens/DB DSNs appear in logs or JSON error responses.
  - Architecture tests confirming zero controller validation or raw model leakage.

---

## 8. Error Codes & Edge Cases

| Check / Edge Case | Expected Verification |
| :--- | :--- |
| Migration rollback failure | CI step `migrate:fresh` -> `migrate:rollback` -> `migrate` fails immediately if any migration omits `down()` or violates FK drop order |
| N+1 lazy loading violation | `Model::preventLazyLoading(true)` throws `LazyLoadingViolationException` in PHPUnit |
| Unbounded query / missing pagination | Architecture & Feature tests reject endpoints returning raw unpaginated arrays for collections |
| `route:cache` closure error | CI runs `php artisan route:cache` to catch accidental route closures |
