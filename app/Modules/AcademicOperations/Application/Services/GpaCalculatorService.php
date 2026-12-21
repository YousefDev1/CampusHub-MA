<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Application\Services;

use App\Modules\Identity\Domain\Models\Student;
use Illuminate\Support\Facades\DB;

/**
 * Recalculates a student's cumulative GPA and completed credits from published course grades.
 */
final class GpaCalculatorService
{
    public function recalculateForStudent(int $studentId, ?int $termId = null): void
    {
        $student = Student::query()->withoutGlobalScopes()->find($studentId);
        if (! $student) {
            return;
        }

        $rows = DB::table('enrollments')
            ->join('course_offerings', 'course_offerings.id', '=', 'enrollments.course_offering_id')
            ->join('courses', 'courses.id', '=', 'course_offerings.course_id')
            ->leftJoin('student_course_grades', 'student_course_grades.enrollment_id', '=', 'enrollments.id')
            ->where('enrollments.student_id', $student->id)
            ->whereNull('enrollments.deleted_at')
            ->select([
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

        foreach ($rows as $row) {
            $credits = (float) ($row->credits ?? 0);
            $isPassed = $row->enrollment_status === 'completed'
                || ($row->grade_status === 'published' && $row->letter_grade !== 'F');

            if ($isPassed && $credits > 0) {
                $completedCredits += $credits;
            }

            if ($row->grade_status === 'published' && $row->grade_points !== null && $credits > 0) {
                $cumQualityPoints += ((float) $row->grade_points) * $credits;
                $cumGpaCredits += $credits;
            }
        }

        $cumulativeGpa = $cumGpaCredits > 0 ? round($cumQualityPoints / $cumGpaCredits, 3) : 0.0;

        $student->forceFill([
            'gpa' => number_format($cumulativeGpa, 3, '.', ''),
            'completed_credits' => number_format($completedCredits, 2, '.', ''),
        ])->save();
    }
}
