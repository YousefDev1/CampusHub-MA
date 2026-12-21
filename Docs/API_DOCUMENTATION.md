# Campus Hub — API Documentation (v1)

**Base URL (Production):** `https://ma.ro2ya-tech.com/api/v1`  
**Auth Scheme:** RS256 JWT (`Authorization: Bearer <access_token>`)  
**Response Envelope:** `{ "data": ..., "meta": ... }` on success, `{ "error": { "code": "...", "message": "...", "details": ... } }` on failure.

---

## Member 1 — Authentication & Profiles
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/auth/register` | Public | Register a new student account (`name`, `email`, `password` min 8, optional `name_ar`, `phone`). |
| `POST` | `/auth/login` | Public | Authenticate with `email` (or `user_code`) + `password`; returns RS256 `access_token` & `refresh_token`. |
| `POST` | `/auth/refresh` | Public | Rotate expired access token using `refresh_token`. |
| `POST` | `/auth/logout` | Auth | Revoke current JWT session. |
| `GET` | `/users/me` | Auth | Fetch authenticated user's profile, role, and student academic summary. |
| `PUT` / `PATCH` | `/users/me` | Auth | Update profile (`name`, `name_ar`, `phone`, `bio`, `preferred_locale`, `avatar_media_id`). |

## Member 2 — Announcements & Notifications
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/announcements` | Auth | List announcements; supports `?courseId=`, `?facultyId=`, `?priority=`, `?q=`. Instructors see only institution-wide + their own faculty/department/course/authored announcements. |
| `GET` | `/announcements/{id}` | Auth | View announcement details with `is_read` status. |
| `POST` | `/announcements` | Instructor / Admin | Create announcement (`title`, `body`, optional `title_ar`, `body_ar`, `scope`, `course_offering_id`, `department_id`, `faculty_id`, `priority`). Instructors are strictly restricted to their own courses, department, or faculty (`403 FORBIDDEN_SCOPE` otherwise). |
| `PUT` / `PATCH` | `/announcements/{id}` | Instructor / Admin | Edit announcement (instructors edit their own; admins edit any). |
| `DELETE` | `/announcements/{id}` | Instructor / Admin | Delete announcement. |
| `POST` | `/announcements/{id}/publish` | Instructor / Admin | Publish announcement & fan-out targeted in-app/push notifications. |
| `POST` | `/announcements/{id}/pin` | Admin | Toggle pinned status. |
| `POST` | `/announcements/{id}/read` | Auth | Mark announcement as read for current user. |
| `GET` | `/notifications` | Auth | List in-app notifications (`unread-count`, `read`, `read-all`, `DELETE`). |
| `POST` | `/devices` | Auth | Register FCM device token for push notifications. |

## Member 3 — Timetable & Events
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/timetable` | Auth | Weekly class timetable slots (scoped per student enrollments or instructor assignments; cached offline in Room on Android). |
| `GET` | `/events` | Auth | List campus events with `is_registered` & `registered_count`. |
| `GET` | `/events/{id}` | Auth | View event details. |
| `POST` | `/events` | Instructor / Admin | Create event (`title`, `starts_at`, optional `ends_at` after `starts_at`, `location`, `capacity`). |
| `PUT` / `PATCH` | `/events/{id}` | Instructor / Admin | Update event. |
| `DELETE` | `/events/{id}` | Instructor / Admin | Delete event. |
| `POST` | `/events/{id}/rsvp` | Auth | RSVP with `{ "status": "going" \| "not_going" }`. |

## Member 4 — Courses & Materials
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/courses` | Auth | List courses (strictly scoped to assigned offerings for Instructors; supports `?q=`). |
| `GET` | `/courses/{id}` | Auth | View course details. |
| `GET` | `/courses/{id}/materials` | Auth | List course materials (files and external links; supports `?q=`). |
| `POST` | `/courses/{id}/materials` | Instructor / Admin | Upload/attach material (`title`, plus `media_file_id` or `external_url`). |
| `GET` | `/courses/{id}/materials/{matId}/download` | Auth | Get signed download URL or external link. |
| `DELETE` | `/courses/{id}/materials/{matId}` | Instructor / Admin | Delete course material. |
| `POST` | `/media/upload-init` / `PUT /media/{id}/upload` / `POST /media/confirm` | Auth | 3-step file upload pipeline for materials & avatars. |
| `GET` | `/offerings/{id}/roster` | Instructor / Admin | Enrolled student roster for an offering. |
| `GET` | `/faculties` & `/departments` | Auth | List faculties/departments (scoped to the instructor's own faculty/department for Instructors). |
| `GET` | `/search` | Auth | Search courses & announcements (`?q=`). |

## Member 5 — Grades & Admin
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/grades` | Auth | Students see published grades; Instructors see grades for their assigned offerings; Admins see all. Includes `coursework_score` (`/40`), `final_score` (`/60`), `total_score` (`/100`), `letter_grade`, `grade_points`. |
| `POST` | `/grades` | Instructor / Admin | Record/update grade (`enrollment_id`, `course_offering_id`, `student_id`, `coursework_score`, `status`: `draft`/`published`). Instructors can only set `coursework_score` (`0–40`); sending `final_score` returns `403 FINAL_SCORE_RESTRICTED`. Admins may also set `final_score` (`0–60`). |
| `PUT` | `/grades/{id}` | Instructor / Admin | Update grade fields/status (same instructor coursework-only restriction applies). |
| `POST` | `/grades/{id}/publish` | Instructor / Admin | Publish draft grade & recalculate student GPA. |
| `POST` | `/grades/{id}/unpublish` | Instructor / Admin | Move a published grade back to `draft` (hides from student & recalculates GPA). |
| `GET` | `/admin/dashboard` & `/admin/analytics` | Admin | System statistics (users, courses, enrollments, published announcements, events). |
| `GET/POST/PUT/DELETE` | `/admin/users` | Admin | Manage users, suspend/activate status, & assign roles (`POST /admin/users/{id}/roles`). |
| `GET/POST/PUT/DELETE` | `/admin/courses` | Admin | Manage & soft-archive university courses. |
| `GET/POST/DELETE` | `/admin/enrollments` | Admin | Manage student course enrollments (blocks removal if student already has grades). |
