<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Application\Services\TimetableScheduleService;
use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Http\Requests\StoreTimetableSlotRequest;
use App\Modules\Academic\Http\Requests\UpdateTimetableSlotRequest;
use App\Modules\Academic\Http\Resources\ClassSessionResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class TimetableController extends BaseApiController
{
    public function __construct(
        private readonly TimetableScheduleService $scheduleService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 100)));

        $query = ClassSession::query()
            ->with([
                'courseSection.courseOffering.course.department.faculty',
                'room',
                'instructor.user',
            ]);

        if ($user && $user->institution_id) {
            $query->where('institution_id', $user->institution_id);
        }

        if ($request->filled('faculty_id')) {
            $fid = trim((string) $request->query('faculty_id'));
            $query->whereHas('courseSection.courseOffering.course.department.faculty', function ($fq) use ($fid): void {
                if (is_numeric($fid)) {
                    $fq->where('id', (int) $fid);
                } else {
                    $fq->where('public_id', $fid)->orWhere('code', $fid);
                }
            });
        }

        if ($request->filled('day_of_week')) {
            $query->where('day_of_week', $request->integer('day_of_week'));
        }

        if ($request->filled('course_offering_id')) {
            $oid = (string) $request->query('course_offering_id');
            $query->whereHas('courseSection.courseOffering', function ($q) use ($oid): void {
                if (is_numeric($oid)) {
                    $q->where('id', (int) $oid);
                } else {
                    $q->where('public_id', $oid);
                }
            });
        }

        $scopeService = app(InstructorScopeService::class);
        if ($scopeService->isRestrictedInstructor($user)) {
            $sectionIds = $scopeService->assignedSectionIds($user);
            if ($sectionIds !== []) {
                $query->whereIn('course_section_id', $sectionIds);
            } else {
                $query->whereRaw('1 = 0');
            }
        } elseif (! $request->filled('course_offering_id') && $user && ! $user->hasRole('admin', 'instructor')) {
            $student = Student::query()->with('department')->where('user_id', $user->id)->first();
            $facultyId = $student?->department?->faculty_id;

            // Isolate students to their own faculty even when querying available/catalog slots
            if ($facultyId !== null) {
                $query->whereHas('courseSection.courseOffering.course.department', fn ($dq) => $dq->where('faculty_id', $facultyId));
            }

            if (! $request->boolean('all')) {
                if ($student) {
                    $enrollments = Enrollment::query()
                        ->where('student_id', $student->id)
                        ->where('status', 'enrolled')
                        ->get(['course_section_id', 'course_offering_id']);

                    $sectionIds = $enrollments->pluck('course_section_id')->filter()->values()->all();
                    $offeringIds = $enrollments->pluck('course_offering_id')->filter()->values()->all();

                    $query->where(function ($q) use ($sectionIds, $offeringIds): void {
                        if ($sectionIds !== []) {
                            $q->whereIn('course_section_id', $sectionIds);
                        }
                        if ($offeringIds !== []) {
                            $q->orWhereHas('courseSection', fn ($sq) => $sq->whereIn('course_offering_id', $offeringIds));
                        }
                        if ($sectionIds === [] && $offeringIds === []) {
                            $q->whereRaw('1 = 0');
                        }
                    });
                } else {
                    $query->whereRaw('1 = 0');
                }
            } elseif ($facultyId === null) {
                $query->whereRaw('1 = 0');
            }
        }

        $sessions = $query->orderBy('day_of_week')->orderBy('starts_at')->paginate($perPage);

        return $this->paginated($sessions, ClassSessionResource::class);
    }

    public function store(StoreTimetableSlotRequest $request): JsonResponse
    {
        $data = $request->validated();
        $user = $request->user();
        $institutionId = (int) ($data['institution_id'] ?? $user->institution_id);

        $section = $this->scheduleService->resolveOrCreateSection(
            institutionId: $institutionId,
            courseSectionId: isset($data['course_section_id']) ? (int) $data['course_section_id'] : null,
            courseOfferingId: isset($data['course_offering_id']) ? (int) $data['course_offering_id'] : null,
            courseId: isset($data['course_id']) ? (int) $data['course_id'] : null,
        );

        $roomId = (int) $data['room_id'];
        $instructorEmployeeId = isset($data['instructor_employee_id']) ? (int) $data['instructor_employee_id'] : null;
        $dayOfWeek = (int) $data['day_of_week'];
        $startsAt = (string) $data['starts_at'];
        $endsAt = (string) $data['ends_at'];

        $conflict = $this->scheduleService->detectConflict(
            institutionId: $institutionId,
            courseSectionId: $section->id,
            roomId: $roomId,
            instructorEmployeeId: $instructorEmployeeId,
            dayOfWeek: $dayOfWeek,
            startsAt: $startsAt,
            endsAt: $endsAt,
        );

        if ($conflict !== null) {
            return $this->error(
                $conflict['message'],
                422,
                'TIMETABLE_CONFLICT',
                ['errors' => [$conflict['field'] => [$conflict['message']]]],
            );
        }

        $session = ClassSession::query()->create([
            'institution_id' => $institutionId,
            'course_section_id' => $section->id,
            'room_id' => $roomId,
            'instructor_employee_id' => $instructorEmployeeId,
            'day_of_week' => $dayOfWeek,
            'starts_at' => $startsAt,
            'ends_at' => $endsAt,
        ]);

        $this->scheduleService->syncSectionInstructor($section->id, $instructorEmployeeId);

        $session->load(['courseSection.courseOffering.course.department.faculty', 'room', 'instructor.user']);

        return $this->created(ClassSessionResource::make($session));
    }

    public function update(UpdateTimetableSlotRequest $request, string $session): JsonResponse
    {
        $user = $request->user();
        $model = ClassSession::query()
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $session)->orWhere('id', is_numeric($session) ? (int) $session : 0))
            ->firstOrFail();

        $data = $request->validated();
        $institutionId = (int) $model->institution_id;

        $sectionId = $model->course_section_id;
        if (isset($data['course_section_id']) || isset($data['course_offering_id']) || isset($data['course_id'])) {
            $section = $this->scheduleService->resolveOrCreateSection(
                institutionId: $institutionId,
                courseSectionId: isset($data['course_section_id']) ? (int) $data['course_section_id'] : null,
                courseOfferingId: isset($data['course_offering_id']) ? (int) $data['course_offering_id'] : null,
                courseId: isset($data['course_id']) ? (int) $data['course_id'] : null,
            );
            $sectionId = $section->id;
        }

        $roomId = array_key_exists('room_id', $data) ? (int) $data['room_id'] : (int) $model->room_id;
        $instructorEmployeeId = array_key_exists('instructor_employee_id', $data)
            ? ($data['instructor_employee_id'] !== null ? (int) $data['instructor_employee_id'] : null)
            : ($model->instructor_employee_id !== null ? (int) $model->instructor_employee_id : null);
        $dayOfWeek = array_key_exists('day_of_week', $data) ? (int) $data['day_of_week'] : (int) $model->day_of_week;
        $startsAt = array_key_exists('starts_at', $data) ? (string) $data['starts_at'] : substr((string) $model->starts_at, 0, 5);
        $endsAt = array_key_exists('ends_at', $data) ? (string) $data['ends_at'] : substr((string) $model->ends_at, 0, 5);

        if ($endsAt <= $startsAt) {
            return $this->error(
                'End time must be after start time.',
                422,
                'VALIDATION_ERROR',
                ['errors' => ['ends_at' => ['End time must be after start time.']]],
            );
        }

        $conflict = $this->scheduleService->detectConflict(
            institutionId: $institutionId,
            courseSectionId: $sectionId,
            roomId: $roomId,
            instructorEmployeeId: $instructorEmployeeId,
            dayOfWeek: $dayOfWeek,
            startsAt: $startsAt,
            endsAt: $endsAt,
            excludeSessionId: $model->id,
        );

        if ($conflict !== null) {
            return $this->error(
                $conflict['message'],
                422,
                'TIMETABLE_CONFLICT',
                ['errors' => [$conflict['field'] => [$conflict['message']]]],
            );
        }

        $model->forceFill([
            'course_section_id' => $sectionId,
            'room_id' => $roomId,
            'instructor_employee_id' => $instructorEmployeeId,
            'day_of_week' => $dayOfWeek,
            'starts_at' => $startsAt,
            'ends_at' => $endsAt,
        ])->save();

        $this->scheduleService->syncSectionInstructor($sectionId, $instructorEmployeeId);

        $model->load(['courseSection.courseOffering.course.department.faculty', 'room', 'instructor.user']);

        return $this->success(ClassSessionResource::make($model));
    }

    public function destroy(Request $request, string $session): JsonResponse
    {
        $user = $request->user();
        $model = ClassSession::query()
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $session)->orWhere('id', is_numeric($session) ? (int) $session : 0))
            ->firstOrFail();

        $model->delete();

        return $this->success(['message' => 'Timetable slot deleted successfully.']);
    }
}
