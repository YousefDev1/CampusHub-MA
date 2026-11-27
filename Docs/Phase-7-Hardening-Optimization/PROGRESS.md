# Phase 7 — Progress Tracker

**Phase:** 7 — Hardening, Security Audit, Performance & Documentation  
**Overall Status:** 🔴 Not Started (`0 / 7` Tasks Completed)

---

## Task Checklist

### Task 01 — OWASP Security Audit & Stateless JWT Hardening
- [ ] Complete OWASP API Security Top 10 (2023) checklist across all endpoints
- [ ] Harden `refresh_tokens` (`family_id` rotation, reuse detection, `revoked_reason`) + `security_incidents` table (`2026_07_01_*`)
- [ ] Verify `audit_logs` & `media_files` security indexes + malware scan gate (`clean` before signed URL)
- [ ] Verify `OrganizationScopeEvaluator` (`super_admin`..`student` hierarchical containment) + `AuditRedactor` PII masking
- [ ] Pass cross-tenant (`404`), cross-department (`403`), IDOR, and JWT reuse revocation tests

### Task 02 — Query Optimization, Index Tuning & N+1 Elimination
- [ ] Apply `phase7_performance_indexes` migration across all Phase 1–6 hot query paths
- [ ] Verify `Model::preventLazyLoading(! app()->isProduction())` passes entire test suite with 0 violations
- [ ] Verify cursor pagination (`WHERE conversation_id = ? AND id < ?`) on `messages` & `notifications`
- [ ] Run automated `INFORMATION_SCHEMA` audit verifying zero `FLOAT`/`DOUBLE` for money/grades and proper `RESTRICT`/`CASCADE` FKs

### Task 03 — Database Caching Strategy, Role Dashboards & Offline Sync
- [ ] Implement versioned shared caching (`inst:{id}:...`, `CACHE_STORE=database`) with `Cache::lock` stampede guard & `DB::afterCommit()` invalidation
- [ ] Implement `/me/dashboard`, `/instructor/dashboard`, `/staff/dashboard`, `/admin/dashboard` aggregates
- [ ] Implement `ETag` / `If-None-Match` (`304 Not Modified`) & `GET /api/v1/sync/delta` for Android Room offline display
- [ ] Configure Supervisor + RabbitMQ (`campus_hub.events` topic exchange + DLX/DLQ) queue priorities (`critical`, `notifications`, `media`, `default`)

### Task 04 — Observability, Health Probes & Disaster Recovery
- [ ] Verify `/api/v1/health`, `/api/v1/health/ready` (MySQL, RabbitMQ AMQP, S3, Queue, Reverb), `/api/v1/metrics`
- [ ] Verify structured JSON logging with `request_id` correlation and secret redaction
- [ ] Wire `/outbox-events/dead-letter`, `/outbox-events/{id}/replay`, `/audit-logs/exports`, `/platform-settings*`
- [ ] Execute staging MySQL snapshot + binary-log PITR restore drill & record RTO/RPO

### Task 05 — Load Testing & Concurrency Verification
- [ ] Seed realistic `LoadTestSeeder` dataset (10,000 students, 600 offerings, 45,000 enrollments)
- [ ] Pass PHPUnit parallel concurrency tests (seat lock race, idempotency race, waitlist promotion race, JWT refresh race)
- [ ] Execute k6/Locust scenarios (Normal, Peak Registration, Final-Seat Burst, 10k Fan-Out, Failure Degradation)
- [ ] Record actual measured p50/p95/p99 latency, error rate, and DB/queue metrics in `docs/LOAD_TEST_PLAN.md`

### Task 06 — Production Deployment Checklist & Runbook
- [ ] Finalize Nginx, PHP-FPM 8.3, MySQL 8 (`STRICT_TRANS_TABLES`, InnoDB durability for `jwt_revoked_tokens`/`cache_locks`), RabbitMQ (`rabbitmq.conf` + durable quorum queues/DLQ), Supervisor configs
- [ ] Verify zero-downtime release script (`migrate --force`, `config:cache`, `route:cache`, `queue:restart` + Supervisor reload, smoke tests)
- [ ] Document zero-downtime JWT `kid` key rotation & emergency rollback procedures

### Task 07 — Master 18-Document Suite & OpenAPI Parity
- [ ] Generate & validate all 18 required documents (`README.md` + 17 `docs/*` files)
- [ ] Lint & contract-test `docs/OPENAPI.yaml` (OpenAPI 3.1) against live API Resource outputs
- [ ] Verify Android Retrofit DTO / Jetpack Compose screen parity in `docs/FRONTEND_API_MAPPING.md` & `docs/FRONTEND_BACKEND_GAP_ANALYSIS.md`

---

## Notes & Decisions Log
- **Measured Benchmarks Only:** All throughput/latency numbers in `docs/LOAD_TEST_PLAN.md` must reflect actual executed runs, never estimates.
- **RabbitMQ & JWT Revocation Durability:** RabbitMQ queues use durable definitions (`durable: true`, `campus_hub.dlx`/`dlq` dead-lettering, consumer manual ACKs) and MySQL `jwt_revoked_tokens` + `users.tokens_invalid_before` guarantee active JWT revocations survive worker restarts with zero eviction.

## Blockers
_None._
