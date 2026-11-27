<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\AcademicOperations\Http\Requests\StoreAssignmentRequest;
use App\Modules\AcademicOperations\Http\Requests\SubmitAssignmentRequest;
use App\Modules\AcademicOperations\Http\Resources\AssignmentResource;
use App\Modules\AcademicOperations\Http\Resources\SubmissionResource;
use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Domain\Models\Submission;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Str;

class AssignmentController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $query = Assignment::query()
            ->when($request->filled('course_offering_id'), fn ($q) => $q->where('course_offering_id', $request->integer('course_offering_id')))
            ->latest('id');

        return $this->paginated(
            $query->paginate($request->integer('per_page', 15)),
            AssignmentResource::class,
        );
    }

    public function store(StoreAssignmentRequest $request): JsonResponse
    {
        $assignment = Assignment::query()->create(array_merge(
            $request->validated(),
            ['public_id' => (string) Str::ulid()],
        ));

        return $this->created(new AssignmentResource($assignment));
    }

    public function submit(SubmitAssignmentRequest $request, string $assignment): JsonResponse
    {
        $assignmentModel = Assignment::query()
            ->where('public_id', $assignment)
            ->firstOrFail();

        $submission = Submission::query()->create(array_merge(
            $request->validated(),
            [
                'public_id' => (string) Str::ulid(),
                'assignment_id' => $assignmentModel->id,
                'status' => 'submitted',
                'submitted_at' => now(),
            ],
        ));

        return $this->created(new SubmissionResource($submission));
    }

    public function gradeSubmission(Request $request, string $assignment, string $submission): JsonResponse
    {
        $validated = $request->validate([
            'score' => ['required', 'numeric', 'min:0'],
            'feedback' => ['sometimes', 'nullable', 'string', 'max:1000'],
        ]);

        $submissionModel = Submission::query()
            ->where('public_id', $submission)
            ->orWhere('id', is_numeric($submission) ? (int) $submission : 0)
            ->firstOrFail();

        $submissionModel->forceFill([
            'score' => $validated['score'],
            'status' => 'graded',
            'feedback' => $validated['feedback'] ?? null,
            'graded_by' => $request->user()?->id,
            'graded_at' => now(),
        ])->save();

        return $this->success(new SubmissionResource($submissionModel->fresh()));
    }
}
