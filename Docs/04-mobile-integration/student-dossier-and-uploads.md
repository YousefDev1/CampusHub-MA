# Student Dossier & Media Uploads

## 1. Personal Details (`GET/PUT /api/v1/students/{studentId}/personal-details`)

Student personal dossier details are **staff-only** (`jwt.auth` + `role:super_admin,university_admin,student_affairs_staff` required; students receive `403 FORBIDDEN`):

- **Fetch personal details:** `GET /api/v1/students/{studentId}/personal-details`
- **Create or update personal details:** `PUT /api/v1/students/{studentId}/personal-details`

### Supported Fields (`StudentDossierController::upsertPersonalDetails`)

| Category | Fields |
| --- | --- |
| Identity | `national_id` (`string|max:50`), `passport_number` (`string|max:50`), `date_of_birth` (`date`), `gender` (`male\|female`), `nationality` (`string|max:80`) |
| Address & Housing | `governorate` (`string|max:80`), `city` (`string|max:80`), `address` (`string|max:500`), `housing_type` (`campus_dorm\|off_campus\|family`) |
| Emergency Contact | `emergency_contact_name` (`string|max:120`), `emergency_contact_relation` (`string|max:60`), `emergency_contact_phone` (`string|max:40`) |
| Medical & Accessibility | `blood_type` (`string|max:10`), `medical_notes` (`string|max:1000`), `accessibility_needs` (`string|max:500`) |
| Prior Education | `previous_school` (`string|max:160`), `graduation_year` (`integer|1980..2100`), `high_school_score` (`numeric|0..100`), `scholarship_type` (`string|max:80`) |
| **Military Education** | `military_status` (`string|max:40`), `military_education_status` (`not_started\|registered\|passed\|exempted`), `military_education_batch` (`string|max:64`), `military_education_grade` (`string|max:32`), `military_education_certificate_number` (`string|max:80`), `military_education_completed_at` (`date`) |

All fields are `nullable` on `PUT /api/v1/students/{studentId}/personal-details`. If the target student does not exist in the current institution, the endpoint returns `404`.

## 2. Student Documents Archive (Staff-Only)

> **Important:** The Student Digital Document Archive endpoints are **strictly staff-only** (`role:super_admin,university_admin,student_affairs_staff`). Student accounts receive `403 FORBIDDEN` on these routes and must **not** expose them in the student mobile UI:
> - `GET /api/v1/students/{studentId}/documents`
> - `POST /api/v1/students/{studentId}/documents` (`throttle:uploads`)
> - `GET /api/v1/students/{studentId}/documents/{documentId}/download`
> - `PATCH /api/v1/students/{studentId}/documents/{documentId}/status`
> - `DELETE /api/v1/students/{studentId}/documents/{documentId}`

## 3. Media Upload Flow (`/api/v1/media`)

For general user media uploads (avatars, assignment submissions, attachments), use the 3-step media upload flow (`jwt.auth` + `throttle:uploads`):

1. **Initialize upload:** `POST /api/v1/media/upload-init` — Returns a `mediaId` and upload target.
2. **Upload content:** `PUT /api/v1/media/{mediaId}/upload` — Uploads the binary file content.
3. **Confirm upload:** `POST /api/v1/media/confirm` — Finalizes the media record so it can be referenced (e.g., `avatar_media_id` on `PATCH /api/v1/auth/me`).

### Media Retrieval & Deletion
- `GET /api/v1/media/{mediaId}` — Fetch media metadata.
- `GET /api/v1/media/{mediaId}/download` or `POST /api/v1/media/{mediaId}/download-url` — Download or obtain download URL.
- `DELETE /api/v1/media/{mediaId}` — Delete media (ownership enforced in `MediaController`).
