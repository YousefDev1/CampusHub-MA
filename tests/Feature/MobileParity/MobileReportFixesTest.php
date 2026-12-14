<?php

declare(strict_types=1);

namespace Tests\Feature\MobileParity;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Domain\Models\ExamSession;
use App\Modules\AcademicOperations\Domain\Models\AcademicStanding;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Permission;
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
use App\Modules\ServicesSupport\Domain\Models\Complaint;
use App\Modules\ServicesSupport\Domain\Models\Faq;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use App\Shared\Infrastructure\Models\MediaFile;
use Database\Seeders\RolesAndPermissionsSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use phpseclib4\Crypt\RSA;
use Tests\TestCase;

final class MobileReportFixesTest extends TestCase
{
    use RefreshDatabase;

    private Institution $inst;
    private Faculty $faculty;
    private Department $dept;
    private Program $program;
    private AcademicYear $year;
    private Term $term;
    private Room $room;
    private Course $course;
    private CourseOffering $offering;
    private CourseSection $section;

    private User $adminUser;
    private User $staffUser;
    private User $supportUser;
    private User $instructorUser;
    private User $studentUser;
    private User $otherStudentUser;

    private Student $student;
    private Student $otherStudent;

    private string $adminToken;
    private string $staffToken;
    private string $supportToken;
    private string $instructorToken;
    private string $studentToken;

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

        $this->inst = Institution::create(['name' => 'Cairo University', 'code' => 'CU', 'status' => 'active']);
        $this->faculty = Faculty::create(['institution_id' => $this->inst->id, 'name' => 'FCAI', 'code' => 'FCAI']);
        $this->dept = Department::create([
            'institution_id' => $this->inst->id,
            'faculty_id' => $this->faculty->id,
            'name' => 'Computer Science',
            'code' => 'CS',
            'phone' => '+20235674001',
            'email' => 'cs@cu.edu.eg',
            'office_location' => 'Building B, Room 201',
            'head_name' => 'Prof. Sherif Nabil',
        ]);
        $this->program = Program::create([
            'institution_id' => $this->inst->id,
            'department_id' => $this->dept->id,
            'name' => 'B.Sc. Computer Science',
            'code' => 'BSC-CS',
            'degree_type' => 'bachelor',
            'total_credits' => '132.00',
        ]);
        $this->year = AcademicYear::create(['institution_id' => $this->inst->id, 'name' => '2026-2027', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $this->term = Term::create(['institution_id' => $this->inst->id, 'academic_year_id' => $this->year->id, 'name' => 'Fall 2026', 'code' => 'F26', 'starts_on' => '2026-09-01', 'ends_on' => '2027-01-15']);
        $this->room = Room::create(['institution_id' => $this->inst->id, 'building' => 'FCAI', 'code' => 'HALL-101', 'capacity' => 100]);
        $this->course = Course::create(['institution_id' => $this->inst->id, 'department_id' => $this->dept->id, 'code' => 'CS101', 'title' => 'Algorithms', 'credits' => '3.00']);
        $this->offering = CourseOffering::create(['institution_id' => $this->inst->id, 'course_id' => $this->course->id, 'term_id' => $this->term->id, 'capacity' => 30]);
        $this->section = CourseSection::create(['institution_id' => $this->inst->id, 'course_offering_id' => $this->offering->id, 'section_code' => 'S1', 'capacity' => 30]);

        $this->adminUser = $this->makeUser('admin@cu.edu.eg', '269001', 'Admin', 'university_admin');
        $this->staffUser = $this->makeUser('affairs@cu.edu.eg', '269002', 'Affairs', 'student_affairs_staff');
        $this->supportUser = $this->makeUser('support@cu.edu.eg', '269003', 'Support', 'support_agent');
        $this->instructorUser = $this->makeUser('inst@cu.edu.eg', '269004', 'Dr. Tarek', 'instructor');
        $this->studentUser = $this->makeUser('student@cu.edu.eg', '260001', 'Omar Student', 'student');
        $this->otherStudentUser = $this->makeUser('student2@cu.edu.eg', '260002', 'Other Student', 'student');

        $advisorUser = $this->makeUser('advisor@cu.edu.eg', '269005', 'Dr. Hany Advisor', 'academic_advisor');
        $advisorEmp = Employee::create([
            'institution_id' => $this->inst->id,
            'user_id' => $advisorUser->id,
            'employee_number' => 'EMP-ADV-1',
            'title' => 'Academic Advisor',
        ]);

        $this->student = Student::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->studentUser->id,
            'department_id' => $this->dept->id,
            'program_id' => $this->program->id,
            'advisor_employee_id' => $advisorEmp->id,
            'student_number' => '20260001',
            'academic_level' => 'Level 3 (Junior)',
            'total_required_credits' => '132.00',
        ]);
        $this->otherStudent = Student::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->otherStudentUser->id,
            'student_number' => '20260002',
        ]);

        $jwt = app(JwtTokenService::class);
        $this->adminToken = $jwt->issueTokenPair($this->adminUser, null, '127.0.0.1', 'Test')['access_token'];
        $this->staffToken = $jwt->issueTokenPair($this->staffUser, null, '127.0.0.1', 'Test')['access_token'];
        $this->supportToken = $jwt->issueTokenPair($this->supportUser, null, '127.0.0.1', 'Test')['access_token'];
        $this->instructorToken = $jwt->issueTokenPair($this->instructorUser, null, '127.0.0.1', 'Test')['access_token'];
        $this->studentToken = $jwt->issueTokenPair($this->studentUser, null, '127.0.0.1', 'Test')['access_token'];
    }

    private function makeUser(string $email, string $code, string $name, string $roleSlug): User
    {
        $user = User::create([
            'institution_id' => $this->inst->id,
            'user_code' => $code,
            'name' => $name,
            'email' => $email,
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
        $role = Role::where('slug', $roleSlug)->firstOrFail();
        UserRoleAssignment::create([
            'institution_id' => $this->inst->id,
            'user_id' => $user->id,
            'role_id' => $role->id,
            'is_active' => true,
        ]);

        return $user;
    }

    public function test_section_1_missing_endpoints_work_end_to_end(): void
    {
        $cat = ServiceCatalogue::create([
            'institution_id' => $this->inst->id,
            'name' => 'Enrollment Certificate',
            'code' => 'ENROLL_CERT',
            'fee_amount' => 50,
            'is_active' => true,
        ]);

        $media = MediaFile::create([
            'institution_id' => $this->inst->id,
            'uploaded_by' => $this->studentUser->id,
            'disk' => 'local',
            'object_key' => 'test/doc.pdf',
            'original_name' => 'doc.pdf',
            'mime_type' => 'application/pdf',
            'size_bytes' => 512,
            'scan_status' => 'clean',
        ]);

        // 1. Service request with media_ids + eager-loaded service_name/title/notes + staff status update
        $req = $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->postJson('/api/v1/service-requests', [
                'service_catalogue_id' => $cat->public_id,
                'title' => 'Bank Certificate',
                'notes' => 'Needed urgently',
                'media_ids' => [$media->public_id],
            ])
            ->assertStatus(201)
            ->assertJsonPath('data.service_name', 'Enrollment Certificate')
            ->assertJsonPath('data.title', 'Bank Certificate')
            ->assertJsonPath('data.notes', 'Needed urgently')
            ->assertJsonCount(1, 'data.documents');

        $reqId = $req->json('data.id');

        // Student affairs staff can view & update status (role mismatch student_affairs vs student_affairs_staff fixed)
        $this->withHeader('Authorization', "Bearer {$this->staffToken}")
            ->getJson("/api/v1/service-requests/{$reqId}")
            ->assertStatus(200);

        $this->withHeader('Authorization', "Bearer {$this->staffToken}")
            ->patchJson("/api/v1/service-requests/{$reqId}/status", [
                'status' => 'approved',
                'staff_note' => 'Verified and ready for pickup.',
            ])
            ->assertStatus(200)
            ->assertJsonPath('data.status', 'approved')
            ->assertJsonPath('data.staff_note', 'Verified and ready for pickup.');

        // 2. Complaints status update
        $complaint = Complaint::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->studentUser->id,
            'category' => 'facilities',
            'subject' => 'Broken projector',
            'description' => 'Room 101 projector not turning on.',
            'status' => 'open',
        ]);

        $this->withHeader('Authorization', "Bearer {$this->staffToken}")
            ->patchJson("/api/v1/complaints/{$complaint->public_id}/status", [
                'status' => 'resolved',
                'resolution_note' => 'Replaced HDMI cable and bulb.',
            ])
            ->assertStatus(200)
            ->assertJsonPath('data.status', 'resolved')
            ->assertJsonPath('data.resolution_note', 'Replaced HDMI cable and bulb.');

        // 3. Support tickets status update + rating
        $ticket = SupportTicket::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->studentUser->id,
            'category' => 'it',
            'subject' => 'Wi-Fi Login',
            'status' => 'open',
        ]);

        $this->withHeader('Authorization', "Bearer {$this->supportToken}")
            ->patchJson("/api/v1/support-tickets/{$ticket->public_id}/status", [
                'status' => 'resolved',
            ])
            ->assertStatus(200)
            ->assertJsonPath('data.status', 'resolved');

        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->postJson("/api/v1/support-tickets/{$ticket->public_id}/rate", [
                'rating' => 5,
                'feedback' => 'Super fast resolution!',
            ])
            ->assertStatus(200)
            ->assertJsonPath('data.rating', 5)
            ->assertJsonPath('data.feedback', 'Super fast resolution!');

        // 4. Offering roster with student details & attendance summary
        Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student->id,
            'course_offering_id' => $this->offering->id,
            'course_section_id' => $this->section->id,
            'status' => 'enrolled',
        ]);
        $instEmp = Employee::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->instructorUser->id,
            'employee_number' => 'EMP-INST-1',
            'title' => 'Instructor',
        ]);
        $session = ClassSession::create([
            'institution_id' => $this->inst->id,
            'course_section_id' => $this->section->id,
            'room_id' => $this->room->id,
            'instructor_employee_id' => $instEmp->id,
            'day_of_week' => 1,
            'starts_at' => '09:00',
            'ends_at' => '10:30',
        ]);
        AttendanceRecord::create([
            'institution_id' => $this->inst->id,
            'class_session_id' => $session->id,
            'student_id' => $this->student->id,
            'status' => 'present',
            'recorded_at' => now(),
        ]);

        $this->withHeader('Authorization', "Bearer {$this->instructorToken}")
            ->getJson("/api/v1/offerings/{$this->offering->public_id}/roster")
            ->assertStatus(200)
            ->assertJsonPath('data.0.name', 'Omar Student')
            ->assertJsonPath('data.0.university_id', '20260001')
            ->assertJsonPath('data.0.attendance_summary.present', 1)
            ->assertJsonPath('data.0.attendance_summary.attendance_rate', 100);

        // 5. Course sections directory + class-sessions enriched fields
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/course-sections')
            ->assertStatus(200)
            ->assertJsonPath('data.0.course_code', 'CS101')
            ->assertJsonPath('data.0.course_offering_id', $this->offering->public_id)
            ->assertJsonPath('data.0.instructor_name', 'Dr. Tarek');

        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/class-sessions?per_page=100')
            ->assertStatus(200)
            ->assertJsonPath('meta.pagination.per_page', 100)
            ->assertJsonPath('data.0.course_offering_id', $this->offering->public_id)
            ->assertJsonPath('data.0.course_code', 'CS101')
            ->assertJsonPath('data.0.instructor_name', 'Dr. Tarek')
            ->assertJsonPath('data.0.room', 'FCAI - HALL-101');

        // 6. Group post creation + author + is_liked
        $group = SocialGroup::create([
            'institution_id' => $this->inst->id,
            'name' => 'CS Club',
            'slug' => 'cs-club',
            'is_private' => false,
        ]);

        $grpPost = $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->postJson("/api/v1/community/groups/{$group->public_id}/posts", [
                'content' => 'Group discussion post!',
            ])
            ->assertStatus(201)
            ->assertJsonPath('data.author.name', 'Omar Student')
            ->assertJsonPath('data.author.role', 'student')
            ->assertJsonPath('data.is_liked', false);

        $postId = $grpPost->json('data.id');
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->postJson("/api/v1/community/posts/{$postId}/like")
            ->assertStatus(200);
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson("/api/v1/community/posts/{$postId}")
            ->assertStatus(200)
            ->assertJsonPath('data.is_liked', true);

        // 7. Roles permissions update (super_admin only; university_admin must be forbidden)
        $studentRole = Role::where('slug', 'student')->firstOrFail();
        $perm = Permission::firstOrFail();
        $this->withHeader('Authorization', "Bearer {$this->adminToken}")
            ->putJson("/api/v1/roles/{$studentRole->id}/permissions", [
                'permission_ids' => [$perm->id],
            ])
            ->assertStatus(403);

        $superAdminRole = Role::query()->firstOrCreate(['slug' => 'super_admin'], ['name' => 'Super Admin', 'scope_level' => 'global']);
        \App\Modules\Identity\Domain\Models\UserRoleAssignment::query()->firstOrCreate(
            ['user_id' => $this->adminUser->id, 'role_id' => $superAdminRole->id],
            ['institution_id' => $this->inst->id, 'scope_type' => 'global', 'scope_id' => null, 'is_active' => true]
        );
        $this->withHeader('Authorization', "Bearer {$this->adminToken}")
            ->putJson("/api/v1/roles/{$studentRole->id}/permissions", [
                'permission_ids' => [$perm->id],
            ])
            ->assertStatus(200)
            ->assertJsonCount(1, 'data.permissions');

        // 8. Delete notification
        $notif = Notification::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->studentUser->id,
            'type' => 'system',
            'title' => 'Hello',
            'body' => 'World',
            'created_at' => now(),
        ]);
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->deleteJson("/api/v1/notifications/{$notif->public_id}")
            ->assertStatus(200)
            ->assertJsonPath('data.deleted', true);
        $this->assertDatabaseMissing('notifications', ['id' => $notif->id]);

        // 9. FAQ helpful
        $faq = Faq::create([
            'institution_id' => $this->inst->id,
            'category' => 'general',
            'question' => 'How to enroll?',
            'answer' => 'Tap enroll.',
            'is_published' => true,
        ]);
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->postJson("/api/v1/faqs/{$faq->public_id}/helpful", ['is_helpful' => true])
            ->assertStatus(200)
            ->assertJsonPath('data.helpful_count', 1);
    }

    public function test_section_2_and_3_incomplete_responses_scoping_ulids_and_auth_fixes(): void
    {
        // 1. Academic profile on /auth/me and /me/academic-profile
        $enr = Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student->id,
            'course_offering_id' => $this->offering->id,
            'status' => 'completed',
        ]);
        $scheme = GradingScheme::create(['institution_id' => $this->inst->id, 'name' => 'Std', 'scale_json' => ['A' => 90]]);
        StudentCourseGrade::create([
            'institution_id' => $this->inst->id,
            'enrollment_id' => $enr->id,
            'grading_scheme_id' => $scheme->id,
            'total_score' => 95,
            'letter_grade' => 'A',
            'grade_points' => 4.0,
            'status' => 'published',
        ]);
        AcademicStanding::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student->id,
            'term_id' => $this->term->id,
            'term_gpa' => '3.850',
            'cumulative_gpa' => '3.850',
            'standing' => 'honors',
        ]);

        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/auth/me')
            ->assertStatus(200)
            ->assertJsonPath('data.university_id', '20260001')
            ->assertJsonPath('data.academic_level', 'Level 3 (Junior)')
            ->assertJsonPath('data.gpa', 3.85)
            ->assertJsonPath('data.completed_credits', 3)
            ->assertJsonPath('data.total_required_credits', 132)
            ->assertJsonPath('data.advisor_name', 'Dr. Hany Advisor')
            ->assertJsonPath('data.faculty_name', 'FCAI')
            ->assertJsonPath('data.department_name', 'Computer Science');

        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/me/academic-profile')
            ->assertStatus(200)
            ->assertJsonPath('data.gpa', 3.85)
            ->assertJsonPath('data.advisor_name', 'Dr. Hany Advisor');

        // 2. Department contacts
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/departments/contacts')
            ->assertStatus(200)
            ->assertJsonPath('data.0.phone', '+20235674001')
            ->assertJsonPath('data.0.email', 'cs@cu.edu.eg')
            ->assertJsonPath('data.0.office_location', 'Building B, Room 201')
            ->assertJsonPath('data.0.head_name', 'Prof. Sherif Nabil');

        // 3. Event registration flags + /me/events + attendees
        $event = Event::create([
            'institution_id' => $this->inst->id,
            'title' => 'Tech Summit',
            'starts_at' => now()->addDays(3),
            'ends_at' => now()->addDays(4),
            'capacity' => 50,
            'registered_count' => 0,
        ]);

        $regRes = $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->postJson("/api/v1/events/{$event->public_id}/register")
            ->assertStatus(201);
        $regId = $regRes->json('data.id');

        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/events')
            ->assertStatus(200)
            ->assertJsonPath('data.0.is_registered', true)
            ->assertJsonPath('data.0.my_registration_id', $regId)
            ->assertJsonPath('data.0.is_checked_in', false);

        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/me/events')
            ->assertStatus(200)
            ->assertJsonCount(1, 'data');

        $this->withHeader('Authorization', "Bearer {$this->staffToken}")
            ->postJson("/api/v1/events/{$event->public_id}/check-in", ['qr_code' => $regId])
            ->assertStatus(200)
            ->assertJsonPath('data.is_checked_in', true);

        $this->withHeader('Authorization', "Bearer {$this->staffToken}")
            ->getJson("/api/v1/events/{$event->public_id}/attendees")
            ->assertStatus(200)
            ->assertJsonPath('data.0.name', 'Omar Student')
            ->assertJsonPath('data.0.is_checked_in', true);

        // 4. Student scoping & per_page=100 on enrollments & exam-sessions
        Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->otherStudent->id,
            'course_offering_id' => $this->offering->id,
            'status' => 'enrolled',
        ]);
        ExamSession::create([
            'institution_id' => $this->inst->id,
            'course_offering_id' => $this->offering->id,
            'room_id' => $this->room->id,
            'exam_type' => 'final',
            'starts_at' => now()->addDays(10),
            'ends_at' => now()->addDays(10)->addHours(2),
        ]);

        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/enrollments?per_page=100')
            ->assertStatus(200)
            ->assertJsonPath('meta.pagination.per_page', 100)
            ->assertJsonCount(1, 'data');

        // 5. ULID acceptance in POST FormRequests (departments, courses, offerings, enrollments)
        $deptRes = $this->withHeader('Authorization', "Bearer {$this->adminToken}")
            ->postJson('/api/v1/departments', [
                'institution_id' => $this->inst->public_id,
                'faculty_id' => $this->faculty->public_id,
                'name' => 'Data Science',
                'code' => 'DS',
            ])->assertStatus(201);

        $courseRes = $this->withHeader('Authorization', "Bearer {$this->adminToken}")
            ->postJson('/api/v1/courses', [
                'institution_id' => $this->inst->public_id,
                'department_id' => $deptRes->json('data.id'),
                'code' => 'DS101',
                'title' => 'Intro to DS',
                'credits' => 3,
            ])->assertStatus(201);

        $offRes = $this->withHeader('Authorization', "Bearer {$this->adminToken}")
            ->postJson('/api/v1/offerings', [
                'institution_id' => $this->inst->public_id,
                'course_id' => $courseRes->json('data.id'),
                'term_id' => $this->term->public_id,
                'capacity' => 40,
            ])->assertStatus(201);

        $this->withHeaders([
            'Authorization' => "Bearer {$this->studentToken}",
            'Idempotency-Key' => (string) Str::ulid(),
        ])->postJson('/api/v1/enrollments', [
            'student_id' => $this->student->public_id,
            'course_offering_id' => $offRes->json('data.id'),
        ])->assertStatus(201);

        // 6. Refresh with invalid token returns 401 (never 500)
        $this->postJson('/api/v1/auth/refresh', ['refresh_token' => 'bad_token_without_dot'])
            ->assertStatus(401)
            ->assertJsonPath('error.code', 'UNAUTHENTICATED');
        $this->postJson('/api/v1/auth/refresh', ['refresh_token' => '01JNOTFOUND000000000000000.invalidsecret'])
            ->assertStatus(401)
            ->assertJsonPath('error.code', 'UNAUTHENTICATED');

        // 7. Login accepts email OR user_code AND enforces 2FA challenge when enabled
        $this->postJson('/api/v1/auth/login', [
            'email' => 'student@cu.edu.eg',
            'password' => 'Secret123!',
        ])->assertStatus(200)->assertJsonStructure(['data' => ['access_token', 'refresh_token']]);

        $this->studentUser->forceFill([
            'two_factor_enabled' => true,
            'two_factor_secret' => 'JBSWY3DPEHPK3PXP',
        ])->save();

        $challenge = $this->postJson('/api/v1/auth/login', [
            'identifier' => '260001',
            'password' => 'Secret123!',
        ])
            ->assertStatus(200)
            ->assertJsonPath('data.two_factor_required', true)
            ->assertJsonStructure(['data' => ['two_factor_required', 'challenge_token', 'temp_token', 'user_id']]);

        $totp = $this->computeTotp('JBSWY3DPEHPK3PXP');
        $this->postJson('/api/v1/auth/2fa/login', [
            'challenge_token' => $challenge->json('data.challenge_token'),
            'code' => $totp,
        ])
            ->assertStatus(200)
            ->assertJsonStructure(['data' => ['access_token', 'refresh_token', 'user']]);
    }

    public function test_email_notifications_are_sent_and_respect_user_preferences(): void
    {
        \Illuminate\Support\Facades\Mail::fake();

        $cat = ServiceCatalogue::create([
            'institution_id' => $this->inst->id,
            'name' => 'Transcript',
            'code' => 'TR_EMAIL',
            'fee_amount' => 10,
            'is_active' => true,
        ]);

        $req = $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->postJson('/api/v1/service-requests', [
                'service_catalogue_id' => $cat->public_id,
            ])->assertStatus(201);

        $this->withHeader('Authorization', "Bearer {$this->staffToken}")
            ->patchJson('/api/v1/service-requests/'.$req->json('data.id').'/status', [
                'status' => 'approved',
            ])->assertStatus(200);

        \Illuminate\Support\Facades\Mail::assertQueued(\App\Mail\UserNotificationMail::class, function ($mail): bool {
            return $mail->hasTo('student@cu.edu.eg')
                && $mail->notificationType === 'service_request_status';
        });

        $this->assertDatabaseHas('notification_deliveries', [
            'channel' => 'email',
            'status' => 'sent',
        ]);

        // Disable email preference for service_request_status
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->putJson('/api/v1/notifications/preferences', [
                'channel' => 'email',
                'category' => 'service_request_status',
                'is_enabled' => false,
            ])->assertStatus(200);

        \Illuminate\Support\Facades\Mail::fake();

        $this->withHeader('Authorization', "Bearer {$this->staffToken}")
            ->patchJson('/api/v1/service-requests/'.$req->json('data.id').'/status', [
                'status' => 'completed',
            ])->assertStatus(200);

        \Illuminate\Support\Facades\Mail::assertNothingSent();
        $this->assertDatabaseHas('notification_deliveries', [
            'channel' => 'email',
            'status' => 'skipped',
        ]);
    }

    private function computeTotp(string $base32Secret): string
    {
        $alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
        $bits = '';
        $binary = '';
        foreach (str_split(strtoupper($base32Secret)) as $ch) {
            $pos = strpos($alphabet, $ch);
            $bits .= str_pad(decbin($pos), 5, '0', STR_PAD_LEFT);
            while (strlen($bits) >= 8) {
                $binary .= chr((int) bindec(substr($bits, 0, 8)));
                $bits = substr($bits, 8);
            }
        }
        $counter = pack('N*', 0) . pack('N*', (int) floor(time() / 30));
        $hash = hash_hmac('sha1', $counter, $binary, true);
        $offset = ord($hash[19]) & 0x0F;
        $code = (
            ((ord($hash[$offset]) & 0x7F) << 24) |
            ((ord($hash[$offset + 1]) & 0xFF) << 16) |
            ((ord($hash[$offset + 2]) & 0xFF) << 8) |
            (ord($hash[$offset + 3]) & 0xFF)
        ) % 1000000;

        return str_pad((string) $code, 6, '0', STR_PAD_LEFT);
    }
}
