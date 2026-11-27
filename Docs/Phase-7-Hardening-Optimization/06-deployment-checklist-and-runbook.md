# Task 06: Production Deployment Checklist, Hardening Config & Runbook

**Module(s):** Infrastructure, DevOps, `Shared/Config`  
**Deliverables:** `docs/DEPLOYMENT.md`, production config baselines (Nginx, PHP-FPM, MySQL 8, RabbitMQ 3.13+, Supervisor), CI/CD release pipeline, rollback & incident runbooks  
**Dependencies:** Tasks 01–05

---

## 1. Objective

Standardize repeatable, zero-downtime production deployments for horizontally scaled stateless Laravel API nodes, Supervisor-managed RabbitMQ queue workers, MySQL 8 transactional/cache storage, S3 private object storage, and Reverb WebSocket workers.

---

## 2. Production Stack Configuration Baselines

### 2.1 Stateless Application Nodes (Nginx + PHP-FPM 8.3)
- **Stateless guarantee:** Zero local user file uploads or local file sessions (`SESSION_DRIVER=array` or unused for stateless API, `FILESYSTEM_DISK=s3_private`, `CACHE_STORE=database`, `QUEUE_CONNECTION=rabbitmq`).
- **Nginx Hardening:**
  - TLS 1.2 / 1.3 only, HSTS (`max-age=31536000; includeSubDomains`), HTTP -> HTTPS redirect.
  - `client_max_body_size 30m` (matching `25 MiB` upload cap + multipart overhead).
  - Deny direct access to `.env`, `.git`, `storage/`, `bootstrap/cache/`.
  - Forward `X-Request-Id` and real client IP via trusted `TrustProxies` configuration.
- **PHP-FPM & OPcache:**
  - `opcache.enable=1`, `opcache.validate_timestamps=0` (cleared on atomic symlink deploy), `opcache.jit=tracing`.
  - `expose_php=Off`, `display_errors=Off`.

### 2.2 MySQL 8.x Tuning Baseline
- `default-storage-engine=InnoDB`
- `character-set-server=utf8mb4`, `collation-server=utf8mb4_unicode_ci`
- `sql_mode=STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION`
- `transaction_isolation=READ-COMMITTED` or `REPEATABLE-READ` (explicitly tested with `SELECT ... FOR UPDATE` lock ordering)
- `innodb_lock_wait_timeout=10` (fail fast rather than piling up PHP-FPM workers)
- `slow_query_log=1`, `long_query_time=0.1` (100ms threshold)
- Least-privilege app DB user (`SELECT, INSERT, UPDATE, DELETE` in normal runtime; `ALTER/CREATE` used only by CI/CD migration job).

### 2.3 RabbitMQ 3.13+ Hardening & Durability
- Declare **Quorum Queues** (or classic mirrored durable queues with `delivery_mode=2` persistent messages) for `critical`, `outbox`, `notifications`, `media`, `default`, `exports` so broker restarts never lose queued events.
- Bind Dead-Letter Exchange `campus_hub.dlx` -> `campus_hub.dlq` on every operational queue and configure Prometheus alerts when `campus_hub.dlq` depth > `0`.
- Export topology JSON (`rabbitmqctl export_definitions`) under version-controlled infra templates; isolate virtual host `/campus_hub` with least-privilege credentials.

### 2.4 Queue Workers & Scheduler (Supervisor)
- Dedicated Supervisor programs (`worker-critical`, `worker-notifications`, `worker-media`, `worker-default`) executing `php artisan queue:work rabbitmq --queue=...` with `stopwaitsecs=60` (graceful shutdown finishing in-flight jobs on SIGTERM) and `php artisan queue:restart` on deploy.
- Dedicated single-leader cron running `* * * * * php artisan schedule:run` (using `onOneServer()` backed by MySQL `cache_locks` so multi-node deployments never duplicate scheduled jobs).

---

## 3. Zero-Downtime Release Checklist

### Pre-Deploy
- [ ] All CI tests (`Unit`, `Feature`, `Concurrency`, `Policy`, `Architecture`, `Pint`, `Larastan level 8`) green on release commit.
- [ ] `APP_ENV=production`, `APP_DEBUG=false`, `LOG_CHANNEL=json`, `LOG_REDACT_SENSITIVE=true`.
- [ ] Secrets (`APP_KEY`, DB credentials, RabbitMQ AMQP credentials, S3 keys, JWT private key in `/run/secrets/` or KMS) verified outside repo.
- [ ] Database migrations reviewed for online safety (no accidental destructive `DROP` on live data; backup snapshot taken prior to schema changes).

### Deploy Sequence
1. Build release artifact (`composer install --no-dev --optimize-autoloader --classmap-authoritative`).
2. Run migrations: `php artisan migrate --force` (backward-compatible schema changes first).
3. Cache framework artifacts: `php artisan config:cache`, `php artisan route:cache`, `php artisan event:cache`.
4. Atomically swap `current` release symlink & reload PHP-FPM (`SIGUSR2`).
5. Gracefully restart Supervisor RabbitMQ workers (`php artisan queue:restart` / `supervisorctl restart campus-hub-workers:*`) and Reverb WebSocket server.
6. Run automated smoke tests against `/api/v1/health`, `/api/v1/health/ready`, and authenticated read endpoint.

---

## 4. JWT Key Rotation & Rollback Runbook

### 4.1 Zero-Downtime JWT Signing Key Rotation
1. Generate new RSA keypair (`kid = key-2026-02`).
2. Deploy public key of `key-2026-02` alongside existing `key-2026-01` in `config('jwt.keys')` (active `kid` still `key-2026-01`) so all nodes recognize both keys.
3. Switch `JWT_KEY_ID=key-2026-02` on all nodes; newly issued 15-min access tokens sign with `key-2026-02`.
4. Wait `> 20` minutes (access TTL + leeway), then remove `key-2026-01` from `config('jwt.keys')`. Zero active users logged out!

### 4.2 Emergency Rollback
1. If smoke tests or error-rate alerts spike post-deploy: immediately repoint `current` symlink to previous release, reload PHP-FPM, and issue `php artisan queue:restart`.
2. Only run `php artisan migrate:rollback --step=1` if the migration caused schema incompatibility AND rollback will not delete newly committed customer rows (otherwise push a forward-fix migration).
