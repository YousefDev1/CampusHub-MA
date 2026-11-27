# Task 07 — Files & Media Endpoints + Unified Search Contract

> **Phase:** 0 / Core Cross-Cutting Foundation (Master Spec §11.18, §11.19 & §19)  
> **Modules:** `App\Modules\Files` (`media_files`), `App\Modules\Reporting` (`UnifiedSearchService`)  
> **Endpoints (5):**  
> - `POST /api/v1/media`  
> - `GET /api/v1/media/{mediaId}`  
> - `DELETE /api/v1/media/{mediaId}`  
> - `POST /api/v1/media/{mediaId}/download-url`  
> - `GET /api/v1/search?q=...&types=...`  
> **Dependencies:** Tasks 01–05 (`media_files`, `JwtAuthenticate`, `ScopedToInstitution`, `AuditLogService`)

---

## 1. Objective

Implement the authoritative private file upload/scan/signed-download pipeline (`App\Modules\Files`) used across user avatars, course materials, assignments, submissions, attendance excuses, service requests, and chat attachments — **plus** the scope-aware, permission-filtered unified search endpoint (`GET /api/v1/search`).

---

## 2. Database Alignment

- Uses **`media_files`** created in Phase 0 Task 04 (`id`, `public_id` ULID, `institution_id` `RESTRICT`, `owner_id` `RESTRICT`, `disk`, `object_key`, `original_name`, `mime_type`, `size_bytes`, `checksum`, `visibility`, `context_type`, `scan_status`, `scanned_at`, `deleted_at`).
- Search leverages Phase 2–6 `FULLTEXT` and composite indexes (`courses`, `announcements`, `events`, `users`, `library_books` when enabled) without external search-engine complexity until measured load requires it (§7.3).

---

## 3. Application Services

### 3.1 `MediaUploadService` (`App\Modules\Files\Application\Services\MediaUploadService`)
1. **`upload(User $actor, UploadedFile $file, string $contextType, MediaVisibility $visibility): MediaFile`**:
   - **Real Content MIME Sniffing:** Inspect actual file magic bytes using PHP `finfo(FILEINFO_MIME_TYPE)` (`$file->getMimeType()`), **never** trusting client-supplied filename extension or `Content-Type` header!
   - Verify sniffed MIME matches an explicit allowlist per `$contextType` (e.g., `avatar`: `image/jpeg, image/png, image/webp` <= 5 MiB; `academic`/`submission`: PDF, DOCX, XLSX, PPTX, ZIP, TXT, PNG, JPG <= 25 MiB; reject executables `.php`, `.exe`, `.sh`, `.js`, SVG with embedded scripts).
   - **Per-User / Institution Quota Check:** Verify user's daily/total active storage usage does not exceed configured quota (`422 UPLOAD_QUOTA_EXCEEDED`).
   - Compute SHA-256 `checksum = hash_file('sha256', $file->getRealPath())`.
   - Generate non-guessable private storage key: `"{$actor->institution->public_id}/{$contextType}/" . now('UTC')->format('Y/m') . "/{$ulid}.{$safeExtension}"`.
   - Store file on private disk (`private` local or `s3_private`, **never** `public` disk).
   - Insert `MediaFile` (`scan_status = pending` or `clean` if malware scanner disabled in local dev, explicit config flag `FILES_SCAN_ENABLED`).
   - Dispatch `ScanUploadedMediaJob` onto `media` RabbitMQ queue (`campus_hub.events` -> `media` routing key) for ClamAV / AV scan and write `AuditLog` (`media.uploaded`).
2. **`issueDownloadUrl(User $actor, MediaFile $media): SignedDownloadDTO`**:
   - Authorize via `MediaFilePolicy::download($actor, $media)` (delegating contextual access checks for linked materials/submissions/messages/requests!).
   - Enforce `scan_status === Clean` (`409 MEDIA_SCAN_PENDING`, `403 MEDIA_QUARANTINED`).
   - Generate short-lived signed URL (TTL `300s`; in local dev, signed temporary route `/api/v1/media/{mediaId}/stream?expires=...&signature=...` backed by `URL::temporarySignedRoute`).
   - Return `download_url`, `expires_at` (ISO 8601 UTC), `original_name`, `mime_type`, `size_bytes`. Never expose raw `object_key`.
3. **`delete(User $actor, MediaFile $media): void`**:
   - Verify `$media` is **not referenced** by any submitted assignment, course material, service request, or chat message (`409 MEDIA_IN_USE` if attached to immutable academic/audit records!).
   - Soft-delete unattached orphaned upload (`deleted_at = now('UTC')`) and schedule storage cleanup job.

### 3.2 `UnifiedSearchService` (`App\Modules\Reporting\Application\Services\UnifiedSearchService`)
1. **`search(User $actor, string $query, array $types, int $perTypeLimit = 5): array`**:
   - Rate-limited by `throttle:search` (`30 req/min` per user).
   - Queries **only** allowlisted entity `types` (`courses`, `announcements`, `events`, `people`, `library_books` [if enabled]).
   - **Strict Privacy & Authorization Enforcement:**
     - `courses`: `active` courses in `$actor->institution_id`.
     - `announcements`: strictly filtered through `AudienceTargetingService::resolveUserAudiencesForFeed($actor)` (`published`, unexpired).
     - `events`: `published` events visible to `$actor->role`/campus.
     - `people`: **never** exposes private emails/phones/addresses unless viewer permission & `privacy_settings_json` permit; disabled or restricted per policy.
     - **NEVER** searches unpublished grades, private chat messages, or confidential complaints in global search!

---

## 4. Form Requests, API Resources & Policies

- **`UploadMediaRequest`**: `file` (`required|file|max:25600`), `context_type` (`required|in:avatar,course_material,assignment,submission,attendance_excuse,service_request,announcement,chat,community`), `visibility` (`sometimes|in:private,institution_authenticated`).
- **`UnifiedSearchRequest`**: `q` (`required|string|min:2|max:100`), `types` (`sometimes|array|max:5`), `types.*` (`in:courses,announcements,events,people,library_books`), `limit` (`sometimes|integer|min:1|max:20`).
- **`MediaFileResource`**: returns `id` (`public_id`), `original_name`, `mime_type`, `size_bytes`, `checksum`, `context_type`, `scan_status`, `created_at` (**NEVER** `object_key` or `disk`).
- **`MediaFilePolicy`**: `view` / `download` / `delete` → uploader (`owner_id === $actor->id`) OR domain entity access verifier (`course_material`, `submission`, `service_request`, `conversation_member`) within same `institution_id`.

---

## 5. Error Codes

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `MEDIA_QUARANTINED` | Download attempted on infected file |
| `409` | `MEDIA_SCAN_PENDING` | Malware scan not yet finished |
| `409` | `MEDIA_IN_USE` | Deleting a file already attached to an academic/service/chat record |
| `422` | `UNSUPPORTED_MEDIA_TYPE` | Sniffed file content MIME does not match allowlist for `context_type` |
| `422` | `UPLOAD_QUOTA_EXCEEDED` | User exceeded allowed storage quota |
