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

    public function update(Request $request, string $grade): JsonResponse
    {
        $validated = $request->validate([
            'total_score' => ['sometimes', 'numeric', 'min:0'],
            'letter_grade' => ['sometimes', 'nullable', 'string', 'max:5'],
            'status' => ['sometimes', 'string', 'in:draft,submitted,published'],
        ]);

        $model = StudentCourseGrade::query()
            ->where('public_id', $grade)
            ->orWhere('id', is_numeric($grade) ? (int) $grade : 0)
            ->firstOrFail();

        $model->fill($validated)->save();

        return $this->success(new StudentCourseGradeResource($model->fresh()));
    }

    public function batch(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'course_offering_id' => ['sometimes', 'integer'],
            'grade_ids' => ['sometimes', 'array'],
            'status' => ['sometimes', 'string', 'in:submitted,published'],
        ]);

        $status = $validated['status'] ?? 'published';
        $query = StudentCourseGrade::query();

        if (! empty($validated['course_offering_id'])) {
            $query->where('course_offering_id', $validated['course_offering_id']);
        }

        if (! empty($validated['grade_ids'])) {
            $query->whereIn('public_id', $validated['grade_ids']);
        }

        $count = $query->update(['status' => $status]);

        return $this->success([
            'updated_count' => $count,
            'status' => $status,
            'message' => "Batch grades updated to {$status} successfully.",
        ]);
    }
}
