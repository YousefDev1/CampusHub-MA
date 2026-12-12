<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Domain\Models\ExamSession;
use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Domain\Models\GradeAmendment;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use App\Modules\Finance\Domain\Models\Refund;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Program;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use App\Modules\ServicesSupport\Domain\Models\ContentReport;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Shared\Http\Middleware\JwtAuthenticate;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Str;
use Tests\TestCase;

final class WebManagementEndpointsTest extends TestCase
{
    use RefreshDatabase;

    private Institution $institution;

    private User $admin;

    private User $studentUser;

    private Student $student;

    protected function setUp(): void
    {
        parent::setUp();

        $this->institution = Institution::query()->create([
            'name' => 'SGU Test',
            'code' => 'SGU-'.Str::random(4),
            'domain' => 'sgu.edu.eg',
            'status' => 'active',
        ]);

        $adminRole = Role::query()->firstOrCreate(['slug' => 'university_admin'], ['name' => 'University Admin', 'scope_level' => 'institution']);
        $studentRole = Role::query()->firstOrCreate(['slug' => 'student'], ['name' => 'Student', 'scope_level' => 'institution']);

        $this->admin = User::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Admin User',
            'email' => 'admin.'.Str::random(5).'@sgu.edu.eg',
            'password' => bcrypt('Secret123!'),
            'status' => 'active',
        ]);
        UserRoleAssignment::query()->create([
            'user_id' => $this->admin->id,
            'role_id' => $adminRole->id,
            'institution_id' => $this->institution->id,
            'scope_type' => 'institution',
            'scope_id' => $this->institution->id,
        ]);

        $this->studentUser = User::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Student User',
            'email' => 'student.'.Str::random(5).'@sgu.edu.eg',
            'password' => bcrypt('Secret123!'),
            'status' => 'active',
        ]);
        UserRoleAssignment::query()->create([
            'user_id' => $this->studentUser->id,
            'role_id' => $studentRole->id,
            'institution_id' => $this->institution->id,
            'scope_type' => 'institution',
            'scope_id' => $this->institution->id,
        ]);

        $this->student = Student::query()->create([
            'institution_id' => $this->institution->id,
            'user_id' => $this->studentUser->id,
            'student_number' => '26'.random_int(1000, 9999),
            'status' => 'active',
        ]);
    }

    public function test_organization_update_and_delete_endpoints(): void
    {
        $faculty = Faculty::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Engineering',
            'code' => 'ENG',
        ]);
        $department = Department::query()->create([
            'institution_id' => $this->institution->id,
            'faculty_id' => $faculty->id,
            'name' => 'CS',
            'code' => 'CS',
        ]);
        $program = Program::query()->create([
            'institution_id' => $this->institution->id,
            'department_id' => $department->id,
            'name' => 'BSc CS',
            'code' => 'BSCCS',
            'degree_type' => 'bachelor',
            'total_credits' => 132,
        ]);
        $year = AcademicYear::query()->create([
            'institution_id' => $this->institution->id,
            'name' => '2026-2027',
            'starts_on' => '2026-09-01',
            'ends_on' => '2027-06-30',
        ]);
        $term = Term::query()->create([
            'institution_id' => $this->institution->id,
            'academic_year_id' => $year->id,
            'name' => 'Fall 2026',
            'code' => 'F26',
            'starts_on' => '2026-09-15',
            'ends_on' => '2027-01-15',
        ]);
        $room = Room::query()->create([
            'institution_id' => $this->institution->id,
            'building' => 'A',
            'code' => 'A-101',
            'capacity' => 50,
            'room_type' => 'lecture',
        ]);

        // Student is forbidden
        $this->withoutMiddleware(JwtAuthenticate::class)
            ->actingAs($this->studentUser)
            ->patchJson("/api/v1/faculties/{$faculty->public_id}", ['name' => 'Hacked'])
            ->assertForbidden();

        // Admin can update all Organization resources
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/faculties/{$faculty->public_id}", ['name' => 'Faculty of Engineering'])
            ->assertOk()
            ->assertJsonPath('data.name', 'Faculty of Engineering');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->putJson("/api/v1/departments/{$department->public_id}", ['name' => 'Computer Science', 'email' => 'cs@sgu.edu.eg'])
            ->assertOk()
            ->assertJsonPath('data.name', 'Computer Science');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/programs/{$program->public_id}", ['total_credits' => 140])
            ->assertOk();

        // Invalid partial date update must fail validation
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/academic-years/{$year->public_id}", ['ends_on' => '2026-08-01'])
            ->assertUnprocessable();

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/academic-years/{$year->public_id}", ['name' => '2026/2027'])
            ->assertOk();

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/terms/{$term->public_id}", ['name' => 'Fall 2026 Updated'])
            ->assertOk();

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/rooms/{$room->public_id}", ['capacity' => 80])
            ->assertOk();

        // Delete leaf resources
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/rooms/{$room->public_id}")->assertOk();
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/terms/{$term->public_id}")->assertOk();
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/academic-years/{$year->public_id}")->assertOk();
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/programs/{$program->public_id}")->assertOk();
    }

    public function test_academic_core_update_delete_and_sections_crud(): void
    {
        $faculty = Faculty::query()->create(['institution_id' => $this->institution->id, 'name' => 'FCI', 'code' => 'FCI']);
        $department = Department::query()->create(['institution_id' => $this->institution->id, 'faculty_id' => $faculty->id, 'name' => 'CS', 'code' => 'CS2']);
        $year = AcademicYear::query()->create(['institution_id' => $this->institution->id, 'name' => '2026-27', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $term = Term::query()->create(['institution_id' => $this->institution->id, 'academic_year_id' => $year->id, 'name' => 'Spring', 'code' => 'S27', 'starts_on' => '2027-02-01', 'ends_on' => '2027-06-01']);

        $course = Course::query()->create([
            'institution_id' => $this->institution->id,
            'department_id' => $department->id,
            'code' => 'CS101',
            'title' => 'Intro to CS',
            'credits' => 3,
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/courses/{$course->public_id}", ['title' => 'Introduction to CS'])
            ->assertOk()
            ->assertJsonPath('data.title', 'Introduction to CS');

        $offering = CourseOffering::query()->create([
            'institution_id' => $this->institution->id,
            'course_id' => $course->id,
            'term_id' => $term->id,
            'capacity' => 60,
            'status' => 'open',
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/offerings/{$offering->public_id}", ['capacity' => 90])
            ->assertOk();

        // Course sections POST / PUT / DELETE
        $sectionRes = $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->postJson('/api/v1/course-sections', [
                'course_offering_id' => $offering->public_id,
                'section_code' => 'SEC-A',
                'capacity' => 30,
            ])
            ->assertCreated();
        $sectionId = $sectionRes->json('data.id');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/course-sections/{$sectionId}", ['capacity' => 45])
            ->assertOk()
            ->assertJsonPath('data.capacity', 45);

        $section = CourseSection::query()->where('public_id', $sectionId)->firstOrFail();

        // Class session PUT / DELETE
        $classSession = ClassSession::query()->create([
            'institution_id' => $this->institution->id,
            'course_section_id' => $section->id,
            'day_of_week' => 1,
            'starts_at' => '09:00',
            'ends_at' => '11:00',
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/class-sessions/{$classSession->public_id}", ['ends_at' => '12:00'])
            ->assertOk();
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/class-sessions/{$classSession->public_id}")
            ->assertOk();

        // Exam session PUT / DELETE
        $examSession = ExamSession::query()->create([
            'institution_id' => $this->institution->id,
            'course_offering_id' => $offering->id,
            'exam_type' => 'midterm',
            'starts_at' => '2027-03-15 10:00:00',
            'ends_at' => '2027-03-15 12:00:00',
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/exam-sessions/{$examSession->public_id}", ['exam_type' => 'final'])
            ->assertOk();
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/exam-sessions/{$examSession->public_id}")
            ->assertOk();

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/course-sections/{$sectionId}")
            ->assertOk();
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/offerings/{$offering->public_id}")
            ->assertOk();
    }

    public function test_assignments_grade_amendments_and_events_endpoints(): void
    {
        $faculty = Faculty::query()->create(['institution_id' => $this->institution->id, 'name' => 'FCI', 'code' => 'FCI3']);
        $department = Department::query()->create(['institution_id' => $this->institution->id, 'faculty_id' => $faculty->id, 'name' => 'CS', 'code' => 'CS3']);
        $year = AcademicYear::query()->create(['institution_id' => $this->institution->id, 'name' => '2026-27b', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $term = Term::query()->create(['institution_id' => $this->institution->id, 'academic_year_id' => $year->id, 'name' => 'Fall 3', 'code' => 'F263', 'starts_on' => '2026-09-15', 'ends_on' => '2027-01-15']);
        $course = Course::query()->create(['institution_id' => $this->institution->id, 'department_id' => $department->id, 'code' => 'CS201', 'title' => 'Algorithms', 'credits' => 3]);
        $offering = CourseOffering::query()->create(['institution_id' => $this->institution->id, 'course_id' => $course->id, 'term_id' => $term->id, 'capacity' => 50, 'status' => 'open']);
        $enrollment = Enrollment::query()->create([
            'institution_id' => $this->institution->id,
            'student_id' => $this->student->id,
            'course_offering_id' => $offering->id,
            'status' => 'enrolled',
        ]);

        // Assignment update & delete
        $assignment = Assignment::query()->create([
            'institution_id' => $this->institution->id,
            'course_offering_id' => $offering->id,
            'title' => 'HW 1',
            'max_score' => 20,
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/assignments/{$assignment->public_id}", ['title' => 'HW 1 Revised', 'max_score' => 25])
            ->assertOk()
            ->assertJsonPath('data.title', 'HW 1 Revised');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/assignments/{$assignment->public_id}")
            ->assertOk();

        // Grade amendments list, approve, reject, and double-review conflict
        $scheme = GradingScheme::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Default Scheme',
            'scale_json' => [],
            'is_default' => true,
        ]);
        $grade = StudentCourseGrade::query()->create([
            'institution_id' => $this->institution->id,
            'enrollment_id' => $enrollment->id,
            'grading_scheme_id' => $scheme->id,
            'total_score' => 75.00,
            'status' => 'draft',
        ]);
        $amendment1 = GradeAmendment::query()->create([
            'institution_id' => $this->institution->id,
            'student_course_grade_id' => $grade->id,
            'previous_score' => 75.00,
            'new_score' => 88.00,
            'reason' => 'Regrade',
            'status' => 'pending',
            'requested_by' => $this->admin->id,
        ]);
        $amendment2 = GradeAmendment::query()->create([
            'institution_id' => $this->institution->id,
            'student_course_grade_id' => $grade->id,
            'previous_score' => 88.00,
            'new_score' => 95.00,
            'reason' => 'Invalid request',
            'status' => 'pending',
            'requested_by' => $this->admin->id,
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->getJson('/api/v1/grades/amendments')
            ->assertOk()
            ->assertJsonCount(2, 'data');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->postJson("/api/v1/grades/amendments/{$amendment1->public_id}/approve", ['note' => 'Verified'])
            ->assertOk()
            ->assertJsonPath('data.status', 'approved');

        $this->assertEquals(88.00, (float) $grade->fresh()->total_score);

        // Re-approving must return 409
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->postJson("/api/v1/grades/amendments/{$amendment1->public_id}/approve")
            ->assertStatus(409);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->postJson("/api/v1/grades/amendments/{$amendment2->public_id}/reject")
            ->assertOk()
            ->assertJsonPath('data.status', 'rejected');

        // Event update & delete
        $event = Event::query()->create([
            'institution_id' => $this->institution->id,
            'title' => 'Tech Talk',
            'starts_at' => '2027-04-01 10:00:00',
            'ends_at' => '2027-04-01 12:00:00',
            'capacity' => 100,
            'registered_count' => 0,
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/events/{$event->public_id}", ['title' => 'AI Tech Talk'])
            ->assertOk()
            ->assertJsonPath('data.title', 'AI Tech Talk');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/events/{$event->public_id}")
            ->assertOk();
    }

    public function test_library_finance_moderation_community_and_services_endpoints(): void
    {
        // Library books CRUD
        $bookRes = $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->postJson('/api/v1/library/books', [
                'title' => 'Clean Architecture',
                'isbn' => '978-0134494166',
                'total_copies' => 3,
            ])
            ->assertCreated();
        $bookId = $bookRes->json('data.id');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/library/books/{$bookId}", ['title' => 'Clean Architecture 2nd Ed'])
            ->assertOk()
            ->assertJsonPath('data.title', 'Clean Architecture 2nd Ed');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/library/books/{$bookId}")
            ->assertOk();

        // Finance: store assessment & update refund status
        $feeType = FeeType::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Tuition',
            'code' => 'TUIT',
            'default_amount' => 12500.00,
        ]);

        $assessRes = $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->postJson('/api/v1/finance/assessments', [
                'student_id' => $this->student->public_id,
                'fee_type_id' => $feeType->public_id,
                'total_amount' => 12500.00,
                'currency' => 'EGP',
            ])
            ->assertCreated();
        $assessment = StudentFeeAssessment::query()->where('public_id', $assessRes->json('data.id'))->firstOrFail();

        $intent = PaymentIntent::query()->create([
            'institution_id' => $this->institution->id,
            'assessment_id' => $assessment->id,
            'user_id' => $this->studentUser->id,
            'provider' => 'stripe',
            'idempotency_key' => 'test_pi_'.Str::random(12),
            'amount' => 12500.00,
            'currency' => 'EGP',
            'status' => 'succeeded',
        ]);
        $tx = PaymentTransaction::query()->create([
            'institution_id' => $this->institution->id,
            'payment_intent_id' => $intent->id,
            'provider_transaction_id' => 'tx_'.Str::random(12),
            'amount' => 12500.00,
            'currency' => 'EGP',
            'type' => 'charge',
            'status' => 'succeeded',
        ]);
        $refund = Refund::query()->create([
            'institution_id' => $this->institution->id,
            'payment_transaction_id' => $tx->id,
            'amount' => 500.00,
            'reason' => 'Overpayment',
            'status' => 'requested',
            'requested_by' => $this->studentUser->id,
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/finance/refunds/{$refund->public_id}/status", ['status' => 'approved'])
            ->assertOk()
            ->assertJsonPath('data.status', 'approved');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/finance/refunds/{$refund->public_id}/status", ['status' => 'completed'])
            ->assertOk()
            ->assertJsonPath('data.status', 'completed');

        // Transitioning from terminal status returns 409
        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/finance/refunds/{$refund->public_id}/status", ['status' => 'rejected'])
            ->assertStatus(409);

        // Content reports moderation
        $report = ContentReport::query()->create([
            'institution_id' => $this->institution->id,
            'reporter_user_id' => $this->studentUser->id,
            'target_type' => 'social_post',
            'target_id' => 1,
            'reason' => 'spam',
            'status' => 'open',
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->studentUser)
            ->getJson('/api/v1/content-reports')
            ->assertForbidden();

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->getJson('/api/v1/content-reports')
            ->assertOk()
            ->assertJsonCount(1, 'data');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/content-reports/{$report->public_id}", [
                'status' => 'resolved',
                'moderation_action' => 'content_removed',
                'review_note' => 'Removed spam content.',
            ])
            ->assertOk()
            ->assertJsonPath('data.status', 'resolved');

        // Community: post update, group update/delete, club update/join/leave/delete
        $post = SocialPost::query()->create([
            'institution_id' => $this->institution->id,
            'author_id' => $this->studentUser->id,
            'body' => 'Original post',
            'status' => 'published',
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->studentUser)
            ->patchJson("/api/v1/community/posts/{$post->public_id}", ['content' => 'Edited post'])
            ->assertOk()
            ->assertJsonPath('data.content', 'Edited post');

        $group = SocialGroup::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Study Group',
            'slug' => 'study-group-'.Str::random(5),
            'type' => 'group',
            'is_private' => false,
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->studentUser)
            ->patchJson("/api/v1/community/groups/{$group->public_id}", ['name' => 'Unauthorized Edit'])
            ->assertForbidden();

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/community/groups/{$group->public_id}", ['name' => 'Study Group Updated'])
            ->assertOk()
            ->assertJsonPath('data.name', 'Study Group Updated');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/community/groups/{$group->public_id}")
            ->assertOk();

        $club = SocialGroup::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Robotics Club',
            'slug' => 'robotics-club-'.Str::random(5),
            'type' => 'club',
            'is_private' => false,
        ]);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->studentUser)
            ->postJson("/api/v1/community/clubs/{$club->public_id}/join")
            ->assertOk()
            ->assertJsonPath('data.joined', true);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->studentUser)
            ->postJson("/api/v1/community/clubs/{$club->public_id}/leave")
            ->assertOk()
            ->assertJsonPath('data.joined', false);

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/community/clubs/{$club->public_id}", ['name' => 'AI & Robotics Club'])
            ->assertOk()
            ->assertJsonPath('data.name', 'AI & Robotics Club');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/community/clubs/{$club->public_id}")
            ->assertOk();

        // Services: service-catalogue POST / PUT / DELETE
        $catRes = $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->postJson('/api/v1/service-catalogue', [
                'name' => 'Official Transcript',
                'code' => 'TRANSCRIPT',
                'fee_amount' => 150.00,
            ])
            ->assertCreated();
        $catId = $catRes->json('data.id');

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->patchJson("/api/v1/service-catalogue/{$catId}", ['fee_amount' => 200.00])
            ->assertOk();

        $this->withoutMiddleware(JwtAuthenticate::class)->actingAs($this->admin)
            ->deleteJson("/api/v1/service-catalogue/{$catId}")
            ->assertOk();
    }
}
