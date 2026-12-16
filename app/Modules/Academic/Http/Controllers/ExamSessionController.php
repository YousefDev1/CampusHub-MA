<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Domain\Models\ExamSession;
use App\Modules\Academic\Http\Requests\StoreExamSessionRequest;
use App\Modules\Academic\Http\Requests\UpdateExamSessionRequest;
use App\Modules\Academic\Http\Resources\ExamSessionResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class ExamSessionController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));

        $query = ExamSession::query()
            ->with(['courseOffering.course', 'room']);

        if ($user && $user->institution_id) {
            $query->where('institution_id', $user->institution_id);
        }

        $scopeService = app(InstructorScopeService::class);
        if ($scopeService->isRestrictedInstructor($user)) {
            $offeringIds = $scopeService->assignedOfferingIds($user);
            if ($offeringIds !== []) {
                $query->whereIn('course_offering_id', $offeringIds);
            } else {
                $query->whereRaw('1 = 0');
            }
        } elseif ($user && $user->hasRole('student') && ! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'registrar', 'instructor', 'teaching_assistant', 'department_head', 'academic_advisor')) {
            $studentId = Student::query()->where('user_id', $user->id)->value('id');
            if ($studentId) {
                $offeringIds = Enrollment::query()
                    ->where('student_id', $studentId)
                    ->where('status', 'enrolled')
                    ->pluck('course_offering_id')
                    ->all();

                $query->whereIn('course_offering_id', $offeringIds !== [] ? $offeringIds : [0]);
            } else {
                $query->whereRaw('1 = 0');
            }
        }

        $examSessions = $query->orderBy('starts_at')->paginate($perPage);

        return $this->paginated($examSessions, ExamSessionResource::class);
    }

    public function store(StoreExamSessionRequest $request): JsonResponse
    {
        $data = $request->validated();
        if (! app(InstructorScopeService::class)->canAccessOffering($request->user(), (int) $data['course_offering_id'])) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $examSession = ExamSession::query()->create($data);
        $examSession->loadMissing(['courseOffering.course', 'room']);

        return $this->created(ExamSessionResource::make($examSession));
    }

    public function update(UpdateExamSessionRequest $request, ExamSession $examSession): JsonResponse
    {
        $scope = app(InstructorScopeService::class);
        if (! $scope->canAccessOffering($request->user(), (int) $examSession->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $data = $request->validated();
        if (isset($data['course_offering_id']) && (int) $data['course_offering_id'] !== (int) $examSession->course_offering_id) {
            if (! $scope->canAccessOffering($request->user(), (int) $data['course_offering_id'])) {
                return $this->error('You are not assigned to the target course offering.', 403, 'PERMISSION_DENIED');
            }
        }

        $examSession->fill($data)->save();
        $examSession->load(['courseOffering.course', 'room']);

        return $this->success(ExamSessionResource::make($examSession));
    }

    public function destroy(Request $request, ExamSession $examSession): JsonResponse
    {
        if (! app(InstructorScopeService::class)->canAccessOffering($request->user(), (int) $examSession->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        try {
            $examSession->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete exam session because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Exam session deleted successfully.']);
    }
}
