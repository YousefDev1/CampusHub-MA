<?php

declare(strict_types=1);

namespace Tests\Feature\MobileParity;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Modules\AcademicOperations\Domain\Models\Submission;
use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

final class AcademicParityTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private Institution $institution;
    private User $user;
    private string $token;
    private Course $course;
    private Term $term;
    private Room $room;

    protected function setUp(): void
    {
        parent::setUp();
        $this->institution = Institution::create([
            'name' => 'State University',
            'code' => 'SGU',
            'slug' => 'sgu',
            'is_active' => true,
        ]);

        $faculty = Faculty::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'name' => 'Faculty of Engineering',
            'code' => 'ENG',
        ]);

        $department = Department::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'faculty_id' => $faculty->id,
            'name' => 'Computer Engineering',
            'code' => 'CSE',
        ]);

        $year = AcademicYear::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'name' => '2026/2027',
            'starts_on' => now()->startOfYear(),
            'ends_on' => now()->endOfYear(),
        ]);

        $this->term = Term::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'academic_year_id' => $year->id,
            'name' => 'Fall 2026',
            'code' => 'F26',
            'starts_on' => now(),
            'ends_on' => now()->addMonths(4),
        ]);

        $this->room = Room::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'name' => 'Hall 101',
            'code' => 'H101',
            'building' => 'Engineering Hall A',
            'capacity' => 100,
        ]);

        $this->course = Course::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'department_id' => $department->id,
            'title' => 'Data Structures',
            'code' => 'CS201',
            'credits' => 3,
        ]);

        $this->user = User::create([
            'institution_id' => $this->institution->id,
            'name' => 'Academic Tester',
            'email' => 'academic@example.com',
            'password' => Hash::make('secret123'),
            'status' => 'active',
        ]);

        $jwtService = app(JwtTokenService::class);
        $pair = $jwtService->issueTokenPair($this->user, null, '127.0.0.1', 'UnitTester');
        $this->token = $pair['access_token'];
    }

    public function test_can_drop_enrollment(): void
    {
        $student = Student::create([
            'institution_id' => $this->institution->id,
            'user_id' => $this->user->id,
            'student_number' => 'STU-1001',
            'academic_status' => 'regular',
            'admission_term_id' => $this->term->id,
        ]);

        $offering = CourseOffering::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_id' => $this->course->id,
            'term_id' => $this->term->id,
            'capacity' => 30,
            'enrolled_count' => 1,
            'status' => 'open',
        ]);

        $section = CourseSection::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_offering_id' => $offering->id,
            'section_code' => 'S2',
            'capacity' => 30,
        ]);
        $emp = \App\Modules\Identity\Domain\Models\Employee::firstOrCreate(
            ['user_id' => $this->user->id],
            ['institution_id' => $this->institution->id, 'employee_number' => 'EMP-AP-2', 'job_title' => 'Instructor']
        );
        \App\Modules\Academic\Domain\Models\CourseInstructor::create([
            'course_section_id' => $section->id,
            'employee_id' => $emp->id,
            'role' => 'primary',
        ]);

        $enrollment = Enrollment::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'student_id' => $student->id,
            'course_offering_id' => $offering->id,
            'status' => 'enrolled',
        ]);

        $res = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->deleteJson("/api/v1/enrollments/{$enrollment->public_id}");

        $res->assertStatus(200);
        $this->assertDatabaseHas('enrollments', ['id' => $enrollment->id, 'status' => 'dropped']);
        $this->assertSame(0, $offering->fresh()->enrolled_count);
    }

    public function test_can_save_session_attendance_and_submit_excuse(): void
    {
        $this->grantRole($this->user, 'instructor');
        $offering = CourseOffering::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_id' => $this->course->id,
            'term_id' => $this->term->id,
            'capacity' => 30,
            'enrolled_count' => 1,
            'status' => 'open',
        ]);

        $section = CourseSection::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_offering_id' => $offering->id,
            'section_code' => 'S2',
            'capacity' => 30,
        ]);
        $emp = \App\Modules\Identity\Domain\Models\Employee::firstOrCreate(
            ['user_id' => $this->user->id],
            ['institution_id' => $this->institution->id, 'employee_number' => 'EMP-AP-2', 'job_title' => 'Instructor']
        );
        \App\Modules\Academic\Domain\Models\CourseInstructor::create([
            'course_section_id' => $section->id,
            'employee_id' => $emp->id,
            'role' => 'primary',
        ]);

        $section = CourseSection::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_offering_id' => $offering->id,
            'section_code' => 'S1',
            'capacity' => 30,
        ]);

        $emp = \App\Modules\Identity\Domain\Models\Employee::firstOrCreate(
            ['user_id' => $this->user->id],
            ['institution_id' => $this->institution->id, 'employee_number' => 'EMP-AP-1', 'job_title' => 'Instructor']
        );
        \App\Modules\Academic\Domain\Models\CourseInstructor::create([
            'course_section_id' => $section->id,
            'employee_id' => $emp->id,
            'role' => 'primary',
        ]);

        $session = ClassSession::forceCreate([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_section_id' => $section->id,
            'room_id' => $this->room->id,
            'day_of_week' => 1,
            'starts_at' => '09:00:00',
            'ends_at' => '10:30:00',
        ]);

        $student = Student::create([
            'institution_id' => $this->institution->id,
            'user_id' => $this->user->id,
            'student_number' => 'STU-1002',
            'academic_status' => 'regular',
            'admission_term_id' => $this->term->id,
        ]);

        $res = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->postJson('/api/v1/attendance/sessions', [
                'class_session_id' => $session->id,
                'records' => [
                    ['student_id' => $student->id, 'status' => 'absent', 'remarks' => 'Illness'],
                ],
            ]);

        $res->assertStatus(200)
            ->assertJsonPath('data.saved_count', 1);

        $absentRecord = AttendanceRecord::where('student_id', $student->id)->firstOrFail();

        $excuseRes = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->postJson('/api/v1/attendance/excuses', [
                'attendance_record_id' => $absentRecord->id,
                'student_id' => $student->id,
                'reason' => 'Severe flu medical excuse',
            ]);

        $excuseRes->assertStatus(201)
            ->assertJsonPath('data.status', 'pending');
    }

    public function test_can_grade_assignment_and_update_gradebook(): void
    {
        $this->grantRole($this->user, 'instructor');
        $offering = CourseOffering::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_id' => $this->course->id,
            'term_id' => $this->term->id,
            'capacity' => 30,
            'enrolled_count' => 1,
            'status' => 'open',
        ]);

        $section = CourseSection::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_offering_id' => $offering->id,
            'section_code' => 'S2',
            'capacity' => 30,
        ]);
        $emp = \App\Modules\Identity\Domain\Models\Employee::firstOrCreate(
            ['user_id' => $this->user->id],
            ['institution_id' => $this->institution->id, 'employee_number' => 'EMP-AP-2', 'job_title' => 'Instructor']
        );
        \App\Modules\Academic\Domain\Models\CourseInstructor::create([
            'course_section_id' => $section->id,
            'employee_id' => $emp->id,
            'role' => 'primary',
        ]);

        $student = Student::create([
            'institution_id' => $this->institution->id,
            'user_id' => $this->user->id,
            'student_number' => 'STU-1003',
            'academic_status' => 'regular',
            'admission_term_id' => $this->term->id,
        ]);

        $assignment = Assignment::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_offering_id' => $offering->id,
            'title' => 'Lab Report',
            'max_score' => 100,
            'due_at' => now()->addDays(7),
        ]);

        $submission = Submission::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'assignment_id' => $assignment->id,
            'student_id' => $student->id,
            'status' => 'submitted',
            'submitted_at' => now(),
        ]);

        $gradeRes = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->postJson("/api/v1/assignments/{$assignment->public_id}/submissions/{$submission->public_id}/grade", [
                'score' => 95.5,
                'feedback' => 'Excellent work on the analysis.',
            ]);

        $gradeRes->assertStatus(200)
            ->assertJsonPath('data.status', 'graded');
        $this->assertEquals(95.5, (float) $gradeRes->json('data.score'));
    }
}
