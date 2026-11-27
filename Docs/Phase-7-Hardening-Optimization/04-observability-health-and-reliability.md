# Task 04: Observability, Health Probes, Outbox Reliability & Disaster Recovery

**Module(s):** `Reporting`, `Shared/Logging`, `Shared/Observability`  
**Endpoints:**  
- `GET /api/v1/health`  
- `GET /api/v1/health/ready`  
- `GET /api/v1/metrics`  
- `GET /api/v1/audit-logs`  
- `GET /api/v1/audit-logs/{auditLogId}`  
- `POST /api/v1/audit-logs/exports`  
- `GET /api/v1/platform-settings`  
- `PUT /api/v1/platform-settings/{settingKey}`  
- `GET /api/v1/outbox-events/dead-letter`  
- `POST /api/v1/outbox-events/{eventId}/replay`  
- `GET /api/v1/security/incidents`  
- `POST /api/v1/security/tokens/revoke-user/{userId}`

**Dependencies:** Phase 0 Tasks 01 & 04, Phase 1 Task 05

---

## 1. Objective

Make Campus Hub production-observable, diagnosable without exposing secrets, resilient to downstream push/realtime outages via transactional `outbox_events` dead-letter inspection & RabbitMQ `DLX`/`DLQ` replay, and recoverable via tested MySQL backup & Point-in-Time Recovery (PITR) and RabbitMQ durable queue definitions procedures.

---

## 2. Database & Retention Standards

1. **`audit_logs` Retention & Partitioning Readiness:**
   - Append-only (`updated_at = null`, `updating`/`deleting` blocked).
   - Document range partitioning plan by `created_at` (quarterly/monthly partitions) once `audit_logs` exceeds 10M rows, keeping `(institution_id, created_at, id)` in any future partition key.
2. **`outbox_events` & `idempotency_keys` Pruning:**
   - Scheduled daily Artisan commands:
     - `campus:prune-idempotency-keys` deletes rows where `expires_at < now('UTC')` in chunks of `5000`.
     - `campus:prune-outbox-events` archives/prunes `published_at < now('UTC')->subDays(30)` (preserving `failed_at` dead-letter events until manually resolved/replayed).

---

## 3. Health Probes, Structured Logging & Metrics

### 3.1 Health & Deep Readiness Probes
- **`GET /api/v1/health` (Liveness):** Returns `200 OK` if PHP-FPM/worker process can boot Laravel; zero external DB/RabbitMQ calls so load balancer doesn't falsely drop nodes during momentary broker blips.
- **`GET /api/v1/health/ready` (Readiness):** Protected by `X-Health-Token` or internal IP allowlist in production; verifies:
  1. **MySQL 8:** `SELECT 1` + query latency (`ms`).
  2. **RabbitMQ:** AMQP connection/channel heartbeat + durable exchanges (`campus_hub.events`, `campus_hub.dlx`) + DLQ depth check.
  3. **Object Storage:** private disk / S3 bucket existence probe.
  4. **Queue Lag:** checks RabbitMQ queue depth (`critical`, `notifications`, `campus_hub.dlq`) via RabbitMQ Management API / AMQP declare passive.
  5. **WebSocket/Reverb:** TCP/HTTP health ping to broadcasting server.
  - Returns `200 OK` if all critical dependencies are up, or `503 SERVICE_UNAVAILABLE` if MySQL or RabbitMQ is down.

### 3.2 Structured JSON Logging (`RedactSensitiveDataTap`)
Every log line emitted to stdout/stderr (for container/ELK/Loki ingestion) is single-line JSON:
```json
{
  "timestamp": "2026-11-27T01:45:00.123456Z",
  "level": "INFO",
  "message": "Enrollment confirmed",
  "request_id": "01J9XREQ000000000000000001",
  "user_id": "01J9XUSR000000000000000001",
  "institution_id": "01J9XINS000000000000000001",
  "http_method": "POST",
  "path": "/api/v1/course-offerings/01J9XOFF.../enrollments",
  "duration_ms": 42.18,
  "db_queries": 7
}
```
**Strict Redaction Rule:** Keys matching `/password|token|secret|authorization|cookie|cvv|card|pin|otp|private_key|push_token/i` and `Bearer ...` substrings are replaced with `"[REDACTED]"` automatically before formatting.

### 3.3 Prometheus Metrics (`GET /api/v1/metrics`)
Guarded by Prometheus scraper bearer token / internal CIDR:
- `campus_hub_http_requests_total{method, route, status}`
- `campus_hub_http_request_duration_seconds` histogram (p50/p95/p99 tracking)
- `campus_hub_db_query_duration_seconds` & `campus_hub_lazy_loading_violations_total`
- `campus_hub_queue_depth{queue}` & `campus_hub_failed_jobs_total`
- `campus_hub_outbox_pending_count` & `campus_hub_outbox_dead_letter_count`
- `campus_hub_cache_hits_total` / `campus_hub_cache_misses_total`

---

## 4. Operations Services & Endpoints

### 4.1 `OutboxReplayService` (`GET /outbox-events/dead-letter`, `POST /outbox-events/{eventId}/replay`)
- Lists `OutboxEvent::deadLettered()` (`failed_at IS NOT NULL`) with `last_error` & `attempts`.
- `replay()`: inside `DB::transaction()`, resets `failed_at = null`, `attempts = 0`, `available_at = now('UTC')`, writes `AuditLog` (`outbox.event_replayed`), and dispatches `PublishOutboxEventsJob` post-commit.

### 4.2 `AuditLogExportService` (`POST /audit-logs/exports`)
- Validates filter criteria (`from`, `to`, `action`), enqueues `ExportAuditLogsJob` (`202 Accepted`), generates redacted CSV/JSON in `private` disk (`media_files`), and notifies requesting admin with authorized download link (5-min TTL).

---

## 5. Form Requests, Resources & Policies

- **`UpdatePlatformSettingRequest`**: validates `settingKey` against `PlatformSettingKey` enum and validates `value` against per-key typed schema (`timezone` -> valid IANA timezone, `max_credits_per_term` -> integer `1..40`, `self_registration_enabled` -> boolean).
- **`ExportAuditLogsRequest`**: `from` (`required|date`), `to` (`required|date|after_or_equal:from`, max 90-day span), `format` (`in:csv,json`).
- **`OutboxEventResource` & `PlatformSettingResource`**: ULID `id`, UTC ISO 8601 timestamps, never exposes raw secrets.
- **`ObservabilityPolicy`**: `/metrics` & `/outbox-events/*` restricted strictly to `super_admin` (or internal Ops token); `/audit-logs*`, `/platform-settings*`, and `/security/*` require `university_admin` or `super_admin` within `institution_id`.

---

## 6. Backup & Point-in-Time Recovery (PITR) Runbook (`docs/BACKUP_AND_RECOVERY.md`)

1. **MySQL 8 Automated Backups:**
   - Daily physical snapshot / `mysqldump --single-transaction --routines --triggers --master-data=2` encrypted with AES-256 and uploaded to geo-redundant S3 bucket.
   - Binary logging (`binlog_format = ROW`, `binlog_expire_logs_seconds = 604800` — 7 days) enabled for **Point-in-Time Recovery (PITR)**.
2. **Object Storage (S3 Private Bucket):** Versioning enabled + cross-region replication for student documents, submissions, and media.
3. **Target Objectives (to confirm with university stakeholders per §31):**
   - Engineering baseline target: **RPO <= 5 minutes** (via MySQL binary logs), **RTO <= 60 minutes**.
4. **Quarterly Restore Drill Procedure:**
   - Restore latest snapshot + replay binary logs up to target timestamp into an isolated staging MySQL instance; run integrity verification (`ROW_COUNT` checks + `php artisan test --group=smoke` + transcript checksum audit); record measured actual duration in restore drill log.
