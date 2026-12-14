<?php

declare(strict_types=1);

namespace Tests\Feature\MobileParity;

use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseInstructor;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookCopy;
use App\Modules\Library\Domain\Models\BookLoan;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Term;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

class FullRouteAuditParityTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private Institution $inst;
    private User $user;
    private Student $student;
    private string $token;
    private Course $course;
    private CourseOffering $offering;

    protected function setUp(): void
    {
        parent::setUp();

        $this->inst = Institution::create(['name' => 'Audit Uni', 'code' => 'AUD', 'slug' => 'aud', 'status' => 'active']);
        $faculty = Faculty::create(['institution_id' => $this->inst->id, 'name' => 'Engineering', 'code' => 'ENG']);
        $dept = Department::create(['institution_id' => $this->inst->id, 'faculty_id' => $faculty->id, 'name' => 'CS', 'code' => 'CS']);
        $year = AcademicYear::create(['institution_id' => $this->inst->id, 'name' => '2026-2027', 'starts_on' => '2026-09-01', 'ends_on' => '2027-06-30']);
        $term = Term::create(['institution_id' => $this->inst->id, 'academic_year_id' => $year->id, 'name' => 'Fall', 'code' => 'F26', 'starts_on' => '2026-09-01', 'ends_on' => '2027-01-15']);
        $this->course = Course::create(['institution_id' => $this->inst->id, 'department_id' => $dept->id, 'code' => 'CS101', 'title' => 'Algorithms', 'credits' => '3.00']);
        $this->offering = CourseOffering::create(['institution_id' => $this->inst->id, 'course_id' => $this->course->id, 'term_id' => $term->id, 'capacity' => 30]);

        $this->user = User::create([
            'institution_id' => $this->inst->id,
            'name' => 'Audit User',
            'email' => 'audit@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
        $this->student = Student::create(['institution_id' => $this->inst->id, 'user_id' => $this->user->id, 'student_number' => 'AUD001']);
        $this->token = app(JwtTokenService::class)->issueTokenPair($this->user, null, '127.0.0.1', 'AuditTest')['access_token'];
    }

    private function auth(): array
    {
        return ['Authorization' => "Bearer {$this->token}"];
    }

    public function test_course_materials_media_and_search_work_end_to_end(): void
    {
        $this->grantRole($this->user, 'instructor');
        $section = CourseSection::create([
            'institution_id' => $this->inst->id,
            'course_offering_id' => $this->offering->id,
            'section_code' => 'S1',
            'capacity' => 30,
        ]);
        $employee = Employee::create([
            'institution_id' => $this->inst->id,
            'user_id' => $this->user->id,
            'employee_number' => 'EMP-AUD-1',
            'title' => 'Lecturer',
            'status' => 'active',
        ]);
        CourseInstructor::create([
            'course_section_id' => $section->id,
            'employee_id' => $employee->id,
            'role' => 'primary',
        ]);
        // Media init + direct upload fallback + confirm + download-url
        $init = $this->withHeaders($this->auth())->postJson('/api/v1/media/upload-init', [
            'filename' => 'notes.pdf',
            'mime_type' => 'application/pdf',
            'size_bytes' => 1024,
            'category' => 'assignment_submission',
        ])->assertStatus(201);

        $mediaId = $init->json('data.id');
        $this->call('PUT', "/api/v1/media/{$mediaId}/upload", [], [], [], [
            'HTTP_AUTHORIZATION' => "Bearer {$this->token}",
            'HTTP_ACCEPT' => 'application/json',
        ], 'PDF_BYTES')
            ->assertStatus(200);
        $this->withHeaders($this->auth())->postJson('/api/v1/media/confirm', ['media_public_id' => $mediaId])
            ->assertStatus(200);
        $this->withHeaders($this->auth())->postJson("/api/v1/media/{$mediaId}/download-url")
            ->assertStatus(200)
            ->assertJsonStructure(['data' => ['download_url']]);

        // Course materials create, list, download, delete
        $mat = $this->withHeaders($this->auth())->postJson("/api/v1/courses/{$this->course->public_id}/materials", [
            'title' => 'Week 1 Slides',
            'media_file_id' => $mediaId,
        ])->assertStatus(201);
        $matId = $mat->json('data.id');

        $this->withHeaders($this->auth())->getJson("/api/v1/courses/{$this->course->public_id}/materials")
            ->assertStatus(200)
            ->assertJsonCount(1, 'data');

        $this->withHeaders($this->auth())->getJson("/api/v1/courses/{$this->course->public_id}/materials/{$matId}/download")
            ->assertStatus(200)
            ->assertJsonStructure(['data' => ['download_url']]);

        $this->withHeaders($this->auth())->deleteJson("/api/v1/courses/{$this->course->public_id}/materials/{$matId}")
            ->assertStatus(200);

        // Search returns real DB course
        $this->withHeaders($this->auth())->getJson('/api/v1/search?q=Algorithms')
            ->assertStatus(200)
            ->assertJsonPath('data.results.0.title', 'Algorithms');
    }

    public function test_platform_settings_sync_grades_and_totp_2fa(): void
    {
        $this->grantRole($this->user);
        // System settings write & read
        $this->withHeaders($this->auth())->putJson('/api/v1/system-settings/maintenance_mode', [
            'value' => ['enabled' => false, 'banner' => 'OK'],
            'is_public' => true,
        ])->assertStatus(200)->assertJsonPath('data.key', 'maintenance_mode');

        $this->getJson('/api/v1/platform/settings')
            ->assertStatus(200)
            ->assertJsonCount(1, 'data');

        // Gradebook filter by course_offering_id & batch publish
        $enrollment = Enrollment::create([
            'institution_id' => $this->inst->id,
            'student_id' => $this->student->id,
            'course_offering_id' => $this->offering->id,
            'status' => 'enrolled',
        ]);
        $scheme = GradingScheme::create(['institution_id' => $this->inst->id, 'name' => 'Std', 'scale_json' => ['A' => 90], 'is_default' => true]);
        $grade = StudentCourseGrade::create([
            'institution_id' => $this->inst->id,
            'enrollment_id' => $enrollment->id,
            'grading_scheme_id' => $scheme->id,
            'total_score' => 91.5,
            'letter_grade' => 'A',
            'status' => 'draft',
        ]);

        $this->withHeaders($this->auth())->getJson("/api/v1/grades?course_offering_id={$this->offering->id}&student_id={$this->student->id}")
            ->assertStatus(200)
            ->assertJsonPath('data.0.numeric_score', 91.5);

        $this->withHeaders($this->auth())->postJson('/api/v1/grades/batch', [
            'course_offering_id' => $this->offering->public_id,
            'status' => 'published',
        ])->assertStatus(200)->assertJsonPath('data.updated_count', 1);

        // TOTP 2FA real verification check
        $setup = $this->withHeaders($this->auth())->postJson('/api/v1/auth/2fa')->assertStatus(200);
        $secret = $setup->json('data.secret');
        $this->withHeaders($this->auth())->postJson('/api/v1/auth/2fa/verify', ['code' => '000000'])
            ->assertStatus(422);
        $validCode = $this->computeTotp($secret);
        $this->withHeaders($this->auth())->postJson('/api/v1/auth/2fa/verify', ['code' => $validCode])
            ->assertStatus(200)
            ->assertJsonPath('data.two_factor_enabled', true);

        // Sync delta returns updated entities cleanly
        $this->withHeaders($this->auth())->getJson('/api/v1/sync/delta')
            ->assertStatus(200)
            ->assertJsonStructure(['data' => ['entities' => ['enrollments', 'timetable_events', 'announcements', 'notifications']]]);
    }

    public function test_services_complaints_tickets_events_library_community_and_finance(): void
    {
        // Complaints persisted with user_id & listed back
        $this->withHeaders($this->auth())->postJson('/api/v1/complaints', [
            'category' => 'facilities',
            'subject' => 'AC issue',
            'description' => 'Lab 2 AC broken',
        ])->assertStatus(201);
        $this->withHeaders($this->auth())->getJson('/api/v1/complaints')
            ->assertStatus(200)
            ->assertJsonCount(1, 'data');

        // Support tickets store + show thread
        $ticket = $this->withHeaders($this->auth())->postJson('/api/v1/support-tickets', [
            'category' => 'it',
            'subject' => 'Portal login',
            'description' => 'Cannot view transcript',
        ])->assertStatus(201)->assertJsonPath('data.category', 'it');

        $ticketId = $ticket->json('data.id');
        $this->withHeaders($this->auth())->postJson("/api/v1/support-tickets/{$ticketId}/reply", ['body' => 'Thanks, checking now'])
            ->assertStatus(201);
        $this->withHeaders($this->auth())->getJson("/api/v1/support-tickets/{$ticketId}")
            ->assertStatus(200)
            ->assertJsonCount(2, 'data.messages');

        // Service Request /requests/{id} update & show
        $cat = ServiceCatalogue::create(['institution_id' => $this->inst->id, 'name' => 'ID Card', 'code' => 'IDC', 'fee_amount' => 10]);
        $req = $this->withHeaders($this->auth())->postJson('/api/v1/requests', [
            'service_catalogue_id' => $cat->public_id,
            'payload' => ['reason' => 'Lost'],
        ])->assertStatus(201);
        $reqId = $req->json('data.id');
        $this->withHeaders($this->auth())->patchJson("/api/v1/requests/{$reqId}", ['payload' => ['campus' => 'Main']])
            ->assertStatus(200)
            ->assertJsonPath('data.payload.campus', 'Main');

        // Event checkIn with student_id + persisted feedback + cancelRegistration
        $event = Event::create(['institution_id' => $this->inst->id, 'title' => 'Career Fair', 'starts_at' => now()->addDay(), 'ends_at' => now()->addDays(2), 'capacity' => 50, 'registered_count' => 0]);
        $this->withHeaders($this->auth())->postJson("/api/v1/events/{$event->public_id}/register")->assertStatus(201);
        $this->withHeaders($this->auth())->postJson("/api/v1/events/{$event->public_id}/check-in", ['student_id' => $this->student->id])
            ->assertStatus(200);
        $this->assertDatabaseHas('event_registrations', ['event_id' => $event->id, 'user_id' => $this->user->id, 'status' => 'attended']);
        $this->withHeaders($this->auth())->postJson("/api/v1/events/{$event->public_id}/feedback", ['rating' => 5, 'comment' => 'Great'])
            ->assertStatus(200);
        $this->assertDatabaseHas('event_feedback', ['event_id' => $event->id, 'user_id' => $this->user->id, 'rating' => 5]);

        // Library returns without param + reservations persisted + cancel
        $book = Book::create(['institution_id' => $this->inst->id, 'title' => 'DDD', 'total_copies' => 1, 'available_copies' => 0]);
        $copy = BookCopy::create(['institution_id' => $this->inst->id, 'book_id' => $book->id, 'barcode' => 'B1', 'status' => 'borrowed']);
        $loan = BookLoan::create(['institution_id' => $this->inst->id, 'book_copy_id' => $copy->id, 'user_id' => $this->user->id, 'borrowed_at' => now()->subDay(), 'due_at' => now()->addWeek(), 'status' => 'active']);
        $this->withHeaders($this->auth())->postJson('/api/v1/library/returns', ['loan_id' => $loan->public_id])
            ->assertStatus(200);
        $this->assertSame(1, $book->fresh()->available_copies);

        $res = $this->withHeaders($this->auth())->postJson('/api/v1/library/reservations', ['book_id' => $book->public_id])
            ->assertStatus(201);
        $this->withHeaders($this->auth())->getJson('/api/v1/library/reservations')->assertStatus(200);
        $this->withHeaders($this->auth())->deleteJson('/api/v1/library/reservations/'.$res->json('data.id'))->assertStatus(200);

        // Community posts content non-null + save + group join/leave/posts
        $grp = SocialGroup::create(['institution_id' => $this->inst->id, 'name' => 'Tech', 'slug' => 'tech-1']);
        $post = SocialPost::create(['institution_id' => $this->inst->id, 'social_group_id' => $grp->id, 'author_id' => $this->user->id, 'body' => 'Hello Group']);
        $this->withHeaders($this->auth())->getJson('/api/v1/community/posts')
            ->assertStatus(200)
            ->assertJsonPath('data.0.content', 'Hello Group');
        $this->withHeaders($this->auth())->postJson("/api/v1/community/posts/{$post->public_id}/save")->assertStatus(200)->assertJsonPath('data.saved', true);
        $this->withHeaders($this->auth())->getJson('/api/v1/community/saved')->assertStatus(200)->assertJsonCount(1, 'data');
        $this->withHeaders($this->auth())->postJson("/api/v1/community/groups/{$grp->public_id}/join")->assertStatus(200);
        $this->withHeaders($this->auth())->getJson("/api/v1/community/groups/{$grp->public_id}/posts")->assertStatus(200)->assertJsonCount(1, 'data');

        // Finance refund & assessments formatting
        $fee = FeeType::create(['institution_id' => $this->inst->id, 'code' => 'LAB', 'name' => 'Lab Fee', 'default_amount' => 100]);
        $ass = StudentFeeAssessment::create(['institution_id' => $this->inst->id, 'student_id' => $this->student->id, 'fee_type_id' => $fee->id, 'total_amount' => 100, 'paid_amount' => 100, 'currency' => 'EGP', 'status' => 'paid']);
        $pi = PaymentIntent::create(['institution_id' => $this->inst->id, 'user_id' => $this->user->id, 'assessment_id' => $ass->id, 'provider' => 'stripe', 'provider_intent_id' => 'pi_test_1', 'amount' => 100, 'currency' => 'EGP', 'status' => 'succeeded', 'idempotency_key' => 'k1']);
        $tx = PaymentTransaction::create(['institution_id' => $this->inst->id, 'payment_intent_id' => $pi->id, 'provider_transaction_id' => 'ch_test_1', 'amount' => 100, 'currency' => 'EGP', 'type' => 'charge', 'status' => 'succeeded', 'created_at' => now()]);

        $this->withHeaders($this->auth())->getJson('/api/v1/finance/assessments')
            ->assertStatus(200)
            ->assertJsonPath('data.0.total_amount_cents', 10000);

        $this->withHeaders($this->auth())->postJson('/api/v1/finance/refunds', [
            'payment_transaction_id' => $tx->public_id,
            'amount' => 50,
            'reason' => 'Duplicate fee',
        ])->assertStatus(201);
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
