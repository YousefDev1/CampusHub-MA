<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Application\Services\GpaCalculatorService;
use App\Modules\AcademicOperations\Application\Services\GradebookService;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\AcademicOperations\Http\Requests\RecordGradeRequest;
use App\Modules\AcademicOperations\Http\Requests\UpdateGradeRequest;
use App\Modules\AcademicOperations\Http\Resources\StudentCourseGradeResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class GradebookController extends BaseApiController
{
    public function __construct(
        private readonly GradebookService $gradebookService,
        private readonly GpaCalculatorService $gpaCalculatorService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));

        $query = StudentCourseGrade::query()
            ->with(['enrollment.courseOffering.course', 'enrollment.courseOffering.term', 'enrollment.student.user'])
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
            ->when($request->filled('term_id'), function ($q) use ($request): void {
                $val = (string) $request->query('term_id');
                $q->whereHas('enrollment.courseOffering', function ($oq) use ($val): void {
                    if (is_numeric($val)) {
                        $oq->where('term_id', (int) $val);
                    } else {
                        $oq->whereHas('term', fn ($tq) => $tq->where('public_id', $val));
                    }
                });
            })
            ->when($request->filled('status'), fn ($q) => $q->where('status', $request->string('status')->toString()));

        $scope = app(InstructorScopeService::class);
        if ($user && $scope->isRestrictedInstructor($user)) {
            $offeringIds = $scope->assignedOfferingIds($user);
            $query->whereHas('enrollment', fn ($eq) => $eq->whereIn('course_offering_id', $offeringIds !== [] ? $offeringIds : [0]));
        } elseif ($user && ! $user->hasRole('admin', 'instructor')) {
            $studentId = Student::query()->where('user_id', $user->id)->value('id');
            $query->where('status', 'published')
                ->whereHas('enrollment', fn ($eq) => $eq->where('student_id', $studentId ?? 0));
        }

        return $this->paginated(
            $query->latest('id')->paginate($perPage),
            StudentCourseGradeResource::class,
        );
    }

    public function recordGrade(RecordGradeRequest $request): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();

        $enrollment = Enrollment::query()
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->findOrFail($validated['enrollment_id']);

        if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $enrollment->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        if ($user && ! $user->hasRole('admin') && array_key_exists('final_score', $validated) && $validated['final_score'] !== null) {
            return $this->error(
                'Instructors can only enter coursework scores (0-40). Final exam scores are restricted.',
                403,
                'FINAL_SCORE_RESTRICTED',
            );
        }

        $grade = $this->gradebookService->recordGrade(
            $validated,
            $user?->id,
            isAdmin: (bool) ($user && $user->hasRole('admin')),
        );

        return $this->created(new StudentCourseGradeResource($grade->loadMissing(['enrollment.courseOffering.course', 'enrollment.courseOffering.term', 'enrollment.student.user'])));
    }

    public function publish(Request $request, string $grade): JsonResponse
    {
        $user = $request->user();

        $model = StudentCourseGrade::query()
            ->with('enrollment')
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $grade)->orWhere('id', is_numeric($grade) ? (int) $grade : 0))
            ->firstOrFail();

        if ($model->enrollment && ! app(InstructorScopeService::class)->canAccessOffering($user, (int) $model->enrollment->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        if ($user && ! $user->hasRole('admin') && array_key_exists('final_score', $validated) && $validated['final_score'] !== null) {
            return $this->error(
                'Instructors can only edit coursework scores (0-40). Final exam scores are restricted.',
                403,
                'FINAL_SCORE_RESTRICTED',
            );
        }

        $published = $this->gradebookService->publishGrade($model, $user?->id);

        return $this->success(new StudentCourseGradeResource($published->loadMissing(['enrollment.courseOffering.course', 'enrollment.courseOffering.term', 'enrollment.student.user'])));
    }

    public function unpublish(Request $request, string $grade): JsonResponse
    {
        $user = $request->user();

        $model = StudentCourseGrade::query()
            ->with('enrollment')
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $grade)->orWhere('id', is_numeric($grade) ? (int) $grade : 0))
            ->firstOrFail();

        if ($model->enrollment && ! app(InstructorScopeService::class)->canAccessOffering($user, (int) $model->enrollment->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $unpublished = $this->gradebookService->unpublishGrade($model, $user?->id);

        return $this->success(new StudentCourseGradeResource($unpublished->loadMissing(['enrollment.courseOffering.course', 'enrollment.courseOffering.term', 'enrollment.student.user'])));
    }

    public function update(UpdateGradeRequest $request, string $grade): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();
        $model = StudentCourseGrade::query()
            ->with('enrollment')
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $grade)->orWhere('id', is_numeric($grade) ? (int) $grade : 0))
            ->firstOrFail();

        if ($model->enrollment && ! app(InstructorScopeService::class)->canAccessOffering($user, (int) $model->enrollment->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        if ($user && ! $user->hasRole('admin') && array_key_exists('final_score', $validated) && $validated['final_score'] !== null) {
            return $this->error(
                'Instructors can only edit coursework scores (0-40). Final exam scores are restricted.',
                403,
                'FINAL_SCORE_RESTRICTED',
            );
        }

        $payload = [];
        if (array_key_exists('coursework_score', $validated)) {
            $payload['coursework_score'] = (float) ($validated['coursework_score'] ?? 0);
        }
        if (array_key_exists('final_score', $validated)) {
            $payload['final_score'] = (float) ($validated['final_score'] ?? 0);
        }
        if (array_key_exists('coursework_score', $validated) || array_key_exists('final_score', $validated)) {
            $cw = $payload['coursework_score'] ?? (float) ($model->coursework_score ?? 0);
            $fn = $payload['final_score'] ?? (float) ($model->final_score ?? 0);
            $payload['total_score'] = min(100.0, round($cw + $fn, 2));
        } elseif (array_key_exists('total_score', $validated) || array_key_exists('numeric_score', $validated)) {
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

        if (($payload['status'] ?? null) === 'published') {
            $enrollment = $model->enrollment()->with('courseOffering')->first();
            if ($enrollment?->student_id) {
                $this->gpaCalculatorService->recalculateForStudent(
                    (int) $enrollment->student_id,
                    $enrollment->courseOffering?->term_id,
                );
            }
        }

        return $this->success(new StudentCourseGradeResource($model->fresh(['enrollment.courseOffering.course', 'enrollment.courseOffering.term', 'enrollment.student.user'])));
    }
}
