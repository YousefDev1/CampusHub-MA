# Campus Hub — Test Cases & Verification Report

## Automated Test Suites
| Suite | Command | Result |
| --- | --- | --- |
| **Backend PHPUnit** | `php artisan test` | **PASS** (7 tests, 84 assertions) |
| **Android Unit Tests** | `.\gradlew.bat testDebugUnitTest --no-daemon` | **PASS** (21 tests) |
| **Production Live E2E & Negative Validation** | `deploy_and_audit_live.py` against `https://ma.ro2ya-tech.com/api/v1` | **PASS** (All positive + negative validation cases verified) |

## Feature & Validation Matrix
| Module | Test Case | Expected Result | Status |
| --- | --- | --- | --- |
| **M1 Auth** | Register with short password (`123`) or invalid email | HTTP `422` validation error | PASS |
| **M1 Auth** | Login with valid credentials (Student/Instructor/Admin) | HTTP `200` + RS256 JWT + `/users/me` | PASS |
| **M1 Auth** | Login with wrong password | HTTP `401` unauthorized | PASS |
| **M1 Profile** | `PUT /users/me` updates profile fields | HTTP `200`, reflected in `/users/me` | PASS |
| **M2 Announcements** | Create bilingual course announcement + publish | HTTP `201` + `200`, `author_name` returned, notifications dispatched | PASS |
| **M2 Announcements** | Filter `GET /announcements?courseId=CS101` & mark read | Filtered list + `is_read: true` | PASS |
| **M2 Announcements** | Student attempts `POST /announcements` | HTTP `403` forbidden (role middleware) | PASS |
| **M3 Timetable** | `GET /timetable` + Room offline cache on Android | Weekly slots returned & cached offline | PASS |
| **M3 Events** | Create event with `ends_at <= starts_at` | HTTP `422` validation error | PASS |
| **M3 Events** | RSVP `going` then `not_going` | HTTP `201` then `200`, count updates | PASS |
| **M4 Courses** | Instructor 1 vs Instructor 2 `GET /courses` | Strictly scoped (`CS101/CS201/SE310` vs `AI101/BIS210`) | PASS |
| **M4 Materials** | Add material with neither file nor valid URL | HTTP `422` validation error | PASS |
| **M4 Materials** | Add material with valid `external_url` link | HTTP `201`, persisted & returned in list | PASS |
| **M5 Grades** | Instructor enters Coursework (`36/40`) + Final (`56/60`) | Total `92/100 (A)` saved & visible to student | PASS |
| **M5 Grades** | Instructor enters invalid Coursework (`55 > 40`) | HTTP `422` validation error | PASS |
| **M5 Admin** | Duplicate course code via `POST /admin/courses` | HTTP `422` validation error | PASS |
| **M5 Admin** | Student attempts `GET /admin/users` | HTTP `403` forbidden | PASS |
| **M5 Admin** | Admin dashboard KPIs & Users/Courses/Enrollments CRUD | HTTP `200`/`201`, zero ULIDs in mobile UI | PASS |
