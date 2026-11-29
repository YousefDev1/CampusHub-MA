<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseInstructor;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CoursePrerequisite;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Domain\Models\EnrollmentStatusHistory;
use App\Modules\Academic\Domain\Models\ExamSession;
use App\Modules\Academic\Domain\Models\ProgramCurriculumCourse;
use App\Modules\AcademicOperations\Domain\Models\AcademicStanding;
use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Domain\Models\AssignmentAttachment;
use App\Modules\AcademicOperations\Domain\Models\AttendanceExcuseRequest;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Modules\AcademicOperations\Domain\Models\CourseMaterial;
use App\Modules\AcademicOperations\Domain\Models\GpaPolicyVersion;
use App\Modules\AcademicOperations\Domain\Models\GradeAmendment;
use App\Modules\AcademicOperations\Domain\Models\GradeStatusHistory;
use App\Modules\AcademicOperations\Domain\Models\GradingComponent;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentComponentGrade;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\AcademicOperations\Domain\Models\Submission;
use App\Modules\AcademicOperations\Domain\Models\SubmissionAttachment;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\AcademicLevel;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Program;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class AcademicAndOperationsSeeder extends Seeder
{
    public function run(): void
    {
        $cu = Institution::query()->where('code', 'SGU')->firstOrFail();
        $depts = Department::query()->where('institution_id', $cu->id)->get()->keyBy('code');
        $programs = Program::query()->where('institution_id', $cu->id)->get()->keyBy('code');
        $levels = AcademicLevel::query()->where('institution_id', $cu->id)->get()->keyBy('code');
        $terms = Term::query()->where('institution_id', $cu->id)->get()->keyBy('code');
        $rooms = Room::query()->where('institution_id', $cu->id)->get()->keyBy('code');
        $employees = Employee::query()->where('institution_id', $cu->id)->get()->keyBy('employee_number');
        $students = Student::query()->where('institution_id', $cu->id)->orderBy('id')->get();
        $adminUser = User::query()->where('email', 'admin@sgu.edu.eg')->firstOrFail();
        $csHead = User::query()->where('email', 'cs-head@sgu.edu.eg')->first();
        $mediaFiles = MediaFile::withoutGlobalScope('institution')->where('institution_id', $cu->id)->get()->keyBy('public_id');

        // 1. 20 Courses across departments
        $coursesData = [
            ['code' => 'CS101', 'dept' => 'CS', 'title' => 'Introduction to Computer Science', 'credits' => '3.00'],
            ['code' => 'CS201', 'dept' => 'CS', 'title' => 'Data Structures & Algorithms', 'credits' => '3.00'],
            ['code' => 'CS202', 'dept' => 'CS', 'title' => 'Object-Oriented Programming', 'credits' => '3.00'],
            ['code' => 'CS301', 'dept' => 'CS', 'title' => 'Operating Systems', 'credits' => '3.00'],
            ['code' => 'CS305', 'dept' => 'CS', 'title' => 'Computer Networks', 'credits' => '3.00'],
            ['code' => 'CS499', 'dept' => 'CS', 'title' => 'Senior Capstone Project', 'credits' => '4.00'],
            ['code' => 'AI101', 'dept' => 'AI', 'title' => 'Foundations of Artificial Intelligence', 'credits' => '3.00'],
            ['code' => 'AI302', 'dept' => 'AI', 'title' => 'Deep Learning & Neural Networks', 'credits' => '3.00'],
            ['code' => 'IS210', 'dept' => 'IS', 'title' => 'Database Management Systems', 'credits' => '3.00'],
            ['code' => 'IS315', 'dept' => 'IS', 'title' => 'Enterprise Architecture & Cloud', 'credits' => '3.00'],
            ['code' => 'SE310', 'dept' => 'SE', 'title' => 'Software Engineering & Testing', 'credits' => '3.00'],
            ['code' => 'SE405', 'dept' => 'SE', 'title' => 'Mobile Application Engineering', 'credits' => '3.00'],
            ['code' => 'CE101', 'dept' => 'CS', 'title' => 'Digital Logic Design', 'credits' => '3.00'],
            ['code' => 'CE220', 'dept' => 'CS', 'title' => 'Computer Architecture', 'credits' => '3.00'],
            ['code' => 'EE201', 'dept' => 'AI', 'title' => 'Signals & Linear Systems', 'credits' => '3.00'],
            ['code' => 'FIN101', 'dept' => 'ACC', 'title' => 'Principles of Corporate Finance', 'credits' => '3.00'],
            ['code' => 'FIN305', 'dept' => 'ACC', 'title' => 'Financial Markets & FinTech', 'credits' => '3.00'],
            ['code' => 'MGT201', 'dept' => 'MGT', 'title' => 'Organizational Behavior & Leadership', 'credits' => '2.00'],
            ['code' => 'MATH101', 'dept' => 'BIS', 'title' => 'Calculus I & Linear Algebra', 'credits' => '3.00'],
            ['code' => 'MATH201', 'dept' => 'BIS', 'title' => 'Probability & Statistics', 'credits' => '3.00'],
        ];

        $courses = [];
        foreach ($coursesData as $c) {
            $courses[$c['code']] = Course::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'code' => $c['code']],
                ['department_id' => $depts[$c['dept']]->id, 'title' => $c['title'], 'credits' => $c['credits'], 'is_active' => true]
            );
        }

        // 2. Prerequisites & Curriculum Map
        $prereqs = [
            ['CS201', 'CS101', 'C'],
            ['CS202', 'CS101', 'C'],
            ['CS301', 'CS201', 'C+'],
            ['CS305', 'CS201', 'C'],
            ['CS499', 'CS301', 'B-'],
            ['AI302', 'AI101', 'B-'],
            ['SE310', 'CS202', 'C'],
            ['SE405', 'SE310', 'C+'],
            ['CE220', 'CE101', 'C'],
            ['FIN305', 'FIN101', 'C'],
            ['MATH201', 'MATH101', 'D+'],
        ];
        foreach ($prereqs as [$courseCode, $reqCode, $minGrade]) {
            CoursePrerequisite::query()->updateOrCreate(
                ['course_id' => $courses[$courseCode]->id, 'prerequisite_course_id' => $courses[$reqCode]->id],
                ['min_grade' => $minGrade]
            );
        }

        $curriculum = [
            ['BSC-CS', 'CS101', 'L1', true], ['BSC-CS', 'MATH101', 'L1', true],
            ['BSC-CS', 'CS201', 'L2', true], ['BSC-CS', 'CS202', 'L2', true], ['BSC-CS', 'IS210', 'L2', true],
            ['BSC-CS', 'CS301', 'L3', true], ['BSC-CS', 'CS305', 'L3', true], ['BSC-CS', 'SE310', 'L3', true],
            ['BSC-CS', 'SE405', 'L4', false], ['BSC-CS', 'CS499', 'L4', true],
            ['BSC-AI', 'AI101', 'L1', true], ['BSC-AI', 'AI302', 'L3', true],
            ['BSC-SE', 'CE101', 'L1', true], ['BSC-SE', 'CE220', 'L2', true],
        ];
        foreach ($curriculum as [$prog, $cCode, $lvl, $mand]) {
            ProgramCurriculumCourse::query()->firstOrCreate(
                ['program_id' => $programs[$prog]->id, 'course_id' => $courses[$cCode]->id],
                ['academic_level_id' => $levels[$lvl]->id, 'is_mandatory' => $mand]
            );
        }

        // 3. Grading Schemes, Components & GPA Policy
        $scheme40 = GradingScheme::query()->updateOrCreate(
            ['institution_id' => $cu->id, 'name' => 'Standard 4.0'],
            [
                'scale_json' => ['A+' => 97, 'A' => 93, 'A-' => 89, 'B+' => 84, 'B' => 80, 'B-' => 76, 'C+' => 73, 'C' => 70, 'D' => 60, 'F' => 0],
                'is_default' => true,
            ]
        );
        $schemeEng = GradingScheme::query()->updateOrCreate(
            ['institution_id' => $cu->id, 'name' => 'Engineering Weighted Scheme'],
            [
                'scale_json' => ['A' => 90, 'B' => 80, 'C' => 70, 'D' => 60, 'F' => 0],
                'is_default' => false,
            ]
        );

        $components = [];
        foreach ([
            ['scheme' => $scheme40, 'name' => 'Assignments & Quizzes', 'weight' => '20.00', 'max' => '20.00'],
            ['scheme' => $scheme40, 'name' => 'Midterm Exam', 'weight' => '25.00', 'max' => '25.00'],
            ['scheme' => $scheme40, 'name' => 'Lab & Practical', 'weight' => '15.00', 'max' => '15.00'],
            ['scheme' => $scheme40, 'name' => 'Final Exam', 'weight' => '40.00', 'max' => '40.00'],
        ] as $comp) {
            $components[] = GradingComponent::query()->firstOrCreate(
                ['grading_scheme_id' => $comp['scheme']->id, 'name' => $comp['name']],
                ['weight_percent' => $comp['weight'], 'max_score' => $comp['max']]
            );
        }
        unset($schemeEng);

        GpaPolicyVersion::query()->updateOrCreate(
            ['institution_id' => $cu->id, 'name' => 'CU Undergraduate Policy 2026'],
            [
                'rules_json' => ['scale' => 4.0, 'probation_threshold' => 2.0, 'honors_threshold' => 3.5],
                'is_active' => true,
            ]
        );

        // 4. Course Offerings: Past Term (SPRING26) + Current Term (FALL26, incl. full-capacity CS499 for waitlist testing)
        $fall26 = $terms['FALL26'];
        $spring26 = $terms['SPRING26'];

        $fallOfferingsSpec = [
            ['code' => 'CS101', 'cap' => 60, 'status' => 'open', 'emp' => 'EMP-1001', 'ta' => 'EMP-2001', 'room' => 'SGU-H101', 'day' => 0, 'start' => '09:00:00', 'end' => '10:30:00'],
            ['code' => 'CS201', 'cap' => 50, 'status' => 'open', 'emp' => 'EMP-1001', 'ta' => 'EMP-2001', 'room' => 'SGU-H102', 'day' => 1, 'start' => '10:30:00', 'end' => '12:00:00'],
            ['code' => 'CS202', 'cap' => 50, 'status' => 'open', 'emp' => 'EMP-1003', 'ta' => 'EMP-2001', 'room' => 'FCI-R201', 'day' => 2, 'start' => '09:00:00', 'end' => '10:30:00'],
            ['code' => 'CS301', 'cap' => 45, 'status' => 'open', 'emp' => 'EMP-1001', 'ta' => 'EMP-2001', 'room' => 'FCI-R202', 'day' => 3, 'start' => '12:00:00', 'end' => '13:30:00'],
            ['code' => 'CS305', 'cap' => 40, 'status' => 'open', 'emp' => 'EMP-1004', 'ta' => 'EMP-2003', 'room' => 'FCI-L1', 'day' => 4, 'start' => '10:00:00', 'end' => '11:30:00'],
            ['code' => 'CS499', 'cap' => 3, 'status' => 'open', 'emp' => 'EMP-1001', 'ta' => 'EMP-2001', 'room' => 'FCI-SEM1', 'day' => 2, 'start' => '14:00:00', 'end' => '16:00:00'], // Capacity 3 -> allows waitlist testing!
            ['code' => 'AI101', 'cap' => 60, 'status' => 'open', 'emp' => 'EMP-1002', 'ta' => 'EMP-2002', 'room' => 'SGU-AUD-01', 'day' => 0, 'start' => '11:00:00', 'end' => '12:30:00'],
            ['code' => 'AI302', 'cap' => 40, 'status' => 'open', 'emp' => 'EMP-1002', 'ta' => 'EMP-2002', 'room' => 'FCI-L2', 'day' => 1, 'start' => '13:00:00', 'end' => '14:30:00'],
            ['code' => 'IS210', 'cap' => 55, 'status' => 'open', 'emp' => 'EMP-1003', 'ta' => 'EMP-2001', 'room' => 'FCI-R201', 'day' => 3, 'start' => '09:30:00', 'end' => '11:00:00'],
            ['code' => 'SE310', 'cap' => 45, 'status' => 'open', 'emp' => 'EMP-1003', 'ta' => 'EMP-2002', 'room' => 'FCI-L3', 'day' => 4, 'start' => '12:00:00', 'end' => '13:30:00'],
            ['code' => 'SE405', 'cap' => 40, 'status' => 'open', 'emp' => 'EMP-1003', 'ta' => 'EMP-2002', 'room' => 'FCI-L1', 'day' => 1, 'start' => '15:00:00', 'end' => '16:30:00'],
            ['code' => 'CE101', 'cap' => 80, 'status' => 'open', 'emp' => 'EMP-1004', 'ta' => 'EMP-2003', 'room' => 'DENT-H1', 'day' => 0, 'start' => '13:00:00', 'end' => '14:30:00'],
            ['code' => 'CE220', 'cap' => 70, 'status' => 'open', 'emp' => 'EMP-1004', 'ta' => 'EMP-2003', 'room' => 'PHARM-H1', 'day' => 2, 'start' => '11:00:00', 'end' => '12:30:00'],
            ['code' => 'FIN101', 'cap' => 90, 'status' => 'open', 'emp' => 'EMP-1005', 'ta' => null, 'room' => 'MIE-A101', 'day' => 1, 'start' => '09:00:00', 'end' => '10:30:00'],
            ['code' => 'FIN305', 'cap' => 45, 'status' => 'open', 'emp' => 'EMP-1005', 'ta' => null, 'room' => 'MIE-TRD1', 'day' => 3, 'start' => '13:00:00', 'end' => '14:30:00'],
            ['code' => 'MATH101', 'cap' => 120, 'status' => 'open', 'emp' => 'EMP-1006', 'ta' => null, 'room' => 'SGU-H101', 'day' => 4, 'start' => '08:30:00', 'end' => '10:00:00'],
        ];

        $springOfferingsSpec = [
            ['code' => 'CS101', 'cap' => 60, 'emp' => 'EMP-1001'],
            ['code' => 'MATH101', 'cap' => 100, 'emp' => 'EMP-1006'],
            ['code' => 'AI101', 'cap' => 50, 'emp' => 'EMP-1002'],
            ['code' => 'CE101', 'cap' => 70, 'emp' => 'EMP-1004'],
            ['code' => 'FIN101', 'cap' => 80, 'emp' => 'EMP-1005'],
        ];

        $fallOfferings = [];
        $fallSections = [];
        $fallSessions = [];

        foreach ($fallOfferingsSpec as $idx => $spec) {
            $course = $courses[$spec['code']];
            $offering = CourseOffering::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'course_id' => $course->id, 'term_id' => $fall26->id],
                ['capacity' => $spec['cap'], 'status' => $spec['status']]
            );
            $fallOfferings[$spec['code']] = $offering;

            $sec1 = CourseSection::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_offering_id' => $offering->id, 'section_code' => 'S1'],
                ['capacity' => max(1, (int) ceil($spec['cap'] / 2))]
            );
            $sec2 = CourseSection::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_offering_id' => $offering->id, 'section_code' => 'S2'],
                ['capacity' => max(1, (int) floor($spec['cap'] / 2))]
            );
            $fallSections[$spec['code']] = [$sec1, $sec2];

            $instEmp = $employees[$spec['emp']];
            CourseInstructor::query()->firstOrCreate(['course_section_id' => $sec1->id, 'employee_id' => $instEmp->id], ['role' => 'primary']);
            CourseInstructor::query()->firstOrCreate(['course_section_id' => $sec2->id, 'employee_id' => $instEmp->id], ['role' => 'primary']);
            if ($spec['ta'] && isset($employees[$spec['ta']])) {
                CourseInstructor::query()->firstOrCreate(['course_section_id' => $sec1->id, 'employee_id' => $employees[$spec['ta']]->id], ['role' => 'ta']);
            }

            // Lecture + Lab/Tutorial Class Sessions
            $session1 = ClassSession::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_section_id' => $sec1->id, 'day_of_week' => $spec['day'], 'starts_at' => $spec['start']],
                ['room_id' => $rooms[$spec['room']]->id, 'instructor_employee_id' => $instEmp->id, 'ends_at' => $spec['end']]
            );
            $labDay = ($spec['day'] + 2) % 6;
            $session2 = ClassSession::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_section_id' => $sec2->id, 'day_of_week' => $labDay, 'starts_at' => '14:00:00'],
                ['room_id' => $rooms['FCI-L1']->id, 'instructor_employee_id' => $instEmp->id, 'ends_at' => '15:30:00']
            );
            $fallSessions[$spec['code']] = [$session1, $session2];

            if ($idx < 3) {
                DB::table('schedule_change_history')->insertOrIgnore([
                    'id' => $idx + 1,
                    'class_session_id' => $session1->id,
                    'changed_by' => $adminUser->id,
                    'change_summary' => json_encode(['field' => 'room_id', 'note' => 'Moved to larger lecture hall for Fall 2026']),
                    'created_at' => now()->subDays(5),
                ]);
            }

            // Exam Sessions (Midterm + Final)
            ExamSession::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_offering_id' => $offering->id, 'exam_type' => 'midterm'],
                [
                    'room_id' => $rooms[$spec['room']]->id,
                    'starts_at' => now()->addDays(4 + $idx)->setTime(10, 0),
                    'ends_at' => now()->addDays(4 + $idx)->setTime(12, 0),
                ]
            );
            ExamSession::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_offering_id' => $offering->id, 'exam_type' => 'final'],
                [
                    'room_id' => $rooms['SGU-AUD-01']->id,
                    'starts_at' => now()->addDays(40 + $idx)->setTime(9, 0),
                    'ends_at' => now()->addDays(40 + $idx)->setTime(12, 0),
                ]
            );

            // Course Materials (2 per offering)
            $mat1Media = $mediaFiles->get('01SEEDMEDIA000000000000003')?->id;
            $mat2Media = $mediaFiles->get('01SEEDMEDIA000000000000004')?->id;
            CourseMaterial::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_offering_id' => $offering->id, 'title' => "{$spec['code']} — Syllabus & Week 1 Slides"],
                ['media_file_id' => $mat1Media, 'is_published' => true]
            );
            CourseMaterial::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_offering_id' => $offering->id, 'title' => "{$spec['code']} — Lab Guide & Practice Sheet"],
                ['media_file_id' => $mat2Media, 'is_published' => $idx % 4 !== 0]
            );
        }

        // Past Spring 2026 Offerings
        $springOfferings = [];
        foreach ($springOfferingsSpec as $sp) {
            $springOfferings[$sp['code']] = CourseOffering::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'course_id' => $courses[$sp['code']]->id, 'term_id' => $spring26->id],
                ['capacity' => $sp['cap'], 'enrolled_count' => 15, 'status' => 'closed']
            );
        }

        // 5. Enrollments (Past Completed + Current Active + Waitlisted + Dropped)
        $primaryStudent = $students->firstWhere('student_number', '260001') ?? $students->firstWhere('student_number', '20260001') ?? $students->first();
        $activeStudents = $students->take(20)->values();

        // Enroll primary student (student@sgu.edu.eg) in 5 Fall courses + 2 Spring completed courses
        $primaryFallCodes = ['CS101', 'CS201', 'IS210', 'SE405', 'AI101'];
        foreach ($primaryFallCodes as $cCode) {
            $off = $fallOfferings[$cCode];
            $sec = $fallSections[$cCode][0];
            $enr = Enrollment::query()->firstOrCreate(
                ['student_id' => $primaryStudent->id, 'course_offering_id' => $off->id],
                ['institution_id' => $cu->id, 'course_section_id' => $sec->id, 'status' => 'enrolled', 'enrolled_at' => now()->subDays(25)]
            );
            EnrollmentStatusHistory::query()->firstOrCreate(
                ['enrollment_id' => $enr->id, 'to_status' => 'enrolled'],
                ['from_status' => null, 'changed_by' => $adminUser->id, 'reason' => 'Regular Fall 2026 registration']
            );
        }

        // Give primary student a dropped course too for history
        $droppedEnr = Enrollment::query()->firstOrCreate(
            ['student_id' => $primaryStudent->id, 'course_offering_id' => $fallOfferings['FIN101']->id],
            ['institution_id' => $cu->id, 'course_section_id' => $fallSections['FIN101'][0]->id, 'status' => 'dropped', 'enrolled_at' => now()->subDays(20), 'dropped_at' => now()->subDays(12)]
        );
        EnrollmentStatusHistory::query()->firstOrCreate(
            ['enrollment_id' => $droppedEnr->id, 'to_status' => 'dropped'],
            ['from_status' => 'enrolled', 'changed_by' => $primaryStudent->user_id, 'reason' => 'Dropped during add/drop window']
        );

        // Enroll other students across offerings + fill CS499 capacity (3 enrolled + 2 waitlisted)
        $fallEnrollmentList = [];
        foreach ($activeStudents as $sIdx => $stu) {
            if ($stu->id !== $primaryStudent->id) {
                $picks = [
                    $fallOfferingsSpec[$sIdx % 8]['code'],
                    $fallOfferingsSpec[($sIdx + 3) % 12]['code'],
                    $fallOfferingsSpec[($sIdx + 7) % count($fallOfferingsSpec)]['code'],
                ];
                foreach (array_unique($picks) as $cCode) {
                    if ($cCode === 'CS499') {
                        continue;
                    }
                    $off = $fallOfferings[$cCode];
                    $sec = $fallSections[$cCode][$sIdx % 2];
                    $enr = Enrollment::query()->firstOrCreate(
                        ['student_id' => $stu->id, 'course_offering_id' => $off->id],
                        ['institution_id' => $cu->id, 'course_section_id' => $sec->id, 'status' => 'enrolled', 'enrolled_at' => now()->subDays(22)]
                    );
                    $fallEnrollmentList[] = [$enr, $cCode, $stu];
                }
            }
        }

        // CS499 capacity=3: students 1,2,3 enrolled; students 4,5 waitlisted
        for ($i = 1; $i <= 5; $i++) {
            if (! isset($activeStudents[$i])) {
                continue;
            }
            $stu = $activeStudents[$i];
            $status = $i <= 3 ? 'enrolled' : 'waitlisted';
            $enr = Enrollment::query()->updateOrCreate(
                ['student_id' => $stu->id, 'course_offering_id' => $fallOfferings['CS499']->id],
                [
                    'institution_id' => $cu->id,
                    'course_section_id' => $fallSections['CS499'][0]->id,
                    'status' => $status,
                    'enrolled_at' => $status === 'enrolled' ? now()->subDays(18) : null,
                ]
            );
            EnrollmentStatusHistory::query()->firstOrCreate(
                ['enrollment_id' => $enr->id, 'to_status' => $status],
                ['from_status' => null, 'changed_by' => $stu->user_id, 'reason' => $status === 'enrolled' ? 'Enrolled within capacity' : 'Added to waitlist; offering at capacity']
            );
        }

        // Sync accurate enrolled_count on offerings & sections
        foreach ($fallOfferings as $off) {
            $enrolledCount = Enrollment::query()->where('course_offering_id', $off->id)->where('status', 'enrolled')->count();
            $off->forceFill(['enrolled_count' => $enrolledCount])->save();
        }
        foreach ($fallSections as $pair) {
            foreach ($pair as $sec) {
                $cnt = Enrollment::query()->where('course_section_id', $sec->id)->where('status', 'enrolled')->count();
                $sec->forceFill(['enrolled_count' => $cnt])->save();
            }
        }

        // Past Spring 2026 Completed Enrollments & Academic Standing
        $springGradesSpec = [
            ['code' => 'CS101', 'score' => '93.50', 'letter' => 'A', 'points' => '4.000'],
            ['code' => 'MATH101', 'score' => '86.00', 'letter' => 'B+', 'points' => '3.400'],
            ['code' => 'AI101', 'score' => '91.00', 'letter' => 'A-', 'points' => '3.700'],
        ];
        foreach ($activeStudents->take(10) as $sIdx => $stu) {
            foreach ($springGradesSpec as $sg) {
                $off = $springOfferings[$sg['code']];
                $enr = Enrollment::query()->firstOrCreate(
                    ['student_id' => $stu->id, 'course_offering_id' => $off->id],
                    ['institution_id' => $cu->id, 'status' => 'completed', 'enrolled_at' => now()->subMonths(8)]
                );
                $score = max(55, min(99, (float) $sg['score'] - ($sIdx * 2.5)));
                $letter = $score >= 93 ? 'A' : ($score >= 89 ? 'A-' : ($score >= 80 ? 'B' : ($score >= 70 ? 'C' : 'D')));
                $pts = $score >= 93 ? '4.000' : ($score >= 89 ? '3.700' : ($score >= 80 ? '3.000' : ($score >= 70 ? '2.200' : '1.400')));
                $grade = StudentCourseGrade::query()->firstOrCreate(
                    ['enrollment_id' => $enr->id],
                    [
                        'institution_id' => $cu->id,
                        'grading_scheme_id' => $scheme40->id,
                        'total_score' => number_format($score, 2, '.', ''),
                        'letter_grade' => $letter,
                        'grade_points' => $pts,
                        'status' => 'published',
                        'published_at' => now()->subMonths(4),
                    ]
                );
                foreach ($components as $comp) {
                    $compScore = round(((float) $comp->max_score) * ($score / 100), 2);
                    StudentComponentGrade::query()->firstOrCreate(
                        ['student_course_grade_id' => $grade->id, 'grading_component_id' => $comp->id],
                        ['score' => number_format($compScore, 2, '.', ''), 'graded_by' => $adminUser->id]
                    );
                }
            }

            $standing = $sIdx === 0 ? 'honors' : ($sIdx <= 6 ? 'good_standing' : ($sIdx <= 8 ? 'warning' : 'probation'));
            $gpa = $sIdx === 0 ? '3.780' : ($sIdx <= 6 ? '3.120' : ($sIdx <= 8 ? '1.920' : '1.650'));
            AcademicStanding::query()->updateOrCreate(
                ['student_id' => $stu->id, 'term_id' => $spring26->id],
                ['institution_id' => $cu->id, 'term_gpa' => $gpa, 'cumulative_gpa' => $gpa, 'standing' => $standing]
            );
        }

        // Fall 2026 In-Progress Grades (draft, submitted, approved, published) + Amendments
        $fallStatuses = ['published', 'approved', 'submitted', 'draft'];
        $allFallEnrollments = Enrollment::query()
            ->where('institution_id', $cu->id)
            ->whereIn('course_offering_id', collect($fallOfferings)->pluck('id'))
            ->where('status', 'enrolled')
            ->get();

        foreach ($allFallEnrollments->take(30) as $idx => $enr) {
            $status = $fallStatuses[$idx % 4];
            $score = 68 + (($idx * 7) % 30);
            $letter = $score >= 90 ? 'A' : ($score >= 80 ? 'B' : ($score >= 70 ? 'C' : 'D'));
            $pts = $score >= 90 ? '3.900' : ($score >= 80 ? '3.200' : ($score >= 70 ? '2.400' : '1.600'));

            $grade = StudentCourseGrade::query()->firstOrCreate(
                ['enrollment_id' => $enr->id],
                [
                    'institution_id' => $cu->id,
                    'grading_scheme_id' => $scheme40->id,
                    'total_score' => number_format((float) $score, 2, '.', ''),
                    'letter_grade' => $letter,
                    'grade_points' => $pts,
                    'status' => $status,
                    'published_at' => $status === 'published' ? now()->subDays(2) : null,
                ]
            );

            GradeStatusHistory::query()->firstOrCreate(
                ['student_course_grade_id' => $grade->id, 'to_status' => $status],
                ['from_status' => null, 'changed_by' => $adminUser->id, 'reason' => "Seeded grade in {$status} state"]
            );

            if ($status === 'published' && $idx < 12) {
                $amendStatus = match ($idx) {
                    0 => 'pending',
                    4 => 'approved',
                    default => 'rejected',
                };
                GradeAmendment::query()->firstOrCreate(
                    ['student_course_grade_id' => $grade->id],
                    [
                        'institution_id' => $cu->id,
                        'previous_score' => $grade->total_score,
                        'new_score' => number_format(min(100, $score + 4), 2, '.', ''),
                        'reason' => 'Re-evaluation of lab bonus points',
                        'status' => $amendStatus,
                        'requested_by' => $employees['EMP-1001']->user_id,
                        'approved_by' => $amendStatus !== 'pending' ? ($csHead?->id ?? $adminUser->id) : null,
                        'approved_at' => $amendStatus !== 'pending' ? now()->subDay() : null,
                    ]
                );
            }
        }

        // 6. Assignments, Attachments & Submissions across Offerings
        $assignSpecMedia = $mediaFiles->get('01SEEDMEDIA000000000000006')?->id;
        $subAttachMedia = $mediaFiles->get('01SEEDMEDIA000000000000007')?->id;
        $instructorUser = User::query()->where('email', 'instructor@sgu.edu.eg')->firstOrFail();

        foreach ($fallOfferings as $cCode => $off) {
            $a1 = Assignment::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_offering_id' => $off->id, 'title' => "{$cCode} — Assignment 1: Core Concepts"],
                ['max_score' => '20.00', 'due_at' => now()->subDays(3)]
            );
            $a2 = Assignment::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'course_offering_id' => $off->id, 'title' => "{$cCode} — Lab Project 2: Implementation"],
                ['max_score' => '30.00', 'due_at' => now()->addDays(9)]
            );
            if ($assignSpecMedia) {
                AssignmentAttachment::query()->firstOrCreate(['assignment_id' => $a1->id, 'media_file_id' => $assignSpecMedia]);
            }

            $enrolledForOff = Enrollment::query()->where('course_offering_id', $off->id)->where('status', 'enrolled')->take(5)->get();
            foreach ($enrolledForOff as $eIdx => $enr) {
                $isGraded = $eIdx < 3;
                $sub1 = Submission::query()->firstOrCreate(
                    ['assignment_id' => $a1->id, 'student_id' => $enr->student_id],
                    [
                        'institution_id' => $cu->id,
                        'status' => $isGraded ? 'graded' : 'submitted',
                        'score' => $isGraded ? number_format(15 + ($eIdx * 1.5), 2, '.', '') : null,
                        'feedback' => $isGraded ? 'Clear methodology and clean implementation.' : null,
                        'graded_by' => $isGraded ? $instructorUser->id : null,
                        'graded_at' => $isGraded ? now()->subDays(1) : null,
                        'submitted_at' => now()->subDays(4),
                    ]
                );
                if ($subAttachMedia && $eIdx === 0) {
                    SubmissionAttachment::query()->firstOrCreate(['submission_id' => $sub1->id, 'media_file_id' => $subAttachMedia]);
                }

                // Upcoming assignment: primary student hasn't submitted yet in some courses so "pending assignments" shows realistically!
                if ($eIdx === 1) {
                    Submission::query()->firstOrCreate(
                        ['assignment_id' => $a2->id, 'student_id' => $enr->student_id],
                        ['institution_id' => $cu->id, 'status' => 'submitted', 'submitted_at' => now()->subHours(6)]
                    );
                }
            }
        }

        // 7. Attendance Records (present, absent, late, excused) + Excuse Requests (pending, approved, rejected)
        $attStatuses = ['present', 'present', 'late', 'absent', 'excused'];
        $excuseStatuses = ['pending', 'approved', 'rejected'];
        $excuseCounter = 0;

        foreach ($fallSessions as $cCode => $sessionPair) {
            $off = $fallOfferings[$cCode];
            $enrolledForOff = Enrollment::query()->where('course_offering_id', $off->id)->where('status', 'enrolled')->get();
            foreach ($sessionPair as $sessIdx => $sess) {
                foreach ($enrolledForOff as $eIdx => $enr) {
                    $status = $attStatuses[($eIdx + $sessIdx) % count($attStatuses)];
                    $rec = AttendanceRecord::query()->firstOrCreate(
                        ['class_session_id' => $sess->id, 'student_id' => $enr->student_id],
                        ['institution_id' => $cu->id, 'status' => $status, 'recorded_at' => now()->subDays(1 + $sessIdx)]
                    );

                    if ($status === 'absent' && $excuseCounter < 15) {
                        $exStatus = $excuseStatuses[$excuseCounter % 3];
                        AttendanceExcuseRequest::query()->firstOrCreate(
                            ['attendance_record_id' => $rec->id],
                            [
                                'institution_id' => $cu->id,
                                'student_id' => $enr->student_id,
                                'reason' => match ($excuseCounter % 3) {
                                    0 => 'Official medical report from University Hospital',
                                    1 => 'Participating in national ICPC programming contest',
                                    default => 'Family emergency travel documentation',
                                },
                                'status' => $exStatus,
                                'reviewed_by' => $exStatus !== 'pending' ? ($csHead?->id ?? $adminUser->id) : null,
                            ]
                        );
                        $excuseCounter++;
                    }
                }
            }
        }
        unset($fallEnrollmentList, $Str);
    }
}
