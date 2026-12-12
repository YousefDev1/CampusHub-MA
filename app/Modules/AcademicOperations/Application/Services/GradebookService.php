<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Application\Services;

use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Domain\Models\GradeAmendment;
use App\Modules\AcademicOperations\Domain\Models\GradeStatusHistory;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Shared\Outbox\OutboxPublisher;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use RuntimeException;

class GradebookService
{
    public function __construct(
        private readonly OutboxPublisher $outboxPublisher,
        private readonly ?GpaCalculatorService $gpaCalculator = null,
    ) {}

    /**
     * Calculate a weighted percentage score using exact bcmath arithmetic.
     *
     * @param  array<int, array{score: string|int|float, max_score: string|int|float, weight: string|int|float}>  $components
     */
    public function calculateWeightedScore(array $components): string
    {
        $totalWeightedScore = '0.0000';
        $totalWeight = '0.0000';

        foreach ($components as $component) {
            $score = (string) $component['score'];
            $maxScore = (string) $component['max_score'];
            $weight = (string) $component['weight'];

            if (bccomp($maxScore, '0', 4) <= 0) {
                continue;
            }

            $ratio = bcdiv($score, $maxScore, 6);
            $weighted = bcmul($ratio, $weight, 6);
            $totalWeightedScore = bcadd($totalWeightedScore, $weighted, 6);
            $totalWeight = bcadd($totalWeight, $weight, 6);
        }

        if (bccomp($totalWeight, '0', 4) <= 0) {
            return '0.00';
        }

        $percentage = bcmul(bcdiv($totalWeightedScore, $totalWeight, 6), '100', 4);

        return bcadd($percentage, '0', 2);
    }

    /**
     * Record or update a student course grade (rejects already-published grades).
     *
     * @param  array<string, mixed>  $data
     */
    public function recordGrade(array $data, ?int $actorId = null): StudentCourseGrade
    {
        return DB::transaction(function () use ($data, $actorId): StudentCourseGrade {
            $grade = StudentCourseGrade::query()
                ->where('enrollment_id', $data['enrollment_id'])
                ->first();

            if ($grade !== null && $grade->status === 'published') {
                throw new RuntimeException('Cannot modify an already-published grade.');
            }

            if ($grade === null) {
                $enrollment = Enrollment::query()
                    ->findOrFail($data['enrollment_id']);

                $schemeId = $data['grading_scheme_id']
                    ?? GradingScheme::query()
                        ->where('institution_id', $enrollment->institution_id)
                        ->orderByDesc('is_default')
                        ->value('id');

                $grade = StudentCourseGrade::query()->create([
                    'public_id' => (string) Str::ulid(),
                    'institution_id' => $enrollment->institution_id,
                    'enrollment_id' => $data['enrollment_id'],
                    'grading_scheme_id' => $schemeId,
                    'total_score' => $data['numeric_score'] ?? $data['total_score'],
                    'letter_grade' => $data['letter_grade'] ?? null,
                    'grade_points' => $data['grade_points'] ?? null,
                    'status' => $data['status'] ?? 'draft',
                ]);

                GradeStatusHistory::query()->create([
                    'student_course_grade_id' => $grade->id,
                    'from_status' => null,
                    'to_status' => $grade->status,
                    'changed_by' => $actorId,
                    'reason' => $data['reason'] ?? 'Initial grade recorded',
                ]);

                return $grade;
            }

            $fromStatus = $grade->status;
            $toStatus = $data['status'] ?? $fromStatus;

            $grade->update([
                'grading_scheme_id' => $data['grading_scheme_id'] ?? $grade->grading_scheme_id,
                'total_score' => $data['numeric_score'] ?? $data['total_score'] ?? $grade->total_score,
                'letter_grade' => $data['letter_grade'] ?? $grade->letter_grade,
                'grade_points' => $data['grade_points'] ?? $grade->grade_points,
                'status' => $toStatus,
            ]);

            if ($fromStatus !== $toStatus) {
                GradeStatusHistory::query()->create([
                    'student_course_grade_id' => $grade->id,
                    'from_status' => $fromStatus,
                    'to_status' => $toStatus,
                    'changed_by' => $actorId,
                    'reason' => $data['reason'] ?? 'Grade updated',
                ]);
            }

            return $grade->refresh();
        });
    }

    /**
     * Publish a draft or approved grade, recording status history and outbox event.
     */
    public function publishGrade(StudentCourseGrade $grade, ?int $actorId = null): StudentCourseGrade
    {
        if ($grade->status === 'published') {
            throw new RuntimeException('Grade is already published and cannot be modified.');
        }

        if (! in_array($grade->status, ['draft', 'submitted', 'approved'], true)) {
            throw new RuntimeException("Cannot publish grade from status '{$grade->status}'.");
        }

        return DB::transaction(function () use ($grade, $actorId): StudentCourseGrade {
            $fromStatus = $grade->status;
            $publishedAt = now();

            $grade->update([
                'status' => 'published',
                'published_at' => $publishedAt,
            ]);

            GradeStatusHistory::query()->create([
                'student_course_grade_id' => $grade->id,
                'from_status' => $fromStatus,
                'to_status' => 'published',
                'changed_by' => $actorId,
                'reason' => 'Grade published',
            ]);

            $enrollment = $grade->enrollment()->with('courseOffering')->withoutGlobalScopes()->first();

            $this->outboxPublisher->record(
                aggregateType: 'student_course_grade',
                aggregateId: (string) $grade->public_id,
                eventType: 'grades.published',
                payload: [
                    'grade_id' => $grade->public_id,
                    'enrollment_id' => $grade->enrollment_id,
                    'course_offering_id' => $enrollment?->course_offering_id,
                    'student_id' => $enrollment?->student_id,
                    'numeric_score' => $grade->total_score,
                    'letter_grade' => $grade->letter_grade,
                    'published_at' => $publishedAt->toIso8601ZuluString(),
                    'published_by' => $actorId,
                ],
            );

            if ($enrollment?->student_id) {
                ($this->gpaCalculator ?? app(GpaCalculatorService::class))
                    ->recalculateForStudent((int) $enrollment->student_id, $enrollment->courseOffering?->term_id);
            }

            return $grade->refresh();
        });
    }

    /**
     * Request an amendment for an existing grade.
     *
     * @param  array<string, mixed>  $data
     */
    public function requestAmendment(StudentCourseGrade $grade, array $data, ?int $actorId = null): GradeAmendment
    {
        return DB::transaction(function () use ($grade, $data, $actorId): GradeAmendment {
            return GradeAmendment::query()->create([
                'public_id' => (string) Str::ulid(),
                'institution_id' => $grade->institution_id,
                'student_course_grade_id' => $grade->id,
                'previous_score' => $grade->total_score,
                'new_score' => $data['proposed_numeric_score'],
                'reason' => $data['reason'],
                'status' => 'pending',
                'requested_by' => $actorId,
            ]);
        });
    }

    /**
     * Approve a pending grade amendment, applying the new score and recalculating GPA if published.
     */
    public function approveAmendment(GradeAmendment $amendment, ?int $actorId = null, ?string $note = null): GradeAmendment
    {
        return DB::transaction(function () use ($amendment, $actorId, $note): GradeAmendment {
            $locked = GradeAmendment::query()
                ->whereKey($amendment->id)
                ->lockForUpdate()
                ->firstOrFail();

            if ($locked->status !== 'pending') {
                throw new RuntimeException("Cannot approve grade amendment from status '{$locked->status}'.");
            }

            $locked->forceFill([
                'status' => 'approved',
                'approved_by' => $actorId,
                'approved_at' => now(),
            ])->save();

            $grade = StudentCourseGrade::query()
                ->whereKey($locked->student_course_grade_id)
                ->lockForUpdate()
                ->first();

            if ($grade) {
                $previousStatus = $grade->status;
                $grade->forceFill([
                    'total_score' => $locked->new_score,
                ])->save();

                GradeStatusHistory::query()->create([
                    'student_course_grade_id' => $grade->id,
                    'from_status' => $previousStatus,
                    'to_status' => $grade->status,
                    'changed_by' => $actorId,
                    'reason' => $note ?: "Grade amendment approved ({$locked->previous_score} -> {$locked->new_score})",
                ]);

                if ($grade->status === 'published') {
                    $enrollment = $grade->enrollment()->with('courseOffering')->withoutGlobalScopes()->first();
                    if ($enrollment?->student_id) {
                        ($this->gpaCalculator ?? app(GpaCalculatorService::class))
                            ->recalculateForStudent((int) $enrollment->student_id, $enrollment->courseOffering?->term_id);
                    }
                }
            }

            return $locked->refresh();
        });
    }

    /**
     * Reject a pending grade amendment.
     */
    public function rejectAmendment(GradeAmendment $amendment, ?int $actorId = null): GradeAmendment
    {
        return DB::transaction(function () use ($amendment, $actorId): GradeAmendment {
            $locked = GradeAmendment::query()
                ->whereKey($amendment->id)
                ->lockForUpdate()
                ->firstOrFail();

            if ($locked->status !== 'pending') {
                throw new RuntimeException("Cannot reject grade amendment from status '{$locked->status}'.");
            }

            $locked->forceFill([
                'status' => 'rejected',
                'approved_by' => $actorId,
                'approved_at' => now(),
            ])->save();

            return $locked->refresh();
        });
    }
}
