# Complete API Integration Report — SGU Android <-> Campus Hub Laravel API (190 Routes)

**Date:** 2026-11-29 | **Android Build:** `1.0.0-beta.36` | **Backend:** Laravel `^13.17`, PHP `^8.3`  
**Live Base URL:** `https://ro2ya-tech.com/api/v1`

## 1. Live Production Non-Destructive Verification (2026-11-29)
- `GET /health` -> `200 OK` (`0.829s`, `TLS=0`), `{"status":"ok"}` — **PASSED**
- `GET /health/ready` -> `200 OK` (`1.180s`, `TLS=0`), `{"status":"ok","checks":{"database":"ok","cache":"ok"}}` — **PASSED**
- `GET /platform/settings` -> `200 OK`, returns public settings array — **PASSED**
- `GET /auth/me` (no token) -> `401 Unauthorized` (`0.354s`), standard `UNAUTHENTICATED` JSON error envelope — **PASSED**
- `POST /auth/login` (`{}`) -> `422 Unprocessable Entity` (`0.317s`), standard `VALIDATION_ERROR` JSON envelope — **PASSED**

## 2. Laravel FormRequest Field-by-Field Audit
- **87 / 87** Laravel `FormRequest` classes inspected (`app/Modules/*/Http/Requests/*Request.php`).
- All student, instructor, staff, auth, dossier, chat, media, community, library, finance, and service required fields matched Kotlin `@Serializable` request DTOs. Only 2 admin-setup fields (`StoreGradingSchemeRequest.scale`, `StoreTermRequest.academic_year_id`) are web-admin-only and intentionally omitted from mobile creation forms.

## 3. Complete Per-Endpoint Contract & Live Matrix (190 Routes)

| # | Method | Path (`/api/v1/...`) | Static Contract Audit | Live API Status |
|---:|---|---|---|---|
| 1 | `GET` | `/health` | PASSED | PASSED (200 OK) |
| 2 | `GET` | `/health/ready` | PASSED | PASSED (200 OK) |
| 3 | `GET` | `/platform/settings` | PASSED | PASSED (200 OK) |
| 4 | `POST` | `/auth/login` | PASSED | PARTIAL (401/422 verified; auth BLOCKED) |
| 5 | `POST` | `/auth/2fa/login` | PASSED | BLOCKED (No staging auth) |
| 6 | `POST` | `/auth/register` | PASSED | BLOCKED (No staging auth) |
| 7 | `POST` | `/auth/refresh` | PASSED | BLOCKED (No staging auth) |
| 8 | `POST` | `/auth/forgot-password` | PASSED | BLOCKED (No staging auth) |
| 9 | `POST` | `/auth/verify-otp` | PASSED | BLOCKED (No staging auth) |
| 10 | `POST` | `/auth/reset-password` | PASSED | BLOCKED (No staging auth) |
| 11 | `POST` | `/webhooks/payments/{provider}` | N/A (Alias/Server) | N/A (Server Webhook) |
| 12 | `GET` | `/search` | PASSED | BLOCKED (No staging auth) |
| 13 | `POST` | `/media/upload-init` | PASSED | BLOCKED (No staging auth) |
| 14 | `PUT` | `/media/{mediaId}/upload` | PASSED | BLOCKED (No staging auth) |
| 15 | `POST` | `/media/confirm` | PASSED | BLOCKED (No staging auth) |
| 16 | `GET` | `/media/{mediaId}` | PASSED | BLOCKED (No staging auth) |
| 17 | `GET` | `/media/{mediaId}/download` | PASSED | BLOCKED (No staging auth) |
| 18 | `POST` | `/media/{mediaId}/download-url` | PASSED | BLOCKED (No staging auth) |
| 19 | `DELETE` | `/media/{mediaId}` | PASSED | BLOCKED (No staging auth) |
| 20 | `POST` | `/auth/logout` | PASSED | BLOCKED (No staging auth) |
| 21 | `POST` | `/auth/logout-all` | PASSED | BLOCKED (No staging auth) |
| 22 | `GET` | `/auth/me` | PASSED | PARTIAL (401/422 verified; auth BLOCKED) |
| 23 | `GET` | `/me/academic-profile` | PASSED | BLOCKED (No staging auth) |
| 24 | `GET` | `/me/personal-details` | PASSED | BLOCKED (No staging auth) |
| 25 | `PUT` | `/me/personal-details` | PASSED | BLOCKED (No staging auth) |
| 26 | `GET` | `/students/{studentId}/documents` | PASSED | BLOCKED (No staging auth) |
| 27 | `POST` | `/students/{studentId}/documents` | PASSED | BLOCKED (No staging auth) |
| 28 | `GET` | `/students/{studentId}/documents/{documentId}/download` | PASSED | BLOCKED (No staging auth) |
| 29 | `PATCH` | `/students/{studentId}/documents/{documentId}/status` | PASSED | BLOCKED (No staging auth) |
| 30 | `DELETE` | `/students/{studentId}/documents/{documentId}` | PASSED | BLOCKED (No staging auth) |
| 31 | `PATCH` | `/auth/me` | PASSED | BLOCKED (No staging auth) |
| 32 | `POST` | `/auth/change-password` | PASSED | BLOCKED (No staging auth) |
| 33 | `GET` | `/auth/sessions` | PASSED | BLOCKED (No staging auth) |
| 34 | `DELETE` | `/auth/sessions/{sessionId}` | PASSED | BLOCKED (No staging auth) |
| 35 | `GET` | `/auth/2fa` | PASSED | BLOCKED (No staging auth) |
| 36 | `POST` | `/auth/2fa` | PASSED | BLOCKED (No staging auth) |
| 37 | `POST` | `/auth/2fa/setup` | PASSED | BLOCKED (No staging auth) |
| 38 | `POST` | `/auth/2fa/verify` | PASSED | BLOCKED (No staging auth) |
| 39 | `POST` | `/auth/2fa/disable` | PASSED | BLOCKED (No staging auth) |
| 40 | `PUT` | `/auth/privacy` | PASSED | BLOCKED (No staging auth) |
| 41 | `POST` | `/auth/export-data` | PASSED | BLOCKED (No staging auth) |
| 42 | `POST` | `/auth/deactivate` | PASSED | BLOCKED (No staging auth) |
| 43 | `POST` | `/institutions` | N/A (Alias/Server) | BLOCKED (No staging auth) |
| 44 | `POST` | `/users/{user}/roles` | PASSED | BLOCKED (No staging auth) |
| 45 | `GET` | `/roles` | PASSED | BLOCKED (No staging auth) |
| 46 | `GET` | `/roles/matrix` | PASSED | BLOCKED (No staging auth) |
| 47 | `PUT` | `/roles/{role}/permissions` | PASSED | BLOCKED (No staging auth) |
| 48 | `GET` | `/permissions` | PASSED | BLOCKED (No staging auth) |
| 49 | `GET` | `/departments/contacts` | PASSED | BLOCKED (No staging auth) |
| 50 | `GET` | `/courses/{course}/materials` | PASSED | BLOCKED (No staging auth) |
| 51 | `POST` | `/courses/{course}/materials` | PASSED | BLOCKED (No staging auth) |
| 52 | `GET` | `/courses/{course}/materials/{material}/download` | PASSED | BLOCKED (No staging auth) |
| 53 | `DELETE` | `/courses/{course}/materials/{material}` | PASSED | BLOCKED (No staging auth) |
| 54 | `GET` | `/offerings/{offering}/roster` | PASSED | BLOCKED (No staging auth) |
| 55 | `GET` | `/course-sections` | PASSED | BLOCKED (No staging auth) |
| 56 | `GET` | `/offerings/{course}/materials` | PASSED | BLOCKED (No staging auth) |
| 57 | `POST` | `/offerings/{course}/materials` | PASSED | BLOCKED (No staging auth) |
| 58 | `GET` | `/enrollments` | PASSED | BLOCKED (No staging auth) |
| 59 | `POST` | `/enrollments` | PASSED | BLOCKED (No staging auth) |
| 60 | `DELETE` | `/enrollments/{id}` | PASSED | BLOCKED (No staging auth) |
| 61 | `GET` | `/class-sessions` | PASSED | BLOCKED (No staging auth) |
| 62 | `POST` | `/class-sessions` | PASSED | BLOCKED (No staging auth) |
| 63 | `GET` | `/exam-sessions` | PASSED | BLOCKED (No staging auth) |
| 64 | `POST` | `/exam-sessions` | PASSED | BLOCKED (No staging auth) |
| 65 | `GET` | `/grades` | PASSED | BLOCKED (No staging auth) |
| 66 | `POST` | `/grades` | PASSED | BLOCKED (No staging auth) |
| 67 | `POST` | `/grades/batch` | PASSED | BLOCKED (No staging auth) |
| 68 | `PUT` | `/grades/{grade}` | PASSED | BLOCKED (No staging auth) |
| 69 | `POST` | `/grades/{grade}/publish` | PASSED | BLOCKED (No staging auth) |
| 70 | `POST` | `/grades/{grade}/amendments` | PASSED | BLOCKED (No staging auth) |
| 71 | `GET` | `/assignments` | PASSED | BLOCKED (No staging auth) |
| 72 | `POST` | `/assignments` | PASSED | BLOCKED (No staging auth) |
| 73 | `GET` | `/assignments/{assignment}` | PASSED | BLOCKED (No staging auth) |
| 74 | `GET` | `/assignments/{assignment}/submissions` | PASSED | BLOCKED (No staging auth) |
| 75 | `POST` | `/assignments/{assignment}/submit` | PASSED | BLOCKED (No staging auth) |
| 76 | `POST` | `/assignments/{assignment}/submissions/{submission}/grade` | PASSED | BLOCKED (No staging auth) |
| 77 | `GET` | `/attendance` | PASSED | BLOCKED (No staging auth) |
| 78 | `POST` | `/attendance` | PASSED | BLOCKED (No staging auth) |
| 79 | `POST` | `/attendance/sessions` | PASSED | BLOCKED (No staging auth) |
| 80 | `GET` | `/attendance/excuses` | PASSED | BLOCKED (No staging auth) |
| 81 | `POST` | `/attendance/excuses` | PASSED | BLOCKED (No staging auth) |
| 82 | `POST` | `/attendance/excuses/{excuse}/approve` | PASSED | BLOCKED (No staging auth) |
| 83 | `POST` | `/attendance/excuses/{excuse}/reject` | PASSED | BLOCKED (No staging auth) |
| 84 | `GET` | `/announcements` | PASSED | BLOCKED (No staging auth) |
| 85 | `POST` | `/announcements` | PASSED | BLOCKED (No staging auth) |
| 86 | `GET` | `/announcements/{announcement}` | PASSED | BLOCKED (No staging auth) |
| 87 | `PUT` | `/announcements/{announcement}` | PASSED | BLOCKED (No staging auth) |
| 88 | `DELETE` | `/announcements/{announcement}` | PASSED | BLOCKED (No staging auth) |
| 89 | `POST` | `/announcements/{announcement}/publish` | PASSED | BLOCKED (No staging auth) |
| 90 | `POST` | `/announcements/{announcement}/read` | PASSED | BLOCKED (No staging auth) |
| 91 | `POST` | `/announcements/{announcement}/pin` | PASSED | BLOCKED (No staging auth) |
| 92 | `GET` | `/notifications` | PASSED | BLOCKED (No staging auth) |
| 93 | `GET` | `/notifications/unread-count` | PASSED | BLOCKED (No staging auth) |
| 94 | `POST` | `/notifications/read-all` | PASSED | BLOCKED (No staging auth) |
| 95 | `POST` | `/notifications/{notification}/read` | PASSED | BLOCKED (No staging auth) |
| 96 | `DELETE` | `/notifications/{notification}` | PASSED | BLOCKED (No staging auth) |
| 97 | `GET` | `/notifications/preferences` | PASSED | BLOCKED (No staging auth) |
| 98 | `PUT` | `/notifications/preferences` | PASSED | BLOCKED (No staging auth) |
| 99 | `GET` | `/me/events` | PASSED | BLOCKED (No staging auth) |
| 100 | `GET` | `/events` | PASSED | BLOCKED (No staging auth) |
| 101 | `POST` | `/events` | PASSED | BLOCKED (No staging auth) |
| 102 | `GET` | `/events/{event}` | PASSED | BLOCKED (No staging auth) |
| 103 | `POST` | `/events/{event}/register` | PASSED | BLOCKED (No staging auth) |
| 104 | `DELETE` | `/events/{event}/register` | PASSED | BLOCKED (No staging auth) |
| 105 | `POST` | `/events/{event}/check-in` | PASSED | BLOCKED (No staging auth) |
| 106 | `POST` | `/events/{event}/feedback` | PASSED | BLOCKED (No staging auth) |
| 107 | `GET` | `/events/{event}/attendees` | PASSED | BLOCKED (No staging auth) |
| 108 | `GET` | `/service-catalogue` | PASSED | BLOCKED (No staging auth) |
| 109 | `GET` | `/service-requests` | PASSED | BLOCKED (No staging auth) |
| 110 | `POST` | `/service-requests` | PASSED | BLOCKED (No staging auth) |
| 111 | `GET` | `/service-requests/{serviceRequest}` | PASSED | BLOCKED (No staging auth) |
| 112 | `PATCH` | `/service-requests/{serviceRequest}/status` | PASSED | BLOCKED (No staging auth) |
| 113 | `POST` | `/service-requests/{serviceRequest}/documents` | PASSED | BLOCKED (No staging auth) |
| 114 | `GET` | `/requests` | N/A (Alias/Server) | BLOCKED (No staging auth) |
| 115 | `POST` | `/requests` | N/A (Alias/Server) | BLOCKED (No staging auth) |
| 116 | `GET` | `/requests/{serviceRequest}` | N/A (Alias/Server) | BLOCKED (No staging auth) |
| 117 | `PATCH` | `/requests/{serviceRequest}/status` | N/A (Alias/Server) | BLOCKED (No staging auth) |
| 118 | `POST` | `/requests/{serviceRequest}/documents` | N/A (Alias/Server) | BLOCKED (No staging auth) |
| 119 | `GET` | `/complaints` | PASSED | BLOCKED (No staging auth) |
| 120 | `POST` | `/complaints` | PASSED | BLOCKED (No staging auth) |
| 121 | `GET` | `/complaints/{complaint}` | PASSED | BLOCKED (No staging auth) |
| 122 | `PATCH` | `/complaints/{complaint}/status` | PASSED | BLOCKED (No staging auth) |
| 123 | `GET` | `/support-tickets` | PASSED | BLOCKED (No staging auth) |
| 124 | `POST` | `/support-tickets` | PASSED | BLOCKED (No staging auth) |
| 125 | `GET` | `/support-tickets/{ticket}` | PASSED | BLOCKED (No staging auth) |
| 126 | `PATCH` | `/support-tickets/{ticket}/status` | PASSED | BLOCKED (No staging auth) |
| 127 | `POST` | `/support-tickets/{ticket}/reply` | PASSED | BLOCKED (No staging auth) |
| 128 | `POST` | `/support-tickets/{ticket}/rate` | PASSED | BLOCKED (No staging auth) |
| 129 | `GET` | `/faqs` | PASSED | BLOCKED (No staging auth) |
| 130 | `POST` | `/faqs/{faq}/helpful` | PASSED | BLOCKED (No staging auth) |
| 131 | `GET` | `/conversations` | PASSED | BLOCKED (No staging auth) |
| 132 | `POST` | `/conversations` | PASSED | BLOCKED (No staging auth) |
| 133 | `GET` | `/conversations/{conversation}` | PASSED | BLOCKED (No staging auth) |
| 134 | `POST` | `/conversations/{conversation}/read` | PASSED | BLOCKED (No staging auth) |
| 135 | `POST` | `/conversations/{conversation}/members` | PASSED | BLOCKED (No staging auth) |
| 136 | `DELETE` | `/conversations/{conversation}/members/{user}` | PASSED | BLOCKED (No staging auth) |
| 137 | `GET` | `/conversations/{conversation}/messages` | PASSED | BLOCKED (No staging auth) |
| 138 | `POST` | `/conversations/{conversation}/messages` | PASSED | BLOCKED (No staging auth) |
| 139 | `PATCH` | `/messages/{message}` | PASSED | BLOCKED (No staging auth) |
| 140 | `DELETE` | `/messages/{message}` | PASSED | BLOCKED (No staging auth) |
| 141 | `POST` | `/messages/{message}/reactions` | PASSED | BLOCKED (No staging auth) |
| 142 | `DELETE` | `/messages/{message}/reactions/{reactionCode}` | PASSED | BLOCKED (No staging auth) |
| 143 | `GET` | `/me/blocks` | PASSED | BLOCKED (No staging auth) |
| 144 | `POST` | `/users/{user}/block` | PASSED | BLOCKED (No staging auth) |
| 145 | `DELETE` | `/users/{user}/block` | PASSED | BLOCKED (No staging auth) |
| 146 | `POST` | `/content-reports` | PASSED | BLOCKED (No staging auth) |
| 147 | `GET` | `/me/dashboard` | PASSED | BLOCKED (No staging auth) |
| 148 | `GET` | `/instructor/dashboard` | PASSED | BLOCKED (No staging auth) |
| 149 | `GET` | `/staff/dashboard` | PASSED | BLOCKED (No staging auth) |
| 150 | `GET` | `/admin/dashboard` | PASSED | BLOCKED (No staging auth) |
| 151 | `GET` | `/sync/delta` | PASSED | BLOCKED (No staging auth) |
| 152 | `GET` | `/system-settings` | PASSED | BLOCKED (No staging auth) |
| 153 | `GET` | `/analytics` | PASSED | BLOCKED (No staging auth) |
| 154 | `PUT` | `/system-settings/{key}` | PASSED | BLOCKED (No staging auth) |
| 155 | `PUT` | `/platform/settings/{key}` | PASSED | BLOCKED (No staging auth) |
| 156 | `GET` | `/metrics` | PASSED | BLOCKED (No staging auth) |
| 157 | `GET` | `/audit-logs` | PASSED | BLOCKED (No staging auth) |
| 158 | `POST` | `/audit-logs` | PASSED | BLOCKED (No staging auth) |
| 159 | `GET` | `/outbox-events/dead-letter` | PASSED | BLOCKED (No staging auth) |
| 160 | `POST` | `/outbox-events/{eventId}/replay` | PASSED | BLOCKED (No staging auth) |
| 161 | `GET` | `/security/incidents` | PASSED | BLOCKED (No staging auth) |
| 162 | `GET` | `/community/posts` | PASSED | BLOCKED (No staging auth) |
| 163 | `POST` | `/community/posts` | PASSED | BLOCKED (No staging auth) |
| 164 | `GET` | `/community/posts/{post}` | PASSED | BLOCKED (No staging auth) |
| 165 | `DELETE` | `/community/posts/{post}` | PASSED | BLOCKED (No staging auth) |
| 166 | `POST` | `/community/posts/{post}/like` | PASSED | BLOCKED (No staging auth) |
| 167 | `POST` | `/community/posts/{post}/save` | PASSED | BLOCKED (No staging auth) |
| 168 | `GET` | `/community/saved` | PASSED | BLOCKED (No staging auth) |
| 169 | `GET` | `/community/posts/{post}/comments` | PASSED | BLOCKED (No staging auth) |
| 170 | `POST` | `/community/posts/{post}/comments` | PASSED | BLOCKED (No staging auth) |
| 171 | `GET` | `/community/groups` | PASSED | BLOCKED (No staging auth) |
| 172 | `POST` | `/community/groups` | PASSED | BLOCKED (No staging auth) |
| 173 | `POST` | `/community/groups/{group}/join` | PASSED | BLOCKED (No staging auth) |
| 174 | `POST` | `/community/groups/{group}/leave` | PASSED | BLOCKED (No staging auth) |
| 175 | `GET` | `/community/groups/{group}/posts` | PASSED | BLOCKED (No staging auth) |
| 176 | `POST` | `/community/groups/{group}/posts` | PASSED | BLOCKED (No staging auth) |
| 177 | `GET` | `/community/clubs` | PASSED | BLOCKED (No staging auth) |
| 178 | `GET` | `/library/books` | PASSED | BLOCKED (No staging auth) |
| 179 | `GET` | `/library/books/{book}` | PASSED | BLOCKED (No staging auth) |
| 180 | `POST` | `/library/loans` | PASSED | BLOCKED (No staging auth) |
| 181 | `POST` | `/library/loans/{id}/return` | PASSED | BLOCKED (No staging auth) |
| 182 | `POST` | `/library/returns` | N/A (Alias/Server) | BLOCKED (No staging auth) |
| 183 | `GET` | `/library/reservations` | PASSED | BLOCKED (No staging auth) |
| 184 | `POST` | `/library/reservations` | PASSED | BLOCKED (No staging auth) |
| 185 | `DELETE` | `/library/reservations/{reservation}` | PASSED | BLOCKED (No staging auth) |
| 186 | `GET` | `/library/history` | PASSED | BLOCKED (No staging auth) |
| 187 | `GET` | `/finance/assessments` | PASSED | BLOCKED (No staging auth) |
| 188 | `GET` | `/finance/transactions` | PASSED | BLOCKED (No staging auth) |
| 189 | `POST` | `/finance/payment-intents` | PASSED | BLOCKED (No staging auth) |
| 190 | `POST` | `/finance/refunds` | PASSED | BLOCKED (No staging auth) |
