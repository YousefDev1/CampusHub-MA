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
use Illuminate\Support\Facades\DB;

final class EnrollmentController extends BaseApiController
{
    public function __construct(
        private readonly EnrollmentService $enrollmentService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));
        $query = Enrollment::query()
            ->with(['courseOffering.course.department.faculty', 'courseSection', 'student.user', 'student.department.faculty'])
            ->where('institution_id', $user->institution_id);

        if (! $user->hasRole('admin', 'instructor')) {
            $studentId = Student::query()
                ->where('user_id', $user->id)
                ->value('id');
            if ($studentId) {
                $query->where('student_id', $studentId);
            } else {
                $query->whereRaw('1=0');
            }
        } elseif (app(InstructorScopeService::class)->isRestrictedInstructor($user)) {
            $offeringIds = app(InstructorScopeService::class)->assignedOfferingIds($user);
            if ($offeringIds !== []) {
                $query->whereIn('course_offering_id', $offeringIds);
            } else {
                $query->whereRaw('1=0');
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
        if ($user && $user->institution_id && (int) $data['institution_id'] !== (int) $user->institution_id) {
            abort(403, 'Cross-institution enrollment denied.');
        }

        $isAdmin = $user && $user->hasRole('admin');
        if ($user && ! $isAdmin) {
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
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $id)->orWhere('id', is_numeric($id) ? (int) $id : 0))
            ->firstOrFail();

        $isAdmin = $user && $user->hasRole('admin');
        if ($user && ! $isAdmin) {
            $ownStudentId = Student::query()->where('user_id', $user->id)->value('id');
            if (! $ownStudentId || (int) $enrollment->student_id !== (int) $ownStudentId) {
                return $this->error('Students can only drop their own enrollments.', 403, 'FORBIDDEN');
            }
        }

        $hasGrades = DB::table('student_course_grades')
            ->where('enrollment_id', $enrollment->id)
            ->whereNull('deleted_at')
            ->exists();
        if ($hasGrades) {
            return $this->error(
                'Cannot remove a student who already has recorded grades in this course.',
                409,
                'ENROLLMENT_HAS_GRADES',
            );
        }

        $this->enrollmentService->drop($enrollment, $user?->id);

        return $this->success(['message' => 'Enrollment dropped successfully.']);
    }
}
