# Task 01 — Laravel Environment, Configuration & Packages

> **Phase:** 0 — Project Foundation & Scaffolding  
> **Dependencies:** Clean Laravel 13 skeleton (`composer.json`, `bootstrap/app.php`, PHP `^8.3`, MySQL 8.x, RabbitMQ 3.13+ / 4.x)  
> **Estimated Effort:** 0.5 day

---

## 1. Objective

Configure the Laravel 13 application skeleton for a stateless, MySQL 8 + RabbitMQ Modular Monolith exposing `/api/v1`, install required security/JWT/AMQP/OpenAPI/static-analysis packages, configure structured JSON logging with PII redaction, and expose `/api/v1/health` and `/api/v1/health/ready` endpoints.

---

## 2. Package Installation & `composer.json`

Install required packages via Composer:

```bash
composer require lcobucci/jwt:^5.3
composer require vladimir-yuldashev/laravel-queue-rabbitmq:^14.0
composer require dedoc/scramble:^0.12
composer require --dev larastan/larastan:^3.0
```

### Package Rationale
| Package | Type | Purpose |
| :--- | :--- | :--- |
| `lcobucci/jwt` | Runtime | Cryptographically strict RS256/HS256 JWT issuance and claim validation (`iss`, `aud`, `sub`, `jti`, `iat`, `nbf`, `exp`) without session state |
| `vladimir-yuldashev/laravel-queue-rabbitmq` | Runtime | Native Laravel AMQP 0-9-1 queue driver connecting to RabbitMQ exchanges, durable queues, and Dead-Letter Exchanges (`DLX`/`DLQ`) |
| `dedoc/scramble` | Runtime | Automated OpenAPI 3.1 schema generation from Laravel Form Requests and API Resources (`docs/OPENAPI.yaml`) |
| `larastan/larastan` | Dev | PHPStan static analysis for Laravel (enforces type safety, prevents unsafe property access and untyped arrays) |
| `laravel/pint` | Dev (installed) | PSR-12 / Laravel preset code formatting |

Ensure `composer.json` PSR-4 autoloading includes `App\\Modules\\` and `App\\Shared\\` (already covered by `"App\\": "app/"`).

---

## 3. Environment & Laravel Configuration Files

### 3.1 `.env.example` Required Keys
Update `.env.example` with production-safe defaults:

```dotenv
APP_NAME="Campus Hub API"
APP_ENV=local
APP_KEY=
APP_DEBUG=false
APP_URL=http://localhost:8000
APP_TIMEZONE=UTC

LOG_CHANNEL=json
LOG_LEVEL=info
LOG_REDACT_SENSITIVE=true

DB_CONNECTION=mysql
DB_HOST=127.0.0.1
DB_PORT=3306
DB_DATABASE=campus_hub
DB_USERNAME=campus_hub_app
DB_PASSWORD=
DB_CHARSET=utf8mb4
DB_COLLATION=utf8mb4_unicode_ci

# RabbitMQ (AMQP 0-9-1 Message & Queue Broker)
RABBITMQ_HOST=127.0.0.1
RABBITMQ_PORT=5672
RABBITMQ_USER=campus_hub
RABBITMQ_PASSWORD=
RABBITMQ_VHOST=/campus_hub
RABBITMQ_EXCHANGE_NAME=campus_hub.events
RABBITMQ_EXCHANGE_TYPE=topic
RABBITMQ_DLX_EXCHANGE=campus_hub.dlx
RABBITMQ_MANAGEMENT_URL=http://127.0.0.1:15672

# Shared Cache & Queue (Zero Redis)
CACHE_STORE=database
QUEUE_CONNECTION=rabbitmq
SESSION_DRIVER=array
BROADCAST_CONNECTION=reverb

FILESYSTEM_DISK=private
AWS_ACCESS_KEY_ID=
AWS_SECRET_ACCESS_KEY=
AWS_DEFAULT_REGION=us-east-1
AWS_BUCKET=
AWS_ENDPOINT=
AWS_USE_PATH_STYLE_ENDPOINT=false

# Stateless JWT Configuration
JWT_ALGO=RS256
JWT_PRIVATE_KEY_PATH=storage/keys/jwt-private.pem
JWT_PUBLIC_KEY_PATH=storage/keys/jwt-public.pem
JWT_KEY_ID=key-2026-01
JWT_SECRET=
JWT_ISSUER="${APP_URL}"
JWT_AUDIENCE=campus-hub-mobile
JWT_ACCESS_TTL_SECONDS=900
JWT_REFRESH_TTL_SECONDS=1209600
JWT_LEEWAY_SECONDS=5

# Campus Hub Operational Defaults
CAMPUS_HUB_IDEMPOTENCY_TTL_HOURS=24
CAMPUS_HUB_OUTBOX_BATCH_SIZE=100
CAMPUS_HUB_SIGNED_URL_TTL_SECONDS=300
CAMPUS_HUB_SELF_REGISTRATION_ENABLED=false
```

### 3.2 `config/database.php` (MySQL 8 Strict Mode)
Configure the `mysql` connection with strict transactional defaults:
- `charset => 'utf8mb4'`
- `collation => 'utf8mb4_unicode_ci'`
- `engine => 'InnoDB'`
- `strict => true` (enables `STRICT_TRANS_TABLES`, `NO_ZERO_IN_DATE`, `NO_ZERO_DATE`, `ERROR_FOR_DIVISION_BY_ZERO`, `NO_ENGINE_SUBSTITUTION`)
- `timezone => '+00:00'` (all DB timestamps stored and retrieved in UTC)
- `options => [PDO::ATTR_EMULATE_PREPARES => false, PDO::ATTR_STRINGIFY_FETCHES => false]` (ensures native MySQL prepared statements and accurate numeric/decimal handling)

### 3.3 `config/filesystems.php`
Add dedicated `private` and `s3_private` disks:
- `'private'` (local development): `driver => 'local'`, `root => storage_path('app/private')`, `visibility => 'private'`, `serve => false`, `throw => true`.
- `'s3_private'` (production): `driver => 's3'`, `visibility => 'private'`, `throw => true`.
- Never expose `public` disk URLs for student documents, submissions, or chat attachments.

### 3.4 `config/campus_hub.php`
Create `config/campus_hub.php` centralizing cross-module operational constants:

```php
<?php

return [
    'api_prefix' => 'api/v1',
    'default_per_page' => 20,
    'max_per_page' => 100,
    'idempotency' => [
        'ttl_hours' => (int) env('CAMPUS_HUB_IDEMPOTENCY_TTL_HOURS', 24),
        'header' => 'Idempotency-Key',
        'max_key_length' => 128,
    ],
    'outbox' => [
        'batch_size' => (int) env('CAMPUS_HUB_OUTBOX_BATCH_SIZE', 100),
        'max_attempts' => 5,
        'backoff_seconds' => [10, 30, 120, 600, 1800],
    ],
    'media' => [
        'disk' => env('FILESYSTEM_DISK', 'private'),
        'signed_url_ttl_seconds' => (int) env('CAMPUS_HUB_SIGNED_URL_TTL_SECONDS', 300),
        'max_upload_bytes' => 25 * 1024 * 1024, // 25 MiB
    ],
    'auth' => [
        'self_registration_enabled' => (bool) env('CAMPUS_HUB_SELF_REGISTRATION_ENABLED', false),
        'password_algo' => PASSWORD_ARGON2ID,
    ],
];
```

### 3.5 `config/logging.php` (Structured JSON & PII Redaction)
Add a `json` Monolog channel using `JsonFormatter` and a custom Monolog tap (`App\Shared\Logging\RedactSensitiveDataTap`) that:
- Injects `request_id`, `user_public_id`, and `institution_public_id` from request context into every log record.
- Recursively redacts keys matching `/password|token|secret|authorization|cookie|cvv|card|pin|otp|private_key/i` with `"[REDACTED]"`.
- Masks Bearer tokens in arbitrary log messages (`Bearer [A-Za-z0-9\-_\.]+` -> `Bearer [REDACTED]`).

### 3.6 `bootstrap/app.php` & `routes/api.php`
Update `bootstrap/app.php`:
- Register API routes from `routes/api.php` with prefix `api/v1` (via `then:` or `apiPrefix: 'api/v1'`).
- Register global API middleware stack: `AssignRequestId`, `ForceJsonResponse`, `SecurityHeaders`.
- Register middleware aliases: `jwt.auth`, `institution.context`, `idempotent`, `permission`.
- Configure `withExceptions(...)` to delegate all `/api/*` exceptions to `App\Shared\Exceptions\ApiExceptionHandler`.

---

## 4. Database Migration Details

Task 01 does not add new custom domain tables; it verifies Laravel's built-in system migrations work with MySQL 8 `utf8mb4` + InnoDB:

| Existing Migration | Tables | Modifications Required in Phase 0 |
| :--- | :--- | :--- |
| `0001_01_01_000001_create_cache_table.php` | `cache`, `cache_locks` | Verify InnoDB & `utf8mb4`; primary shared store for `CACHE_STORE=database`, versioned cache keys, distributed locks, and rate limits across stateless API nodes |
| `0001_01_01_000002_create_jobs_table.php` | `jobs`, `job_batches`, `failed_jobs` | Verify `failed_jobs` uses `uuid` unique index; used for Laravel job batching and failed-job fallback alongside RabbitMQ DLQ |
| `0001_01_01_000000_create_users_table.php` | `users`, `password_reset_tokens`, `sessions` | **Keep untouched in Phase 0** (or drop `sessions` since API is stateless); `users` is fully replaced in **Phase 1** |

---

## 5. Model Details

No custom domain models are created in Task 01. The existing `App\Models\User` skeleton remains a temporary placeholder until Phase 1 moves it to `App\Modules\Identity\Domain\Models\User`.

---

## 6. Service Methods (Health & Readiness Probe)

### `App\Modules\Reporting\Application\Services\HealthCheckService`

#### Method: `liveness(): array`
1. Read `config('app.name')`, `config('app.env')`, and current UTC timestamp (`now('UTC')->toIso8601ZuluString()`).
2. Return `['status' => 'ok', 'service' => config('app.name'), 'timestamp' => ...]`.

#### Method: `readiness(): array`
1. Initialize `$checks = []` and `$healthy = true`.
2. **MySQL check:** Run `DB::connection()->selectOne('SELECT 1 AS ok')` inside `try/catch`; measure latency in milliseconds. On exception, set `database => ['status' => 'down']` and `$healthy = false` (log internal error without exposing DSN/credentials in HTTP response).
3. **RabbitMQ broker check:** Open/verify AMQP channel heartbeat (`AMQPStreamConnection` / `Queue::connection('rabbitmq')`) inside `try/catch`; measure latency in ms. On exception, set `rabbitmq => ['status' => 'down']` and `$healthy = false`.
4. **Storage check:** Verify `Storage::disk(config('campus_hub.media.disk'))->exists('.healthcheck')` or directory writability check without writing sensitive data. On exception, set `storage => ['status' => 'down']` and `$healthy = false`.
5. **Queue & DLQ check:** Confirm RabbitMQ durable exchange `campus_hub.events` and `campus_hub.dlx` are reachable.
6. Return `['healthy' => $healthy, 'checks' => $checks]`.

---

## 7. Form Request Validation Rules

### `GET /api/v1/health` and `GET /api/v1/health/ready`
- **Form Request:** `App\Modules\Reporting\Http\Requests\HealthCheckRequest` (extends `BaseFormRequest`).
- `authorize(): bool` -> returns `true` (public probe endpoints).
- `rules(): array` -> returns `[]` (no query or body parameters accepted; unexpected parameters are ignored).

---

## 8. API Resource Response Shapes

### `App\Modules\Reporting\Http\Resources\HealthResource`

#### `GET /api/v1/health` (`200 OK`)
```json
{
  "data": {
    "status": "ok",
    "service": "Campus Hub API",
    "version": "1.0.0"
  },
  "meta": {
    "request_id": "01JXXXXXXXXXXXXXXXXXXXXXXX",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```

#### `GET /api/v1/health/ready` (`200 OK` when healthy, `503 Service Unavailable` when degraded)
```json
{
  "data": {
    "status": "ready",
    "checks": {
      "database": { "status": "up", "latency_ms": 1.42 },
      "rabbitmq": { "status": "up", "latency_ms": 1.18 },
      "storage": { "status": "up" }
    }
  },
  "meta": {
    "request_id": "01JXXXXXXXXXXXXXXXXXXXXXXX",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```

---

## 9. Policy Authorization Rules

- `GET /api/v1/health` and `GET /api/v1/health/ready` are unauthenticated infrastructure probes protected by dedicated IP rate limiting (`throttle:health` — 60 req/min per IP) and NEVER leak DB hostnames, credentials, stack traces, or environment variables.
- When `APP_ENV=production`, `health/ready` returns only `{ "status": "up" | "down" }` per dependency without latency or diagnostic strings unless an internal `X-Health-Token` header matches `config('campus_hub.health_token')`.

---

## 10. Error Codes & Edge Cases

| HTTP Status | Error Code | Trigger | Handling |
| :--- | :--- | :--- | :--- |
| `503` | `SERVICE_UNAVAILABLE` | MySQL, RabbitMQ, or private storage disk fails readiness check | Return standard error envelope with `details.checks` showing `"down"` (no credentials/traces) |
| `429` | `RATE_LIMIT_EXCEEDED` | Probe endpoint abused (> 60/min/IP) | Return standard `429` envelope with `Retry-After` header |

### Edge Cases
1. **RabbitMQ unreachable during boot:** `HealthCheckService::readiness()` catches `AMQPIOException`/`Exception` cleanly and returns `503` instead of crashing with an unhandled `500` HTML error page (while transactional `outbox_events` keep accumulating safely in MySQL until RabbitMQ recovers).
2. **MySQL emulated prepares disabled:** Verify `DECIMAL` columns and `BIGINT` values return exact expected types in PHPUnit without float precision loss.
3. **Production debug guard:** `AppServiceProvider::boot()` enforces `Model::shouldBeStrict(! app()->isProduction())` (preventing lazy loading / N+1 queries, silently discarded attributes, and missing attribute access in local/testing environments).
