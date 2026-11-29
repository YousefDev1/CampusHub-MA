<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Application\Services;

use App\Modules\AcademicOperations\Domain\Models\AcademicStanding;
use App\Modules\AcademicOperations\Domain\Models\GpaPolicyVersion;
use App\Modules\Identity\Domain\Models\Student;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

/**
 * Recalculates a student's cumulative GPA, term GPA, completed credits, and academic standing
 * from published course grades.
 */
final class GpaCalculatorService
{
    public function recalculateForStudent(int $studentId, ?int $termId = null): ?AcademicStanding
    {
        $student = Student::query()->withoutGlobalScopes()->find($studentId);
        if (! $student) {
            return null;
        }

        $rows = DB::table('enrollments')
            ->join('course_offerings', 'course_offerings.id', '=', 'enrollments.course_offering_id')
            ->join('courses', 'courses.id', '=', 'course_offerings.course_id')
            ->leftJoin('student_course_grades', 'student_course_grades.enrollment_id', '=', 'enrollments.id')
            ->where('enrollments.student_id', $student->id)
            ->whereNull('enrollments.deleted_at')
            ->select([
                'course_offerings.term_id',
                'enrollments.status as enrollment_status',
                'courses.credits',
                'student_course_grades.grade_points',
                'student_course_grades.letter_grade',
                'student_course_grades.status as grade_status',
            ])
            ->get();

        $completedCredits = 0.0;
        $cumQualityPoints = 0.0;
        $cumGpaCredits = 0.0;
        $termQualityPoints = 0.0;
        $termGpaCredits = 0.0;

        foreach ($rows as $row) {
            $credits = (float) ($row->credits ?? 0);
            $isPassed = $row->enrollment_status === 'completed'
                || ($row->grade_status === 'published' && $row->letter_grade !== 'F');

            if ($isPassed && $credits > 0) {
                $completedCredits += $credits;
            }

            if ($row->grade_status === 'published' && $row->grade_points !== null && $credits > 0) {
                $qp = ((float) $row->grade_points) * $credits;
                $cumQualityPoints += $qp;
                $cumGpaCredits += $credits;

                if ($termId !== null && (int) $row->term_id === $termId) {
                    $termQualityPoints += $qp;
                    $termGpaCredits += $credits;
                }
            }
        }

        $cumulativeGpa = $cumGpaCredits > 0 ? round($cumQualityPoints / $cumGpaCredits, 3) : 0.0;
        $termGpa = $termGpaCredits > 0 ? round($termQualityPoints / $termGpaCredits, 3) : $cumulativeGpa;

        $student->forceFill([
            'gpa' => number_format($cumulativeGpa, 3, '.', ''),
            'completed_credits' => number_format($completedCredits, 2, '.', ''),
        ])->save();

        if ($termId === null) {
            return null;
        }

        $standing = $this->resolveStanding($student->institution_id, $cumulativeGpa);

        return AcademicStanding::query()->updateOrCreate(
            [
                'institution_id' => $student->institution_id,
                'student_id' => $student->id,
                'term_id' => $termId,
            ],
            [
                'public_id' => (string) Str::ulid(),
                'term_gpa' => number_format($termGpa, 3, '.', ''),
                'cumulative_gpa' => number_format($cumulativeGpa, 3, '.', ''),
                'standing' => $standing,
            ],
        );
    }

    private function resolveStanding(int $institutionId, float $cumulativeGpa): string
    {
        $policy = GpaPolicyVersion::query()
            ->withoutGlobalScopes()
            ->where('institution_id', $institutionId)
            ->where('is_active', true)
            ->latest('id')
            ->first();

        $rules = is_array($policy?->rules_json) ? $policy->rules_json : [];
        $honorsMin = (float) ($rules['honors_min_gpa'] ?? 3.70);
        $goodMin = (float) ($rules['good_standing_min_gpa'] ?? 2.00);

        return match (true) {
            $cumulativeGpa >= $honorsMin => 'honors',
            $cumulativeGpa >= $goodMin => 'good_standing',
            default => 'probation',
        };
    }
}
