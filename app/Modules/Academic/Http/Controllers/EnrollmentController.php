<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Application\Services\EnrollmentService;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Http\Requests\EnrollStudentRequest;
use App\Modules\Academic\Http\Resources\EnrollmentResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class EnrollmentController extends BaseApiController
{
    public function __construct(
        private readonly EnrollmentService $enrollmentService,
    ) {
    }

    public function index(): JsonResponse
    {
        $enrollments = Enrollment::query()->paginate();

        return $this->paginated($enrollments, EnrollmentResource::class);
    }

    public function store(EnrollStudentRequest $request): JsonResponse
    {
        $data = $request->validated();
        $user = $request->user();
        if ($user && $user->institution_id && (int) $data['institution_id'] !== (int) $user->institution_id) {
            abort(403, 'Cross-institution enrollment denied.');
        }

        $enrollment = $this->enrollmentService->enroll(
            institutionId: (int) $data['institution_id'],
            studentId: (int) $data['student_id'],
            offeringId: (int) $data['course_offering_id'],
            sectionId: isset($data['course_section_id']) ? (int) $data['course_section_id'] : null,
            actorId: $user?->id,
        );

        return $this->created(EnrollmentResource::make($enrollment));
    }

    public function destroy(Request $request, string $id): JsonResponse
    {
        $enrollment = Enrollment::query()
            ->where(fn ($q) => $q->where('public_id', $id)->orWhere('id', is_numeric($id) ? (int) $id : 0))
            ->firstOrFail();

        $this->enrollmentService->drop($enrollment, $request->user()?->id);

        return $this->success(['message' => 'Enrollment dropped successfully.']);
    }
}
