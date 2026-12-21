# Member 4 — Courses & Materials

## Scope & Responsibilities
- **UI:** My Courses & Available Courses (with faculty isolation, search, and department filter), Course Page, Materials List (with search/filter), Instructor Material Upload (file upload or external link), and In-App / External File Viewer & Download.
- **API:** `GET /api/v1/courses`, `GET /api/v1/courses/{id}`, `GET/POST/DELETE /api/v1/courses/{id}/materials`, `GET /api/v1/courses/{id}/materials/{material}/download`, `/api/v1/media/*` file upload/download pipeline, `/api/v1/enrollments`, and `GET /api/v1/search`.
- **Database:** `courses`, `course_offerings`, `course_sections`, `course_instructors`, `enrollments`, `course_materials`, `media_files`.
- **Extra:** Search and filter for courses and course materials; in-app PDF/image/web material viewer + one-tap external open/download.

---

## 1. Frontend (`SGU-Mobile/`)

### Files Owned

| Layer | File Path | Purpose |
| --- | --- | --- |
| **Courses UI** | `app/src/main/java/com/sgu/app/features/academic/MyCoursesScreen.kt` | Top-level `Courses` tab for students: segmented `My Courses` / `Available` switch, search bar, department filter chips, 2-column `CourseGridCard` grid with icons, pagination |
| **Academics Hub** | `app/src/main/java/com/sgu/app/features/academic/CoursesListScreen.kt` | Academics tile menu (Courses, Timetable, Grades) with descriptive icons |
| **Course Detail UI** | `app/src/main/java/com/sgu/app/features/academic/CourseDetailScreen.kt` | Course overview, self-enroll button (for available courses), materials search/filter, material upload sheet (file picker or URL for instructor/admin), delete material, open/download actions |
| **In-App Viewer** | `app/src/main/java/com/sgu/app/features/academic/InAppMaterialViewerDialog.kt` | Full-screen dialog rendering PDFs (via `PdfRenderer`), images, or web links directly inside the app |
| **File Actions** | `app/src/main/java/com/sgu/app/features/academic/MaterialFileActions.kt` | Downloads file to cache/Downloads, opens via `FileProvider` external intent, or hands off to `InAppMaterialViewerDialog` |
| **Academic VM** | `app/src/main/java/com/sgu/app/features/academic/AcademicViewModel.kt` | `enrollInCourse()`, `uploadCourseMaterialFile()`, `addCourseMaterialLink()`, `deleteCourseMaterial()` |
| **Cards & Helpers** | `app/src/main/java/com/sgu/app/core/designsystem/components/SurfacesAndCards.kt` & `MediaHelpers.kt` | `CourseGridCard` (with icon, code, credits, title, department) & image/media helpers |
| **Network & Sync** | `app/src/main/java/com/sgu/app/core/network/AcademicApi.kt`, `AcademicApiModels.kt`, `AcademicSync.kt`, `AcademicMapper.kt` | Retrofit endpoints for `/courses`, `/materials`, `/media/*`, `/enrollments` |
| **Models** | `app/src/main/java/com/sgu/app/core/model/AcademicModels.kt` | `Course`, `CourseMaterial`, `EnrollmentRecord` |

### How the UI Is Built
1. **Courses Screen (`MyCoursesScreen.kt`)**:
   - Directly reachable from the **Courses** bottom navigation tab for Students.
   - Strictly filters courses to the student's own faculty (`facultyId` / `departmentId`) and excludes archived (soft-deleted) courses.
   - Provides a segmented toggle (`My Courses` vs `Available`), live text search (`code`, `name`, `department`), department `FilterChip` row, 2-column `CourseGridCard` grid with `Icons.Rounded.MenuBook`, and pagination (`8` per page).
2. **Course Detail & Materials (`CourseDetailScreen.kt`)**:
   - Shows course code, title, credits, department, and instructor.
   - **Materials Section:** Searchable list of uploaded files (PDF, slides, images) and external links.
   - **Open / Download (`InAppMaterialViewerDialog.kt` + `MaterialFileActions.kt`)**: Users can tap **View in app** (renders PDF pages / images / links natively inside a modal dialog) OR **Open externally / Download** (saves via `FileProvider` and launches Android chooser).
   - **Instructor Upload:** Authorized instructors & admins can upload a local file (via `ActivityResultContracts.OpenDocument` → `/media/upload-init` → `PUT /media/{id}/upload` → `/media/confirm` → `POST /courses/{id}/materials`) or attach an external URL.

---

## 2. Backend (`Mobile-Project/`)

### Files Owned & Backend Structure Location

```text
Mobile-Project/app/Modules/
├── Academic/
│   ├── Application/Services/
│   │   ├── EnrollmentService.php                   # Atomic enrollment, capacity checks, duplicate prevention
│   │   └── InstructorScopeService.php              # Restricts instructors to their assigned courses/sections
│   ├── Domain/Models/
│   │   ├── Course.php
│   │   ├── CourseOffering.php
│   │   ├── CourseSection.php
│   │   ├── CourseInstructor.php
│   │   └── Enrollment.php
│   └── Http/
│       ├── Controllers/CourseController.php        # Courses CRUD + materials list/store/download/delete
│       ├── Controllers/OfferingController.php      # Offerings list + enrolled roster
│       ├── Controllers/EnrollmentController.php    # List, enroll (idempotent), drop/remove
│       ├── Requests/StoreCourseMaterialRequest.php
│       ├── Requests/EnrollStudentRequest.php
│       └── Resources/CourseResource.php, CourseOfferingResource.php, EnrollmentResource.php
├── AcademicOperations/
│   └── Domain/Models/CourseMaterial.php
├── Files/
│   └── Http/
│       ├── Controllers/MediaController.php         # initUpload, uploadContent, confirm, download, streamSigned
│       ├── Requests/InitMediaUploadRequest.php, ConfirmMediaUploadRequest.php
│       └── Resources/MediaFileResource.php
└── Search/
    └── Http/
        ├── Controllers/SearchController.php        # GET /api/v1/search?q=... across courses & announcements
        └── Requests/SearchRequest.php
```

### API Endpoints

| Method | Endpoint | Role / Middleware | Controller Action | Description |
| --- | --- | --- | --- | --- |
| `GET` | `/api/v1/courses` | `jwt.auth` | `CourseController@index` | Faculty-scoped courses list with `?q=`, `?department_id=`, `?faculty_id=`, `?include_archived=` |
| `GET` | `/api/v1/courses/{course}` | `jwt.auth` | `CourseController@show` | Single course detail with offering & instructor info |
| `GET` | `/api/v1/courses/{course}/materials` | `jwt.auth` | `CourseController@materials` | Lists materials (files & links) for a course; supports `?q=` search |
| `POST` | `/api/v1/courses/{course}/materials` | `jwt.auth`, `role:admin,instructor` | `CourseController@storeMaterial` | Attaches uploaded `media_file_id` or `external_url` to course offering |
| `GET` | `/api/v1/courses/{course}/materials/{material}/download` | `jwt.auth` | `CourseController@downloadMaterial` | Returns signed download URL or external link |
| `DELETE` | `/api/v1/courses/{course}/materials/{material}` | `jwt.auth`, `role:admin,instructor` | `CourseController@destroyMaterial` | Deletes a course material |
| `POST` | `/api/v1/media/upload-init` | `jwt.auth`, `throttle:uploads` | `MediaController@initUpload` | Creates `media_files` record & returns upload endpoint |
| `PUT` | `/api/v1/media/{mediaId}/upload` | `jwt.auth`, `throttle:uploads` | `MediaController@uploadContent` | Streams raw file bytes to local/cloud storage |
| `POST` | `/api/v1/media/confirm` | `jwt.auth`, `throttle:uploads` | `MediaController@confirm` | Verifies size/checksum and marks upload `ready` |
| `GET` | `/api/v1/media/{mediaId}/file` | `signed` | `MediaController@streamSigned` | Streams file via temporary signed URL |
| `GET` / `POST` / `DELETE` | `/api/v1/enrollments` | `jwt.auth`, `idempotency` (on POST) | `EnrollmentController` | List enrollments, enroll student, drop enrollment (blocked if grades exist) |
| `GET` | `/api/v1/search` | `jwt.auth` | `SearchController@index` | Unified search across courses & announcements |

---

## 3. Database

### Migration & Seeder Location
- **Courses, Enrollments & Materials Migration:** `Mobile-Project/database/migrations/2026_01_01_000003_create_courses_and_enrollments_tables.php`
- **Media Files Migration:** `Mobile-Project/database/migrations/0001_01_01_000001_create_framework_tables.php` (`media_files`)
- **Seeders:** `AcademicAndOperationsSeeder.php` (courses, offerings, sections, instructors, enrollments, materials) & `PlatformAndMediaSeeder.php`.

### Tables & Key Columns

| Table | Key Columns | Constraints & Notes |
| --- | --- | --- |
| `courses` | `id`, `public_id` (ULID), `institution_id`, `department_id` (FK), `code`, `title`, `credits`, `is_active`, `deleted_at` | Unique `(institution_id, code)`; supports soft-delete archiving & restore |
| `course_offerings` | `id`, `public_id`, `institution_id`, `course_id` (FK), `term_id` (FK), `capacity`, `enrolled_count`, `status` | Links course to active academic term |
| `course_sections` | `id`, `public_id`, `institution_id`, `course_offering_id` (FK), `section_code`, `capacity`, `enrolled_count` | Supports multiple sections per offering |
| `course_instructors` | `id`, `course_section_id` (FK cascade), `employee_id` (FK), `role` (`primary`/`assistant`) | Assigns specific instructors to specific sections (strict scope) |
| `enrollments` | `id`, `public_id`, `institution_id`, `student_id` (FK), `course_offering_id` (FK), `course_section_id` (nullable FK), `status`, `enrolled_at`, `dropped_at`, `deleted_at` | Unique `(student_id, course_offering_id)`; indexed `(institution_id, status, course_offering_id)` |
| `course_materials` | `id`, `public_id`, `institution_id`, `course_offering_id` (FK), `media_file_id` (nullable), `external_url` (nullable), `title`, `is_published` | Supports either uploaded files (`media_files`) or external URLs |
| `media_files` | `id`, `public_id`, `institution_id`, `uploader_user_id`, `category`, `storage_disk`, `object_key`, `original_name`, `mime_type`, `size_bytes`, `status` | Tracks uploaded materials and profile avatars |

---

## 4. End-to-End Flow (Instructor File Upload → Student View/Download)

```mermaid
sequenceDiagram
    participant INST as Instructor (CourseDetailScreen)
    participant MEDIA as MediaController
    participant COURSE as CourseController
    participant DB as media_files & course_materials
    participant STU as Student (InAppMaterialViewerDialog)

    INST->>MEDIA: 1. POST /media/upload-init → PUT /media/{id}/upload → POST /media/confirm
    MEDIA->>DB: Store file + mark media_files.status = ready
    INST->>COURSE: 2. POST /courses/{id}/materials { title, media_file_id }
    COURSE->>DB: Insert course_materials row
    STU->>COURSE: 3. GET /courses/{id}/materials/{matId}/download
    COURSE-->>STU: Signed URL (/media/{id}/file?signature=...)
    STU->>STU: Render in InAppMaterialViewerDialog or open externally
```
