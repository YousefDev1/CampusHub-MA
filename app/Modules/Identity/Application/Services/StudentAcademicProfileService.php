<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Domain\Models\AcademicStanding;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Program;
use Illuminate\Support\Facades\DB;

/**
 * Computes and resolves a student's academic profile fields
 * (GPA, completed credits, required credits, level, advisor, faculty, department).
 */
final class StudentAcademicProfileService
{
    /**
     * @return array<string, mixed>|null
     */
    public function forUser(User $user): ?array
    {
        $student = $user->relationLoaded('student')
            ? $user->student
            : Student::query()->where('user_id', $user->id)->first();

        if (! $student) {
            return null;
        }

        return $this->forStudent($student);
    }

    /**
     * @return array<string, mixed>
     */
    public function forStudent(Student $student): array
    {
        $student->loadMissing(['department.faculty', 'program', 'advisor.user']);

        $department = $student->department;
        $program = $student->program;

        // Infer department/program from enrollments when explicit FKs are not populated
        if ($department === null) {
            $deptId = Enrollment::query()
                ->join('course_offerings', 'course_offerings.id', '=', 'enrollments.course_offering_id')
                ->join('courses', 'courses.id', '=', 'course_offerings.course_id')
                ->where('enrollments.student_id', $student->id)
                ->whereNotNull('courses.department_id')
                ->value('courses.department_id');

            if ($deptId) {
                $department = Department::query()->with('faculty')->find($deptId);
            }
        }

        if ($program === null && $department !== null) {
            $program = Program::query()
                ->where('department_id', $department->id)
                ->where('is_active', true)
                ->orderBy('id')
                ->first();
        }

        $advisorName = $student->advisor?->user?->name;
        if ($advisorName === null) {
            $advisorName = User::query()
                ->where('institution_id', $student->institution_id)
                ->whereHas('roles', fn ($q) => $q->where('slug', 'academic_advisor'))
                ->orderBy('id')
                ->value('name');

            if ($advisorName === null) {
                $advisorName = Employee::query()
                    ->where('institution_id', $student->institution_id)
                    ->where('title', 'like', '%Advisor%')
                    ->with('user')
                    ->first()?->user?->name;
            }
        }

        // Completed credits & weighted GPA from published grades / completed enrollments
        $gradeRows = DB::table('enrollments')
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

        $computedCompletedCredits = 0.0;
        $totalQualityPoints = 0.0;
        $gpaCredits = 0.0;

        foreach ($gradeRows as $row) {
            $credits = (float) ($row->credits ?? 0);
            $isPassed = $row->enrollment_status === 'completed'
                || ($row->grade_status === 'published' && $row->letter_grade !== 'F');

            if ($isPassed) {
                $computedCompletedCredits += $credits;
            }

            if ($row->grade_status === 'published' && $row->grade_points !== null && $credits > 0) {
                $totalQualityPoints += ((float) $row->grade_points) * $credits;
                $gpaCredits += $credits;
            }
        }

        $latestStanding = AcademicStanding::query()
            ->where('student_id', $student->id)
            ->latest('id')
            ->first();

        $gpa = $student->gpa !== null
            ? round((float) $student->gpa, 2)
            : ($latestStanding?->cumulative_gpa !== null
                ? round((float) $latestStanding->cumulative_gpa, 2)
                : ($gpaCredits > 0 ? round($totalQualityPoints / $gpaCredits, 2) : 0.0));

        $completedCredits = $student->completed_credits !== null
            ? round((float) $student->completed_credits, 2)
            : round($computedCompletedCredits, 2);

        $totalRequiredCredits = $student->total_required_credits !== null
            ? round((float) $student->total_required_credits, 2)
            : ($program?->total_credits !== null ? round((float) $program->total_credits, 2) : 132.0);

        $academicLevel = $student->academic_level;
        if ($academicLevel === null || $academicLevel === '') {
            $academicLevel = match (true) {
                $completedCredits >= 99 => 'Level 4 (Senior)',
                $completedCredits >= 66 => 'Level 3 (Junior)',
                $completedCredits >= 33 => 'Level 2 (Sophomore)',
                default => 'Level 1 (Freshman)',
            };
        }

        return [
            'student_id' => $student->public_id,
            'university_id' => $student->student_number,
            'student_number' => $student->student_number,
            'academic_level' => $academicLevel,
            'gpa' => $gpa,
            'completed_credits' => $completedCredits,
            'total_required_credits' => $totalRequiredCredits,
            'advisor_name' => $advisorName,
            'faculty_name' => $department?->faculty?->name,
            'department_name' => $department?->name,
            'program_name' => $program?->name,
            'standing' => $latestStanding?->standing,
            'status' => $student->status,
        ];
    }
}
