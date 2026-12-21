<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseInstructor;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Domain\Models\CourseMaterial;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\Seeder;

class AcademicAndOperationsSeeder extends Seeder
{
    public function run(): void
    {
        $sgu = Institution::query()->where('code', 'SGU')->firstOrFail();
        $faculties = Faculty::query()->where('institution_id', $sgu->id)->get()->keyBy('code');
        $depts = Department::query()->where('institution_id', $sgu->id)->get()->keyBy('code');
        $term = Term::query()->where('institution_id', $sgu->id)->where('code', 'FALL26')->firstOrFail();
        $rooms = Room::query()->where('institution_id', $sgu->id)->get()->keyBy('code');
        $employees = Employee::query()->where('institution_id', $sgu->id)->get()->keyBy('employee_number');
        $media = MediaFile::withoutGlobalScope('institution')->where('institution_id', $sgu->id)->first();

        $scheme = GradingScheme::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'name' => 'Standard 4.0'],
            [
                'scale_json' => ['A' => 90, 'B+' => 85, 'B' => 80, 'C+' => 75, 'C' => 70, 'D' => 60, 'F' => 0],
                'is_default' => true,
            ]
        );

        // 12 realistic courses across all 5 faculties (each assigned to specific faculty instructors)
        $coursesData = [
            // FCAI
            ['code' => 'CS101', 'faculty' => 'FCAI', 'dept' => 'CS', 'title' => 'Introduction to Computer Science', 'credits' => '3.00', 'emp' => 'EMP-001', 'day' => 0, 'start' => '09:00', 'end' => '10:30', 'room' => 'H101', 'base_cw' => 36, 'base_fn' => 54, 'status' => 'published', 'link' => 'https://cs50.harvard.edu/x/'],
            ['code' => 'CS201', 'faculty' => 'FCAI', 'dept' => 'CS', 'title' => 'Data Structures & Algorithms', 'credits' => '3.00', 'emp' => 'EMP-001', 'day' => 1, 'start' => '11:00', 'end' => '12:30', 'room' => 'LAB201', 'base_cw' => 34, 'base_fn' => 51, 'status' => 'published', 'link' => 'https://visualgo.net/en'],
            ['code' => 'AI101', 'faculty' => 'FCAI', 'dept' => 'AI', 'title' => 'Foundations of Artificial Intelligence', 'credits' => '3.00', 'emp' => 'EMP-002', 'day' => 2, 'start' => '10:00', 'end' => '11:30', 'room' => 'R305', 'base_cw' => 35, 'base_fn' => 52, 'status' => 'published', 'link' => 'https://aima.cs.berkeley.edu/'],
            ['code' => 'SE310', 'faculty' => 'FCAI', 'dept' => 'CS', 'title' => 'Mobile Application Engineering', 'credits' => '3.00', 'emp' => 'EMP-003', 'day' => 3, 'start' => '13:00', 'end' => '14:30', 'room' => 'LAB202', 'base_cw' => 37, 'base_fn' => 55, 'status' => 'draft', 'link' => 'https://developer.android.com/compose'],
            // ENG
            ['code' => 'CE101', 'faculty' => 'ENG', 'dept' => 'CE', 'title' => 'Digital Logic Design', 'credits' => '3.00', 'emp' => 'EMP-006', 'day' => 0, 'start' => '11:00', 'end' => '12:30', 'room' => 'H102', 'base_cw' => 34, 'base_fn' => 50, 'status' => 'published', 'link' => 'https://www.allaboutcircuits.com/textbook/digital/'],
            ['code' => 'EE201', 'faculty' => 'ENG', 'dept' => 'EE', 'title' => 'Electric Circuits I', 'credits' => '3.00', 'emp' => 'EMP-007', 'day' => 2, 'start' => '12:00', 'end' => '13:30', 'room' => 'LAB201', 'base_cw' => 32, 'base_fn' => 48, 'status' => 'draft', 'link' => 'https://www.electronics-tutorials.ws/'],
            // BUS
            ['code' => 'BIS210', 'faculty' => 'BUS', 'dept' => 'BIS', 'title' => 'Database Management Systems', 'credits' => '3.00', 'emp' => 'EMP-011', 'day' => 1, 'start' => '09:30', 'end' => '11:00', 'room' => 'R305', 'base_cw' => 33, 'base_fn' => 49, 'status' => 'published', 'link' => 'https://www.postgresql.org/docs/'],
            ['code' => 'ACC101', 'faculty' => 'BUS', 'dept' => 'ACC', 'title' => 'Financial Accounting Principles', 'credits' => '3.00', 'emp' => 'EMP-012', 'day' => 3, 'start' => '10:00', 'end' => '11:30', 'room' => 'H102', 'base_cw' => 35, 'base_fn' => 50, 'status' => 'draft', 'link' => 'https://www.accountingcoach.com/'],
            // MED
            ['code' => 'MED101', 'faculty' => 'MED', 'dept' => 'GM', 'title' => 'Human Anatomy I', 'credits' => '4.00', 'emp' => 'EMP-016', 'day' => 0, 'start' => '08:30', 'end' => '10:30', 'room' => 'MED-A1', 'base_cw' => 37, 'base_fn' => 53, 'status' => 'published', 'link' => 'https://www.kenhub.com/'],
            ['code' => 'MED201', 'faculty' => 'MED', 'dept' => 'GM', 'title' => 'Medical Physiology', 'credits' => '4.00', 'emp' => 'EMP-017', 'day' => 4, 'start' => '10:00', 'end' => '12:00', 'room' => 'MED-A1', 'base_cw' => 34, 'base_fn' => 52, 'status' => 'draft', 'link' => 'https://openstax.org/details/books/anatomy-and-physiology-2e'],
            // PHARM
            ['code' => 'PH101', 'faculty' => 'PHARM', 'dept' => 'PH', 'title' => 'Pharmaceutical Chemistry', 'credits' => '3.00', 'emp' => 'EMP-021', 'day' => 1, 'start' => '13:00', 'end' => '14:30', 'room' => 'PH-LAB1', 'base_cw' => 35, 'base_fn' => 51, 'status' => 'published', 'link' => 'https://pubchem.ncbi.nlm.nih.gov/'],
            ['code' => 'PH201', 'faculty' => 'PHARM', 'dept' => 'PH', 'title' => 'Clinical Pharmacology', 'credits' => '3.00', 'emp' => 'EMP-022', 'day' => 3, 'start' => '11:30', 'end' => '13:00', 'room' => 'PH-LAB1', 'base_cw' => 33, 'base_fn' => 49, 'status' => 'draft', 'link' => 'https://www.drugs.com/'],
        ];

        foreach ($coursesData as $c) {
            $faculty = $faculties->get($c['faculty']);
            $deptIdsInFaculty = Department::query()
                ->where('institution_id', $sgu->id)
                ->where('faculty_id', $faculty->id)
                ->pluck('id')
                ->all();
            $facultyStudents = Student::query()
                ->where('institution_id', $sgu->id)
                ->whereIn('department_id', $deptIdsInFaculty)
                ->orderBy('id')
                ->get();

            $emp = $employees->get($c['emp']);

            $course = Course::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'code' => $c['code']],
                ['department_id' => $depts[$c['dept']]->id, 'title' => $c['title'], 'credits' => $c['credits'], 'is_active' => true]
            );

            $offering = CourseOffering::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'course_id' => $course->id, 'term_id' => $term->id],
                ['capacity' => 60, 'enrolled_count' => $facultyStudents->count(), 'status' => 'open']
            );

            $section = CourseSection::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'course_offering_id' => $offering->id, 'section_code' => 'S1'],
                ['capacity' => 60, 'enrolled_count' => $facultyStudents->count()]
            );

            if ($emp) {
                CourseInstructor::query()->updateOrCreate(
                    ['course_section_id' => $section->id, 'employee_id' => $emp->id],
                    ['role' => 'primary']
                );
            }

            ClassSession::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'course_section_id' => $section->id, 'day_of_week' => $c['day']],
                [
                    'room_id' => $rooms[$c['room']]->id,
                    'instructor_employee_id' => $emp?->id,
                    'starts_at' => $c['start'],
                    'ends_at' => $c['end'],
                ]
            );

            CourseMaterial::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'course_offering_id' => $offering->id, 'title' => "{$c['code']} - Week 1 Lecture Notes"],
                ['media_file_id' => $media?->id, 'external_url' => null, 'is_published' => true]
            );
            CourseMaterial::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'course_offering_id' => $offering->id, 'title' => "{$c['code']} - Official Reference Guide"],
                ['media_file_id' => null, 'external_url' => $c['link'], 'is_published' => true]
            );

            foreach ($facultyStudents as $idx => $student) {
                $enrollment = Enrollment::query()->updateOrCreate(
                    ['institution_id' => $sgu->id, 'student_id' => $student->id, 'course_offering_id' => $offering->id],
                    ['course_section_id' => $section->id, 'status' => 'enrolled', 'enrolled_at' => now()]
                );

                // Leave the last student in draft courses ungraded so Admin can test unenrollment cleanly
                if ($c['status'] === 'draft' && $idx === $facultyStudents->count() - 1) {
                    continue;
                }

                $offset = ($idx % 3) - 1; // -1, 0, +1 variation
                $cw = max(0, min(40, $c['base_cw'] + $offset));
                $fn = max(0, min(60, $c['base_fn'] + $offset * 2));
                $total = min(100, $cw + $fn);
                [$letter, $points] = $this->scoreToGrade($total);

                StudentCourseGrade::query()->updateOrCreate(
                    ['institution_id' => $sgu->id, 'enrollment_id' => $enrollment->id],
                    [
                        'grading_scheme_id' => $scheme->id,
                        'coursework_score' => $cw,
                        'final_score' => $fn,
                        'total_score' => $total,
                        'letter_grade' => $letter,
                        'grade_points' => $points,
                        'status' => $c['status'],
                        'published_at' => $c['status'] === 'published' ? now() : null,
                    ]
                );
            }
        }
    }

    /**
     * @return array{0: string, 1: float}
     */
    private function scoreToGrade(float $score): array
    {
        return match (true) {
            $score >= 90 => ['A', 4.000],
            $score >= 85 => ['B+', 3.500],
            $score >= 80 => ['B', 3.000],
            $score >= 75 => ['C+', 2.500],
            $score >= 70 => ['C', 2.000],
            $score >= 60 => ['D', 1.000],
            default => ['F', 0.000],
        };
    }
}
