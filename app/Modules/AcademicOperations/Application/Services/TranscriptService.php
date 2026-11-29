<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Application\Services;

use App\Modules\Identity\Application\Services\StudentAcademicProfileService;
use App\Modules\Identity\Domain\Models\Student;
use Illuminate\Support\Facades\DB;

/**
 * Generates an official academic transcript structure for a student from published course grades.
 */
final class TranscriptService
{
    public function __construct(
        private readonly StudentAcademicProfileService $profileService,
    ) {}

    /**
     * @return array<string, mixed>
     */
    public function generateForStudent(Student $student): array
    {
        $student->loadMissing(['user', 'department.faculty', 'program']);
        $profile = $this->profileService->forStudent($student);

        $rows = DB::table('student_course_grades')
            ->join('enrollments', 'enrollments.id', '=', 'student_course_grades.enrollment_id')
            ->join('course_offerings', 'course_offerings.id', '=', 'enrollments.course_offering_id')
            ->join('courses', 'courses.id', '=', 'course_offerings.course_id')
            ->join('terms', 'terms.id', '=', 'course_offerings.term_id')
            ->where('enrollments.student_id', $student->id)
            ->where('student_course_grades.status', 'published')
            ->whereNull('enrollments.deleted_at')
            ->whereNull('student_course_grades.deleted_at')
            ->orderBy('terms.starts_on')
            ->orderBy('courses.code')
            ->select([
                'terms.public_id as term_id',
                'terms.name as term_name',
                'terms.code as term_code',
                'courses.public_id as course_id',
                'courses.code as course_code',
                'courses.title as course_title',
                'courses.credits',
                'student_course_grades.public_id as grade_id',
                'student_course_grades.total_score',
                'student_course_grades.letter_grade',
                'student_course_grades.grade_points',
                'student_course_grades.published_at',
            ])
            ->get();

        $terms = [];
        foreach ($rows as $row) {
            $termKey = (string) $row->term_id;
            if (! isset($terms[$termKey])) {
                $terms[$termKey] = [
                    'term_id' => $row->term_id,
                    'term_name' => $row->term_name,
                    'term_code' => $row->term_code,
                    'term_credits' => 0.0,
                    'term_gpa' => 0.0,
                    '_quality_points' => 0.0,
                    '_gpa_credits' => 0.0,
                    'courses' => [],
                ];
            }

            $credits = (float) ($row->credits ?? 0);
            $points = $row->grade_points !== null ? (float) $row->grade_points : null;

            if ($row->letter_grade !== 'F') {
                $terms[$termKey]['term_credits'] += $credits;
            }
            if ($points !== null && $credits > 0) {
                $terms[$termKey]['_quality_points'] += $points * $credits;
                $terms[$termKey]['_gpa_credits'] += $credits;
            }

            $terms[$termKey]['courses'][] = [
                'grade_id' => $row->grade_id,
                'course_id' => $row->course_id,
                'course_code' => $row->course_code,
                'course_title' => $row->course_title,
                'credits' => $credits,
                'total_score' => $row->total_score !== null ? (float) $row->total_score : null,
                'letter_grade' => $row->letter_grade,
                'grade_points' => $points,
                'published_at' => $row->published_at,
            ];
        }

        $formattedTerms = [];
        foreach ($terms as $term) {
            $gpa = $term['_gpa_credits'] > 0
                ? round($term['_quality_points'] / $term['_gpa_credits'], 2)
                : 0.0;
            unset($term['_quality_points'], $term['_gpa_credits']);
            $term['term_gpa'] = $gpa;
            $formattedTerms[] = $term;
        }

        return [
            'generated_at' => now()->toIso8601ZuluString(),
            'student' => [
                'id' => $student->public_id,
                'student_number' => $student->student_number,
                'name' => $student->user?->name,
                'name_ar' => $student->user?->name_ar,
                'faculty_name' => $profile['faculty_name'],
                'department_name' => $profile['department_name'],
                'program_name' => $profile['program_name'],
                'academic_level' => $profile['academic_level'],
            ],
            'summary' => [
                'cumulative_gpa' => $profile['gpa'],
                'completed_credits' => $profile['completed_credits'],
                'total_required_credits' => $profile['total_required_credits'],
                'standing' => $profile['standing'],
                'courses_count' => $rows->count(),
            ],
            'terms' => $formattedTerms,
        ];
    }
}
