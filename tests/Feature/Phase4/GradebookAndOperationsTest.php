<?php

namespace Tests\Feature\Phase4;

use App\Modules\Academic\Application\Services\EnrollmentService;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Term;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

class GradebookAndOperationsTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private string $accessToken;

    private int $institutionId;

    private int $enrollmentId;

    private int $offeringId;

    private int $studentId;

    private int $schemeId;

    protected function setUp(): void
    {
        parent::setUp();

        $private = RSA::createKey(2048);
        config([
            'jwt.active_kid' => 'k1',
            'jwt.keys' => [
                'k1' => [
                    'private' => $private->toString('PKCS8'),
                    'public' => $private->getPublicKey()->toString('PKCS8'),
                ],
            ],
        ]);

        $inst = Institution::create(['name' => 'CU', 'code' => 'CU', 'status' => 'active']);
        $this->institutionId = $inst->id;

        $admin = User::create([
            'institution_id' => $inst->id,
            'name' => 'Instructor',
            'email' => 'inst@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
        $this->grantRole($admin, 'instructor');
        $this->accessToken = app(JwtTokenService::class)->issueTokenPair($admin, null, '127.0.0.1', 'PHPUnit')['access_token'];

        $faculty = Faculty::create(['institution_id' => $inst->id, 'name' => 'FCAI', 'code' => 'FCAI']);
        $dept = Department::create(['institution_id' => $inst->id, 'faculty_id' => $faculty->id, 'name' => 'CS', 'code' => 'CS']);
        $year = AcademicYear::create(['institution_id' => $inst->id, 'name' => '2026-2027', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $term = Term::create(['institution_id' => $inst->id, 'academic_year_id' => $year->id, 'name' => 'Fall', 'code' => 'F26', 'starts_on' => '2026-09-01', 'ends_on' => '2027-01-15']);
        $course = Course::create(['institution_id' => $inst->id, 'department_id' => $dept->id, 'code' => 'CS101', 'title' => 'Intro to CS', 'credits' => '3.00']);
        $offering = CourseOffering::create(['institution_id' => $inst->id, 'course_id' => $course->id, 'term_id' => $term->id, 'capacity' => 30]);
        $this->offeringId = $offering->id;

        $emp = \App\Modules\Identity\Domain\Models\Employee::create([
            'institution_id' => $inst->id,
            'user_id' => $admin->id,
            'employee_number' => 'EMP-GB-1',
            'job_title' => 'Instructor',
        ]);
        $section = \App\Modules\Academic\Domain\Models\CourseSection::create([
            'institution_id' => $inst->id,
            'course_offering_id' => $offering->id,
            'section_code' => 'SEC-1',
            'capacity' => 30,
        ]);
        \App\Modules\Academic\Domain\Models\CourseInstructor::create([
            'course_section_id' => $section->id,
            'employee_id' => $emp->id,
            'role' => 'primary',
        ]);

        $u1 = User::create(['institution_id' => $inst->id, 'name' => 'S1', 'email' => 's1@cu.edu.eg', 'password' => Hash::make('Secret123!')]);
        $student = Student::create(['institution_id' => $inst->id, 'user_id' => $u1->id, 'student_number' => '2026001']);
        $this->studentId = $student->id;

        $this->enrollmentId = app(EnrollmentService::class)->enroll($inst->id, $student->id, $offering->id)->id;

        $scheme = GradingScheme::create([
            'institution_id' => $inst->id,
            'name' => 'Standard 4.0',
            'scale_json' => ['A' => 90, 'B' => 80, 'C' => 70, 'D' => 60, 'F' => 0],
            'is_default' => true,
        ]);
        $this->schemeId = $scheme->id;
    }

    public function test_grade_record_publish_and_amendment_workflow(): void
    {
        $recorded = $this->withHeader('Authorization', "Bearer {$this->accessToken}")
            ->postJson('/api/v1/grades', [
                'enrollment_id' => $this->enrollmentId,
                'course_offering_id' => $this->offeringId,
                'student_id' => $this->studentId,
                'grading_scheme_id' => $this->schemeId,
                'numeric_score' => '92.50',
                'letter_grade' => 'A',
                'grade_points' => '4.000',
            ]);

        $recorded->assertStatus(201)->assertJsonPath('data.status', 'draft');
        $gradePublicId = $recorded->json('data.id');

        $published = $this->withHeader('Authorization', "Bearer {$this->accessToken}")
            ->postJson("/api/v1/grades/{$gradePublicId}/publish");

        $published->assertStatus(200)->assertJsonPath('data.status', 'published');
        $this->assertDatabaseHas('outbox_events', ['event_type' => 'grades.published']);

        $amendment = $this->withHeader('Authorization', "Bearer {$this->accessToken}")
            ->postJson("/api/v1/grades/{$gradePublicId}/amendments", [
                'proposed_numeric_score' => '95.00',
                'reason' => 'Re-grading bonus question',
            ]);

        $amendment->assertStatus(201)->assertJsonPath('data.status', 'pending');
    }
}
