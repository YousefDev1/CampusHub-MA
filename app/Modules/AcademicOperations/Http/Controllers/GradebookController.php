<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\AcademicOperations\Application\Services\GradebookService;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\AcademicOperations\Http\Requests\BatchGradesRequest;
use App\Modules\AcademicOperations\Http\Requests\RecordGradeRequest;
use App\Modules\AcademicOperations\Http\Requests\StoreGradeAmendmentRequest;
use App\Modules\AcademicOperations\Http\Requests\UpdateGradeRequest;
use App\Modules\AcademicOperations\Http\Resources\GradeAmendmentResource;
use App\Modules\AcademicOperations\Http\Resources\StudentCourseGradeResource;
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
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));

        $query = StudentCourseGrade::query()
            ->with('enrollment')
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->when($request->filled('course_offering_id'), function ($q) use ($request): void {
                $val = (string) $request->query('course_offering_id');
                $q->whereHas('enrollment', function ($eq) use ($val): void {
                    $eq->where(function ($sub) use ($val): void {
                        if (is_numeric($val)) {
                            $sub->where('course_offering_id', (int) $val);
                        } else {
                            $sub->whereHas('courseOffering', fn ($oq) => $oq->where('public_id', $val));
                        }
                    });
                });
            })
            ->when($request->filled('student_id'), function ($q) use ($request): void {
                $val = (string) $request->query('student_id');
                $q->whereHas('enrollment', function ($eq) use ($val): void {
                    if (is_numeric($val)) {
                        $eq->where('student_id', (int) $val);
                    } else {
                        $eq->whereHas('student', fn ($sq) => $sq->where('public_id', $val));
                    }
                });
            })
            ->when($request->filled('status'), fn ($q) => $q->where('status', $request->string('status')->toString()));

        if ($user && $user->hasRole('student') && ! $user->hasRole('super_admin', 'university_admin', 'registrar', 'instructor', 'teaching_assistant', 'department_head', 'academic_advisor')) {
            $studentId = \App\Modules\Identity\Domain\Models\Student::query()->where('user_id', $user->id)->value('id');
            $query->whereHas('enrollment', fn ($eq) => $eq->where('student_id', $studentId ?? 0));
        }

        return $this->paginated(
            $query->latest('id')->paginate($perPage),
            StudentCourseGradeResource::class,
        );
    }

    public function recordGrade(RecordGradeRequest $request): JsonResponse
    {
        $grade = $this->gradebookService->recordGrade(
            $request->validated(),
            $request->user()?->id,
        );

        return $this->created(new StudentCourseGradeResource($grade->loadMissing('enrollment')));
    }

    public function publish(Request $request, string $grade): JsonResponse
    {
        $model = StudentCourseGrade::query()
            ->where(fn ($q) => $q->where('public_id', $grade)->orWhere('id', is_numeric($grade) ? (int) $grade : 0))
            ->firstOrFail();

        $published = $this->gradebookService->publishGrade($model, $request->user()?->id);

        return $this->success(new StudentCourseGradeResource($published->loadMissing('enrollment')));
    }

    public function requestAmendment(StoreGradeAmendmentRequest $request, string $grade): JsonResponse
    {
        $model = StudentCourseGrade::query()
            ->where(fn ($q) => $q->where('public_id', $grade)->orWhere('id', is_numeric($grade) ? (int) $grade : 0))
            ->firstOrFail();

        $amendment = $this->gradebookService->requestAmendment(
            $model,
            $request->validated(),
            $request->user()?->id,
        );

        return $this->created(new GradeAmendmentResource($amendment));
    }

    public function update(UpdateGradeRequest $request, string $grade): JsonResponse
    {
        $validated = $request->validated();
        $model = StudentCourseGrade::query()
            ->where(fn ($q) => $q->where('public_id', $grade)->orWhere('id', is_numeric($grade) ? (int) $grade : 0))
            ->firstOrFail();

        $payload = [];
        if (array_key_exists('total_score', $validated) || array_key_exists('numeric_score', $validated)) {
            $payload['total_score'] = $validated['total_score'] ?? $validated['numeric_score'];
        }
        if (array_key_exists('letter_grade', $validated)) {
            $payload['letter_grade'] = $validated['letter_grade'];
        }
        if (array_key_exists('grade_points', $validated)) {
            $payload['grade_points'] = $validated['grade_points'];
        }
        if (array_key_exists('status', $validated)) {
            $payload['status'] = $validated['status'];
            if ($validated['status'] === 'published') {
                $payload['published_at'] = now();
            }
        }

        $model->fill($payload)->save();

        return $this->success(new StudentCourseGradeResource($model->fresh(['enrollment'])));
    }

    public function batch(BatchGradesRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $status = $validated['status'] ?? 'published';
        $query = StudentCourseGrade::query();

        if (! empty($validated['course_offering_id'])) {
            $offeringVal = $validated['course_offering_id'];
            $query->whereHas('enrollment', function ($eq) use ($offeringVal): void {
                if (is_numeric($offeringVal)) {
                    $eq->where('course_offering_id', (int) $offeringVal);
                } else {
                    $eq->whereHas('courseOffering', fn ($oq) => $oq->where('public_id', (string) $offeringVal));
                }
            });
        }

        if (! empty($validated['grade_ids'])) {
            $ids = $validated['grade_ids'];
            $query->where(fn ($q) => $q->whereIn('public_id', $ids)->orWhereIn('id', array_filter($ids, 'is_numeric')));
        }

        $updatePayload = ['status' => $status];
        if ($status === 'published') {
            $updatePayload['published_at'] = now();
        }

        $count = $query->update($updatePayload);

        return $this->success([
            'updated_count' => $count,
            'status' => $status,
            'message' => "Batch grades updated to {$status} successfully.",
        ]);
    }
}
