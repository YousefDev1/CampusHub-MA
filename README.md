# CampusHub-MA

**Campus Hub (Smart University Services)** — a full-stack university services platform bringing together announcements, offline-capable weekly timetables, course materials, grades, campus events with RSVP, and role-based administration for **Students**, **Instructors**, and **Administrators**.

## Repository Structure

```text
CampusHub-MA/
├── docs/             # End-to-end documentation per team member (Frontend + Backend + DB)
├── Mobile-Project/   # Laravel 12 REST API Backend (PHP 8.3+, JWT Auth, SQLite/MySQL)
└── SGU-Mobile/       # Android App (Kotlin, Jetpack Compose Material 3, MVVM, Room, Retrofit)
```

## Team Documentation (`docs/`)

- [Architecture & Documentation Index](./docs/README.md)
- [Member 1 — Authentication & Profiles (Team Leader)](./docs/member-1-authentication-and-profiles.md)
- [Member 2 — Announcements & Notifications](./docs/member-2-announcements-and-notifications.md)
- [Member 3 — Timetable & Events](./docs/member-3-timetable-and-events.md)
- [Member 4 — Courses & Materials](./docs/member-4-courses-and-materials.md)
- [Member 5 — Grades & Admin (Testing & Documentation)](./docs/member-5-grades-and-admin.md)

## Core Features

- **Authentication & Profiles:** Registration, JWT login, role-based access (`student`, `instructor`, `admin`), profile & edit profile with validation.
- **Announcements & Notifications:** Faculty/course-filtered announcements feed, detail view, read status, create/edit for instructors & admins, and in-app/local notifications.
- **Timetable & Events:** Weekly class timetable with offline **Room** cache, conflict validation, timetable CRUD, campus events list, event details, and RSVP (`going` / `not going`).
- **Courses & Materials:** Course listings with search & filter, course pages, instructor material uploads (files & links), and in-app/external file viewer & download.
- **Grades & Admin Dashboard:** Student grades inquiry, instructor coursework grade entry, admin management for users (block/unblock), courses (soft delete/restore), enrollments, and statistics.

## Quick Start

### 1. Backend (`Mobile-Project/`)

```bash
cd Mobile-Project
composer install
cp .env.example .env
php artisan key:generate
php artisan migrate --seed
php artisan serve
```

Run backend tests:
```bash
php artisan test
```

### 2. Android App (`SGU-Mobile/`)

Open `SGU-Mobile/` in Android Studio (or run via Gradle):

```bash
cd SGU-Mobile
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
