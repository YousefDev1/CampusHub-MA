<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Mail\ExecutiveReportMail;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use Database\Seeders\RolesAndPermissionsSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Mail;
use Illuminate\Support\Str;
use Tests\TestCase;

class ExecutiveCommandsTest extends TestCase
{
    use RefreshDatabase;

    private Institution $institution;

    private Faculty $engFaculty;

    private Faculty $medFaculty;

    private Department $csDept;

    private User $president;

    private User $engDean;

    private User $medDean;

    private User $csHead;

    private Student $student;

    protected function setUp(): void
    {
        parent::setUp();

        $this->seed(RolesAndPermissionsSeeder::class);

        $this->institution = Institution::create([
            'name' => 'Cairo University',
            'code' => 'CU',
            'status' => 'active',
        ]);

        $this->engFaculty = Faculty::create([
            'institution_id' => $this->institution->id,
            'name' => 'Faculty of Engineering',
            'code' => 'ENG',
            'is_active' => true,
        ]);

        $this->medFaculty = Faculty::create([
            'institution_id' => $this->institution->id,
            'name' => 'Faculty of Medicine',
            'code' => 'MED',
            'is_active' => true,
        ]);

        $this->csDept = Department::create([
            'institution_id' => $this->institution->id,
            'faculty_id' => $this->engFaculty->id,
            'name' => 'Computer Engineering',
            'code' => 'CE',
            'is_active' => true,
        ]);

        $this->president = $this->createUserWithRole('president@cu.edu.eg', 'university_admin', 'institution', $this->institution->id);
        $this->engDean = $this->createUserWithRole('eng-dean@cu.edu.eg', 'faculty_admin', 'faculty', $this->engFaculty->id);
        $this->medDean = $this->createUserWithRole('med-dean@cu.edu.eg', 'faculty_admin', 'faculty', $this->medFaculty->id);
        $this->csHead = $this->createUserWithRole('cs-head@cu.edu.eg', 'department_head', 'department', $this->csDept->id);

        $studentUser = User::create([
            'institution_id' => $this->institution->id,
            'name' => 'Test Student',
            'email' => 'student@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
        $this->student = Student::create([
            'institution_id' => $this->institution->id,
            'user_id' => $studentUser->id,
            'student_number' => '2026999',
            'status' => 'active',
        ]);
    }

    public function test_executive_commands_scope_recipients_and_queue_emails(): void
    {
        Mail::fake();

        // Seed SLA breach + security incident + attendance + exam session
        DB::table('complaints')->insert([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'user_id' => $this->student->user_id,
            'is_anonymous' => false,
            'category' => 'academic',
            'subject' => 'Lab issue',
            'description' => 'Projector broken',
            'status' => 'open',
            'created_at' => now()->subHours(72),
            'updated_at' => now()->subHours(72),
        ]);

        DB::table('security_incidents')->insert([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'user_id' => $this->student->user_id,
            'incident_type' => 'refresh_token_reuse',
            'severity' => 'critical',
            'ip_address' => '10.0.0.5',
            'created_at' => now()->subHour(),
        ]);

        $yearId = DB::table('academic_years')->insertGetId([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'name' => '2026-2027',
            'starts_on' => now()->subMonths(2)->toDateString(),
            'ends_on' => now()->addMonths(8)->toDateString(),
            'is_current' => true,
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        $termId = DB::table('terms')->insertGetId([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'academic_year_id' => $yearId,
            'name' => 'Fall 2026',
            'code' => 'FALL26',
            'starts_on' => now()->subMonth()->toDateString(),
            'ends_on' => now()->addMonths(3)->toDateString(),
            'is_current' => true,
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        $courseId = DB::table('courses')->insertGetId([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'department_id' => $this->csDept->id,
            'code' => 'CE101',
            'title' => 'Intro to Systems',
            'credits' => 3.00,
            'is_active' => true,
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        $offeringId = DB::table('course_offerings')->insertGetId([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_id' => $courseId,
            'term_id' => $termId,
            'capacity' => 30,
            'status' => 'open',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        $sectionId = DB::table('course_sections')->insertGetId([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_offering_id' => $offeringId,
            'section_code' => 'S1',
            'capacity' => 30,
            'enrolled_count' => 29,
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        $sessionId = DB::table('class_sessions')->insertGetId([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_section_id' => $sectionId,
            'day_of_week' => 1,
            'starts_at' => '09:00:00',
            'ends_at' => '10:30:00',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        DB::table('enrollments')->insert([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'student_id' => $this->student->id,
            'course_offering_id' => $offeringId,
            'course_section_id' => $sectionId,
            'status' => 'enrolled',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        $attendanceId = DB::table('attendance_records')->insertGetId([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'class_session_id' => $sessionId,
            'student_id' => $this->student->id,
            'status' => 'absent',
            'recorded_at' => now()->subHours(5),
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        DB::table('attendance_excuse_requests')->insert([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'attendance_record_id' => $attendanceId,
            'student_id' => $this->student->id,
            'reason' => 'Medical',
            'status' => 'pending',
            'created_at' => now()->subHours(72),
            'updated_at' => now()->subHours(72),
        ]);

        DB::table('exam_sessions')->insert([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'course_offering_id' => $offeringId,
            'room_id' => null,
            'exam_type' => 'midterm',
            'starts_at' => now()->addDays(2),
            'ends_at' => now()->addDays(2)->addHours(2),
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        DB::table('academic_standing')->insert([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'student_id' => $this->student->id,
            'term_id' => $termId,
            'term_gpa' => 1.500,
            'cumulative_gpa' => 1.750,
            'standing' => 'probation',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        // Run all 16 commands
        $commands = [
            'exec:president-morning-brief',
            'exec:weekly-university-kpi',
            'exec:monthly-financial-summary',
            'exec:security-compliance-digest',
            'exec:sla-breach-escalation',
            'dean:weekly-attendance-risk',
            'dean:grade-amendments-audit',
            'dean:course-drop-waitlist-report',
            'dean:faculty-workload-attendance',
            'dean:complaints-sentiment-summary',
            'dept:academic-standing-alert',
            'dept:exam-readiness-check',
            'dept:pending-excuses-reminder',
            'ops:library-inventory-health',
            'ops:community-moderation-digest',
            'ops:system-capacity-report',
        ];

        foreach ($commands as $command) {
            $this->artisan($command)->assertSuccessful();
        }

        // Verify President received institution-wide reports
        Mail::assertQueued(ExecutiveReportMail::class, function (ExecutiveReportMail $mail): bool {
            return $mail->hasTo($this->president->email)
                && $mail->reportTitle === 'Daily Executive Morning Brief';
        });

        // Verify Engineering Dean received Engineering report, NOT Medicine report
        Mail::assertQueued(ExecutiveReportMail::class, function (ExecutiveReportMail $mail): bool {
            return $mail->hasTo($this->engDean->email)
                && $mail->scopeLabel === 'Faculty of Engineering';
        });

        Mail::assertNotQueued(ExecutiveReportMail::class, function (ExecutiveReportMail $mail): bool {
            return $mail->hasTo($this->engDean->email)
                && $mail->scopeLabel === 'Faculty of Medicine';
        });

        // Verify CS Department Head received department-scoped alerts
        Mail::assertQueued(ExecutiveReportMail::class, function (ExecutiveReportMail $mail): bool {
            return $mail->hasTo($this->csHead->email)
                && $mail->scopeLabel === 'Computer Engineering';
        });

        // Verify in-app notifications were created and idempotency prevents duplicates
        $notifCountBefore = Notification::query()->count();
        $this->assertGreaterThan(0, $notifCountBefore);

        $this->artisan('exec:president-morning-brief')->assertSuccessful();
        $this->assertSame($notifCountBefore, Notification::query()->count());

        // Verify Blade email template renders cleanly without errors
        $renderedHtml = (new ExecutiveReportMail(
            reportTitle: 'Daily Executive Morning Brief',
            institutionName: 'Cairo University',
            scopeLabel: 'Faculty of Engineering',
            metrics: ['24h Attendance' => '95%'],
            sections: [[
                'title' => 'Details',
                'headers' => ['Item', 'Count'],
                'rows' => [['Open Complaints', 1]],
            ]],
            severity: 'warning',
            summaryText: 'Test summary.',
        ))->render();

        $this->assertStringContainsString('Daily Executive Morning Brief', $renderedHtml);
        $this->assertStringContainsString('Faculty of Engineering', $renderedHtml);
    }

    public function test_non_student_override_routes_cron_reports_and_staff_emails_without_affecting_students(): void
    {
        Mail::fake();
        config(['mail.non_student_override_to' => 'khaled.test10203040@gmail.com']);

        $this->artisan('exec:president-morning-brief')->assertSuccessful();

        Mail::assertQueued(ExecutiveReportMail::class, function (ExecutiveReportMail $mail): bool {
            return $mail->hasTo('khaled.test10203040@gmail.com')
                && ! $mail->hasTo($this->president->email)
                && str_contains((string) $mail->intendedRecipient, $this->president->email);
        });

        $rendered = (new ExecutiveReportMail(
            reportTitle: 'Daily Executive Morning Brief',
            institutionName: 'Cairo University',
            scopeLabel: 'Cairo University',
            intendedRecipient: 'president <president@cu.edu.eg>',
        ))->render();
        $this->assertStringContainsString('Routed for: president &lt;president@cu.edu.eg&gt;', $rendered);

        $pushService = app(\App\Modules\Communications\Application\Services\FcmPushService::class);
        $pushService->notifyUser(
            institutionId: $this->institution->id,
            userId: $this->president->id,
            type: 'system.alert',
            title: 'Staff Alert',
            body: 'Check admin action.',
        );
        $pushService->notifyUser(
            institutionId: $this->institution->id,
            userId: $this->student->user_id,
            type: 'system.alert',
            title: 'Student Alert',
            body: 'Check student action.',
        );

        Mail::assertQueued(\App\Mail\UserNotificationMail::class, function (\App\Mail\UserNotificationMail $mail): bool {
            return $mail->notificationTitle === 'Staff Alert'
                && $mail->hasTo('khaled.test10203040@gmail.com');
        });
        Mail::assertQueued(\App\Mail\UserNotificationMail::class, function (\App\Mail\UserNotificationMail $mail): bool {
            return $mail->notificationTitle === 'Student Alert'
                && $mail->hasTo('student@cu.edu.eg');
        });
    }

    private function createUserWithRole(string $email, string $roleSlug, string $scopeType, int $scopeId): User
    {
        $user = User::create([
            'institution_id' => $this->institution->id,
            'name' => Str::before($email, '@'),
            'email' => $email,
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);

        $role = Role::query()->where('slug', $roleSlug)->firstOrFail();

        UserRoleAssignment::create([
            'user_id' => $user->id,
            'role_id' => $role->id,
            'institution_id' => $this->institution->id,
            'scope_type' => $scopeType,
            'scope_id' => $scopeId,
            'is_active' => true,
        ]);

        return $user;
    }
}
