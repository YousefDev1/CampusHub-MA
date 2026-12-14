<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Academic\Application\Services\EnrollmentService;
use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Domain\Models\AttendanceExcuseRequest;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\AcademicOperations\Domain\Models\Submission;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use App\Modules\ServicesSupport\Domain\Models\Complaint;
use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use Database\Seeders\RolesAndPermissionsSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use phpseclib4\Crypt\RSA;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

final class AuditFixesVerificationTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private Institution $inst;
    private Institution $otherInst;
    private User $studentUser;
    private User $otherStudentUser;
    private User $instructorUser;
    private User $adminUser;
    private User $staffUser;
    private User $supportUser;
    private Student $student;
    private Student $otherStudent;
    private Course $course;
    private CourseOffering $offering;
    private CourseSection $section;
    private Term $term;
    private Room $room;

    private string $studentToken;
    private string $otherStudentToken;
    private string $instructorToken;
    private string $adminToken;
    private string $staffToken;
    private string $supportToken;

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
        $this->otherInst = Institution::create(['name' => 'Other Uni', 'code' => 'OU', 'status' => 'active']);

        $faculty = Faculty::create(['institution_id' => $this->inst->id, 'name' => 'FCAI', 'code' => 'FCAI']);
        $dept = Department::create(['institution_id' => $this->inst->id, 'faculty_id' => $faculty->id, 'name' => 'CS', 'code' => 'CS']);
        $year = AcademicYear::create(['institution_id' => $this->inst->id, 'name' => '2026-2027', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $this->term = Term::create(['institution_id' => $this->inst->id, 'academic_year_id' => $year->id, 'name' => 'Fall', 'code' => 'F26', 'starts_on' => '2026-09-01', 'ends_on' => '2027-01-15']);
        $this->room = Room::create(['institution_id' => $this->inst->id, 'building' => 'B1', 'code' => 'R101', 'capacity' => 50]);
        $this->course = Course::create(['institution_id' => $this->inst->id, 'department_id' => $dept->id, 'code' => 'CS101', 'title' => 'Algorithms', 'credits' => '3.00']);
        $this->offering = CourseOffering::create(['institution_id' => $this->inst->id, 'course_id' => $this->course->id, 'term_id' => $this->term->id, 'capacity' => 1]);
        $this->section = CourseSection::create(['institution_id' => $this->inst->id, 'course_offering_id' => $this->offering->id, 'section_code' => 'S1', 'capacity' => 1]);

        $this->studentUser = User::create(['institution_id' => $this->inst->id, 'name' => 'Student 1', 'email' => 's1@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->studentUser, 'student');
        $this->student = Student::create(['institution_id' => $this->inst->id, 'user_id' => $this->studentUser->id, 'student_number' => '20260001']);

        $this->otherStudentUser = User::create(['institution_id' => $this->inst->id, 'name' => 'Student 2', 'email' => 's2@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->otherStudentUser, 'student');
        $this->otherStudent = Student::create(['institution_id' => $this->inst->id, 'user_id' => $this->otherStudentUser->id, 'student_number' => '20260002']);

        $this->instructorUser = User::create(['institution_id' => $this->inst->id, 'name' => 'Instructor', 'email' => 'inst@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->instructorUser, 'instructor');

        $this->adminUser = User::create(['institution_id' => $this->inst->id, 'name' => 'Admin', 'email' => 'admin@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->adminUser, 'university_admin');

        $this->staffUser = User::create(['institution_id' => $this->inst->id, 'name' => 'Affairs', 'email' => 'affairs@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->staffUser, 'student_affairs_staff');

        $this->supportUser = User::create(['institution_id' => $this->inst->id, 'name' => 'Support', 'email' => 'support@cu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->supportUser, 'support_agent');

        $jwt = app(JwtTokenService::class);
        $this->studentToken = $jwt->issueTokenPair($this->studentUser, null, '127.0.0.1', 'Test')['access_token'];
        $this->otherStudentToken = $jwt->issueTokenPair($this->otherStudentUser, null, '127.0.0.1', 'Test')['access_token'];
        $this->instructorToken = $jwt->issueTokenPair($this->instructorUser, null, '127.0.0.1', 'Test')['access_token'];
        $this->adminToken = $jwt->issueTokenPair($this->adminUser, null, '127.0.0.1', 'Test')['access_token'];
        $this->staffToken = $jwt->issueTokenPair($this->staffUser, null, '127.0.0.1', 'Test')['access_token'];
        $this->supportToken = $jwt->issueTokenPair($this->supportUser, null, '127.0.0.1', 'Test')['access_token'];
    }

    public function test_students_are_blocked_from_privileged_routes_and_other_students_resources(): void
    {
        $announcement = Announcement::create([
            'institution_id' => $this->inst->id,
            'author_id' => $this->adminUser->id,
            'title' => 'Official Notice',
            'body' => 'Body',
            'status' => 'draft',
        ]);

        $event = Event::create([
            'institution_id' => $this->inst->id,
            'title' => 'Townhall',
            'starts_at' => now()->addDays(2),
            'ends_at' => now()->addDays(3),
            'capacity' => 100,
        ]);

        $enrollment = Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->otherStudent->id,
            'course_offering_id' => $this->offering->id,
            'status' => 'enrolled',
        ]);

        $scheme = GradingScheme::create(['institution_id' => $this->inst->id, 'name' => '4.0', 'scale_json' => ['A' => 90]]);
        $grade = StudentCourseGrade::create([
            'institution_id' => $this->inst->id,
            'enrollment_id' => $enrollment->id,
            'grading_scheme_id' => $scheme->id,
            'total_score' => 88,
            'letter_grade' => 'B+',
            'grade_points' => 3.3,
            'status' => 'draft',
        ]);

        $assignment = Assignment::create([
            'institution_id' => $this->inst->id,
            'course_offering_id' => $this->offering->id,
            'title' => 'HW1',
            'max_score' => 100,
            'due_at' => now()->addDays(4),
        ]);

        $submission = Submission::create([
            'institution_id' => $this->inst->id,
            'assignment_id' => $assignment->id,
            'student_id' => $this->otherStudent->id,
            'status' => 'submitted',
            'submitted_at' => now(),
        ]);

        $session = ClassSession::create([
            'institution_id' => $this->inst->id,
            'course_section_id' => $this->section->id,
            'room_id' => $this->room->id,
            'day_of_week' => 1,
            'starts_at' => '09:00:00',
            'ends_at' => '10:30:00',
        ]);

        $attendance = AttendanceRecord::create([
            'institution_id' => $this->inst->id,
            'class_session_id' => $session->id,
            'student_id' => $this->otherStudent->id,
            'status' => 'absent',
            'recorded_at' => now(),
        ]);

        $excuse = AttendanceExcuseRequest::create([
            'institution_id' => $this->inst->id,
            'attendance_record_id' => $attendance->id,
            'student_id' => $this->otherStudent->id,
            'reason' => 'Sick',
            'status' => 'pending',
        ]);

        $complaint = Complaint::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->studentUser->id,
            'category' => 'facilities',
            'subject' => 'Chair',
            'description' => 'Broken',
            'status' => 'open',
        ]);

        $ticket = SupportTicket::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->studentUser->id,
            'category' => 'it',
            'subject' => 'VPN',
            'status' => 'open',
        ]);

        $stu = $this->withToken($this->studentToken);

        // Announcements & Events
        $stu->postJson('/api/v1/announcements', ['title' => 'Fake', 'body' => 'Fake'])->assertForbidden();
        $stu->putJson("/api/v1/announcements/{$announcement->public_id}", ['title' => 'Hack'])->assertForbidden();
        $stu->deleteJson("/api/v1/announcements/{$announcement->public_id}")->assertForbidden();
        $stu->postJson("/api/v1/announcements/{$announcement->public_id}/publish")->assertForbidden();
        $stu->postJson("/api/v1/announcements/{$announcement->public_id}/pin")->assertForbidden();
        $stu->postJson('/api/v1/events', ['title' => 'Fake', 'starts_at' => now()->addDay()->toIso8601ZuluString(), 'ends_at' => now()->addDays(2)->toIso8601ZuluString()])->assertForbidden();
        $stu->getJson("/api/v1/events/{$event->public_id}/attendees")->assertForbidden();
        $stu->postJson("/api/v1/events/{$event->public_id}/check-in", ['student_id' => $this->otherStudent->id])->assertForbidden();

        // Grades & Transcript
        $stu->postJson('/api/v1/grades', ['enrollment_id' => $enrollment->id, 'course_offering_id' => $this->offering->id, 'student_id' => $this->student->id, 'numeric_score' => 100])->assertForbidden();
        $stu->putJson("/api/v1/grades/{$grade->public_id}", ['numeric_score' => 100])->assertForbidden();
        $stu->postJson("/api/v1/grades/{$grade->public_id}/publish")->assertForbidden();
        $stu->postJson("/api/v1/grades/{$grade->public_id}/amendments", ['proposed_numeric_score' => 100, 'reason' => 'Self'])->assertForbidden();
        $stu->postJson('/api/v1/grades/batch', ['status' => 'published'])->assertForbidden();
        $stu->getJson("/api/v1/students/{$this->otherStudent->public_id}/transcript")->assertForbidden();

        // Assignments & Attendance & Materials
        $stu->postJson('/api/v1/assignments', ['course_offering_id' => $this->offering->id, 'title' => 'Fake', 'max_score' => 100, 'due_at' => now()->addDay()->toIso8601ZuluString()])->assertForbidden();
        $stu->getJson("/api/v1/assignments/{$assignment->public_id}/submissions")->assertForbidden();
        $stu->postJson("/api/v1/assignments/{$assignment->public_id}/submissions/{$submission->public_id}/grade", ['score' => 100])->assertForbidden();
        $stu->postJson("/api/v1/assignments/{$assignment->public_id}/submit", ['student_id' => $this->otherStudent->id])->assertForbidden();
        $stu->postJson('/api/v1/attendance', ['class_session_id' => $session->id, 'student_id' => $this->student->id, 'status' => 'present'])->assertForbidden();
        $stu->postJson('/api/v1/attendance/sessions', ['class_session_id' => $session->id, 'records' => []])->assertForbidden();
        $stu->postJson("/api/v1/attendance/excuses/{$excuse->public_id}/approve")->assertForbidden();
        $stu->postJson("/api/v1/attendance/excuses/{$excuse->public_id}/reject")->assertForbidden();
        $stu->postJson('/api/v1/attendance/excuses', ['attendance_record_id' => $attendance->id, 'reason' => 'Not mine'])->assertForbidden();
        $stu->postJson("/api/v1/courses/{$this->course->public_id}/materials", ['title' => 'Fake'])->assertForbidden();

        // Complaints, Tickets & FAQs
        $stu->patchJson("/api/v1/complaints/{$complaint->public_id}/status", ['status' => 'resolved'])->assertForbidden();
        $stu->patchJson("/api/v1/support-tickets/{$ticket->public_id}/status", ['status' => 'closed'])->assertForbidden();
        $stu->postJson('/api/v1/faqs', ['category' => 'general', 'question' => 'Q', 'answer' => 'A'])->assertForbidden();

        // Enrollments & Finance ownership
        $stu->withHeaders(['Idempotency-Key' => (string) Str::ulid()])
            ->postJson('/api/v1/enrollments', [
                'institution_id' => $this->inst->id,
                'student_id' => $this->otherStudent->id,
                'course_offering_id' => $this->offering->id,
            ])->assertForbidden();
        $stu->deleteJson("/api/v1/enrollments/{$enrollment->public_id}")->assertForbidden();

        $fee = FeeType::create(['institution_id' => $this->inst->id, 'code' => 'TUI', 'name' => 'Tuition', 'default_amount' => 1000]);
        $otherAssessment = StudentFeeAssessment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->otherStudent->id,
            'fee_type_id' => $fee->id,
            'total_amount' => 1000,
            'paid_amount' => 0,
            'currency' => 'EGP',
            'status' => 'unpaid',
        ]);
        $stu->withHeaders(['Idempotency-Key' => (string) Str::ulid()])
            ->postJson('/api/v1/finance/payment-intents', ['assessment_id' => $otherAssessment->public_id])
            ->assertForbidden();

        $otherIntent = PaymentIntent::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->otherStudentUser->id,
            'assessment_id' => $otherAssessment->id,
            'provider' => 'stripe',
            'provider_intent_id' => 'pi_other_1',
            'amount' => 1000,
            'currency' => 'EGP',
            'status' => 'succeeded',
            'idempotency_key' => 'k_other_1',
        ]);
        $otherTx = PaymentTransaction::create([
            'institution_id' => $this->inst->id,
            'payment_intent_id' => $otherIntent->id,
            'provider_transaction_id' => 'ch_other_1',
            'amount' => 1000,
            'currency' => 'EGP',
            'type' => 'charge',
            'status' => 'succeeded',
            'created_at' => now(),
        ]);
        $stu->postJson('/api/v1/finance/refunds', ['payment_transaction_id' => $otherTx->public_id, 'reason' => 'Steal'])
            ->assertForbidden();
    }

    public function test_gpa_recalculation_transcript_waitlist_promotion_clubs_and_faq_crud(): void
    {
        // 1. Waitlist auto-promotion on drop
        $enrollmentService = app(EnrollmentService::class);
        $first = $enrollmentService->enroll($this->inst->id, $this->student->id, $this->offering->id, $this->section->id, $this->studentUser->id);
        $second = $enrollmentService->enroll($this->inst->id, $this->otherStudent->id, $this->offering->id, $this->section->id, $this->otherStudentUser->id);

        $this->assertSame('enrolled', $first->status);
        $this->assertSame('waitlisted', $second->status);

        $this->withToken($this->studentToken)
            ->deleteJson("/api/v1/enrollments/{$first->public_id}")
            ->assertOk();

        $this->assertSame('dropped', $first->fresh()->status);
        $this->assertSame('enrolled', $second->fresh()->status);
        $this->assertSame(1, $this->offering->fresh()->enrolled_count);

        // 2. Auto GPA & AcademicStanding on grade publish + Transcript
        $emp = \App\Modules\Identity\Domain\Models\Employee::firstOrCreate(
            ['user_id' => $this->instructorUser->id],
            ['institution_id' => $this->inst->id, 'employee_number' => 'EMP-AF-1', 'job_title' => 'Instructor']
        );
        \App\Modules\Academic\Domain\Models\CourseInstructor::firstOrCreate([
            'course_section_id' => $this->section->id,
            'employee_id' => $emp->id,
        ], ['role' => 'primary']);

        $scheme = GradingScheme::create(['institution_id' => $this->inst->id, 'name' => '4.0', 'scale_json' => ['A' => 90]]);
        $gradeRes = $this->withToken($this->instructorToken)
            ->postJson('/api/v1/grades', [
                'enrollment_id' => $second->id,
                'course_offering_id' => $this->offering->id,
                'student_id' => $this->otherStudent->id,
                'grading_scheme_id' => $scheme->id,
                'numeric_score' => '95.00',
                'letter_grade' => 'A',
                'grade_points' => '4.000',
            ])->assertCreated();

        $this->withToken($this->instructorToken)
            ->postJson('/api/v1/grades/'.$gradeRes->json('data.id').'/publish')
            ->assertOk();

        $this->otherStudent->refresh();
        $this->assertSame('4.000', (string) $this->otherStudent->gpa);
        $this->assertSame('3.00', (string) $this->otherStudent->completed_credits);
        $this->assertDatabaseHas('academic_standing', [
            'student_id' => $this->otherStudent->id,
            'term_id' => $this->term->id,
            'standing' => 'honors',
        ]);

        // Transcript endpoints (student self + staff for student)
        $this->withToken($this->otherStudentToken)
            ->getJson('/api/v1/me/transcript')
            ->assertOk()
            ->assertJsonPath('data.summary.cumulative_gpa', 4)
            ->assertJsonPath('data.summary.courses_count', 1)
            ->assertJsonPath('data.terms.0.courses.0.course_code', 'CS101');

        $this->withToken($this->staffToken)
            ->getJson("/api/v1/students/{$this->otherStudent->public_id}/transcript")
            ->assertOk()
            ->assertJsonPath('data.student.student_number', '20260002');

        // 3. Clubs vs Groups filtering
        $this->withToken($this->studentToken)
            ->postJson('/api/v1/community/groups', ['name' => 'Study Group'])
            ->assertCreated()
            ->assertJsonPath('data.type', 'group');

        $this->withToken($this->studentToken)
            ->postJson('/api/v1/community/clubs', ['name' => 'Robotics Club'])
            ->assertCreated()
            ->assertJsonPath('data.type', 'club');

        $this->withToken($this->studentToken)
            ->getJson('/api/v1/community/clubs')
            ->assertOk()
            ->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.name', 'Robotics Club');

        // 4. FAQ Admin CRUD
        $faqRes = $this->withToken($this->supportToken)
            ->postJson('/api/v1/faqs', [
                'category' => 'academic',
                'question' => 'How to get transcript?',
                'answer' => 'Visit /me/transcript.',
            ])->assertCreated();

        $faqId = $faqRes->json('data.id');
        $this->withToken($this->supportToken)
            ->putJson("/api/v1/faqs/{$faqId}", ['answer' => 'Updated answer.'])
            ->assertOk()
            ->assertJsonPath('data.answer', 'Updated answer.');

        $this->withToken($this->supportToken)
            ->deleteJson("/api/v1/faqs/{$faqId}")
            ->assertOk()
            ->assertJsonPath('data.deleted', true);

        // 5. AnnouncementController standard BaseApiController envelope
        $ann = $this->withToken($this->staffToken)
            ->postJson('/api/v1/announcements', ['title' => 'Envelope Check', 'body' => 'Hello'])
            ->assertCreated()
            ->assertJsonStructure(['data' => ['id', 'title'], 'meta' => ['request_id', 'timestamp']]);

        $this->withToken($this->studentToken)
            ->getJson('/api/v1/announcements')
            ->assertOk()
            ->assertJsonStructure(['data', 'meta' => ['request_id', 'timestamp', 'pagination']]);
    }
}
