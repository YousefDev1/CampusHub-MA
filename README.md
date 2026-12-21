# Campus Hub (Smart University Services) — Backend API

Laravel 13 REST API for **Project 1: Campus Hub (Smart University Services)** supporting **Student**, **Instructor**, and **Admin** roles.

**Production API:** `https://ma.ro2ya-tech.com/api/v1`

## Modules & Endpoints

- **Member 1 — Authentication & Profiles**: `POST /auth/register`, `POST /auth/login` (RS256 JWT), `POST /auth/refresh`, `POST /auth/logout`, `GET/PUT /users/me`, role middleware (`student`, `instructor`, `admin`), bcrypt hashed passwords.
- **Member 2 — Announcements & Notifications**: `CRUD /announcements`, `GET /announcements?courseId=`, `POST /announcements/{id}/publish`, `POST /announcements/{id}/read`, instructor scope enforcement (courses/department/faculty only), `/notifications`, `/devices`.
- **Member 3 — Timetable & Events**: `GET /timetable`, `CRUD /events`, `POST /events/{id}/rsvp` (`going` / `not_going`).
- **Member 4 — Courses & Materials**: `GET /courses`, `GET/POST/DELETE /courses/{id}/materials`, `GET /courses/{id}/materials/{matId}/download`, 3-step file upload (`/media/upload-init`, `PUT /media/{id}/upload`, `/media/confirm`), search & filter.
- **Member 5 — Grades & Admin**: `GET/POST/PUT /grades` (coursework-only `0–40` for instructors), `POST /grades/{id}/publish`, `POST /grades/{id}/unpublish`, `/admin/dashboard`, `/admin/analytics`, `/admin/users`, `/admin/courses`, `/admin/enrollments`.

## Documentation
- [API Documentation](Docs/API_DOCUMENTATION.md)
- [Test Cases & Verification Report](Docs/TEST_REPORT.md)
- [User Manual](Docs/USER_MANUAL.md)

## Quick Start

```bash
composer install
cp .env.example .env
php artisan key:generate
php artisan migrate:fresh --seed
php artisan test
```

## Demo Accounts (Password: `Password123!`)
- **Admin**: `admin@sgu.edu.eg` (`100001`)
- **Instructor**: `instructor@sgu.edu.eg` (`200001`)
- **Student**: `student@sgu.edu.eg` (`260001`)
