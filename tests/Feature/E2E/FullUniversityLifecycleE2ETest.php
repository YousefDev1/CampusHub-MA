<?php

namespace Tests\Feature\E2E;

use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Term;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use Database\Seeders\RolesAndPermissionsSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

class FullUniversityLifecycleE2ETest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(RolesAndPermissionsSeeder::class);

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
    }

    public function test_complete_end_to_end_university_lifecycle(): void
    {
        // 1. Institution & Users
        $inst = Institution::create(['name' => 'Cairo University', 'code' => 'CU', 'status' => 'active']);
        $adminUser = User::create([
            'institution_id' => $inst->id,
            'name' => 'Admin',
            'user_code' => '269001',
            'email' => 'admin@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
        $this->grantRole($adminUser);
        $studentUser = User::create([
            'institution_id' => $inst->id,
            'name' => 'Student',
            'user_code' => '260001',
            'email' => 'student@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
        $student = Student::create([
            'institution_id' => $inst->id,
            'user_id' => $studentUser->id,
            'student_number' => '2026999',
        ]);

        // 2. Login via Stateless RS256 JWT
        $adminToken = $this->postJson('/api/v1/auth/login', [
            'user_code' => '269001',
            'email' => 'admin@cu.edu.eg',
            'password' => 'Secret123!',
        ])->assertStatus(200)->json('data.access_token');

        $studentToken = $this->postJson('/api/v1/auth/login', [
            'user_code' => '260001',
            'email' => 'student@cu.edu.eg',
            'password' => 'Secret123!',
        ])->assertStatus(200)->json('data.access_token');

        // 3. Organization & Academic Setup
        $faculty = Faculty::create(['institution_id' => $inst->id, 'name' => 'FCAI', 'code' => 'FCAI']);
        $dept = Department::create(['institution_id' => $inst->id, 'faculty_id' => $faculty->id, 'name' => 'CS', 'code' => 'CS']);
        $year = AcademicYear::create(['institution_id' => $inst->id, 'name' => '2026-2027', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $term = Term::create(['institution_id' => $inst->id, 'academic_year_id' => $year->id, 'name' => 'Fall', 'code' => 'F26', 'starts_on' => '2026-09-01', 'ends_on' => '2027-01-15']);

        $courseRes = $this->withHeader('Authorization', "Bearer {$adminToken}")
            ->postJson('/api/v1/courses', [
                'institution_id' => $inst->id,
                'department_id' => $dept->id,
                'code' => 'CS202',
                'title' => 'Data Structures',
                'credits' => '3.00',
            ])->assertStatus(201);

        $courseId = Course::where('public_id', $courseRes->json('data.id'))->value('id');

        $offeringRes = $this->withHeader('Authorization', "Bearer {$adminToken}")
            ->postJson('/api/v1/offerings', [
                'institution_id' => $inst->id,
                'course_id' => $courseId,
                'term_id' => $term->id,
                'capacity' => 50,
            ])->assertStatus(201);

        $offeringId = CourseOffering::where('public_id', $offeringRes->json('data.id'))->value('id');

        // 4. Student Enrollment (Idempotent + FOR UPDATE + Outbox)
        $enrollRes = $this->withHeaders([
            'Authorization' => "Bearer {$studentToken}",
            'Idempotency-Key' => 'e2e-enroll-1',
        ])->postJson('/api/v1/enrollments', [
            'institution_id' => $inst->id,
            'student_id' => $student->id,
            'course_offering_id' => $offeringId,
        ])->assertStatus(201)->assertJsonPath('data.status', 'enrolled');

        $enrollmentId = Enrollment::where('public_id', $enrollRes->json('data.id'))->value('id');

        // 5. Gradebook Record & Publish
        $scheme = GradingScheme::create(['institution_id' => $inst->id, 'name' => '4.0', 'scale_json' => ['A' => 90]]);
        $gradeRes = $this->withHeader('Authorization', "Bearer {$adminToken}")
            ->postJson('/api/v1/grades', [
                'enrollment_id' => $enrollmentId,
                'course_offering_id' => $offeringId,
                'student_id' => $student->id,
                'grading_scheme_id' => $scheme->id,
                'numeric_score' => '94.00',
                'letter_grade' => 'A',
                'grade_points' => '4.000',
            ])->assertStatus(201);

        $this->withHeader('Authorization', "Bearer {$adminToken}")
            ->postJson('/api/v1/grades/'.$gradeRes->json('data.id').'/publish')
            ->assertStatus(200)
            ->assertJsonPath('data.status', 'published');

        // 6. Service Request & Cursor-Paginated Chat
        $service = ServiceCatalogue::create(['institution_id' => $inst->id, 'name' => 'Transcript', 'code' => 'TRANS', 'fee_amount' => '25.00']);
        $this->withHeader('Authorization', "Bearer {$studentToken}")
            ->postJson('/api/v1/service-requests', [
                'service_catalogue_id' => $service->public_id,
                'payload' => ['copies' => 1],
            ])->assertStatus(201);

        $conv = Conversation::create(['institution_id' => $inst->id, 'type' => 'direct', 'title' => 'Support']);
        ConversationMember::create([
            'conversation_id' => $conv->id,
            'user_id' => $studentUser->id,
            'role' => 'member',
            'joined_at' => now(),
        ]);
        $this->withHeader('Authorization', "Bearer {$studentToken}")
            ->postJson("/api/v1/conversations/{$conv->public_id}/messages", ['body' => 'E2E message'])
            ->assertStatus(201);

        // 7. Dashboard ETag & Offline Sync
        $dash = $this->withHeader('Authorization', "Bearer {$studentToken}")
            ->getJson('/api/v1/me/dashboard')
            ->assertStatus(200)
            ->assertHeader('ETag');

        $this->withHeaders([
            'Authorization' => "Bearer {$studentToken}",
            'If-None-Match' => $dash->headers->get('ETag'),
        ])->getJson('/api/v1/me/dashboard')->assertStatus(304);

        // 8. Verify Outbox Events recorded across modules
        $this->assertDatabaseHas('outbox_events', ['event_type' => 'enrollment.confirmed']);
        $this->assertDatabaseHas('outbox_events', ['event_type' => 'grades.published']);
        $this->assertDatabaseHas('outbox_events', ['event_type' => 'message.sent']);
    }
}
