<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseInstructor;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Domain\Models\ExamSession;
use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Domain\Models\AttendanceExcuseRequest;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\Communications\Application\Services\FcmPushService;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventRegistration;
use App\Modules\Communications\Domain\Models\NotificationPreference;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Domain\Models\MessageAttachment;
use App\Modules\Community\Domain\Models\SocialComment;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialGroupMember;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use App\Modules\ServicesSupport\Domain\Models\SupportTicketMessage;
use App\Shared\Infrastructure\Models\MediaFile;
use Database\Seeders\RolesAndPermissionsSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;
use phpseclib4\Crypt\RSA;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

final class MobileBackendCompatibilityTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private Institution $inst;
    private Faculty $faculty;
    private Department $dept;
    private Term $term;
    private Room $room;
    private Course $courseA;
    private CourseOffering $offeringA;
    private CourseSection $sectionA1;
    private CourseSection $sectionA2;

    private User $admin;
    private User $supportAgent;
    private User $taUser;
    private User $studentUser1;
    private User $studentUser2;
    private Student $student1;
    private Student $student2;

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

        $this->inst = Institution::create(['name' => 'Smart Global Uni', 'code' => 'SGU', 'status' => 'active']);
        $this->faculty = Faculty::create(['institution_id' => $this->inst->id, 'name' => 'Engineering', 'code' => 'ENG']);
        $this->dept = Department::create(['institution_id' => $this->inst->id, 'faculty_id' => $this->faculty->id, 'name' => 'Computer Science', 'code' => 'CS']);
        $year = AcademicYear::create(['institution_id' => $this->inst->id, 'name' => '2026-2027', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $this->term = Term::create(['institution_id' => $this->inst->id, 'academic_year_id' => $year->id, 'name' => 'Fall 2026', 'code' => 'F26', 'starts_on' => '2026-09-01', 'ends_on' => '2027-01-15']);
        $this->room = Room::create(['institution_id' => $this->inst->id, 'building' => 'B1', 'code' => 'R101', 'capacity' => 60]);

        $this->courseA = Course::create(['institution_id' => $this->inst->id, 'department_id' => $this->dept->id, 'code' => 'CS101', 'title' => 'Algorithms', 'credits' => '3.00']);
        $this->offeringA = CourseOffering::create(['institution_id' => $this->inst->id, 'course_id' => $this->courseA->id, 'term_id' => $this->term->id, 'capacity' => 40]);
        $this->sectionA1 = CourseSection::create(['institution_id' => $this->inst->id, 'course_offering_id' => $this->offeringA->id, 'section_code' => 'SEC-A1', 'capacity' => 20]);
        $this->sectionA2 = CourseSection::create(['institution_id' => $this->inst->id, 'course_offering_id' => $this->offeringA->id, 'section_code' => 'SEC-A2', 'capacity' => 20]);

        $this->admin = User::create(['institution_id' => $this->inst->id, 'name' => 'Uni Admin', 'email' => 'admin@sgu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->admin, 'university_admin');

        $this->supportAgent = User::create(['institution_id' => $this->inst->id, 'name' => 'Support Agent', 'email' => 'support@sgu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->supportAgent, 'support_agent');

        $this->taUser = User::create(['institution_id' => $this->inst->id, 'name' => 'TA One', 'email' => 'ta1@sgu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->taUser, 'teaching_assistant');
        $taEmployee = Employee::create(['institution_id' => $this->inst->id, 'user_id' => $this->taUser->id, 'employee_number' => 'TA-001', 'title' => 'Teaching Assistant', 'status' => 'active']);
        CourseInstructor::create(['course_section_id' => $this->sectionA1->id, 'employee_id' => $taEmployee->id, 'role' => 'ta']);

        $this->studentUser1 = User::create(['institution_id' => $this->inst->id, 'name' => 'Student One', 'email' => 's1@sgu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->studentUser1, 'student');
        $this->student1 = Student::create(['institution_id' => $this->inst->id, 'user_id' => $this->studentUser1->id, 'student_number' => '2026001']);

        $this->studentUser2 = User::create(['institution_id' => $this->inst->id, 'name' => 'Student Two', 'email' => 's2@sgu.edu', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($this->studentUser2, 'student');
        $this->student2 = Student::create(['institution_id' => $this->inst->id, 'user_id' => $this->studentUser2->id, 'student_number' => '2026002']);
    }

    /**
     * @return array<string, string>
     */
    private function authAs(User $user): array
    {
        $token = app(JwtTokenService::class)->issueTokenPair($user, null, '127.0.0.1', 'MobileCompatTest')['access_token'];

        return ['Authorization' => "Bearer {$token}"];
    }

    public function test_ulid_foreign_keys_across_academic_org_finance_and_social_resources(): void
    {
        $enrollment = Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student1->id,
            'course_offering_id' => $this->offeringA->id,
            'course_section_id' => $this->sectionA1->id,
            'status' => 'enrolled',
            'enrolled_at' => now(),
        ]);

        $scheme = GradingScheme::create([
            'institution_id' => $this->inst->id,
            'name' => 'Standard 4.0',
            'scale_json' => ['A' => 4.0, 'B' => 3.0],
        ]);

        StudentCourseGrade::create([
            'institution_id' => $this->inst->id,
            'enrollment_id' => $enrollment->id,
            'grading_scheme_id' => $scheme->id,
            'numeric_score' => 92.5,
            'letter_grade' => 'A',
            'grade_points' => 4.0,
            'status' => 'published',
            'published_at' => now(),
        ]);

        Assignment::create([
            'institution_id' => $this->inst->id,
            'course_offering_id' => $this->offeringA->id,
            'title' => 'HW1',
            'description' => 'Sorting',
            'max_score' => 100,
            'due_at' => now()->addDays(5),
            'is_published' => true,
        ]);

        ClassSession::create([
            'institution_id' => $this->inst->id,
            'course_section_id' => $this->sectionA1->id,
            'room_id' => $this->room->id,
            'day_of_week' => 1,
            'starts_at' => '09:00:00',
            'ends_at' => '10:30:00',
            'session_type' => 'lecture',
        ]);

        ExamSession::create([
            'institution_id' => $this->inst->id,
            'course_offering_id' => $this->offeringA->id,
            'room_id' => $this->room->id,
            'exam_type' => 'midterm',
            'starts_at' => now()->addDays(10),
            'ends_at' => now()->addDays(10)->addHours(2),
        ]);

        $feeType = FeeType::create([
            'institution_id' => $this->inst->id,
            'code' => 'TUIT',
            'name' => 'Tuition Fee',
            'default_amount' => 1000.00,
        ]);

        $assessment = StudentFeeAssessment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student1->id,
            'term_id' => $this->term->id,
            'fee_type_id' => $feeType->id,
            'total_amount' => 1000.00,
            'paid_amount' => 0.00,
            'currency' => 'EGP',
            'status' => 'pending',
            'due_date' => now()->addDays(30)->toDateString(),
        ]);

        $group = SocialGroup::create([
            'institution_id' => $this->inst->id,
            'name' => 'Algorithms Club',
            'slug' => 'algorithms-club',
            'is_private' => false,
            'created_by' => $this->studentUser1->id,
        ]);
        SocialGroupMember::create([
            'social_group_id' => $group->id,
            'user_id' => $this->studentUser1->id,
            'role' => 'admin',
            'joined_at' => now(),
        ]);

        $post = SocialPost::create([
            'institution_id' => $this->inst->id,
            'social_group_id' => $group->id,
            'author_id' => $this->studentUser1->id,
            'body' => 'Welcome to Algorithms!',
            'status' => 'published',
        ]);

        SocialComment::create([
            'institution_id' => $this->inst->id,
            'social_post_id' => $post->id,
            'author_id' => $this->studentUser2->id,
            'body' => 'Excited!',
            'status' => 'published',
        ]);

        $headers = $this->authAs($this->studentUser1);

        $this->withHeaders($headers)->getJson('/api/v1/departments')
            ->assertOk()
            ->assertJsonPath('data.0.faculty_id', $this->faculty->public_id);

        $this->withHeaders($headers)->getJson('/api/v1/courses')
            ->assertOk()
            ->assertJsonPath('data.0.department_id', $this->dept->public_id);

        $this->withHeaders($headers)->getJson('/api/v1/offerings')
            ->assertOk()
            ->assertJsonPath('data.0.course_id', $this->courseA->public_id)
            ->assertJsonPath('data.0.term_id', $this->term->public_id);

        $this->withHeaders($headers)->getJson('/api/v1/enrollments')
            ->assertOk()
            ->assertJsonPath('data.0.student_id', $this->student1->public_id)
            ->assertJsonPath('data.0.course_offering_id', $this->offeringA->public_id)
            ->assertJsonPath('data.0.course_section_id', $this->sectionA1->public_id)
            ->assertJsonPath('data.0.course_id', $this->courseA->public_id);

        $this->withHeaders($headers)->getJson('/api/v1/grades')
            ->assertOk()
            ->assertJsonPath('data.0.enrollment_id', $enrollment->public_id)
            ->assertJsonPath('data.0.course_offering_id', $this->offeringA->public_id)
            ->assertJsonPath('data.0.student_id', $this->student1->public_id);

        $this->withHeaders($headers)->getJson('/api/v1/assignments')
            ->assertOk()
            ->assertJsonPath('data.0.course_offering_id', $this->offeringA->public_id);

        $this->withHeaders($headers)->getJson('/api/v1/class-sessions')
            ->assertOk()
            ->assertJsonPath('data.0.course_section_id', $this->sectionA1->public_id)
            ->assertJsonPath('data.0.room_id', $this->room->public_id);

        $this->withHeaders($headers)->getJson('/api/v1/exam-sessions')
            ->assertOk()
            ->assertJsonPath('data.0.course_offering_id', $this->offeringA->public_id)
            ->assertJsonPath('data.0.room_id', $this->room->public_id);

        $this->withHeaders($headers)->postJson('/api/v1/finance/payment-intents', [
            'assessment_id' => $assessment->public_id,
            'provider' => 'stripe',
            'amount' => 250.00,
        ])->assertCreated()
            ->assertJsonPath('data.assessment_id', $assessment->public_id)
            ->assertJsonPath('data.student_id', $this->student1->public_id);

        $this->withHeaders($headers)->getJson('/api/v1/community/posts')
            ->assertOk()
            ->assertJsonPath('data.0.author_id', $this->studentUser1->public_id)
            ->assertJsonPath('data.0.social_group_id', $group->public_id);

        $this->withHeaders($headers)->getJson("/api/v1/community/posts/{$post->public_id}/comments")
            ->assertOk()
            ->assertJsonPath('data.0.post_id', $post->public_id)
            ->assertJsonPath('data.0.author_id', $this->studentUser2->public_id);
    }

    public function test_auth_sessions_returns_device_ulid_uuid_name_and_is_current_on_first_login(): void
    {
        $deviceUuid = (string) Str::uuid();

        $loginRes = $this->postJson('/api/v1/auth/login', [
            'email' => 's1@sgu.edu',
            'password' => 'Secret123!',
            'device_id' => $deviceUuid,
        ])->assertOk();

        $accessToken = (string) $loginRes->json('data.access_token');
        $headers = ['Authorization' => "Bearer {$accessToken}"];

        $sessionsRes = $this->withHeaders($headers)->getJson('/api/v1/auth/sessions')
            ->assertOk();

        $session = $sessionsRes->json('data.0');
        $this->assertNotEmpty($session['device_id']);
        $this->assertTrue(Str::isUlid((string) $session['device_id']), 'device_id must be a ULID');
        $this->assertSame($deviceUuid, $session['device_uuid']);
        $this->assertArrayHasKey('device_name', $session);
        $this->assertTrue($session['is_current']);

        // Registering device with a human-readable device_name updates the session's device_name
        $this->withHeaders($headers)->postJson('/api/v1/devices', [
            'device_uuid' => $deviceUuid,
            'platform' => 'android',
            'device_name' => 'Pixel 9 Pro',
            'push_token' => 'fcm-token-123',
        ])->assertCreated();

        $this->withHeaders($headers)->getJson('/api/v1/auth/sessions')
            ->assertOk()
            ->assertJsonPath('data.0.device_name', 'Pixel 9 Pro')
            ->assertJsonPath('data.0.is_current', true);
    }

    public function test_sync_delta_returns_json_booleans_and_304_on_if_none_match(): void
    {
        Announcement::create([
            'institution_id' => $this->inst->id,
            'author_id' => $this->admin->id,
            'title' => 'Pinned Notice',
            'body' => 'Important campus update.',
            'priority' => 'high',
            'status' => 'published',
            'is_pinned' => true,
            'published_at' => now()->subMinute(),
        ]);

        $headers = $this->authAs($this->studentUser1);

        $first = $this->withHeaders($headers)->getJson('/api/v1/sync/delta')
            ->assertOk();

        $etag = $first->headers->get('ETag');
        $this->assertNotEmpty($etag);

        $announcements = $first->json('data.entities.announcements');
        $this->assertNotEmpty($announcements);
        $this->assertSame(true, $announcements[0]['is_pinned']);

        $this->withHeaders(array_merge($headers, ['If-None-Match' => $etag]))
            ->getJson('/api/v1/sync/delta')
            ->assertStatus(304);
    }

    public function test_community_post_media_ids_and_media_download_access_control(): void
    {
        Storage::fake('local');
        Storage::disk('local')->put('community/sample.jpg', 'fake-image-bytes');
        Storage::disk('local')->put('chat/secret.pdf', 'fake-pdf-bytes');

        $postMedia = MediaFile::create([
            'institution_id' => $this->inst->id,
            'uploaded_by' => $this->studentUser1->id,
            'disk' => 'local',
            'object_key' => 'community/sample.jpg',
            'original_name' => 'sample.jpg',
            'mime_type' => 'image/jpeg',
            'size_bytes' => 16,
            'scan_status' => 'clean',
        ]);

        $postRes = $this->withHeaders($this->authAs($this->studentUser1))
            ->postJson('/api/v1/community/posts', [
                'content' => 'Post with image',
                'media_ids' => [$postMedia->public_id],
            ])->assertCreated();

        $this->assertSame([$postMedia->public_id], $postRes->json('data.media_ids'));

        // Another user in the same institution can download published community post media
        $this->withHeaders($this->authAs($this->studentUser2))
            ->getJson("/api/v1/media/{$postMedia->public_id}/download")
            ->assertOk()
            ->assertJsonStructure(['data' => ['download_url']]);

        // Chat media: a removed conversation member must receive 404
        $conversation = Conversation::create([
            'institution_id' => $this->inst->id,
            'type' => 'group',
            'title' => 'Private Study Chat',
            'created_by' => $this->studentUser1->id,
        ]);
        ConversationMember::create([
            'conversation_id' => $conversation->id,
            'user_id' => $this->studentUser1->id,
            'role' => 'admin',
            'joined_at' => now()->subHour(),
        ]);
        ConversationMember::create([
            'conversation_id' => $conversation->id,
            'user_id' => $this->studentUser2->id,
            'role' => 'member',
            'joined_at' => now()->subHour(),
            'left_at' => now()->subMinutes(5),
        ]);

        $chatMedia = MediaFile::create([
            'institution_id' => $this->inst->id,
            'uploaded_by' => $this->studentUser1->id,
            'disk' => 'local',
            'object_key' => 'chat/secret.pdf',
            'original_name' => 'secret.pdf',
            'mime_type' => 'application/pdf',
            'size_bytes' => 14,
            'scan_status' => 'clean',
        ]);

        $message = Message::create([
            'conversation_id' => $conversation->id,
            'sender_id' => $this->studentUser1->id,
            'type' => 'file',
            'body' => 'Attached PDF',
            'sent_at' => now(),
        ]);
        MessageAttachment::create([
            'message_id' => $message->id,
            'media_file_id' => $chatMedia->id,
        ]);

        $this->withHeaders($this->authAs($this->studentUser2))
            ->getJson("/api/v1/media/{$chatMedia->public_id}/download")
            ->assertNotFound();
    }

    public function test_finance_partial_payments_provider_validation_and_transaction_resource_fields(): void
    {
        $feeType = FeeType::create([
            'institution_id' => $this->inst->id,
            'code' => 'LAB',
            'name' => 'Lab Fee',
            'default_amount' => 1000.00,
        ]);

        $assessment = StudentFeeAssessment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student1->id,
            'term_id' => $this->term->id,
            'fee_type_id' => $feeType->id,
            'total_amount' => 1000.00,
            'paid_amount' => 200.00,
            'currency' => 'EGP',
            'status' => 'partial',
            'due_date' => now()->addDays(20)->toDateString(),
        ]);

        $headers = $this->authAs($this->studentUser1);

        // Partial payment (amount < remaining 800.00) succeeds
        $intentRes = $this->withHeaders($headers)->postJson('/api/v1/finance/payment-intents', [
            'assessment_id' => $assessment->public_id,
            'provider' => 'stripe',
            'amount' => 300.00,
        ])->assertCreated();

        $this->assertEquals(300.00, (float) $intentRes->json('data.amount'));

        // Overpayment (amount > remaining 800.00) rejected with 422
        $this->withHeaders($headers)->postJson('/api/v1/finance/payment-intents', [
            'assessment_id' => $assessment->public_id,
            'provider' => 'stripe',
            'amount' => 900.00,
        ])->assertUnprocessable();

        // Unsupported providers paymob and fawry rejected with 422
        $this->withHeaders($headers)->postJson('/api/v1/finance/payment-intents', [
            'assessment_id' => $assessment->public_id,
            'provider' => 'paymob',
            'amount' => 100.00,
        ])->assertUnprocessable();

        $this->withHeaders($headers)->postJson('/api/v1/finance/payment-intents', [
            'assessment_id' => $assessment->public_id,
            'provider' => 'fawry',
            'amount' => 100.00,
        ])->assertUnprocessable();

        // PaymentTransactionResource includes assessment_id (ULID) and provider
        $intentModel = PaymentIntent::query()->where('public_id', $intentRes->json('data.id'))->firstOrFail();
        PaymentTransaction::create([
            'institution_id' => $this->inst->id,
            'payment_intent_id' => $intentModel->id,
            'student_id' => $this->student1->id,
            'provider_transaction_id' => 'txn_'.Str::random(10),
            'amount' => 300.00,
            'currency' => 'EGP',
            'status' => 'succeeded',
            'paid_at' => now(),
        ]);

        $this->withHeaders($headers)->getJson('/api/v1/finance/transactions')
            ->assertOk()
            ->assertJsonPath('data.0.assessment_id', $assessment->public_id)
            ->assertJsonPath('data.0.provider', 'stripe');
    }

    public function test_teaching_assistant_attendance_excuses_scoped_to_own_section(): void
    {
        $session1 = ClassSession::create([
            'institution_id' => $this->inst->id,
            'course_section_id' => $this->sectionA1->id,
            'room_id' => $this->room->id,
            'day_of_week' => 1,
            'starts_at' => '09:00:00',
            'ends_at' => '10:30:00',
            'session_type' => 'lab',
        ]);
        $session2 = ClassSession::create([
            'institution_id' => $this->inst->id,
            'course_section_id' => $this->sectionA2->id,
            'room_id' => $this->room->id,
            'day_of_week' => 2,
            'starts_at' => '11:00:00',
            'ends_at' => '12:30:00',
            'session_type' => 'lab',
        ]);

        $record1a = AttendanceRecord::create([
            'institution_id' => $this->inst->id,
            'class_session_id' => $session1->id,
            'student_id' => $this->student1->id,
            'status' => 'absent',
            'recorded_at' => now()->subDay(),
        ]);
        $record1b = AttendanceRecord::create([
            'institution_id' => $this->inst->id,
            'class_session_id' => $session1->id,
            'student_id' => $this->student2->id,
            'status' => 'absent',
            'recorded_at' => now()->subDay(),
        ]);
        $record2 = AttendanceRecord::create([
            'institution_id' => $this->inst->id,
            'class_session_id' => $session2->id,
            'student_id' => $this->student2->id,
            'status' => 'absent',
            'recorded_at' => now()->subDay(),
        ]);

        $excuseOwnApprove = AttendanceExcuseRequest::create([
            'institution_id' => $this->inst->id,
            'attendance_record_id' => $record1a->id,
            'student_id' => $this->student1->id,
            'reason' => 'Medical appointment',
            'status' => 'pending',
        ]);
        $excuseOwnReject = AttendanceExcuseRequest::create([
            'institution_id' => $this->inst->id,
            'attendance_record_id' => $record1b->id,
            'student_id' => $this->student2->id,
            'reason' => 'Overslept',
            'status' => 'pending',
        ]);
        $excuseOtherSection = AttendanceExcuseRequest::create([
            'institution_id' => $this->inst->id,
            'attendance_record_id' => $record2->id,
            'student_id' => $this->student2->id,
            'reason' => 'Other section excuse',
            'status' => 'pending',
        ]);

        $taHeaders = $this->authAs($this->taUser);

        // TA sees only excuses in own assigned section (sectionA1)
        $listRes = $this->withHeaders($taHeaders)->getJson('/api/v1/attendance/excuses')
            ->assertOk();
        $ids = collect($listRes->json('data'))->pluck('id')->all();
        $this->assertContains($excuseOwnApprove->public_id, $ids);
        $this->assertContains($excuseOwnReject->public_id, $ids);
        $this->assertNotContains($excuseOtherSection->public_id, $ids);

        // TA can approve and reject excuses in own section
        $this->withHeaders($taHeaders)
            ->postJson("/api/v1/attendance/excuses/{$excuseOwnApprove->public_id}/approve", ['review_note' => 'Approved by TA'])
            ->assertOk()
            ->assertJsonPath('data.status', 'approved');

        $this->withHeaders($taHeaders)
            ->postJson("/api/v1/attendance/excuses/{$excuseOwnReject->public_id}/reject", ['review_note' => 'Unexcused'])
            ->assertOk()
            ->assertJsonPath('data.status', 'rejected');

        // TA is blocked (403) from approving or rejecting excuses in another section
        $this->withHeaders($taHeaders)
            ->postJson("/api/v1/attendance/excuses/{$excuseOtherSection->public_id}/approve")
            ->assertForbidden();

        $this->withHeaders($taHeaders)
            ->postJson("/api/v1/attendance/excuses/{$excuseOtherSection->public_id}/reject")
            ->assertForbidden();
    }

    public function test_event_cancel_registration_decrements_count_and_checkin_accepts_colon_and_hyphen_qr(): void
    {
        $event = Event::create([
            'institution_id' => $this->inst->id,
            'organizer_id' => $this->admin->id,
            'title' => 'Tech Symposium',
            'description' => 'Annual tech event',
            'location' => 'Main Hall',
            'starts_at' => now()->addDays(3),
            'ends_at' => now()->addDays(3)->addHours(3),
            'capacity' => 50,
            'registered_count' => 0,
            'status' => 'published',
        ]);

        // Register student 1 -> count = 1, then cancel -> count = 0
        $this->withHeaders($this->authAs($this->studentUser1))
            ->postJson("/api/v1/events/{$event->public_id}/register")
            ->assertCreated();

        $this->assertSame(1, (int) $event->fresh()->registered_count);

        $this->withHeaders($this->authAs($this->studentUser1))
            ->deleteJson("/api/v1/events/{$event->public_id}/register")
            ->assertOk()
            ->assertJsonPath('data.cancelled', true);

        $this->assertSame(0, (int) $event->fresh()->registered_count);

        // Register both students and check in using colon (:) and hyphen (-) QR formats
        $reg1Id = (string) $this->withHeaders($this->authAs($this->studentUser1))
            ->postJson("/api/v1/events/{$event->public_id}/register")
            ->assertCreated()
            ->json('data.id');

        $reg2Id = (string) $this->withHeaders($this->authAs($this->studentUser2))
            ->postJson("/api/v1/events/{$event->public_id}/register")
            ->assertCreated()
            ->json('data.id');

        // Colon-delimited QR format: event:<eventId>:<registrationPublicId>
        $this->withHeaders($this->authAs($this->admin))
            ->postJson("/api/v1/events/{$event->public_id}/check-in", [
                'qr_code' => "event:{$event->public_id}:{$reg1Id}",
            ])->assertOk();

        // Hyphen-delimited legacy QR format: <registrationPublicId>-<universityId>
        $this->withHeaders($this->authAs($this->admin))
            ->postJson("/api/v1/events/{$event->public_id}/check-in", [
                'qr_code' => "{$reg2Id}-2026002",
            ])->assertOk();

        $this->assertNotNull(EventRegistration::query()->where('public_id', $reg1Id)->value('checked_in_at'));
        $this->assertNotNull(EventRegistration::query()->where('public_id', $reg2Id)->value('checked_in_at'));
    }

    public function test_fcm_push_service_maps_categories_and_enforces_overnight_quiet_hours(): void
    {
        Profile::updateOrCreate(
            ['user_id' => $this->studentUser1->id],
            ['timezone' => 'UTC']
        );

        NotificationPreference::create([
            'user_id' => $this->studentUser1->id,
            'channel' => 'push',
            'category' => 'messages',
            'is_enabled' => false,
        ]);

        NotificationPreference::create([
            'user_id' => $this->studentUser1->id,
            'channel' => 'push',
            'category' => 'services',
            'is_enabled' => false,
        ]);

        NotificationPreference::create([
            'user_id' => $this->studentUser1->id,
            'channel' => 'push',
            'category' => 'announcements',
            'is_enabled' => true,
            'quiet_hours_start' => '22:00',
            'quiet_hours_end' => '07:00',
        ]);

        $service = app(FcmPushService::class);

        try {
            // Noon UTC (outside overnight quiet hours): category mappings respected
            Carbon::setTestNow(Carbon::create(2026, 12, 16, 12, 0, 0, 'UTC'));
            $this->assertFalse($service->isChannelEnabled($this->studentUser1->id, 'push', 'chat_message'));
            $this->assertFalse($service->isChannelEnabled($this->studentUser1->id, 'push', 'support_ticket_reply'));
            $this->assertTrue($service->isChannelEnabled($this->studentUser1->id, 'push', 'announcement_published'));

            // 23:30 UTC (inside overnight quiet hours before midnight) -> blocked
            Carbon::setTestNow(Carbon::create(2026, 12, 16, 23, 30, 0, 'UTC'));
            $this->assertFalse($service->isChannelEnabled($this->studentUser1->id, 'push', 'announcement_published'));

            // 03:00 UTC (inside overnight quiet hours after midnight) -> blocked
            Carbon::setTestNow(Carbon::create(2026, 12, 17, 3, 0, 0, 'UTC'));
            $this->assertFalse($service->isChannelEnabled($this->studentUser1->id, 'push', 'announcement_published'));
        } finally {
            Carbon::setTestNow();
        }
    }

    public function test_announcements_returns_is_read_and_support_ticket_messages_return_is_staff(): void
    {
        $announcement = Announcement::create([
            'institution_id' => $this->inst->id,
            'author_id' => $this->admin->id,
            'title' => 'Exam Schedule Posted',
            'body' => 'Check your timetable.',
            'priority' => 'normal',
            'status' => 'published',
            'published_at' => now()->subMinute(),
        ]);

        $studentHeaders = $this->authAs($this->studentUser1);

        $this->withHeaders($studentHeaders)->getJson('/api/v1/announcements')
            ->assertOk()
            ->assertJsonPath('data.0.is_read', false);

        $this->withHeaders($studentHeaders)->postJson("/api/v1/announcements/{$announcement->public_id}/read")
            ->assertOk();

        $this->withHeaders($studentHeaders)->getJson('/api/v1/announcements')
            ->assertOk()
            ->assertJsonPath('data.0.is_read', true);

        // Support ticket messages include is_staff flag
        $ticket = SupportTicket::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->studentUser1->id,
            'subject' => 'Cannot access LMS',
            'category' => 'technical',
            'priority' => 'medium',
            'status' => 'open',
        ]);

        SupportTicketMessage::create([
            'support_ticket_id' => $ticket->id,
            'user_id' => $this->studentUser1->id,
            'body' => 'Help me login please.',
        ]);

        SupportTicketMessage::create([
            'support_ticket_id' => $ticket->id,
            'user_id' => $this->supportAgent->id,
            'body' => 'We have reset your LMS session.',
        ]);

        $ticketRes = $this->withHeaders($studentHeaders)
            ->getJson("/api/v1/support-tickets/{$ticket->public_id}")
            ->assertOk();

        $messages = $ticketRes->json('data.messages');
        $this->assertCount(2, $messages);
        $this->assertSame(false, $messages[0]['is_staff']);
        $this->assertSame(true, $messages[1]['is_staff']);
    }
}
