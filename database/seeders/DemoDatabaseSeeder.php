<?php

namespace Database\Seeders;

use App\Modules\Academic\Application\Services\EnrollmentService;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Identity\Domain\Models\Campus;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookCopy;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Program;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\Hash;

class DemoDatabaseSeeder extends Seeder
{
    public function run(): void
    {
        $this->call(RolesAndPermissionsSeeder::class);

        $inst = Institution::firstOrCreate(
            ['code' => 'CU'],
            ['name' => 'Cairo University', 'status' => 'active', 'timezone' => 'Africa/Cairo']
        );

        Campus::firstOrCreate(
            ['institution_id' => $inst->id, 'code' => 'MAIN'],
            ['name' => 'Main Campus', 'status' => 'active']
        );

        $admin = User::firstOrCreate(
            ['email' => 'admin@cu.edu.eg'],
            ['institution_id' => $inst->id, 'name' => 'Dr. Khaled Mansour', 'password' => Hash::make('Secret123!'), 'status' => 'active']
        );
        $instructorUser = User::firstOrCreate(
            ['email' => 'instructor@cu.edu.eg'],
            ['institution_id' => $inst->id, 'name' => 'Dr. Sara Hassan', 'password' => Hash::make('Secret123!'), 'status' => 'active']
        );
        $studentUser = User::firstOrCreate(
            ['email' => 'student@cu.edu.eg'],
            ['institution_id' => $inst->id, 'name' => 'Omar Ahmed', 'password' => Hash::make('Secret123!'), 'status' => 'active']
        );

        $adminRole = Role::where('slug', 'university_admin')->first();
        $instRole = Role::where('slug', 'instructor')->first();
        $studRole = Role::where('slug', 'student')->first();

        if ($adminRole) {
            UserRoleAssignment::firstOrCreate(['user_id' => $admin->id, 'role_id' => $adminRole->id, 'institution_id' => $inst->id]);
        }
        if ($instRole) {
            UserRoleAssignment::firstOrCreate(['user_id' => $instructorUser->id, 'role_id' => $instRole->id, 'institution_id' => $inst->id]);
        }
        if ($studRole) {
            UserRoleAssignment::firstOrCreate(['user_id' => $studentUser->id, 'role_id' => $studRole->id, 'institution_id' => $inst->id]);
        }

        Employee::firstOrCreate(
            ['institution_id' => $inst->id, 'employee_number' => 'EMP-1001'],
            ['user_id' => $instructorUser->id, 'title' => 'Associate Professor']
        );
        $student = Student::firstOrCreate(
            ['institution_id' => $inst->id, 'student_number' => '20260001'],
            ['user_id' => $studentUser->id]
        );

        $faculty = Faculty::firstOrCreate(['institution_id' => $inst->id, 'code' => 'FCAI'], ['name' => 'Faculty of Computers & AI']);
        $dept = Department::firstOrCreate(['institution_id' => $inst->id, 'code' => 'CS'], ['faculty_id' => $faculty->id, 'name' => 'Computer Science']);
        Program::firstOrCreate(['institution_id' => $inst->id, 'code' => 'BSC-CS'], ['department_id' => $dept->id, 'name' => 'B.Sc. Computer Science', 'degree_type' => 'bachelor', 'total_credits' => '132.00']);

        $year = AcademicYear::firstOrCreate(['institution_id' => $inst->id, 'name' => '2026-2027'], ['starts_on' => '2026-09-01', 'ends_on' => '2027-06-30', 'is_current' => true]);
        $term = Term::firstOrCreate(['institution_id' => $inst->id, 'code' => 'FALL26'], ['academic_year_id' => $year->id, 'name' => 'Fall 2026', 'starts_on' => '2026-09-01', 'ends_on' => '2027-01-15', 'is_current' => true]);
        Room::firstOrCreate(['institution_id' => $inst->id, 'code' => 'HALL-101'], ['building' => 'Main Building', 'capacity' => 150, 'room_type' => 'lecture_hall']);

        $course = Course::firstOrCreate(['institution_id' => $inst->id, 'code' => 'CS101'], ['department_id' => $dept->id, 'title' => 'Introduction to Computer Science', 'credits' => '3.00']);
        $offering = CourseOffering::firstOrCreate(['institution_id' => $inst->id, 'course_id' => $course->id, 'term_id' => $term->id], ['capacity' => 60]);

        if (! \App\Modules\Academic\Domain\Models\Enrollment::where('student_id', $student->id)->where('course_offering_id', $offering->id)->exists()) {
            $enrollment = app(EnrollmentService::class)->enroll($inst->id, $student->id, $offering->id, null, $admin->id);
            $scheme = GradingScheme::firstOrCreate(['institution_id' => $inst->id, 'name' => 'Standard 4.0'], ['scale_json' => ['A' => 90, 'B' => 80, 'C' => 70, 'D' => 60], 'is_default' => true]);
            StudentCourseGrade::firstOrCreate(
                ['enrollment_id' => $enrollment->id],
                ['institution_id' => $inst->id, 'grading_scheme_id' => $scheme->id, 'total_score' => '93.50', 'letter_grade' => 'A', 'grade_points' => '4.000', 'status' => 'published', 'published_at' => now()]
            );
        }

        Announcement::firstOrCreate(['institution_id' => $inst->id, 'title' => 'Welcome to Fall 2026'], ['author_id' => $admin->id, 'body' => 'Classes begin September 1st.', 'priority' => 'high', 'status' => 'published', 'published_at' => now()]);
        Event::firstOrCreate(['institution_id' => $inst->id, 'title' => 'Annual Tech Summit'], ['description' => 'Campus-wide engineering & AI showcase.', 'location' => 'Main Auditorium', 'capacity' => 200, 'starts_at' => now()->addDays(10), 'ends_at' => now()->addDays(10)->addHours(4)]);
        ServiceCatalogue::firstOrCreate(['institution_id' => $inst->id, 'code' => 'TRANSCRIPT'], ['name' => 'Official Transcript', 'fee_amount' => '100.00']);

        $conv = Conversation::firstOrCreate(['institution_id' => $inst->id, 'title' => 'Academic Advising'], ['type' => 'direct']);
        if ($conv->messages()->count() === 0) {
            Message::create(['conversation_id' => $conv->id, 'sender_id' => $studentUser->id, 'body' => 'Hello Dr. Sara, I have a question about CS101.', 'created_at' => now()]);
        }

        $book = Book::firstOrCreate(['institution_id' => $inst->id, 'title' => 'Clean Architecture'], ['isbn' => '978-0134494166', 'total_copies' => 3, 'available_copies' => 3]);
        BookCopy::firstOrCreate(['barcode' => 'CU-LIB-001'], ['book_id' => $book->id, 'status' => 'available']);

        $fee = FeeType::firstOrCreate(['institution_id' => $inst->id, 'code' => 'TUITION_FALL26'], ['name' => 'Fall 2026 Tuition', 'default_amount' => '2500.00']);
        StudentFeeAssessment::firstOrCreate(['institution_id' => $inst->id, 'student_id' => $student->id, 'fee_type_id' => $fee->id], ['total_amount' => '2500.00', 'paid_amount' => '0.00', 'currency' => 'EGP', 'status' => 'unpaid']);

        $group = SocialGroup::firstOrCreate(['institution_id' => $inst->id, 'slug' => 'fcai-students'], ['name' => 'FCAI Students Club']);
        SocialPost::firstOrCreate(['institution_id' => $inst->id, 'social_group_id' => $group->id, 'author_id' => $studentUser->id, 'body' => 'Excited for the Fall 2026 semester!']);
    }
}
