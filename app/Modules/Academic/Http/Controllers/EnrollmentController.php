<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Application\Services\EnrollmentService;
use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Http\Requests\EnrollStudentRequest;
use App\Modules\Academic\Http\Resources\EnrollmentResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class EnrollmentController extends BaseApiController
{
    public function __construct(
        private readonly EnrollmentService $enrollmentService,
    ) {
    }

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));
        $query = Enrollment::query()
            ->with(['courseOffering.course', 'courseSection', 'student.user'])
            ->where('institution_id', $user->institution_id);

        if (! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'registrar', 'instructor', 'teaching_assistant', 'department_head', 'academic_advisor')) {
            $studentId = Student::query()
                ->where('user_id', $user->id)
                ->value('id');
            if ($studentId) {
                $query->where('student_id', $studentId);
            } else {
                $query->whereRaw('1=0');
            }
        } elseif (app(InstructorScopeService::class)->isRestrictedInstructor($user)) {
            $scopeService = app(InstructorScopeService::class);
            if ($user->hasRole('teaching_assistant') && ! $user->hasRole('instructor')) {
                $sectionIds = $scopeService->assignedSectionIds($user);
                if ($sectionIds !== []) {
                    $query->whereIn('course_section_id', $sectionIds);
                } else {
                    $query->whereRaw('1=0');
                }
            } else {
                $offeringIds = $scopeService->assignedOfferingIds($user);
                if ($offeringIds !== []) {
                    $query->whereIn('course_offering_id', $offeringIds);
                } else {
                    $query->whereRaw('1=0');
                }
            }
        }

        if ($request->filled('status')) {
            $query->where('status', $request->string('status')->toString());
        }

        return $this->paginated(
            $query->latest('id')->paginate($perPage),
            EnrollmentResource::class,
        );
    }

    public function store(EnrollStudentRequest $request): JsonResponse
    {
        $data = $request->validated();
        $user = $request->user();
        if ($user && $user->institution_id && ! $user->hasRole('super_admin') && (int) $data['institution_id'] !== (int) $user->institution_id) {
            abort(403, 'Cross-institution enrollment denied.');
        }

        $isStaff = $user && $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'academic_advisor');
        if ($user && ! $isStaff) {
            $ownStudentId = Student::query()->where('user_id', $user->id)->value('id');
            if (! $ownStudentId || (int) $data['student_id'] !== (int) $ownStudentId) {
                return $this->error('Students can only enroll themselves.', 403, 'FORBIDDEN');
            }
        }

        $enrollment = $this->enrollmentService->enroll(
            institutionId: (int) $data['institution_id'],
            studentId: (int) $data['student_id'],
            offeringId: (int) $data['course_offering_id'],
            sectionId: isset($data['course_section_id']) ? (int) $data['course_section_id'] : null,
            actorId: $user?->id,
        );

        return $this->created(EnrollmentResource::make($enrollment->load(['courseOffering.course', 'courseSection', 'student.user'])));
    }

    public function destroy(Request $request, string $id): JsonResponse
    {
        $user = $request->user();
        $enrollment = Enrollment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $id)->orWhere('id', is_numeric($id) ? (int) $id : 0))
            ->firstOrFail();

        $isStaff = $user && $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'academic_advisor');
        if ($user && ! $isStaff) {
            $ownStudentId = Student::query()->where('user_id', $user->id)->value('id');
            if (! $ownStudentId || (int) $enrollment->student_id !== (int) $ownStudentId) {
                return $this->error('Students can only drop their own enrollments.', 403, 'FORBIDDEN');
            }
        }

        $this->enrollmentService->drop($enrollment, $user?->id);

        return $this->success(['message' => 'Enrollment dropped successfully.']);
    }
}
