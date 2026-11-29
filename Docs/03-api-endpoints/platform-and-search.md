# Platform & Search Endpoints

All paths are relative to `/api/v1`. Unless marked **Public**, all endpoints require `jwt.auth`.

## Health & Settings

| Method | Path | Auth / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/health` | Public | Liveness probe (`{ "status": "ok" }`) |
| `GET` | `/health/ready` | Public | Readiness probe checking `database` and `cache` (`200` or `503`) |
| `GET` | `/platform/settings` | Public (returns `is_public = true` only when unauthenticated) | List platform settings |
| `GET` | `/system-settings` | `jwt.auth` | List system settings |
| `PUT` | `/system-settings/{key}` | `jwt.auth`, `role:super_admin,university_admin` | Update a system setting |
| `PUT` | `/platform/settings/{key}` | `jwt.auth`, `role:super_admin,university_admin` | Update a platform setting |

## Dashboards

| Method | Path | Role Restriction | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/me/dashboard` | Any authenticated user | Personal/student dashboard summary |
| `GET` | `/instructor/dashboard` | `super_admin`, `university_admin`, `campus_admin`, `faculty_admin`, `department_head`, `registrar`, `instructor`, `teaching_assistant`, `academic_advisor` | Instructor dashboard summary |
| `GET` | `/staff/dashboard` | `super_admin`, `university_admin`, `campus_admin`, `faculty_admin`, `department_head`, `registrar`, `student_affairs_staff`, `support_agent`, `finance_officer`, `academic_advisor`, `staff`, `advisor` | Staff dashboard summary |
| `GET` | `/admin/dashboard` | `super_admin`, `university_admin`, `campus_admin` | Admin dashboard summary |

## Observability & Administration

All endpoints below require `jwt.auth` and `role:super_admin,university_admin`.

| Method | Path | Middleware | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/analytics` | `role:super_admin,university_admin` | Platform analytics summary |
| `GET` | `/metrics` | `role:super_admin,university_admin` | System/application metrics |
| `GET` | `/audit-logs` | `role:super_admin,university_admin` | Query audit logs |
| `POST` | `/audit-logs` | `role:super_admin,university_admin`, `throttle:uploads` | Record an audit log entry |
| `GET` | `/outbox-events/dead-letter` | `role:super_admin,university_admin` | List dead-lettered outbox events |
| `POST` | `/outbox-events/{eventId}/replay` | `role:super_admin,university_admin` | Replay a dead-lettered outbox event |
| `GET` | `/security/incidents` | `role:super_admin,university_admin` | List security incidents |

## Sync & Global Search

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/sync/delta` | `jwt.auth` | Fetch incremental delta sync payload for mobile clients |
| `GET` | `/search` | `jwt.auth` | Tenant-scoped global search across campus entities |

## Media

All media endpoints require `jwt.auth`; ownership is enforced in `MediaController`.

| Method | Path | Middleware | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/media/upload-init` | `jwt.auth`, `throttle:uploads` | Initialize a media upload |
| `PUT` | `/media/{mediaId}/upload` | `jwt.auth`, `throttle:uploads` | Upload media binary content |
| `POST` | `/media/confirm` | `jwt.auth`, `throttle:uploads` | Confirm and finalize a media upload |
| `GET` | `/media/{mediaId}` | `jwt.auth` | Get media metadata |
| `GET` | `/media/{mediaId}/download` | `jwt.auth` | Download media file |
| `POST` | `/media/{mediaId}/download-url` | `jwt.auth` | Generate/fetch media download URL |
| `DELETE` | `/media/{mediaId}` | `jwt.auth` | Delete a media file |
