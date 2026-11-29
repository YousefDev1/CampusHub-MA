<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Domain\Models\Submission;
use App\Modules\AcademicOperations\Domain\Models\SubmissionAttachment;
use App\Modules\AcademicOperations\Http\Requests\GradeSubmissionRequest;
use App\Modules\AcademicOperations\Http\Requests\StoreAssignmentRequest;
use App\Modules\AcademicOperations\Http\Requests\SubmitAssignmentRequest;
use App\Modules\AcademicOperations\Http\Resources\AssignmentResource;
use App\Modules\AcademicOperations\Http\Resources\SubmissionResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Arr;
use Illuminate\Support\Str;

class AssignmentController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $query = Assignment::query()
            ->when($request->filled('course_offering_id'), fn ($q) => $q->where('course_offering_id', $request->integer('course_offering_id')))
            ->latest('id');

        return $this->paginated(
            $query->paginate(max(1, min($request->integer('per_page', 15), 100))),
            AssignmentResource::class,
        );
    }

    public function show(Request $request, string $assignment): JsonResponse
    {
        $model = Assignment::query()
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        return $this->success(new AssignmentResource($model));
    }

    public function store(StoreAssignmentRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $data = Arr::only($validated, ['course_offering_id', 'title', 'max_score', 'due_at']);
        $data['institution_id'] = $request->user()?->institution_id ?? 1;
        $data['public_id'] = (string) Str::ulid();

        $assignment = Assignment::query()->create($data);

        return $this->created(new AssignmentResource($assignment));
    }

    public function submissions(Request $request, string $assignment): JsonResponse
    {
        $assignmentModel = Assignment::query()
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        $paginator = Submission::query()
            ->with('assignment')
            ->where('assignment_id', $assignmentModel->id)
            ->latest('id')
            ->paginate(max(1, min($request->integer('per_page', 20), 100)));

        return $this->paginated($paginator, SubmissionResource::class);
    }

    public function submit(SubmitAssignmentRequest $request, string $assignment): JsonResponse
    {
        $assignmentModel = Assignment::query()
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        $validated = $request->validated();

        $submission = Submission::query()->updateOrCreate(
            [
                'assignment_id' => $assignmentModel->id,
                'student_id' => $validated['student_id'],
            ],
            [
                'institution_id' => $assignmentModel->institution_id,
                'status' => 'submitted',
                'submitted_at' => now(),
            ],
        );

        if (! empty($validated['attachment_media_id'])) {
            SubmissionAttachment::query()->firstOrCreate([
                'submission_id' => $submission->id,
                'media_file_id' => (int) $validated['attachment_media_id'],
            ]);
        }

        return $this->created(new SubmissionResource($submission->fresh(['assignment'])));
    }

    public function gradeSubmission(GradeSubmissionRequest $request, string $assignment, string $submission): JsonResponse
    {
        $validated = $request->validated();
        $assignmentModel = Assignment::query()
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        $submissionModel = Submission::query()
            ->where('assignment_id', $assignmentModel->id)
            ->where(fn ($q) => $q->where('public_id', $submission)->orWhere('id', is_numeric($submission) ? (int) $submission : 0))
            ->firstOrFail();

        $submissionModel->forceFill([
            'score' => $validated['score'],
            'status' => 'graded',
            'feedback' => $validated['feedback'] ?? null,
            'graded_by' => $request->user()?->id,
            'graded_at' => now(),
        ])->save();

        return $this->success(new SubmissionResource($submissionModel->fresh(['assignment'])));
    }
}
