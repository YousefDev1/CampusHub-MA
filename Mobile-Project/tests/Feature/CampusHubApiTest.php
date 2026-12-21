<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use Database\Seeders\DatabaseSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

class CampusHubApiTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(DatabaseSeeder::class);
    }

    private function loginAs(string $email, string $password = 'Password123!'): string
    {
        $response = $this->postJson('/api/v1/auth/login', [
            'email' => $email,
            'password' => $password,
        ]);

        $response->assertOk()->assertJsonPath('data.token_type', 'Bearer');

        return (string) $response->json('data.access_token');
    }

    public function test_member1_register_login_profile_and_role_access(): void
    {
        $reg = $this->postJson('/api/v1/auth/register', [
            'name' => 'New Student',
            'email' => 'newstudent@sgu.edu.eg',
            'password' => 'Password123!',
            'password_confirmation' => 'Password123!',
        ]);
        $reg->assertCreated()->assertJsonPath('data.user.email', 'newstudent@sgu.edu.eg');

        $token = (string) $reg->json('data.access_token');

        $this->withToken($token)
            ->getJson('/api/v1/users/me')
            ->assertOk()
            ->assertJsonPath('data.email', 'newstudent@sgu.edu.eg');

        $this->withToken($token)
            ->putJson('/api/v1/users/me', [
                'phone' => '+201001234567',
                'bio' => 'CS Student',
            ])
            ->assertOk()
            ->assertJsonPath('data.phone', '+201001234567')
            ->assertJsonPath('data.bio', 'CS Student');

        // Student cannot access admin routes
        $this->withToken($token)
            ->getJson('/api/v1/admin/users')
            ->assertForbidden();

        // Logout
        $this->withToken($token)
            ->postJson('/api/v1/auth/logout')
            ->assertNoContent();
    }

    public function test_member2_announcements_crud_filter_and_notifications(): void
    {
        $instructorToken = $this->loginAs('instructor@sgu.edu.eg');
        $studentToken = $this->loginAs('student@sgu.edu.eg');
        $offering = CourseOffering::query()->firstOrFail();

        $created = $this->withToken($instructorToken)
            ->postJson('/api/v1/announcements', [
                'title' => 'Midterm Schedule',
                'body' => 'Midterms start next week.',
                'priority' => 'high',
                'course_offering_id' => $offering->id,
            ]);
        $created->assertCreated();
        $annId = (string) $created->json('data.id');

        $this->withToken($instructorToken)
            ->putJson("/api/v1/announcements/{$annId}", [
                'title' => 'Updated Midterm Schedule',
            ])
            ->assertOk()
            ->assertJsonPath('data.title', 'Updated Midterm Schedule');

        $this->withToken($instructorToken)
            ->postJson("/api/v1/announcements/{$annId}/publish")
            ->assertOk()
            ->assertJsonPath('data.status', 'published');

        $this->withToken($studentToken)
            ->getJson('/api/v1/announcements?courseId='.$offering->public_id)
            ->assertOk();

        $this->withToken($studentToken)
            ->postJson("/api/v1/announcements/{$annId}/read")
            ->assertOk();

        // Editing a published announcement dispatches a fresh notification immediately
        $this->withToken($instructorToken)
            ->putJson("/api/v1/announcements/{$annId}", [
                'title' => 'Final Midterm Schedule',
                'body' => 'Updated exam room to H102.',
            ])
            ->assertOk()
            ->assertJsonPath('data.title', 'Final Midterm Schedule');

        $notifRes = $this->withToken($studentToken)
            ->getJson('/api/v1/notifications')
            ->assertOk();
        $notifTitles = collect($notifRes->json('data'))->pluck('title')->all();
        $this->assertContains('Updated: Final Midterm Schedule', $notifTitles);

        $this->withToken($instructorToken)
            ->deleteJson("/api/v1/announcements/{$annId}")
            ->assertOk();
    }

    public function test_member3_timetable_and_events_rsvp(): void
    {
        $studentToken = $this->loginAs('student@sgu.edu.eg');
        $adminToken = $this->loginAs('admin@sgu.edu.eg');

        $this->withToken($studentToken)
            ->getJson('/api/v1/timetable')
            ->assertOk();

        $created = $this->withToken($adminToken)
            ->postJson('/api/v1/events', [
                'title' => 'AI Workshop',
                'description' => 'Hands-on AI workshop.',
                'location' => 'Hall B',
                'capacity' => 50,
                'starts_at' => now()->addDays(5)->toIso8601String(),
                'ends_at' => now()->addDays(5)->addHours(2)->toIso8601String(),
            ]);
        $created->assertCreated();
        $eventId = (string) $created->json('data.id');

        $this->withToken($studentToken)
            ->postJson("/api/v1/events/{$eventId}/rsvp", ['status' => 'going'])
            ->assertCreated();

        $this->withToken($studentToken)
            ->postJson("/api/v1/events/{$eventId}/rsvp", ['status' => 'not_going'])
            ->assertOk()
            ->assertJsonPath('data.status', 'not_going');

        $this->withToken($adminToken)
            ->deleteJson("/api/v1/events/{$eventId}")
            ->assertOk();
    }

    public function test_member4_courses_materials_and_search(): void
    {
        $studentToken = $this->loginAs('student@sgu.edu.eg');
        $instructorToken = $this->loginAs('instructor@sgu.edu.eg');
        $course = Course::query()->where('code', 'CS101')->firstOrFail();

        $this->withToken($studentToken)
            ->getJson('/api/v1/courses?q=CS101')
            ->assertOk();

        $this->withToken($studentToken)
            ->getJson("/api/v1/courses/{$course->public_id}/materials")
            ->assertOk();

        $this->withToken($instructorToken)
            ->postJson("/api/v1/courses/{$course->public_id}/materials", [
                'title' => 'Empty Material',
            ])
            ->assertStatus(422);

        $mat = $this->withToken($instructorToken)
            ->postJson("/api/v1/courses/{$course->public_id}/materials", [
                'title' => 'Week 2 Slides',
                'external_url' => 'https://example.edu/cs101/week2.pdf',
                'is_published' => true,
            ]);
        $mat->assertCreated();
        $matId = (string) $mat->json('data.id');

        $this->withToken($instructorToken)
            ->deleteJson("/api/v1/courses/{$course->public_id}/materials/{$matId}")
            ->assertOk();

        $this->withToken($studentToken)
            ->getJson('/api/v1/search?q=CS101')
            ->assertOk();
    }

    public function test_member5_grades_and_admin_management(): void
    {
        $studentToken = $this->loginAs('student@sgu.edu.eg');
        $instructorToken = $this->loginAs('instructor@sgu.edu.eg');
        $adminToken = $this->loginAs('admin@sgu.edu.eg');

        $this->withToken($studentToken)
            ->getJson('/api/v1/grades')
            ->assertOk();

        $this->withToken($instructorToken)
            ->getJson('/api/v1/grades')
            ->assertOk();

        $this->withToken($adminToken)
            ->getJson('/api/v1/admin/dashboard')
            ->assertOk()
            ->assertJsonStructure(['data' => ['users_count', 'courses_count', 'enrollments_count', 'announcements_count', 'events_count']]);

        $this->withToken($adminToken)
            ->getJson('/api/v1/admin/analytics')
            ->assertOk()
            ->assertJsonStructure(['data' => ['total_users', 'total_courses', 'total_enrollments', 'announcements_published', 'events_total']]);

        $this->withToken($adminToken)
            ->getJson('/api/v1/admin/users')
            ->assertOk();

        $this->withToken($adminToken)
            ->getJson('/api/v1/admin/courses')
            ->assertOk();
    }

    public function test_out_of_scope_endpoints_are_permanently_removed(): void
    {
        $adminToken = $this->loginAs('admin@sgu.edu.eg');

        $removedEndpoints = [
            '/api/v1/community/posts',
            '/api/v1/library/books',
            '/api/v1/finance/assessments',
            '/api/v1/conversations',
            '/api/v1/assignments',
            '/api/v1/attendance',
            '/api/v1/support-tickets',
            '/api/v1/complaints',
            '/api/v1/faqs',
            '/api/v1/service-requests',
            '/api/v1/exam-sessions',
            '/api/v1/audit-logs',
            '/api/v1/security/incidents',
            '/api/v1/auth/2fa',
            '/api/v1/me/transcript',
        ];

        foreach ($removedEndpoints as $endpoint) {
            $this->withToken($adminToken)
                ->getJson($endpoint)
                ->assertNotFound();
        }
    }

    public function test_faculty_isolation_for_student_courses_announcements_and_timetable(): void
    {
        $studentToken = $this->loginAs('student@sgu.edu.eg');

        $coursesRes = $this->withToken($studentToken)
            ->getJson('/api/v1/courses?per_page=50')
            ->assertOk();
        $courseCodes = collect($coursesRes->json('data'))->pluck('code')->all();
        $this->assertContains('CS101', $courseCodes);
        $this->assertNotContains('MED101', $courseCodes);
        $this->assertNotContains('PH101', $courseCodes);
        $this->assertNotContains('CE101', $courseCodes);

        $annRes = $this->withToken($studentToken)
            ->getJson('/api/v1/announcements?per_page=50')
            ->assertOk();
        $annTitles = collect($annRes->json('data'))->pluck('title')->all();
        $this->assertContains('FCAI Project Showcase Registration Open', $annTitles);
        $this->assertNotContains('Medical Clinical Rotation Schedule', $annTitles);
        $this->assertNotContains('Engineering Lab Safety Briefing', $annTitles);
    }

    public function test_admin_course_archive_restore_and_user_public_id_enrollment(): void
    {
        $adminToken = $this->loginAs('admin@sgu.edu.eg');

        $deptId = \App\Modules\Organization\Domain\Models\Department::query()->where('code', 'CS')->value('public_id');
        $createdCourse = $this->withToken($adminToken)
            ->postJson('/api/v1/admin/courses', [
                'department_id' => $deptId,
                'code' => 'CS499',
                'title' => 'Senior Capstone',
                'credits' => 3,
            ])
            ->assertCreated();
        $coursePublicId = (string) $createdCourse->json('data.id');
        $this->assertNotEmpty($createdCourse->json('data.primary_offering_id'));

        $studentUser = \App\Modules\Identity\Domain\Models\User::query()->where('email', 'student@sgu.edu.eg')->firstOrFail();

        // Enrolling using user's public_id (as well as course public_id) resolves cleanly without integer validation failure
        $enr = $this->withToken($adminToken)
            ->postJson('/api/v1/admin/enrollments', [
                'student_id' => $studentUser->public_id,
                'course_offering_id' => $coursePublicId,
            ])
            ->assertCreated();
        $enrId = (string) $enr->json('data.id');

        $this->withToken($adminToken)->deleteJson("/api/v1/admin/enrollments/{$enrId}")->assertOk();

        // Soft delete & restore flow
        $this->withToken($adminToken)->deleteJson("/api/v1/admin/courses/{$coursePublicId}")->assertOk();

        $archivedRes = $this->withToken($adminToken)
            ->getJson('/api/v1/admin/courses?archived=1')
            ->assertOk();
        $this->assertContains('CS499', collect($archivedRes->json('data'))->pluck('code')->all());

        $this->withToken($adminToken)
            ->postJson("/api/v1/admin/courses/{$coursePublicId}/restore")
            ->assertOk()
            ->assertJsonPath('data.is_archived', false);

        $activeCodes = collect($this->withToken($adminToken)->getJson('/api/v1/admin/courses?per_page=50')->json('data'))->pluck('code')->all();
        $this->assertContains('CS499', $activeCodes);
    }

    public function test_timetable_crud_faculty_isolation_and_conflict_checks(): void
    {
        $adminToken = $this->loginAs('admin@sgu.edu.eg');
        $studentToken = $this->loginAs('student@sgu.edu.eg');

        $fcaiTt = $this->withToken($adminToken)->getJson('/api/v1/timetable?faculty_id=FCAI')->assertOk();
        $facultiesReturned = collect($fcaiTt->json('data'))->pluck('faculty_code')->unique()->values()->all();
        $this->assertEquals(['FCAI'], $facultiesReturned);

        $roomH101 = \App\Modules\Organization\Domain\Models\Room::query()->where('code', 'H101')->firstOrFail();
        $roomR305 = \App\Modules\Organization\Domain\Models\Room::query()->where('code', 'R305')->firstOrFail();
        $courseCS101 = Course::query()->where('code', 'CS101')->firstOrFail();
        $courseCS201 = Course::query()->where('code', 'CS201')->firstOrFail();
        $inst2 = \App\Modules\Identity\Domain\Models\User::query()->where('email', 'instructor2@sgu.edu.eg')->firstOrFail();

        // Student cannot mutate timetable
        $this->withToken($studentToken)->postJson('/api/v1/timetable', [
            'course_id' => $courseCS201->public_id,
            'room_id' => $roomR305->public_id,
            'day_of_week' => 5,
            'starts_at' => '09:00',
            'ends_at' => '10:30',
        ])->assertForbidden();

        // Room conflict with seeded CS101 on Saturday (day 0) 09:00-10:30 in H101
        $this->withToken($adminToken)->postJson('/api/v1/timetable', [
            'course_id' => $courseCS201->public_id,
            'room_id' => $roomH101->public_id,
            'instructor_id' => $inst2->public_id,
            'day_of_week' => 0,
            'starts_at' => '09:30',
            'ends_at' => '11:00',
        ])->assertStatus(422);

        // Instructor conflict with seeded AI101 instructor2 on Monday (day 2) 10:00-11:30
        $this->withToken($adminToken)->postJson('/api/v1/timetable', [
            'course_id' => $courseCS201->public_id,
            'room_id' => $roomH101->public_id,
            'instructor_id' => $inst2->public_id,
            'day_of_week' => 2,
            'starts_at' => '10:30',
            'ends_at' => '12:00',
        ])->assertStatus(422);

        // Valid slot creation -> update -> delete
        $created = $this->withToken($adminToken)->postJson('/api/v1/timetable', [
            'course_id' => $courseCS101->public_id,
            'room_id' => $roomR305->public_id,
            'instructor_id' => $inst2->public_id,
            'day_of_week' => 5,
            'starts_at' => '09:00',
            'ends_at' => '10:30',
        ])->assertCreated();
        $slotId = (string) $created->json('data.id');

        $this->withToken($adminToken)->patchJson("/api/v1/timetable/{$slotId}", [
            'starts_at' => '10:30',
            'ends_at' => '12:00',
        ])->assertOk()->assertJsonPath('data.starts_at', '10:30');

        $this->withToken($adminToken)->deleteJson("/api/v1/timetable/{$slotId}")->assertOk();
    }
}
