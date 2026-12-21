# Campus Hub — Test Cases & Verification Report

## Automated Test Suites
| Suite | Command | Result |
| --- | --- | --- |
| **Backend PHPUnit** | `php artisan test` | **PASS** (7 tests, 85 assertions) |
| **Android Unit Tests** | `.\gradlew.bat testDebugUnitTest --no-daemon` | **PASS** (All unit tests passing, 0 errors) |
| **Production Live E2E** | Verified directly against `https://ma.ro2ya-tech.com/api/v1` | **PASS** (All 5 modules + negative/authorization cases verified) |

## Feature & Validation Matrix
| Module | Test Case | Expected Result | Status |
| --- | --- | --- | --- |
| **M1 Auth** | Register with short password (`123`) or invalid email | HTTP `422` validation error | PASS |
| **M1 Auth** | Login with valid credentials (Student/Instructor/Admin) | HTTP `200` + RS256 JWT + `/users/me` | PASS |
| **M1 Auth** | Login with wrong password | HTTP `401` unauthorized | PASS |
| **M1 Profile** | `PUT /users/me` updates profile fields | HTTP `200`, reflected in `/users/me` | PASS |
| **M2 Announcements** | Instructor creates announcement for own course/department/faculty | HTTP `201` + targeted notification fan-out | PASS |
| **M2 Announcements** | Instructor attempts `scope=university` or another faculty | HTTP `403 FORBIDDEN_SCOPE` | PASS |
| **M2 Announcements** | Instructor `GET /faculties` & `GET /departments` | Strictly scoped to instructor's own faculty/department | PASS |
| **M2 Announcements** | Student attempts `POST /announcements` | HTTP `403` forbidden (role middleware) | PASS |
| **M3 Timetable** | `GET /timetable` + Room offline cache (`timetable_slots`) | Weekly slots returned & available offline on Android | PASS |
| **M3 Events** | Full `CRUD /events` (`POST`, `GET`, `PUT`, `DELETE`) | HTTP `201`/`200`, persisted cleanly | PASS |
| **M3 Events** | `POST /events/{id}/rsvp` (`going` then `not_going`) | HTTP `201` then `200`, attendance count updates | PASS |
| **M4 Courses** | Instructor `GET /courses` + Student `GET /courses?q=CS101` | Scoped courses & search results returned | PASS |
| **M4 Materials** | 3-step file upload (`upload-init` → `PUT` → `confirm`) + attach + download URL + delete | HTTP `201`/`200`, signed URL works in-app & externally | PASS |
| **M4 Materials** | External link material (`external_url`) + invalid empty material | `201` for valid URL, `422` for empty | PASS |
| **M5 Grades** | Instructor enters Coursework (`0–40`) only | HTTP `201`/`200`, existing `final_score` preserved | PASS |
| **M5 Grades** | Instructor attempts to send `final_score` | HTTP `403 FINAL_SCORE_RESTRICTED` | PASS |
| **M5 Grades** | `POST /grades/{id}/unpublish` then `POST /grades/{id}/publish` | Status toggles `published ↔ draft`, GPA recalculated | PASS |
| **M5 Admin** | `GET /admin/dashboard` & `/admin/analytics` KPI queries | HTTP `200`, live counts (52 users, 12 courses, 60 enrollments) | PASS |
| **M5 Admin** | `/admin/users` & `/admin/courses` CRUD + Student `GET /admin/users` | `200`/`201` for Admin, `403` for Student | PASS |
