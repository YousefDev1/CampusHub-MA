<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseInstructor;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Domain\Models\AttendanceExcuseRequest;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Modules\AcademicOperations\Domain\Models\GradeAmendment;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\AcademicOperations\Domain\Models\Submission;
use App\Modules\AcademicOperations\Domain\Models\SubmissionAttachment;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialGroupMember;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\RefreshToken;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Platform\Domain\Models\SecurityIncident;
use App\Shared\Infrastructure\Models\MediaFile;
use Database\Seeders\RolesAndPermissionsSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use phpseclib4\Crypt\RSA;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

final class FullSystemAuditRemediationTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private Institution $inst;
    private Institution $otherInst;
    private Faculty $faculty;
    private Department $dept;
    private Term $term;
    private Room $room;
    private Course $courseA;
    private Course $courseB;
    private CourseOffering $offeringA;
    private CourseOffering $offeringB;
    private CourseSection $sectionA1;
    private CourseSection $sectionA2;
    private CourseSection $sectionB1;

    private User $superAdmin;
    private User $admin;
    private User $campusAdmin;
    private User $registrar;
    private User $instructor;
    private User $studentUser1;
    private User $studentUser2;
    private User $otherInstUser;
    private Student $student1;
    private Student $student2;
    private Student $otherInstStudent;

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

        $this->inst = Institution::create(['name' => 'Cairo Uni', 'code' => 'CU', 'status' => 'active']);
        $this->otherInst = Institution::create(['name' => 'Alex Uni', 'code' => 'AU', 'status' => 'active']);

        $this->faculty = Faculty::create(['institution_id' => $this->inst->id, 'name' => 'Engineering', 'code' => 'ENG']);
        $this->dept = Department::create(['institution_id' => $this->inst->id, 'faculty_id' => $this->faculty->id, 'name' => 'Computer Science', 'code' => 'CS']);
        $year = AcademicYear::create(['institution_id' => $this->inst->id, 'name' => '2026-2027', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $this->term = Term::create(['institution_id' => $this->inst->id, 'academic_year_id' => $year->id, 'name' => 'Fall 2026', 'code' => 'F26', 'starts_on' => '2026-09-01', 'ends_on' => '2027-01-15']);
        $this->room = Room::create(['institution_id' => $this->inst->id, 'building' => 'B1', 'code' => 'R101', 'capacity' => 60]);

        $this->courseA = Course::create(['institution_id' => $this->inst->id, 'department_id' => $this->dept->id, 'code' => 'CS101', 'title' => 'Algorithms', 'credits' => '3.00']);
        $this->courseB = Course::create(['institution_id' => $this->inst->id, 'department_id' => $this->dept->id, 'code' => 'MATH201', 'title' => 'Linear Algebra', 'credits' => '3.00']);

        $this->offeringA = CourseOffering::create(['institution_id' => $this->inst->id, 'course_id' => $this->courseA->id, 'term_id' => $this->term->id, 'capacity' => 40]);
        $this->offeringB = CourseOffering::create(['institution_id' => $this->inst->id, 'course_id' => $this->courseB->id, 'term_id' => $this->term->id, 'capacity' => 40]);

        $this->sectionA1 = CourseSection::create(['institution_id' => $this->inst->id, 'course_offering_id' => $this->offeringA->id, 'section_code' => 'SEC-A1', 'capacity' => 20]);
        $this->sectionA2 = CourseSection::create(['institution_id' => $this->inst->id, 'course_offering_id' => $this->offeringA->id, 'section_code' => 'SEC-A2', 'capacity' => 20]);
        $this->sectionB1 = CourseSection::create(['institution_id' => $this->inst->id, 'course_offering_id' => $this->offeringB->id, 'section_code' => 'SEC-B1', 'capacity' => 20]);

        $this->superAdmin = User::create(['institution_id' => null, 'name' => 'Super Admin', 'email' => 'super@platform.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $superRole = Role::query()->where('slug', 'super_admin')->firstOrFail();
        UserRoleAssignment::create([
            'user_id' => $this->superAdmin->id,
            'role_id' => $superRole->id,
            'institution_id' => $this->inst->id,
            'scope_type' => 'global',
            'scope_id' => null,
            'is_active' => true,
        ]);

        $this->admin = User::create(['institution_id' => $this->inst->id, 'name' => 'Uni Admin', 'email' => 'admin@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->admin, 'university_admin');

        $this->campusAdmin = User::create(['institution_id' => $this->inst->id, 'name' => 'Campus Admin', 'email' => 'campus@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->campusAdmin, 'campus_admin');

        $this->registrar = User::create(['institution_id' => $this->inst->id, 'name' => 'Registrar', 'email' => 'registrar@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->registrar, 'registrar');

        $this->instructor = User::create(['institution_id' => $this->inst->id, 'name' => 'Dr. Ada', 'email' => 'ada@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->instructor, 'instructor');
        $employee = Employee::create(['institution_id' => $this->inst->id, 'user_id' => $this->instructor->id, 'employee_number' => 'EMP-001', 'title' => 'Professor', 'status' => 'active']);
        CourseInstructor::create(['course_section_id' => $this->sectionA1->id, 'employee_id' => $employee->id, 'role' => 'primary']);

        $this->studentUser1 = User::create(['institution_id' => $this->inst->id, 'name' => 'Student One', 'email' => 's1@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->studentUser1, 'student');
        $this->student1 = Student::create(['institution_id' => $this->inst->id, 'user_id' => $this->studentUser1->id, 'student_number' => '2026001']);

        $this->studentUser2 = User::create(['institution_id' => $this->inst->id, 'name' => 'Student Two', 'email' => 's2@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->studentUser2, 'student');
        $this->student2 = Student::create(['institution_id' => $this->inst->id, 'user_id' => $this->studentUser2->id, 'student_number' => '2026002']);

        $this->otherInstUser = User::create(['institution_id' => $this->otherInst->id, 'name' => 'Other Student', 'email' => 'other@au.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->otherInstUser, 'student');
        $this->otherInstStudent = Student::create(['institution_id' => $this->otherInst->id, 'user_id' => $this->otherInstUser->id, 'student_number' => 'AU-999']);
    }

    private function authAs(User $user): array
    {
        $token = app(JwtTokenService::class)->issueTokenPair($user, null, '127.0.0.1', 'AuditRemediationTest')['access_token'];

        return ['Authorization' => "Bearer {$token}"];
    }

    public function test_private_community_group_idor_and_self_join_blocked(): void
    {
        $privateGroup = SocialGroup::create([
            'institution_id' => $this->inst->id,
            'name' => 'Secret Honors Group',
            'slug' => 'secret-honors-group',
            'description' => 'Invite only',
            'is_private' => true,
            'created_by' => $this->studentUser1->id,
        ]);
        SocialGroupMember::create([
            'social_group_id' => $privateGroup->id,
            'user_id' => $this->studentUser1->id,
            'role' => 'admin',
            'joined_at' => now(),
        ]);

        $privatePost = SocialPost::create([
            'institution_id' => $this->inst->id,
            'author_id' => $this->studentUser1->id,
            'social_group_id' => $privateGroup->id,
            'body' => 'Confidential discussion',
            'status' => 'published',
        ]);

        $s2Headers = $this->authAs($this->studentUser2);
        $s1Headers = $this->authAs($this->studentUser1);

        // Non-member cannot self-join private group
        $this->withHeaders($s2Headers)
            ->postJson("/api/v1/community/groups/{$privateGroup->public_id}/join")
            ->assertStatus(403)
            ->assertJsonPath('error.code', 'PRIVATE_GROUP');

        // Non-member cannot see private group posts in main feed
        $feed = $this->withHeaders($s2Headers)
            ->getJson('/api/v1/community/posts')
            ->assertStatus(200);
        $this->assertNotContains($privatePost->public_id, collect($feed->json('data'))->pluck('id')->all());

        // Non-member blocked from show, groupPosts, comments, comment creation, like, save, posting
        $this->withHeaders($s2Headers)->getJson("/api/v1/community/posts/{$privatePost->public_id}")->assertStatus(403);
        $this->withHeaders($s2Headers)->getJson("/api/v1/community/groups/{$privateGroup->public_id}/posts")->assertStatus(403);
        $this->withHeaders($s2Headers)->getJson("/api/v1/community/posts/{$privatePost->public_id}/comments")->assertStatus(403);
        $this->withHeaders($s2Headers)->postJson("/api/v1/community/posts/{$privatePost->public_id}/comments", ['body' => 'Spy'])->assertStatus(403);
        $this->withHeaders($s2Headers)->postJson("/api/v1/community/posts/{$privatePost->public_id}/like")->assertStatus(403);
        $this->withHeaders($s2Headers)->postJson("/api/v1/community/posts/{$privatePost->public_id}/save")->assertStatus(403);
        $this->withHeaders($s2Headers)->postJson('/api/v1/community/posts', [
            'content' => 'Sneaking in',
            'group_id' => $privateGroup->public_id,
        ])->assertStatus(403);

        // Member CAN view, like, save, and see is_saved=true
        $this->withHeaders($s1Headers)->getJson("/api/v1/community/posts/{$privatePost->public_id}")->assertStatus(200);
        $this->withHeaders($s1Headers)->postJson("/api/v1/community/posts/{$privatePost->public_id}/save")->assertStatus(200);
        $this->withHeaders($s1Headers)->getJson('/api/v1/community/saved')
            ->assertStatus(200)
            ->assertJsonPath('data.0.id', $privatePost->public_id)
            ->assertJsonPath('data.0.is_saved', true);
    }

    public function test_finance_double_refund_409_approval_gated_refund_and_assessments_summary(): void
    {
        $feeType = FeeType::create(['institution_id' => $this->inst->id, 'name' => 'Tuition', 'code' => 'TUI', 'default_amount' => 1000.00]);
        $assessment = StudentFeeAssessment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student1->id,
            'fee_type_id' => $feeType->id,
            'total_amount' => 1000.00,
            'paid_amount' => 1000.00,
            'currency' => 'EGP',
            'status' => 'paid',
        ]);
        StudentFeeAssessment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student1->id,
            'fee_type_id' => $feeType->id,
            'total_amount' => 500.00,
            'paid_amount' => 200.00,
            'currency' => 'EGP',
            'status' => 'partial',
        ]);

        $intent = PaymentIntent::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->studentUser1->id,
            'assessment_id' => $assessment->id,
            'amount' => 1000.00,
            'currency' => 'EGP',
            'provider' => 'stripe',
            'idempotency_key' => (string) Str::ulid(),
            'status' => 'succeeded',
        ]);
        $tx = PaymentTransaction::create([
            'institution_id' => $this->inst->id,
            'payment_intent_id' => $intent->id,
            'provider_transaction_id' => 'GW-REF-1001',
            'amount' => 1000.00,
            'currency' => 'EGP',
            'type' => 'charge',
            'status' => 'succeeded',
            'created_at' => now(),
        ]);

        $s1Headers = $this->authAs($this->studentUser1);
        $adminHeaders = $this->authAs($this->admin);

        // Assessments summary returns total_outstanding = 300.00
        $this->withHeaders($s1Headers)
            ->getJson('/api/v1/finance/assessments')
            ->assertStatus(200)
            ->assertJsonPath('meta.summary.total_outstanding', 300);

        // Request partial refund of 600 -> created in 'requested' status, paid_amount unchanged until approved
        $r1 = $this->withHeaders($s1Headers)->postJson('/api/v1/finance/refunds', [
            'payment_transaction_id' => $tx->public_id,
            'amount' => 600,
            'reason' => 'Dropped course',
        ])->assertStatus(201)
            ->assertJsonPath('data.status', 'requested');

        $this->assertEquals(1000.00, (float) $assessment->fresh()->paid_amount);

        // Second refund requesting 500 (total 1100 > 1000) must fail with 409
        $this->withHeaders($s1Headers)->postJson('/api/v1/finance/refunds', [
            'payment_transaction_id' => $tx->public_id,
            'amount' => 500,
            'reason' => 'Over-refund attempt',
        ])->assertStatus(409);

        // Admin approves refund -> executes gateway refund & decrements assessment paid_amount to 400 (partial)
        $refundId = $r1->json('data.id');
        $this->withHeaders($adminHeaders)
            ->patchJson("/api/v1/finance/refunds/{$refundId}/status", ['status' => 'approved'])
            ->assertStatus(200)
            ->assertJsonPath('data.status', 'approved');

        $assessment->refresh();
        $this->assertEquals(400.00, (float) $assessment->paid_amount);
        $this->assertSame('partial', $assessment->status);

        // Now total_outstanding = (1000 - 400) + (500 - 200) = 900
        $this->withHeaders($s1Headers)
            ->getJson('/api/v1/finance/assessments')
            ->assertStatus(200)
            ->assertJsonPath('meta.summary.total_outstanding', 900);
    }

    public function test_service_request_media_idor_notes_update_and_locked_status_409(): void
    {
        $catalogue = ServiceCatalogue::create([
            'institution_id' => $this->inst->id,
            'name' => 'Official Transcript',
            'code' => 'TRANSCRIPT',
            'fee_amount' => 50.00,
            'is_active' => true,
        ]);

        $otherUserMedia = MediaFile::create([
            'institution_id' => $this->inst->id,
            'uploaded_by' => $this->studentUser2->id,
            'disk' => 'local',
            'object_key' => 'uploads/other.pdf',
            'original_name' => 'other.pdf',
            'mime_type' => 'application/pdf',
            'size_bytes' => 100,
            'scan_status' => 'clean',
        ]);

        $s1Headers = $this->authAs($this->studentUser1);
        $registrarHeaders = $this->authAs($this->registrar);

        // Submitting with another user's media_id -> 403
        $this->withHeaders($s1Headers)->postJson('/api/v1/service-requests', [
            'service_catalogue_id' => $catalogue->public_id,
            'notes' => 'Trying IDOR',
            'media_ids' => [$otherUserMedia->public_id],
        ])->assertStatus(403);

        // Valid submission
        $created = $this->withHeaders($s1Headers)->postJson('/api/v1/service-requests', [
            'service_catalogue_id' => $catalogue->public_id,
            'notes' => 'Initial note',
        ])->assertStatus(201);
        $reqId = $created->json('data.id');

        // Student can update notes while pending/submitted
        $this->withHeaders($s1Headers)->patchJson("/api/v1/service-requests/{$reqId}", [
            'notes' => 'Updated note text',
        ])->assertStatus(200);
        $this->assertSame('Updated note text', ServiceRequest::where('public_id', $reqId)->value('notes'));

        // Student cannot update status (403); registrar CAN
        $this->withHeaders($s1Headers)->patchJson("/api/v1/service-requests/{$reqId}/status", [
            'status' => 'approved',
        ])->assertStatus(403);

        $this->withHeaders($registrarHeaders)->patchJson("/api/v1/service-requests/{$reqId}/status", [
            'status' => 'approved',
        ])->assertStatus(200);

        // Once approved, student update returns 409 REQUEST_LOCKED
        $this->withHeaders($s1Headers)->patchJson("/api/v1/service-requests/{$reqId}", [
            'notes' => 'Late tamper',
        ])->assertStatus(409)
            ->assertJsonPath('error.code', 'REQUEST_LOCKED');
    }

    public function test_admin_hierarchy_403_and_cross_user_revoke_session_404(): void
    {
        $campusHeaders = $this->authAs($this->campusAdmin);
        $registrarHeaders = $this->authAs($this->registrar);

        // campus_admin cannot update or deactivate university_admin
        $this->withHeaders($campusHeaders)
            ->patchJson("/api/v1/users/{$this->admin->public_id}", ['name' => 'Hacked'])
            ->assertStatus(403);
        $this->withHeaders($campusHeaders)
            ->deleteJson("/api/v1/users/{$this->admin->public_id}")
            ->assertStatus(403);
        $this->withHeaders($registrarHeaders)
            ->patchJson("/api/v1/users/{$this->admin->public_id}", ['name' => 'Hacked'])
            ->assertStatus(403);

        // Cross-user revokeSession returns 404 SESSION_NOT_FOUND
        app(JwtTokenService::class)->issueTokenPair($this->studentUser2, null, '127.0.0.1', 'OtherDevice');
        $otherSession = RefreshToken::query()->where('user_id', $this->studentUser2->id)->latest('id')->firstOrFail();

        $this->withHeaders($this->authAs($this->studentUser1))
            ->deleteJson("/api/v1/auth/sessions/{$otherSession->family_id}")
            ->assertStatus(404)
            ->assertJsonPath('error.code', 'SESSION_NOT_FOUND');

        $this->assertNull($otherSession->fresh()->revoked_at);
    }

    public function test_cross_tenant_fk_rejected_with_422(): void
    {
        $otherFaculty = Faculty::create(['institution_id' => $this->otherInst->id, 'name' => 'Other Fac', 'code' => 'OFAC']);
        $otherDept = Department::create(['institution_id' => $this->otherInst->id, 'faculty_id' => $otherFaculty->id, 'name' => 'Other Dept', 'code' => 'ODEPT']);
        $otherCourse = Course::create(['institution_id' => $this->otherInst->id, 'department_id' => $otherDept->id, 'code' => 'OTH101', 'title' => 'Other Course', 'credits' => '3.00']);

        $adminHeaders = $this->authAs($this->admin);

        // Department referencing other institution's faculty -> 422
        $this->withHeaders($adminHeaders)->postJson('/api/v1/departments', [
            'faculty_id' => $otherFaculty->public_id,
            'name' => 'Injected Dept',
            'code' => 'INJ',
        ])->assertStatus(422);

        // Course referencing other institution's department -> 422
        $this->withHeaders($adminHeaders)->postJson('/api/v1/courses', [
            'department_id' => $otherDept->public_id,
            'code' => 'INJ101',
            'title' => 'Injected Course',
            'credits' => 3,
        ])->assertStatus(422);

        // Offering referencing other institution's course -> 422
        $this->withHeaders($adminHeaders)->postJson('/api/v1/offerings', [
            'course_id' => $otherCourse->public_id,
            'term_id' => $this->term->public_id,
            'capacity' => 30,
        ])->assertStatus(422);
    }

    public function test_instructor_scoping_on_materials_timetable_exams_enrollments_and_amendments(): void
    {
        $instHeaders = $this->authAs($this->instructor);

        $media = MediaFile::create([
            'institution_id' => $this->inst->id,
            'uploaded_by' => $this->instructor->id,
            'disk' => 'local',
            'object_key' => 'materials/slides.pdf',
            'original_name' => 'slides.pdf',
            'mime_type' => 'application/pdf',
            'size_bytes' => 500,
            'scan_status' => 'clean',
        ]);

        // Unassigned courseB -> 403; assigned courseA -> 201
        $this->withHeaders($instHeaders)->postJson("/api/v1/courses/{$this->courseB->public_id}/materials", [
            'title' => 'Unauthorized Slides',
            'media_file_id' => $media->public_id,
        ])->assertStatus(403);

        $this->withHeaders($instHeaders)->postJson("/api/v1/courses/{$this->courseA->public_id}/materials", [
            'title' => 'Authorized Slides',
            'media_file_id' => $media->public_id,
        ])->assertStatus(201);

        // Class session: unassigned sectionB1 -> 403; assigned sectionA1 -> 201
        $this->withHeaders($instHeaders)->postJson('/api/v1/class-sessions', [
            'course_section_id' => $this->sectionB1->public_id,
            'room_id' => $this->room->public_id,
            'day_of_week' => 1,
            'starts_at' => '09:00',
            'ends_at' => '10:30',
        ])->assertStatus(403);

        $this->withHeaders($instHeaders)->postJson('/api/v1/class-sessions', [
            'course_section_id' => $this->sectionA1->public_id,
            'room_id' => $this->room->public_id,
            'day_of_week' => 1,
            'starts_at' => '09:00',
            'ends_at' => '10:30',
        ])->assertStatus(201);

        // Exam session: unassigned offeringB -> 403; assigned offeringA -> 201
        $this->withHeaders($instHeaders)->postJson('/api/v1/exam-sessions', [
            'course_offering_id' => $this->offeringB->public_id,
            'room_id' => $this->room->public_id,
            'exam_type' => 'midterm',
            'starts_at' => '2026-11-10 10:00:00',
            'ends_at' => '2026-11-10 12:00:00',
        ])->assertStatus(403);

        $this->withHeaders($instHeaders)->postJson('/api/v1/exam-sessions', [
            'course_offering_id' => $this->offeringA->public_id,
            'room_id' => $this->room->public_id,
            'exam_type' => 'midterm',
            'starts_at' => '2026-11-11 10:00:00',
            'ends_at' => '2026-11-11 12:00:00',
        ])->assertStatus(201);

        // Enrollments & Grade Amendments scoped to assigned offeringA
        $enrA = Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student1->id,
            'course_offering_id' => $this->offeringA->id,
            'course_section_id' => $this->sectionA1->id,
            'status' => 'enrolled',
            'enrolled_at' => now(),
        ]);
        $enrB = Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student2->id,
            'course_offering_id' => $this->offeringB->id,
            'course_section_id' => $this->sectionB1->id,
            'status' => 'enrolled',
            'enrolled_at' => now(),
        ]);

        $enrResp = $this->withHeaders($instHeaders)->getJson('/api/v1/enrollments')->assertStatus(200);
        $this->assertSame([$enrA->public_id], collect($enrResp->json('data'))->pluck('id')->all());

        $scheme = GradingScheme::create(['institution_id' => $this->inst->id, 'name' => 'Standard', 'scale_json' => ['A' => 90]]);
        $gradeA = StudentCourseGrade::create(['institution_id' => $this->inst->id, 'enrollment_id' => $enrA->id, 'grading_scheme_id' => $scheme->id, 'numeric_score' => 85, 'letter_grade' => 'B+']);
        $gradeB = StudentCourseGrade::create(['institution_id' => $this->inst->id, 'enrollment_id' => $enrB->id, 'grading_scheme_id' => $scheme->id, 'numeric_score' => 70, 'letter_grade' => 'C']);

        $amendA = GradeAmendment::create(['institution_id' => $this->inst->id, 'student_course_grade_id' => $gradeA->id, 'previous_score' => 85, 'new_score' => 90, 'reason' => 'Regrade', 'status' => 'pending', 'requested_by' => $this->instructor->id]);
        GradeAmendment::create(['institution_id' => $this->inst->id, 'student_course_grade_id' => $gradeB->id, 'previous_score' => 70, 'new_score' => 75, 'reason' => 'Other course', 'status' => 'pending', 'requested_by' => $this->admin->id]);

        $amendResp = $this->withHeaders($instHeaders)->getJson('/api/v1/grades/amendments')->assertStatus(200);
        $this->assertSame([$amendA->public_id], collect($amendResp->json('data'))->pluck('id')->all());
        $amendResp
            ->assertJsonPath('data.0.student_name', 'Student One')
            ->assertJsonPath('data.0.student_number', '2026001')
            ->assertJsonPath('data.0.course_code', 'CS101')
            ->assertJsonPath('data.0.course_name', 'Algorithms');
    }

    public function test_draft_announcement_hiding_event_checkin_cross_tenant_404_and_avatar_ulid_read(): void
    {
        $draft = Announcement::create([
            'institution_id' => $this->inst->id,
            'author_id' => $this->admin->id,
            'title' => 'Draft Notice',
            'body' => 'Not ready',
            'status' => 'draft',
        ]);
        $published = Announcement::create([
            'institution_id' => $this->inst->id,
            'author_id' => $this->admin->id,
            'title' => 'Public Notice',
            'body' => 'Ready',
            'status' => 'published',
            'published_at' => now(),
        ]);

        $s1Headers = $this->authAs($this->studentUser1);
        $instHeaders = $this->authAs($this->instructor);

        // Student sees only published announcement, cannot view draft
        $list = $this->withHeaders($s1Headers)->getJson('/api/v1/announcements')->assertStatus(200);
        $this->assertSame([$published->public_id], collect($list->json('data'))->pluck('id')->all());
        $this->withHeaders($s1Headers)->getJson("/api/v1/announcements/{$draft->public_id}")->assertStatus(404);

        // Instructor cannot pin announcements or edit admin's announcement
        $this->withHeaders($instHeaders)->postJson("/api/v1/announcements/{$published->public_id}/pin")->assertStatus(403);
        $this->withHeaders($instHeaders)->putJson("/api/v1/announcements/{$published->public_id}", ['title' => 'Hijack'])->assertStatus(403);

        // Event check-in with cross-tenant user/student returns 404
        $event = Event::create([
            'institution_id' => $this->inst->id,
            'title' => 'Orientation',
            'starts_at' => now()->addDay(),
            'ends_at' => now()->addDay()->addHours(2),
            'capacity' => 50,
            'created_by' => $this->admin->id,
        ]);
        $this->withHeaders($this->authAs($this->admin))
            ->postJson("/api/v1/events/{$event->public_id}/check-in", [
                'student_id' => $this->otherInstStudent->public_id,
            ])->assertStatus(404);

        // Avatar ULID read check: student2 can read student1's avatar media via ULID match
        $avatar = MediaFile::create([
            'institution_id' => $this->inst->id,
            'uploaded_by' => $this->studentUser1->id,
            'disk' => 'local',
            'object_key' => 'avatars/s1.png',
            'original_name' => 's1.png',
            'mime_type' => 'image/png',
            'size_bytes' => 256,
            'scan_status' => 'clean',
        ]);
        $this->studentUser1->forceFill(['avatar_media_id' => $avatar->public_id])->save();

        $this->withHeaders($this->authAs($this->studentUser2))
            ->getJson("/api/v1/media/{$avatar->public_id}")
            ->assertStatus(200)
            ->assertJsonPath('data.id', $avatar->public_id);
    }

    public function test_web_team_resources_rosters_attendance_summary_search_analytics_and_incidents(): void
    {
        // Section roster & offering roster filtered by course_section_id
        Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student1->id,
            'course_offering_id' => $this->offeringA->id,
            'course_section_id' => $this->sectionA1->id,
            'status' => 'enrolled',
            'enrolled_at' => now(),
        ]);
        Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student2->id,
            'course_offering_id' => $this->offeringA->id,
            'course_section_id' => $this->sectionA2->id,
            'status' => 'enrolled',
            'enrolled_at' => now(),
        ]);

        $adminHeaders = $this->authAs($this->admin);
        $this->withHeaders($adminHeaders)
            ->getJson("/api/v1/course-sections/{$this->sectionA1->public_id}/roster")
            ->assertStatus(200)
            ->assertJsonCount(1, 'data');

        $this->withHeaders($adminHeaders)
            ->getJson("/api/v1/offerings/{$this->offeringA->public_id}/roster?course_section_id={$this->sectionA2->public_id}")
            ->assertStatus(200)
            ->assertJsonCount(1, 'data');

        // SubmissionResource exposes attachment_media_id and attachments array
        $assignment = Assignment::create([
            'institution_id' => $this->inst->id,
            'course_offering_id' => $this->offeringA->id,
            'title' => 'HW1',
            'max_score' => 100,
            'is_published' => true,
            'due_at' => now()->addDays(5),
        ]);
        $subMedia = MediaFile::create([
            'institution_id' => $this->inst->id,
            'uploaded_by' => $this->studentUser1->id,
            'disk' => 'local',
            'object_key' => 'subs/hw1.pdf',
            'original_name' => 'hw1.pdf',
            'mime_type' => 'application/pdf',
            'size_bytes' => 128,
            'scan_status' => 'clean',
        ]);
        $submission = Submission::create([
            'institution_id' => $this->inst->id,
            'assignment_id' => $assignment->id,
            'student_id' => $this->student1->id,
            'content' => 'My solution',
            'submitted_at' => now(),
        ]);
        SubmissionAttachment::create([
            'submission_id' => $submission->id,
            'media_file_id' => $subMedia->id,
        ]);

        $this->withHeaders($adminHeaders)
            ->getJson("/api/v1/assignments/{$assignment->public_id}/submissions")
            ->assertStatus(200)
            ->assertJsonPath('data.0.attachment_media_id', $subMedia->public_id)
            ->assertJsonPath('data.0.attachments.0.media_id', $subMedia->public_id)
            ->assertJsonPath('data.0.attachments.0.original_name', 'hw1.pdf');

        // Attendance meta.summary & AttendanceExcuseResource course_code / recorded_at + double-review 409
        $session = ClassSession::create([
            'institution_id' => $this->inst->id,
            'course_section_id' => $this->sectionA1->id,
            'room_id' => $this->room->id,
            'day_of_week' => 2,
            'starts_at' => '11:00',
            'ends_at' => '12:30',
        ]);
        $session2 = ClassSession::create([
            'institution_id' => $this->inst->id,
            'course_section_id' => $this->sectionA1->id,
            'room_id' => $this->room->id,
            'day_of_week' => 4,
            'starts_at' => '11:00',
            'ends_at' => '12:30',
        ]);
        $attPresent = AttendanceRecord::create([
            'institution_id' => $this->inst->id,
            'class_session_id' => $session->id,
            'student_id' => $this->student1->id,
            'status' => 'present',
            'recorded_by' => $this->instructor->id,
            'recorded_at' => now()->subDay(),
        ]);
        $attAbsent = AttendanceRecord::create([
            'institution_id' => $this->inst->id,
            'class_session_id' => $session2->id,
            'student_id' => $this->student1->id,
            'status' => 'absent',
            'recorded_by' => $this->instructor->id,
            'recorded_at' => now(),
        ]);
        $excuse = AttendanceExcuseRequest::create([
            'institution_id' => $this->inst->id,
            'attendance_record_id' => $attAbsent->id,
            'student_id' => $this->student1->id,
            'reason' => 'Medical appointment',
            'status' => 'pending',
        ]);

        $this->withHeaders($this->authAs($this->studentUser1))
            ->getJson('/api/v1/attendance')
            ->assertStatus(200)
            ->assertJsonPath('meta.summary.total', 2)
            ->assertJsonPath('meta.summary.present', 1)
            ->assertJsonPath('meta.summary.absent', 1);

        $this->withHeaders($adminHeaders)
            ->getJson('/api/v1/attendance/excuses')
            ->assertStatus(200)
            ->assertJsonPath('data.0.course_code', 'CS101')
            ->assertJsonStructure(['data' => [['recorded_at']]]);

        $this->withHeaders($adminHeaders)
            ->postJson("/api/v1/attendance/excuses/{$excuse->public_id}/approve")
            ->assertStatus(200);
        $this->withHeaders($adminHeaders)
            ->postJson("/api/v1/attendance/excuses/{$excuse->public_id}/reject")
            ->assertStatus(409);

        // Search filters on courses & course-sections + department_name & faculty_name
        $this->withHeaders($adminHeaders)
            ->getJson('/api/v1/courses?q=Algo')
            ->assertStatus(200)
            ->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.code', 'CS101')
            ->assertJsonPath('data.0.department_name', 'Computer Science');

        $this->withHeaders($adminHeaders)
            ->getJson('/api/v1/course-sections?q=SEC-B1')
            ->assertStatus(200)
            ->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.section_code', 'SEC-B1');

        $this->withHeaders($adminHeaders)
            ->getJson('/api/v1/departments')
            ->assertStatus(200)
            ->assertJsonPath('data.0.faculty_name', 'Engineering');

        // /roles admin-only & /sync/delta invalid since -> 422
        $this->withHeaders($this->authAs($this->studentUser1))
            ->getJson('/api/v1/roles')
            ->assertStatus(403);

        $this->withHeaders($this->authAs($this->studentUser1))
            ->getJson('/api/v1/sync/delta?since=not-a-valid-date')
            ->assertStatus(422)
            ->assertJsonPath('error.code', 'INVALID_SINCE_PARAMETER');

        // super_admin with null institution_id on /analytics & SecurityIncidentResource on /security/incidents
        $incident = SecurityIncident::create([
            'institution_id' => $this->inst->id,
            'incident_type' => 'brute_force',
            'severity' => 'high',
            'ip_address' => '10.0.0.5',
            'metadata_json' => ['description' => 'Too many failed logins', 'status' => 'open'],
        ]);

        $superHeaders = $this->authAs($this->superAdmin);
        $this->withHeaders($superHeaders)
            ->getJson('/api/v1/analytics')
            ->assertStatus(200);

        $this->withHeaders($superHeaders)
            ->getJson('/api/v1/security/incidents')
            ->assertStatus(200)
            ->assertJsonPath('data.0.id', $incident->public_id)
            ->assertJsonPath('data.0.incident_type', 'brute_force')
            ->assertJsonPath('data.0.description', 'Too many failed logins')
            ->assertJsonPath('data.0.status', 'open');
    }
}
