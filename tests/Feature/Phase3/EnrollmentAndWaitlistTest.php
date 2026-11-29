<?php

namespace Tests\Feature\Phase3;

use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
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

class EnrollmentAndWaitlistTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private string $accessToken;

    private int $institutionId;

    private int $offeringId;

    private int $student1Id;

    private int $student2Id;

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
            'name' => 'Admin',
            'email' => 'admin@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
        $this->grantRole($admin, 'registrar');
        $this->accessToken = app(JwtTokenService::class)->issueTokenPair($admin, null, '127.0.0.1', 'PHPUnit')['access_token'];

        $faculty = Faculty::create(['institution_id' => $inst->id, 'name' => 'FCAI', 'code' => 'FCAI']);
        $dept = Department::create(['institution_id' => $inst->id, 'faculty_id' => $faculty->id, 'name' => 'CS', 'code' => 'CS']);
        $year = AcademicYear::create(['institution_id' => $inst->id, 'name' => '2026-2027', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $term = Term::create(['institution_id' => $inst->id, 'academic_year_id' => $year->id, 'name' => 'Fall', 'code' => 'F26', 'starts_on' => '2026-09-01', 'ends_on' => '2027-01-15']);

        $course = Course::create(['institution_id' => $inst->id, 'department_id' => $dept->id, 'code' => 'CS101', 'title' => 'Intro to CS', 'credits' => '3.00']);
        $offering = CourseOffering::create(['institution_id' => $inst->id, 'course_id' => $course->id, 'term_id' => $term->id, 'capacity' => 1]);
        $this->offeringId = $offering->id;

        $u1 = User::create(['institution_id' => $inst->id, 'name' => 'S1', 'email' => 's1@cu.edu.eg', 'password' => Hash::make('Secret123!')]);
        $u2 = User::create(['institution_id' => $inst->id, 'name' => 'S2', 'email' => 's2@cu.edu.eg', 'password' => Hash::make('Secret123!')]);
        $this->student1Id = Student::create(['institution_id' => $inst->id, 'user_id' => $u1->id, 'student_number' => '2026001'])->id;
        $this->student2Id = Student::create(['institution_id' => $inst->id, 'user_id' => $u2->id, 'student_number' => '2026002'])->id;
    }

    public function test_enrollment_locks_capacity_and_waitlists_overflow(): void
    {
        $first = $this->withHeaders([
            'Authorization' => "Bearer {$this->accessToken}",
            'Idempotency-Key' => 'enroll-key-1',
        ])->postJson('/api/v1/enrollments', [
            'institution_id' => $this->institutionId,
            'student_id' => $this->student1Id,
            'course_offering_id' => $this->offeringId,
        ]);

        $first->assertStatus(201)->assertJsonPath('data.status', 'enrolled');

        $second = $this->withHeaders([
            'Authorization' => "Bearer {$this->accessToken}",
            'Idempotency-Key' => 'enroll-key-2',
        ])->postJson('/api/v1/enrollments', [
            'institution_id' => $this->institutionId,
            'student_id' => $this->student2Id,
            'course_offering_id' => $this->offeringId,
        ]);

        $second->assertStatus(201)->assertJsonPath('data.status', 'waitlisted');

        $this->assertDatabaseHas('outbox_events', ['event_type' => 'enrollment.confirmed']);
    }
}
