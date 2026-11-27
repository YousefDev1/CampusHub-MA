# Task 04: Course Materials & Secure Private File Downloads

**Module:** `App\Modules\Learning` (integrating `App\Modules\Files`)  
**Table:** `course_materials`  
**Endpoints (5):**  
- `GET /api/v1/course-offerings/{offeringId}/materials`  
- `POST /api/v1/course-offerings/{offeringId}/materials`  
- `GET /api/v1/materials/{materialId}`  
- `POST /api/v1/materials/{materialId}/download-url`  
- `DELETE /api/v1/materials/{materialId}` *(Retention-safe archive/retire)*

**Dependencies:** Phase 0 (`media_files` & `FileStorageInterface`), Phase 3 (`course_offerings`, `enrollments`, `course_instructors`)

---

## 1. Purpose

Allow assigned instructors to upload, version, publish, and retire learning materials (lecture slides, syllabi, lab guides, readings) backed strictly by private object storage (`media_files`) and authorized short-lived signed download URLs.

---

## 2. Database Migration (`course_materials`)

Migration: `2026_04_01_000008_create_course_materials_table.php`

| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE` (`uq_course_materials_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `course_offering_id` | `BIGINT UNSIGNED` | NO | — | FK → `course_offerings.id` (`ON DELETE RESTRICT`) |
| `media_id` | `BIGINT UNSIGNED` | NO | — | FK → `media_files.id` (`ON DELETE RESTRICT`) |
| `title` | `VARCHAR(200)` | NO | — | Display title |
| `description` | `TEXT` | YES | `NULL` | Optional notes |
| `category` | `VARCHAR(32)` | NO | `'lecture_notes'` | Enum: `syllabus`, `lecture_notes`, `slides`, `lab_manual`, `reading`, `reference`, `other` |
| `visibility` | `VARCHAR(32)` | NO | `'enrolled_only'` | Enum: `enrolled_only`, `institution_authenticated` |
| `status` | `VARCHAR(24)` | NO | `'published'` | Enum: `draft`, `published`, `retired` |
| `version` | `SMALLINT UNSIGNED` | NO | `1` | Version number for updated revisions |
| `published_at` | `DATETIME` | YES | `NULL` | UTC |
| `uploaded_by` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `retired_at` | `DATETIME` | YES | `NULL` | UTC timestamp when retired (never hard-deleted) |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_course_materials_public_id (public_id)`
- `INDEX idx_materials_offering_status_cat (course_offering_id, status, category, published_at)`
- `INDEX idx_materials_inst_media (institution_id, media_id)`

---

## 3. Enums & Model (`CourseMaterial`)

- **`MaterialCategory: string`**: `Syllabus`, `LectureNotes`, `Slides`, `LabManual`, `Reading`, `Reference`, `Other`
- **`MaterialVisibility: string`**: `EnrolledOnly = 'enrolled_only'`, `InstitutionAuthenticated = 'institution_authenticated'`
- **`MaterialStatus: string`**: `Draft = 'draft'`, `Published = 'published'`, `Retired = 'retired'`
- **`CourseMaterial` (`App\Modules\Learning\Domain\Models\CourseMaterial`)**:
  - Traits: `HasFactory`, `HasPublicId`, `ScopedToInstitution`
  - `$fillable`: `['institution_id', 'course_offering_id', 'media_id', 'title', 'description', 'category', 'visibility', 'status', 'version', 'published_at', 'uploaded_by', 'retired_at']`
  - `$casts`: `'category' => MaterialCategory::class`, `'visibility' => MaterialVisibility::class`, `'status' => MaterialStatus::class`, `'version' => 'integer'`, `'published_at' => 'immutable_datetime'`, `'retired_at' => 'immutable_datetime'`
  - Scopes: `scopeActive()` (`where('status', MaterialStatus::Published)`), `scopeForInstitution()`, `scopeVisibleToStudent()`.

---

## 4. Application Service (`CourseMaterialService`)

1. **`listForOffering(User $actor, CourseOffering $offering, array $filters): LengthAwarePaginator`**:
   - Authorizes via `CourseMaterialPolicy::viewAnyForOffering($actor, $offering)`.
   - Instructors/staff see `draft` + `published` (and optional `retired` if requested). Enrolled students see **only** `status = 'published'`.
   - Eager loads `mediaFile:id,public_id,original_name,mime_type,size_bytes,scan_status`, `uploader:id,public_id,name`.
2. **`create(User $actor, CourseOffering $offering, CreateMaterialDTO $dto): CourseMaterial`**:
   - Inside `DB::transaction()`:
     - Verify `$mediaFile` exists in `$actor->institution_id`, belongs to `$actor->id` (or shared instructor), and `scan_status !== 'infected'` (`403 MEDIA_QUARANTINED`).
     - Validate allowed academic MIME types (`pdf`, `pptx`, `docx`, `xlsx`, `txt`, `zip`, `mp4`, `png`, `jpg` — verified via `finfo` content sniffing at upload in `POST /media`).
     - Create `CourseMaterial`, set `published_at = now('UTC')` if `status = published`, emit `OutboxEvent` (`course_material.published`) when published, write `AuditLog`.
3. **`issueSignedDownloadUrl(User $actor, CourseMaterial $material): SignedDownloadData`**:
   - Authorize via `CourseMaterialPolicy::download($actor, $material)` (verifies active enrollment or assigned instructor or scoped staff!).
   - Delegate to `FileStorageInterface::createTemporaryDownloadUrl($material->media_id, ttlSeconds: 300)` which verifies `scan_status === 'clean'` before returning a signed temporary URL expiring in 5 minutes.
4. **`retire(User $actor, CourseMaterial $material): void`**:
   - Transitions `status` → `retired`, sets `retired_at = now('UTC')`, writes `AuditLog`. Never physically destroys active historical file records (`ON DELETE RESTRICT`).

---

## 5. Form Requests, API Resources & Policies

- **`StoreCourseMaterialRequest`**: `media_id` (`required|string|size:26`), `title` (`required|string|min:2|max:200`), `description` (`nullable|string|max:2000`), `category` (`required|in:syllabus,lecture_notes,slides,lab_manual,reading,reference,other`), `visibility` (`sometimes|in:enrolled_only,institution_authenticated`), `status` (`sometimes|in:draft,published`).
- **`CourseMaterialResource`**: exposes `id` (`public_id`), `title`, `description`, `category`, `visibility`, `status`, `version`, `published_at`, `file: { id, original_name, mime_type, size_bytes, scan_status }` (**NEVER** `object_key` or permanent public disk path!).
- **`CourseMaterialPolicy`**:
  - `view` / `download`: if `retired` or `draft` → assigned instructor or scoped academic staff only; if `published` and `enrolled_only` → student actively `enrolled` (or `completed`) in `$material->course_offering_id` OR assigned instructor OR scoped staff.

---

## 6. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `NOT_ENROLLED_IN_OFFERING` | Student not enrolled tries to list or download `enrolled_only` materials |
| `403` | `MEDIA_QUARANTINED` | Uploaded file flagged `infected` by malware scanner |
| `409` | `MEDIA_SCAN_PENDING` | Download requested before malware scan completes |
