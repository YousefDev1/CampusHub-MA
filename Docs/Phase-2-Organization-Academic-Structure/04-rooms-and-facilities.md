# Task 04: Rooms & Instructional Facilities

**Module:** `App\Modules\Organization`  
**Table:** `rooms` (plus `2026_01_02_000009_add_organization_foreign_keys_to_identity_tables.php` wiring Phase 1 deferred FKs)  
**Endpoints (8):**  
- `GET /api/v1/campuses` *(wired to Phase 1 `CampusService`, `CampusPolicy`, `CampusResource`)*  
- `POST /api/v1/campuses`  
- `GET /api/v1/campuses/{campusId}`  
- `PATCH /api/v1/campuses/{campusId}`  
- `GET /api/v1/rooms`  
- `POST /api/v1/rooms`  
- `GET /api/v1/rooms/{roomId}`  
- `PATCH /api/v1/rooms/{roomId}`

---

## 1. Database Migrations

### 1.1 `rooms` Migration
File: `database/migrations/2026_01_02_000008_create_rooms_table.php`

| Column | Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE` (`uq_rooms_public_id`); ULID via `HasPublicId` |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `campus_id` | `BIGINT UNSIGNED` | NO | — | FK → `campuses.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `building` | `VARCHAR(100)` | No | — | Normalized building name/code (e.g., `Engineering Hall`, `BLDG-B`) |
| `room_code` | `VARCHAR(32)` | NO | — | Normalized uppercase room identifier (e.g., `B-204`, `LAB-03`) |
| `floor` | `VARCHAR(24)` | YES | `NULL` | Floor label (`G`, `1`, `2`, `B1`) |
| `capacity` | `SMALLINT UNSIGNED` | NO | — | Seating capacity (`CHECK (capacity >= 1 AND capacity <= 5000)`) |
| `exam_capacity` | `SMALLINT UNSIGNED` | YES | `NULL` | Reduced distanced exam seating capacity (`CHECK (exam_capacity IS NULL OR exam_capacity <= capacity)`) |
| `room_type` | `VARCHAR(32)` | NO | — | `RoomType` enum (`lecture_hall`, `classroom`, `lab`, `seminar_room`, `auditorium`, `computer_lab`, `virtual`) |
| `facilities_json` | `JSON` | YES | `NULL` | Allowlisted facilities metadata (e.g. `{"projector": true, "ac": true, "wheelchair_accessible": true, "workstations": 40}`) |
| `status` | `VARCHAR(24)` | NO | `'active'` | `RoomStatus` enum (`active`, `maintenance`, `inactive`, `archived`) |
| `created_at` | `TIMESTAMP(6)` | NO | — | UTC |
| `updated_at` | `TIMESTAMP(6)` | NO | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_rooms_public_id (public_id)`
- `UNIQUE uq_rooms_campus_building_code (campus_id, building, room_code)` (matches Master Spec §9.2)
- `INDEX idx_rooms_inst_campus_status (institution_id, campus_id, status)`
- `INDEX idx_rooms_inst_type_capacity (institution_id, room_type, status, capacity)` (accelerates Scheduling room finder & exam allocation queries)

### 1.2 Deferred Phase 1 Foreign Key Migration
File: `database/migrations/2026_01_02_000009_add_organization_foreign_keys_to_identity_tables.php`
Attaches `ON DELETE RESTRICT` foreign keys on `students` (`faculty_id`, `department_id`, `program_id`, `academic_cohort_id`, `current_level_id`) and `employees` (`faculty_id`, `department_id`) now that all Phase 2 parent tables exist.

---

## 2. Enums & Model

### 2.1 Backed PHP 8.3 Enums (`App\Modules\Organization\Domain\Enums`)
- **`RoomType: string`**: `LectureHall = 'lecture_hall'`, `Classroom = 'classroom'`, `Lab = 'lab'`, `SeminarRoom = 'seminar_room'`, `Auditorium = 'auditorium'`, `ComputerLab = 'computer_lab'`, `Virtual = 'virtual'`
- **`RoomStatus: string`**: `Active = 'active'`, `Maintenance = 'maintenance'`, `Inactive = 'inactive'`, `Archived = 'archived'`
  - Transitions: `active <-> maintenance | inactive`, `active|maintenance|inactive -> archived`, `archived -> []` (terminal).

### 2.2 `Room` Model (`App\Modules\Organization\Domain\Models\Room`)
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'campus_id', 'building', 'room_code', 'floor', 'capacity', 'exam_capacity', 'room_type', 'facilities_json', 'status']`
- **`$hidden`:** `['id']`
- **`$casts`:**
  - `'capacity' => 'integer'`
  - `'exam_capacity' => 'integer'`
  - `'room_type' => RoomType::class`
  - `'status' => RoomStatus::class`
  - `'facilities_json' => 'array'`
- **Relationships:**
  - `institution(): BelongsTo`
  - `campus(): BelongsTo`
  - `classSessions(): HasMany` (`ClassSession` in Scheduling)
  - `examSessions(): HasMany` (`ExamSession` in Scheduling)
- **Scopes:**
  - `scopeActive(Builder $q): Builder` → `where('status', RoomStatus::Active)`
  - `scopeForInstitution(Builder $q, int $institutionId): Builder`
  - `scopeForCampus(Builder $q, int $campusId): Builder`
  - `scopeMinCapacity(Builder $q, int $capacity): Builder` → `where('capacity', '>=', $capacity)`
  - `scopeWithType(Builder $q, RoomType $type): Builder`

---

## 3. Application Service (`RoomService`) & Contract (`RoomCatalogContract`)

### 3.1 `RoomService` (`App\Modules\Organization\Application\Services\RoomService`)
1. **`list(User $actor, array $filters): LengthAwarePaginator`**
   - Filters (allowlist): `campus_id` (ULID resolved), `room_type`, `min_capacity`, `status` (non-admin authenticated users see `active` rooms only), `search` (`building` or `room_code`), `sort` (`building`, `room_code`, `capacity`, `created_at`).
   - Eager loads `campus:id,public_id,name,code` to prevent N+1 queries.
2. **`create(User $actor, CreateRoomDTO $dto): Room`**
   - Inside `DB::transaction()`:
     - Resolve `$campus` inside `$actor->institution_id` (foreign campus throws `422 ORG_CROSS_INSTITUTION_REFERENCE` / `404`).
     - Normalize `room_code = strtoupper(trim($dto->roomCode))`, `building = trim($dto->building)`.
     - Verify `exam_capacity <= capacity` if set.
     - Persist `Room`, write `AuditLog` (`room.created`), invalidate organization room cache.
3. **`update(User $actor, Room $room, UpdateRoomDTO $dto): Room`**
   - Inside `DB::transaction()`:
     - Lock `$room` row (`lockForUpdate()`).
     - If changing `campus_id`, ensure new campus belongs to same `institution_id` and no future scheduled sessions exist (`409 ORG_RESOURCE_IN_USE`).
     - If reducing `capacity`, verify no future active `class_sessions` or `exam_sessions` exceed the reduced capacity unless overridden (`409 ROOM_CAPACITY_BELOW_SCHEDULED`).
     - If transitioning status to `maintenance`/`inactive`/`archived`, validate `RoomStatus::canTransitionTo()` and emit `RoomStatusChanged` outbox event if future scheduled sessions exist so Scheduling/staff are alerted.
     - Persist, write `AuditLog` (`room.updated`), invalidate cache.

### 3.2 `RoomCatalogContract` (Cross-Module Read Contract for Phase 3 Scheduling)
- `findActiveRoom(string $roomPublicId, int $institutionId): ?RoomSummaryData`
- `hasMinimumCapacity(int $roomId, int $requiredCapacity, bool $isExam = false): bool`

---

## 4. Form Request Validation Rules

- **`IndexRoomsRequest`**:
  - `campus_id`: `sometimes|string|size:26`
  - `room_type`: `sometimes|string|in:lecture_hall,classroom,lab,seminar_room,auditorium,computer_lab,virtual`
  - `min_capacity`: `sometimes|integer|min:1|max:5000`
  - `status`: `sometimes|string|in:active,maintenance,inactive,archived`
  - `search`: `sometimes|string|max:80`
  - `sort`: `sometimes|string|in:building,room_code,capacity,created_at`
  - `direction`: `sometimes|in:asc,desc`
  - `per_page`: `sometimes|integer|min:1|max:100`
- **`StoreRoomRequest`**:
  - `campus_id`: `required|string|size:26`
  - `building`: `required|string|min:1|max:100`
  - `room_code`: `required|string|min:1|max:32|regex:/^[A-Za-z0-9\-_]+$/`
  - `floor`: `nullable|string|max:24`
  - `capacity`: `required|integer|min:1|max:5000`
  - `exam_capacity`: `nullable|integer|min:1|lte:capacity`
  - `room_type`: `required|in:lecture_hall,classroom,lab,seminar_room,auditorium,computer_lab,virtual`
  - `facilities`: `nullable|array`
  - `facilities.projector`: `sometimes|boolean`
  - `facilities.smart_board`: `sometimes|boolean`
  - `facilities.ac`: `sometimes|boolean`
  - `facilities.wheelchair_accessible`: `sometimes|boolean`
  - `facilities.workstations`: `sometimes|integer|min:0|max:500`
  - `facilities.video_conferencing`: `sometimes|boolean`
- **`UpdateRoomRequest`**: same rules using `sometimes`, plus `status` (`sometimes|in:active,maintenance,inactive,archived`).

---

## 5. API Resource Response Shapes (`RoomResource`)

```json
{
  "data": {
    "id": "01J9XRM0000000000000000001",
    "building": "Engineering Hall",
    "room_code": "B-204",
    "floor": "2",
    "capacity": 80,
    "exam_capacity": 40,
    "room_type": "lecture_hall",
    "facilities": {
      "projector": true,
      "ac": true,
      "wheelchair_accessible": true
    },
    "status": "active",
    "campus": {
      "id": "01J9XCMP000000000000000001",
      "code": "MAIN",
      "name": "Main Campus"
    },
    "created_at": "2026-08-01T10:00:00Z",
    "updated_at": "2026-08-01T10:00:00Z"
  },
  "meta": {
    "request_id": "01J9XREQ000000000000000001",
    "timestamp": "2026-09-01T08:00:00Z"
  }
}
```

---

## 6. Policy Authorization Rules (`RoomPolicy`)

| Action | Allowed Roles | Scope Rule |
| :--- | :--- | :--- |
| `viewAny` / `view` | All authenticated institution users (`organization.rooms.view`) | Same `institution_id`. Non-admin/non-scheduler users see `active` rooms only. |
| `create` / `update` | `super_admin`, `university_admin`, `academic_affairs_officer`, campus-scoped facility admin | `organization.rooms.manage` + scope covers `institution` or `room.campus_id`. |

---

## 7. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `409` | `DUPLICATE_ROOM_CODE` | `(campus_id, building, room_code)` already exists |
| `409` | `ROOM_CAPACITY_BELOW_SCHEDULED` | Shrinking `capacity` below active scheduled class/exam size |
| `422` | `ORG_CROSS_INSTITUTION_REFERENCE` | `campus_id` belongs to another institution |
| `422` | `INVALID_STATE_TRANSITION` | Illegal `RoomStatus` transition (e.g., `archived` -> `active`) |
