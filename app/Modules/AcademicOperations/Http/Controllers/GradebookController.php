<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\AcademicOperations\Application\Services\GradebookService;
use App\Modules\AcademicOperations\Http\Requests\RecordGradeRequest;
use App\Modules\AcademicOperations\Http\Requests\StoreGradeAmendmentRequest;
use App\Modules\AcademicOperations\Http\Resources\GradeAmendmentResource;
use App\Modules\AcademicOperations\Http\Resources\StudentCourseGradeResource;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class GradebookController extends BaseApiController
{
    public function __construct(
        private readonly GradebookService $gradebookService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $query = StudentCourseGrade::query()
            ->when($request->filled('course_offering_id'), fn ($q) => $q->where('course_offering_id', $request->integer('course_offering_id')))
            ->when($request->filled('student_id'), fn ($q) => $q->where('student_id', $request->integer('student_id')))
            ->when($request->filled('status'), fn ($q) => $q->where('status', $request->string('status')->toString()))
            ->latest('id');

        return $this->paginated(
            $query->paginate($request->integer('per_page', 15)),
            StudentCourseGradeResource::class,
        );
    }

    public function recordGrade(RecordGradeRequest $request): JsonResponse
    {
        $grade = $this->gradebookService->recordGrade(
            $request->validated(),
            $request->user()?->id,
        );

        return $this->created(new StudentCourseGradeResource($grade));
    }

    public function publish(Request $request, string $grade): JsonResponse
    {
        $model = StudentCourseGrade::query()
            ->where('public_id', $grade)
            ->firstOrFail();

        $published = $this->gradebookService->publishGrade($model, $request->user()?->id);

        return $this->success(new StudentCourseGradeResource($published));
    }

    public function requestAmendment(StoreGradeAmendmentRequest $request, string $grade): JsonResponse
    {
        $model = StudentCourseGrade::query()
            ->where('public_id', $grade)
            ->firstOrFail();

        $amendment = $this->gradebookService->requestAmendment(
            $model,
            $request->validated(),
            $request->user()?->id,
        );

        return $this->created(new GradeAmendmentResource($amendment));
    }
}
