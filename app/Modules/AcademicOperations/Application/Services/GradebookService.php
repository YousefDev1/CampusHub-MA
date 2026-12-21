<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Application\Services;

use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use RuntimeException;

class GradebookService
{
    public function __construct(
        private readonly ?GpaCalculatorService $gpaCalculator = null,
    ) {}

    /**
     * Record or update a student course grade.
     *
     * @param  array<string, mixed>  $data
     */
    public function recordGrade(array $data, ?int $actorId = null, bool $isAdmin = true): StudentCourseGrade
    {
        return DB::transaction(function () use ($data, $isAdmin): StudentCourseGrade {
            $grade = StudentCourseGrade::query()
                ->where('enrollment_id', $data['enrollment_id'])
                ->first();

            $hasComponents = array_key_exists('coursework_score', $data) || array_key_exists('final_score', $data);

            if ($grade === null) {
                $enrollment = Enrollment::query()
                    ->findOrFail($data['enrollment_id']);

                $schemeId = $data['grading_scheme_id']
                    ?? GradingScheme::query()
                        ->where('institution_id', $enrollment->institution_id)
                        ->orderByDesc('is_default')
                        ->value('id');

                $status = $data['status'] ?? 'draft';
                $coursework = $hasComponents
                    ? (float) ($data['coursework_score'] ?? 0)
                    : 0.0;
                $final = $isAdmin
                    ? ($hasComponents ? (float) ($data['final_score'] ?? 0) : (float) ($data['numeric_score'] ?? $data['total_score'] ?? 0))
                    : 0.0;
                $total = ($hasComponents || ! $isAdmin)
                    ? min(100.0, round($coursework + $final, 2))
                    : (float) ($data['numeric_score'] ?? $data['total_score'] ?? 0);

                $grade = StudentCourseGrade::query()->create([
                    'public_id' => (string) Str::ulid(),
                    'institution_id' => $enrollment->institution_id,
                    'enrollment_id' => $data['enrollment_id'],
                    'grading_scheme_id' => $schemeId,
                    'coursework_score' => $coursework,
                    'final_score' => $final,
                    'total_score' => $total,
                    'letter_grade' => $data['letter_grade'] ?? $this->scoreToLetter($total),
                    'grade_points' => $data['grade_points'] ?? $this->scoreToPoints($total),
                    'status' => $status,
                    'published_at' => $status === 'published' ? now() : null,
                ]);

                if ($status === 'published') {
                    ($this->gpaCalculator ?? app(GpaCalculatorService::class))
                        ->recalculateForStudent((int) $enrollment->student_id, $enrollment->courseOffering?->term_id);
                }

                return $grade;
            }

            $toStatus = $data['status'] ?? $grade->status;
            $coursework = array_key_exists('coursework_score', $data)
                ? (float) ($data['coursework_score'] ?? 0)
                : (float) ($grade->coursework_score ?? 0);
            $final = ($isAdmin && array_key_exists('final_score', $data))
                ? (float) ($data['final_score'] ?? 0)
                : (float) ($grade->final_score ?? 0);
            $total = ($hasComponents || ! $isAdmin)
                ? min(100.0, round($coursework + $final, 2))
                : (float) ($data['numeric_score'] ?? $data['total_score'] ?? $grade->total_score);

            $grade->update([
                'grading_scheme_id' => $data['grading_scheme_id'] ?? $grade->grading_scheme_id,
                'coursework_score' => $coursework,
                'final_score' => $final,
                'total_score' => $total,
                'letter_grade' => $data['letter_grade'] ?? $this->scoreToLetter($total),
                'grade_points' => $data['grade_points'] ?? $this->scoreToPoints($total),
                'status' => $toStatus,
                'published_at' => $toStatus === 'published' ? ($grade->published_at ?? now()) : null,
            ]);

            if ($toStatus === 'published') {
                $enrollment = $grade->enrollment()->with('courseOffering')->withoutGlobalScopes()->first();
                if ($enrollment?->student_id) {
                    ($this->gpaCalculator ?? app(GpaCalculatorService::class))
                        ->recalculateForStudent((int) $enrollment->student_id, $enrollment->courseOffering?->term_id);
                }
            }

            return $grade->refresh();
        });
    }

    public function publishGrade(StudentCourseGrade $grade, ?int $actorId = null): StudentCourseGrade
    {
        if ($grade->status === 'published') {
            throw new RuntimeException('Grade is already published and cannot be modified.');
        }

        if (! in_array($grade->status, ['draft', 'submitted', 'approved'], true)) {
            throw new RuntimeException("Cannot publish grade from status '{$grade->status}'.");
        }

        return DB::transaction(function () use ($grade): StudentCourseGrade {
            $grade->update([
                'status' => 'published',
                'published_at' => now(),
            ]);

            $enrollment = $grade->enrollment()->with('courseOffering')->withoutGlobalScopes()->first();

            if ($enrollment?->student_id) {
                ($this->gpaCalculator ?? app(GpaCalculatorService::class))
                    ->recalculateForStudent((int) $enrollment->student_id, $enrollment->courseOffering?->term_id);
            }

            return $grade->refresh();
        });
    }

    public function unpublishGrade(StudentCourseGrade $grade, ?int $actorId = null): StudentCourseGrade
    {
        return DB::transaction(function () use ($grade): StudentCourseGrade {
            $grade->update([
                'status' => 'draft',
                'published_at' => null,
            ]);

            $enrollment = $grade->enrollment()->with('courseOffering')->withoutGlobalScopes()->first();

            if ($enrollment?->student_id) {
                ($this->gpaCalculator ?? app(GpaCalculatorService::class))
                    ->recalculateForStudent((int) $enrollment->student_id, $enrollment->courseOffering?->term_id);
            }

            return $grade->refresh();
        });
    }

    private function scoreToLetter(float $score): string
    {
        return match (true) {
            $score >= 90 => 'A',
            $score >= 85 => 'B+',
            $score >= 80 => 'B',
            $score >= 75 => 'C+',
            $score >= 70 => 'C',
            $score >= 60 => 'D',
            default => 'F',
        };
    }

    private function scoreToPoints(float $score): float
    {
        return match (true) {
            $score >= 90 => 4.0,
            $score >= 85 => 3.5,
            $score >= 80 => 3.0,
            $score >= 75 => 2.5,
            $score >= 70 => 2.0,
            $score >= 60 => 1.0,
            default => 0.0,
        };
    }
}
