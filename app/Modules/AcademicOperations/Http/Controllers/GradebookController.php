<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Application\Services\GpaCalculatorService;
use App\Modules\AcademicOperations\Application\Services\GradebookService;
use App\Modules\AcademicOperations\Application\Services\TranscriptService;
use App\Modules\AcademicOperations\Domain\Models\GradeAmendment;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\AcademicOperations\Http\Requests\BatchGradesRequest;
use App\Modules\AcademicOperations\Http\Requests\RecordGradeRequest;
use App\Modules\AcademicOperations\Http\Requests\ReviewGradeAmendmentRequest;
use App\Modules\AcademicOperations\Http\Requests\StoreGradeAmendmentRequest;
use App\Modules\AcademicOperations\Http\Requests\UpdateGradeRequest;
use App\Modules\AcademicOperations\Http\Resources\GradeAmendmentResource;
use App\Modules\AcademicOperations\Http\Resources\StudentCourseGradeResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use RuntimeException;

class GradebookController extends BaseApiController
{
    public function __construct(
        private readonly GradebookService $gradebookService,
        private readonly GpaCalculatorService $gpaCalculatorService,
        private readonly TranscriptService $transcriptService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));

        $query = StudentCourseGrade::query()
            ->with(['enrollment.courseOffering.course', 'enrollment.courseOffering.term', 'enrollment.student.user'])
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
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
            if ($user->hasRole('teaching_assistant') && ! $user->hasRole('instructor')) {
                $sectionIds = $scope->assignedSectionIds($user);
                $query->whereHas('enrollment', fn ($eq) => $eq->whereIn('course_section_id', $sectionIds !== [] ? $sectionIds : [0]));
            } else {
                $offeringIds = $scope->assignedOfferingIds($user);
                $query->whereHas('enrollment', fn ($eq) => $eq->whereIn('course_offering_id', $offeringIds !== [] ? $offeringIds : [0]));
            }
        } elseif ($user && ! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'registrar', 'instructor', 'teaching_assistant', 'department_head', 'academic_advisor')) {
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
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->findOrFail($validated['enrollment_id']);

        if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $enrollment->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $grade = $this->gradebookService->recordGrade(
            $validated,
            $user?->id,
        );

        return $this->created(new StudentCourseGradeResource($grade->loadMissing(['enrollment.courseOffering.course', 'enrollment.courseOffering.term', 'enrollment.student.user'])));
    }

    public function publish(Request $request, string $grade): JsonResponse
    {
        $user = $request->user();

        $model = StudentCourseGrade::query()
            ->with('enrollment')
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $grade)->orWhere('id', is_numeric($grade) ? (int) $grade : 0))
            ->firstOrFail();

        if ($model->enrollment && ! app(InstructorScopeService::class)->canAccessOffering($user, (int) $model->enrollment->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $published = $this->gradebookService->publishGrade($model, $user?->id);

        return $this->success(new StudentCourseGradeResource($published->loadMissing(['enrollment.courseOffering.course', 'enrollment.courseOffering.term', 'enrollment.student.user'])));
    }

    public function requestAmendment(StoreGradeAmendmentRequest $request, string $grade): JsonResponse
    {
        $user = $request->user();

        $model = StudentCourseGrade::query()
            ->with('enrollment')
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $grade)->orWhere('id', is_numeric($grade) ? (int) $grade : 0))
            ->firstOrFail();

        if ($model->enrollment && ! app(InstructorScopeService::class)->canAccessOffering($user, (int) $model->enrollment->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $amendment = $this->gradebookService->requestAmendment(
            $model,
            $request->validated(),
            $user?->id,
        );

        return $this->created(new GradeAmendmentResource($amendment));
    }

    public function amendments(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));
        $scope = app(InstructorScopeService::class);

        $query = GradeAmendment::query()
            ->with([
                'studentCourseGrade.enrollment.student.user',
                'studentCourseGrade.enrollment.courseOffering.course',
            ])
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->when($user && $scope->isRestrictedInstructor($user), function ($q) use ($scope, $user): void {
                $offeringIds = $scope->assignedOfferingIds($user);
                $q->whereHas('studentCourseGrade.enrollment', fn ($eq) => $eq->whereIn('course_offering_id', $offeringIds !== [] ? $offeringIds : [0]));
            })
            ->when($request->filled('status'), fn ($q) => $q->where('status', $request->string('status')->toString()))
            ->when($request->filled('student_course_grade_id'), function ($q) use ($request): void {
                $val = (string) $request->query('student_course_grade_id');
                if (is_numeric($val)) {
                    $q->where('student_course_grade_id', (int) $val);
                } else {
                    $gradeId = StudentCourseGrade::query()->where('public_id', $val)->value('id');
                    $q->where('student_course_grade_id', $gradeId ?? 0);
                }
            })
            ->latest('id');

        return $this->paginated($query->paginate($perPage), GradeAmendmentResource::class);
    }

    public function approveAmendment(ReviewGradeAmendmentRequest $request, string $amendment): JsonResponse
    {
        $user = $request->user();
        $model = GradeAmendment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $amendment)->orWhere('id', is_numeric($amendment) ? (int) $amendment : 0))
            ->firstOrFail();

        try {
            $approved = $this->gradebookService->approveAmendment(
                $model,
                $user?->id,
                $request->validated()['note'] ?? null,
            );
        } catch (RuntimeException $e) {
            return $this->error($e->getMessage(), 409, 'INVALID_AMENDMENT_STATE');
        }

        return $this->success(new GradeAmendmentResource($approved));
    }

    public function rejectAmendment(ReviewGradeAmendmentRequest $request, string $amendment): JsonResponse
    {
        $user = $request->user();
        $model = GradeAmendment::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $amendment)->orWhere('id', is_numeric($amendment) ? (int) $amendment : 0))
            ->firstOrFail();

        try {
            $rejected = $this->gradebookService->rejectAmendment($model, $user?->id);
        } catch (RuntimeException $e) {
            return $this->error($e->getMessage(), 409, 'INVALID_AMENDMENT_STATE');
        }

        return $this->success(new GradeAmendmentResource($rejected));
    }

    public function update(UpdateGradeRequest $request, string $grade): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();
        $model = StudentCourseGrade::query()
            ->with('enrollment')
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $grade)->orWhere('id', is_numeric($grade) ? (int) $grade : 0))
            ->firstOrFail();

        if ($model->enrollment && ! app(InstructorScopeService::class)->canAccessOffering($user, (int) $model->enrollment->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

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
            if ($validated['status'] === 'published' && $user && ! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'instructor')) {
                return $this->error('Teaching assistants cannot publish grades.', 403, 'PERMISSION_DENIED');
            }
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

    public function batch(BatchGradesRequest $request): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();
        $status = $validated['status'] ?? 'published';

        if ($status === 'published' && $user && ! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'instructor')) {
            return $this->error('Teaching assistants cannot publish grades.', 403, 'PERMISSION_DENIED');
        }

        if (empty($validated['course_offering_id']) && empty($validated['grade_ids'])) {
            return $this->error('Either course_offering_id or grade_ids is required for batch grade updates.', 422, 'VALIDATION_ERROR');
        }

        $query = StudentCourseGrade::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id));

        $scope = app(InstructorScopeService::class);
        if ($user && $scope->isRestrictedInstructor($user)) {
            $offeringIds = $scope->assignedOfferingIds($user);
            $query->whereHas('enrollment', fn ($eq) => $eq->whereIn('course_offering_id', $offeringIds !== [] ? $offeringIds : [0]));
        }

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

        $affectedGrades = $status === 'published'
            ? (clone $query)->with('enrollment.courseOffering')->get()
            : collect();

        $updatePayload = ['status' => $status];
        if ($status === 'published') {
            $updatePayload['published_at'] = now();
        }

        $count = $query->update($updatePayload);

        if ($status === 'published' && $affectedGrades->isNotEmpty()) {
            $seen = [];
            foreach ($affectedGrades as $g) {
                $sid = $g->enrollment?->student_id;
                $tid = $g->enrollment?->courseOffering?->term_id;
                if ($sid && ! isset($seen["{$sid}:{$tid}"])) {
                    $seen["{$sid}:{$tid}"] = true;
                    $this->gpaCalculatorService->recalculateForStudent((int) $sid, $tid);
                }
            }
        }

        return $this->success([
            'updated_count' => $count,
            'status' => $status,
            'message' => "Batch grades updated to {$status} successfully.",
        ]);
    }

    public function myTranscript(Request $request): JsonResponse
    {
        $student = Student::query()
            ->where('user_id', $request->user()->id)
            ->first();

        if (! $student) {
            return $this->error('Student profile not found.', 404, 'STUDENT_NOT_FOUND');
        }

        return $this->success($this->transcriptService->generateForStudent($student));
    }

    public function studentTranscript(Request $request, string $studentId): JsonResponse
    {
        $user = $request->user();
        $student = Student::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(function ($q) use ($studentId): void {
                $q->where('public_id', $studentId);
                if (ctype_digit($studentId)) {
                    $q->orWhere('id', (int) $studentId);
                }
            })
            ->first();

        if (! $student) {
            return $this->error('Student not found.', 404, 'STUDENT_NOT_FOUND');
        }

        return $this->success($this->transcriptService->generateForStudent($student));
    }
}
