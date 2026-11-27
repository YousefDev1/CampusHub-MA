# Task 05: Load Testing & Concurrency Verification Plan

**Module(s):** All Modules (`Enrollment`, `Grades`, `Scheduling`, `Messaging`, `Communications`)  
**Deliverables:** k6 / Locust Load Test Suite (`tests/Load/`), Concurrency Proof Test Suite (`tests/Concurrency/`), `docs/LOAD_TEST_PLAN.md`  
**Dependencies:** Tasks 01–04

---

## 1. Objective

Provide an executable, reproducible load-testing and concurrency-verification suite measuring actual latency (`p50`, `p95`, `p99`), error rates, DB connection saturation, query execution plans, and RabbitMQ queue lag/throughput under realistic university peak workloads.

> **Honesty Rule (§20 & §30):** Never claim a throughput or latency metric as achieved without attached benchmark evidence executed against a production-like dataset. All targets below are **engineering SLO targets to verify via measured test runs**.

---

## 2. Seeded Benchmark Dataset Specification (`LoadTestSeeder`)

Before executing k6/Locust scenarios, seed a deterministic staging database reflecting real institutional volume:
- `1` primary Institution (`3` Campuses, `10` Faculties, `30` Departments, `50` Programs)
- `10,000` Students (`users` + `students` + `profiles`), `400` Instructors/TAs, `100` Staff/Admins
- `300` Catalog Courses, `600` Course Offerings in active term, `1,200` Sections
- `45,000` Historical & Active Enrollments, `60,000` Attendance Records
- `50,000` Notifications, `2,000` Conversations with `100,000` Messages

---

## 3. Target Engineering SLOs (To Measure & Verify)

| Endpoint / Workload | Target p95 | Target p99 | Max Error Rate | Integrity Invariant |
|---|---|---|---|---|
| `GET /me/dashboard` (cached / cold) | `< 300 ms` | `< 500 ms` | `< 0.1%` | Zero unpublished grades leaked |
| `GET /me/timetable`, `GET /announcements`, `GET /courses` | `< 250 ms` | `< 450 ms` | `< 0.1%` | Zero N+1 queries |
| `POST /course-offerings/{id}/enrollments` (transactional write) | `< 500 ms` | `< 900 ms` | `< 0.5%` (excl. expected `409 CAPACITY_REACHED`) | **0 over-enrollments** (`enrolled_count <= capacity`) |
| `GET /conversations/{id}/messages?cursor=...` | `< 200 ms` | `< 350 ms` | `< 0.1%` | Constant latency at page 1 vs page 1000 |
| `POST /conversations/{id}/messages` | `< 350 ms` | `< 600 ms` | `< 0.1%` | **0 duplicate messages** on retries |
| Queued Announcement Fan-Out (`10,000` users) | Drain `< 60 s` | — | `0` lost events | Each user gets exactly `1` notification |

---

## 4. Load Test Scenarios (`tests/Load/k6/*.js`)

1. **Scenario A — Normal Academic Day (30 min, 150 VUs):**
   - Mix: `35%` `/me/dashboard`, `20%` `/me/timetable`, `15%` `/announcements`, `15%` `/me/notifications`, `10%` `/conversations/{id}/messages`, `5%` writes (assignment submission, mark read, chat send).
2. **Scenario B — Peak Registration Rush (15 min, 500 VUs):**
   - Mix: `50%` `/course-offerings`, `35%` `POST /course-offerings/{id}/enrollments` (with unique `Idempotency-Key`s + `10%` intentional retries with identical `Idempotency-Key`), `15%` `DELETE /enrollments/{id}`.
   - Assert invariant post-run: `SELECT COUNT(*) FROM course_offerings WHERE enrolled_count > capacity` MUST equal `0`!
3. **Scenario C — Final-Seat Contention Burst (100 simultaneous VUs hitting 1 offering with `capacity = 10`):**
   - Assert strictly **10** `201 Created`, **90** `409 CAPACITY_REACHED` (or waitlisted if enabled), `0` MySQL deadlocks causing unhandled `500`s.
4. **Scenario D — Bulk Announcement + Grade Publication Fan-Out (10,000 recipients):**
   - Publish university-wide announcement & publish 500-student offering gradebook concurrently; measure RabbitMQ queue drain rate, consumer ack latency, DLQ count, and DB write IOPS.
5. **Scenario E — Dependency Failure Degradation:**
   - Simulate FCM push endpoint timeout (5s) or WebSocket broker offline; verify core enrollment, grading, and `in_app` writes continue succeeding within SLO without DB corruption.

---

## 5. Automated PHPUnit Concurrency Proof Tests (`tests/Concurrency/`)

Run in CI on every release candidate using real parallel MySQL connections (`RunsConcurrentClosures`):
1. `SeatReservationRaceTest`: 10 parallel processes compete for `capacity = 2` -> asserts `2` enrolled, `8` `CAPACITY_REACHED`, `enrolled_count === 2`.
2. `EnrollmentIdempotencyRaceTest`: 5 parallel requests with identical `Idempotency-Key` -> asserts `1` created row, `1` `201` + replay/in-progress handling, `0` duplicate enrollments.
3. `EventWaitlistPromotionRaceTest`: parallel drop + cancel -> deterministic lowest-position waitlist promotion with zero capacity drift.
4. `RefreshTokenRotationRaceTest`: 2 parallel refresh requests with same token -> 1 succeeds, 1 detects reuse & revokes family.

---

## 6. Benchmark Report Template (`docs/LOAD_TEST_PLAN.md`)

Every executed run records:
- Git SHA, server CPU/RAM, MySQL `innodb_buffer_pool_size`, PHP-FPM `pm.max_children`, RabbitMQ memory/disk alarm thresholds & prefetch, Supervisor worker count
- Table of observed `p50` / `p95` / `p99` / `RPS` / `error%` per endpoint
- MySQL slow query log summary & queue drain latency
- Identified bottlenecks and configuration tuning applied
