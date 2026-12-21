# Campus Hub (Smart University Services) — Backend API

Laravel REST API for **Project 1: Campus Hub (Smart University Services)** supporting **Student**, **Instructor**, and **Admin** roles.

## Implemented Scope (Strictly Per Project Specification)

- **Member 1 — Authentication & Profiles**: `POST /api/v1/auth/register`, `POST /api/v1/auth/login` (JWT), `POST /api/v1/auth/refresh`, `POST /api/v1/auth/logout`, `GET/PUT /api/v1/users/me` (`GET/PATCH /api/v1/auth/me`), role middleware (`student`, `instructor`, `admin`).
- **Member 2 — Announcements & Notifications**: CRUD `/api/v1/announcements`, filter by `courseId` / `facultyId` / `q`, read status (`POST /api/v1/announcements/{id}/read`), in-app & push notifications (`/api/v1/notifications`, `/api/v1/devices`).
- **Member 3 — Timetable & Events**: `GET /api/v1/timetable` (`GET /api/v1/class-sessions`), CRUD `/api/v1/events`, `POST /api/v1/events/{id}/rsvp` (`going` / `not_going`), `GET /api/v1/me/events`.
- **Member 4 — Courses & Materials**: `GET /api/v1/courses`, `/api/v1/courses/{id}/materials`, file upload (`/api/v1/media/*`), search & filter (`/api/v1/search`, `/api/v1/courses?q=`).
- **Member 5 — Grades & Admin**: `GET/POST/PUT /api/v1/grades`, `POST /api/v1/grades/{id}/publish`, `/api/v1/admin/dashboard`, `/api/v1/analytics`, `/api/v1/admin/users`, `/api/v1/admin/courses`, `/api/v1/admin/enrollments`.

## Quick Start

```bash
composer install
cp .env.example .env
php artisan key:generate
php artisan migrate:fresh --seed
php artisan test
```

## Demo Accounts (Password: `Password123!`)

- **Admin**: `admin@sgu.edu.eg` (code: `100001`)
- **Instructor**: `instructor@sgu.edu.eg` (code: `200001`)
- **Student**: `student@sgu.edu.eg` (code: `260001`)
