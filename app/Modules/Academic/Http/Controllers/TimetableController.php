<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Http\Requests\StoreClassSessionRequest;
use App\Modules\Academic\Http\Requests\UpdateClassSessionRequest;
use App\Modules\Academic\Http\Resources\ClassSessionResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class TimetableController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));

        $query = ClassSession::query()
            ->with([
                'courseSection.courseOffering.course',
                'room',
                'instructor.user',
            ]);

        if ($user && $user->institution_id) {
            $query->where('institution_id', $user->institution_id);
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
        } elseif (! $request->filled('course_offering_id') && $user && ! $request->boolean('all') && $user->hasRole('student') && ! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'registrar', 'instructor', 'teaching_assistant', 'department_head', 'academic_advisor')) {
            $studentId = Student::query()->where('user_id', $user->id)->value('id');
            if ($studentId) {
                $enrollments = Enrollment::query()
                    ->where('student_id', $studentId)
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
        }

        $sessions = $query->orderBy('day_of_week')->orderBy('starts_at')->paginate($perPage);

        return $this->paginated($sessions, ClassSessionResource::class);
    }

    public function store(StoreClassSessionRequest $request): JsonResponse
    {
        $data = $request->validated();
        if (! app(InstructorScopeService::class)->canAccessSection($request->user(), (int) $data['course_section_id'])) {
            return $this->error('You are not assigned to this course section.', 403, 'PERMISSION_DENIED');
        }

        $session = ClassSession::query()->create($data);
        $session->loadMissing(['courseSection.courseOffering.course', 'room', 'instructor.user']);

        return $this->created(ClassSessionResource::make($session));
    }

    public function update(UpdateClassSessionRequest $request, ClassSession $classSession): JsonResponse
    {
        $scope = app(InstructorScopeService::class);
        if (! $scope->canAccessSection($request->user(), (int) $classSession->course_section_id)) {
            return $this->error('You are not assigned to this course section.', 403, 'PERMISSION_DENIED');
        }

        $data = $request->validated();
        if (isset($data['course_section_id']) && (int) $data['course_section_id'] !== (int) $classSession->course_section_id) {
            if (! $scope->canAccessSection($request->user(), (int) $data['course_section_id'])) {
                return $this->error('You are not assigned to the target course section.', 403, 'PERMISSION_DENIED');
            }
        }

        $classSession->fill($data)->save();
        $classSession->load(['courseSection.courseOffering.course', 'room', 'instructor.user']);

        return $this->success(ClassSessionResource::make($classSession));
    }

    public function destroy(Request $request, ClassSession $classSession): JsonResponse
    {
        if (! app(InstructorScopeService::class)->canAccessSection($request->user(), (int) $classSession->course_section_id)) {
            return $this->error('You are not assigned to this course section.', 403, 'PERMISSION_DENIED');
        }

        try {
            $classSession->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete class session because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Class session deleted successfully.']);
    }
}
