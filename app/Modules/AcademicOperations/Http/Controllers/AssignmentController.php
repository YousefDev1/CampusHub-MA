<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Domain\Models\Submission;
use App\Modules\AcademicOperations\Domain\Models\SubmissionAttachment;
use App\Modules\AcademicOperations\Http\Requests\GradeSubmissionRequest;
use App\Modules\AcademicOperations\Http\Requests\StoreAssignmentRequest;
use App\Modules\AcademicOperations\Http\Requests\SubmitAssignmentRequest;
use App\Modules\AcademicOperations\Http\Requests\UpdateAssignmentRequest;
use App\Modules\AcademicOperations\Http\Resources\AssignmentResource;
use App\Modules\AcademicOperations\Http\Resources\SubmissionResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Arr;
use Illuminate\Support\Str;

class AssignmentController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $isAcademicStaff = $user && $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'instructor', 'teaching_assistant');

        $scope = app(InstructorScopeService::class);
        $query = Assignment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->when(! $isAcademicStaff, fn ($q) => $q->where('is_published', true))
            ->when($user && $scope->isRestrictedInstructor($user), function ($q) use ($scope, $user): void {
                $offeringIds = $scope->assignedOfferingIds($user);
                $q->whereIn('course_offering_id', $offeringIds !== [] ? $offeringIds : [0]);
            })
            ->when($request->filled('course_offering_id'), function ($q) use ($request): void {
                $val = (string) $request->query('course_offering_id');
                if (is_numeric($val)) {
                    $q->where('course_offering_id', (int) $val);
                } else {
                    $offeringId = CourseOffering::query()->where('public_id', $val)->value('id');
                    $q->where('course_offering_id', $offeringId ?? 0);
                }
            })
            ->latest('id');

        return $this->paginated(
            $query->paginate(max(1, min($request->integer('per_page', 15), 100))),
            AssignmentResource::class,
        );
    }

    public function show(Request $request, string $assignment): JsonResponse
    {
        $user = $request->user();
        $isAcademicStaff = $user && $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'instructor', 'teaching_assistant');

        $model = Assignment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->when(! $isAcademicStaff, fn ($q) => $q->where('is_published', true))
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        return $this->success(new AssignmentResource($model));
    }

    public function store(StoreAssignmentRequest $request): JsonResponse
    {
        $user = $request->user();
        if (! $user?->institution_id) {
            return $this->error('User is not scoped to an institution.', 403, 'INSTITUTION_REQUIRED');
        }

        $validated = $request->validated();
        if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $validated['course_offering_id'])) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $data = Arr::only($validated, ['course_offering_id', 'title', 'description', 'max_score', 'weight', 'due_at', 'is_published']);
        $data['institution_id'] = $user->institution_id;
        $data['public_id'] = (string) Str::ulid();

        $assignment = Assignment::query()->create($data);

        return $this->created(new AssignmentResource($assignment));
    }

    public function update(UpdateAssignmentRequest $request, string $assignment): JsonResponse
    {
        $user = $request->user();
        $model = Assignment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $model->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $validated = $request->validated();
        if (isset($validated['course_offering_id']) && (int) $validated['course_offering_id'] !== (int) $model->course_offering_id) {
            if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $validated['course_offering_id'])) {
                return $this->error('You are not assigned to the target course offering.', 403, 'PERMISSION_DENIED');
            }
        }

        $data = Arr::only($validated, ['course_offering_id', 'title', 'description', 'max_score', 'weight', 'due_at', 'is_published']);
        $model->fill($data)->save();

        return $this->success(new AssignmentResource($model->fresh()));
    }

    public function destroy(Request $request, string $assignment): JsonResponse
    {
        $user = $request->user();
        $model = Assignment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $model->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        try {
            $model->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete assignment because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Assignment deleted successfully.']);
    }

    public function submissions(Request $request, string $assignment): JsonResponse
    {
        $user = $request->user();

        $assignmentModel = Assignment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $assignmentModel->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $paginator = Submission::query()
            ->with(['assignment', 'student.user', 'attachments.mediaFile'])
            ->where('assignment_id', $assignmentModel->id)
            ->latest('id')
            ->paginate(max(1, min($request->integer('per_page', 20), 100)));

        return $this->paginated($paginator, SubmissionResource::class);
    }

    public function submit(SubmitAssignmentRequest $request, string $assignment): JsonResponse
    {
        $user = $request->user();
        $assignmentModel = Assignment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        $validated = $request->validated();
        $isStaff = $user && $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'instructor', 'teaching_assistant');

        if ($user && ! $isStaff) {
            $ownStudentId = Student::query()->where('user_id', $user->id)->value('id');
            if (! $ownStudentId || (int) $validated['student_id'] !== (int) $ownStudentId) {
                return $this->error('Students can only submit assignments for themselves.', 403, 'FORBIDDEN');
            }
        }

        $submission = Submission::query()->updateOrCreate(
            [
                'assignment_id' => $assignmentModel->id,
                'student_id' => $validated['student_id'],
            ],
            [
                'institution_id' => $assignmentModel->institution_id,
                'content' => $validated['content'] ?? null,
                'status' => 'submitted',
                'submitted_at' => now(),
            ],
        );

        if (! empty($validated['attachment_media_id'])) {
            $rawMedia = $validated['attachment_media_id'];
            $media = MediaFile::query()
                ->where('institution_id', $assignmentModel->institution_id)
                ->when(! $isStaff, fn ($q) => $q->where('uploaded_by', $user->id))
                ->where(fn ($q) => is_numeric($rawMedia) ? $q->where('id', (int) $rawMedia) : $q->where('public_id', (string) $rawMedia))
                ->first();

            if (! $media) {
                return $this->error('Attachment media file not found or access denied.', 403, 'FORBIDDEN');
            }

            SubmissionAttachment::query()->firstOrCreate([
                'submission_id' => $submission->id,
                'media_file_id' => $media->id,
            ]);
        }

        return $this->created(new SubmissionResource($submission->fresh(['assignment', 'student.user', 'attachments.mediaFile'])));
    }

    public function gradeSubmission(GradeSubmissionRequest $request, string $assignment, string $submission): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();

        $assignmentModel = Assignment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $assignment)->orWhere('id', is_numeric($assignment) ? (int) $assignment : 0))
            ->firstOrFail();

        if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $assignmentModel->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $submissionModel = Submission::query()
            ->where('assignment_id', $assignmentModel->id)
            ->where(fn ($q) => $q->where('public_id', $submission)->orWhere('id', is_numeric($submission) ? (int) $submission : 0))
            ->firstOrFail();

        $submissionModel->forceFill([
            'score' => $validated['score'],
            'status' => 'graded',
            'feedback' => $validated['feedback'] ?? null,
            'graded_by' => $user?->id,
            'graded_at' => now(),
        ])->save();

        return $this->success(new SubmissionResource($submissionModel->fresh(['assignment', 'student.user', 'attachments.mediaFile'])));
    }
}
