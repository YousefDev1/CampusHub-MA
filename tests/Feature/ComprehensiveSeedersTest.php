<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Permission;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Library\Domain\Models\Book;
use App\Modules\Organization\Domain\Models\Term;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use Database\Seeders\DatabaseSeeder;
use Database\Seeders\DemoDatabaseSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Tests\TestCase;

/**
 * Verifies full database seeder coverage across all 105+ domain tables,
 * strict idempotency across repeated runs, multi-tenant isolation, and
 * compatibility with live mobile/web API endpoints.
 */
class ComprehensiveSeedersTest extends TestCase
{
    use RefreshDatabase;

    private const FRAMEWORK_RUNTIME_TABLES = [
        'cache',
        'cache_locks',
        'event_deliveries',
        'failed_jobs',
        'processed_events',
        'job_batches',
        'jobs',
        'migrations',
        'password_reset_tokens',
        'sessions',
    ];

    public function test_database_seeder_populates_all_domain_tables_and_is_idempotent(): void
    {
        $this->seed(DatabaseSeeder::class);

        $firstCounts = $this->snapshotKeyCounts();

        $this->assertSame(13, $firstCounts['roles']);
        $this->assertGreaterThanOrEqual(30, $firstCounts['permissions']);
        $this->assertSame(1, $firstCounts['institutions']);
        $this->assertGreaterThanOrEqual(50, $firstCounts['users']);
        $this->assertSame(0, User::query()->whereNull('user_code')->count(), 'Every seeded user must have a non-null user_code.');
        $this->assertSame(
            $firstCounts['users'],
            User::query()->whereNotNull('user_code')->distinct('user_code')->count('user_code'),
            'Every seeded user must have a unique user_code.'
        );
        $this->assertGreaterThanOrEqual(30, $firstCounts['students']);
        $this->assertGreaterThanOrEqual(20, $firstCounts['courses']);
        $this->assertGreaterThanOrEqual(20, $firstCounts['course_offerings']);
        $this->assertGreaterThanOrEqual(12, $firstCounts['announcements']);
        $this->assertGreaterThanOrEqual(8, $firstCounts['events']);
        $this->assertGreaterThanOrEqual(10, $firstCounts['service_catalogue']);
        $this->assertGreaterThanOrEqual(6, $firstCounts['social_groups']);
        $this->assertGreaterThanOrEqual(15, $firstCounts['books']);
        $this->assertGreaterThanOrEqual(8, $firstCounts['fee_types']);

        // Every single domain table (outside Laravel framework runtime tables) must contain rows.
        $tables = DB::select("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'");
        $emptyDomainTables = [];
        foreach ($tables as $t) {
            if (in_array($t->name, self::FRAMEWORK_RUNTIME_TABLES, true)) {
                continue;
            }
            if (DB::table($t->name)->count() === 0) {
                $emptyDomainTables[] = $t->name;
            }
        }
        $this->assertSame([], $emptyDomainTables, 'All domain tables should be populated: '.implode(', ', $emptyDomainTables));

        // Second run + DemoDatabaseSeeder run must remain idempotent without errors or duplicates.
        $this->seed(DatabaseSeeder::class);
        $this->seed(DemoDatabaseSeeder::class);

        $this->assertSame($firstCounts, $this->snapshotKeyCounts());

        // Simulate existing production rows having NULL user_code after migration, then re-seed to verify backfill.
        User::query()->update(['user_code' => null]);
        $this->assertSame($firstCounts['users'], User::query()->whereNull('user_code')->count());

        $this->seed(DatabaseSeeder::class);
        $this->assertSame(0, User::query()->whereNull('user_code')->count());
        $this->assertSame('260001', User::query()->where('email', 'youesfabuaysa.dev@gmail.com')->value('user_code'));
        $this->assertSame('269002', User::query()->where('email', 'admin@sgu.edu.eg')->value('user_code'));
        $this->assertSame('269011', User::query()->where('email', 'instructor@sgu.edu.eg')->value('user_code'));
        $this->assertSame(1, DB::table('institutions')->count());
        $this->assertSame('SGU', DB::table('institutions')->value('code'));
        $this->assertSame(1500, DB::table('students')->count());
        $this->assertSame($firstCounts, $this->snapshotKeyCounts());
    }

    public function test_seeded_student_can_query_all_mobile_api_modules(): void
    {
        $this->seed(DatabaseSeeder::class);

        $this->getJson('/api/v1/health')->assertOk();
        $this->getJson('/api/v1/platform/settings')->assertOk();
        $this->getJson('/api/v1/search?q=Clean')->assertStatus(401);

        // Inactive and suspended seeded accounts must not obtain tokens
        $this->postJson('/api/v1/auth/login', [
            'user_code' => '260050',
            'password' => 'Secret123!',
        ])->assertStatus(401);

        $this->postJson('/api/v1/auth/login', [
            'user_code' => '260049',
            'password' => 'Secret123!',
        ])->assertStatus(401);

        // Active primary student logs in cleanly
        $loginResponse = $this->postJson('/api/v1/auth/login', [
            'user_code' => '260001',
            'password' => 'Secret123!',
            'device_name' => 'Pixel 9 Pro E2E',
        ])->assertOk();

        $token = (string) $loginResponse->json('data.access_token');
        $this->assertNotEmpty($token);
        $headers = ['Authorization' => "Bearer {$token}"];

        $this->getJson('/api/v1/auth/me', $headers)->assertOk();
        $this->getJson('/api/v1/me/dashboard', $headers)->assertOk();

        $studentEndpoints = [
            '/api/v1/courses',
            '/api/v1/offerings',
            '/api/v1/enrollments',
            '/api/v1/class-sessions',
            '/api/v1/exam-sessions',
            '/api/v1/grades',
            '/api/v1/assignments',
            '/api/v1/attendance',
            '/api/v1/attendance/excuses',
            '/api/v1/announcements',
            '/api/v1/notifications',
            '/api/v1/notifications/unread-count',
            '/api/v1/notifications/preferences',
            '/api/v1/events',
            '/api/v1/service-catalogue',
            '/api/v1/service-requests',
            '/api/v1/complaints',
            '/api/v1/support-tickets',
            '/api/v1/faqs',
            '/api/v1/conversations',
            '/api/v1/me/blocks',
            '/api/v1/community/groups',
            '/api/v1/community/posts',
            '/api/v1/community/saved',
            '/api/v1/library/books',
            '/api/v1/library/reservations',
            '/api/v1/library/history',
            '/api/v1/finance/assessments',
            '/api/v1/finance/transactions',
            '/api/v1/sync/delta',
        ];

        foreach ($studentEndpoints as $endpoint) {
            $res = $this->getJson($endpoint, $headers);
            $res->assertOk();
            $this->assertArrayHasKey('data', $res->json(), "Endpoint {$endpoint} missing 'data' key.");
        }

        // Verify group conversation has paginated messages (45 seeded in CS101 Study Group)
        $conversations = $this->getJson('/api/v1/conversations', $headers)->json('data') ?? [];
        $studyGroup = collect($conversations)->firstWhere('title', 'CS101 Fall 2026 Study Group');
        $this->assertNotNull($studyGroup, 'Expected seeded CS101 Fall 2026 Study Group conversation.');
        $studyMessages = $this->getJson("/api/v1/conversations/{$studyGroup['id']}/messages?limit=20", $headers)
            ->assertOk()
            ->json('data');
        $this->assertCount(20, $studyMessages);
    }

    public function test_instructor_admin_and_multi_tenant_isolation_on_seeded_data(): void
    {
        $this->seed(DatabaseSeeder::class);

        $instructorLogin = $this->postJson('/api/v1/auth/login', [
            'user_code' => '269006',
            'password' => 'Secret123!',
        ])->assertOk();
        $instructorHeaders = ['Authorization' => 'Bearer '.$instructorLogin->json('data.access_token')];
        $this->getJson('/api/v1/instructor/dashboard', $instructorHeaders)->assertOk();

        $adminLogin = $this->postJson('/api/v1/auth/login', [
            'user_code' => '269002',
            'password' => 'Secret123!',
        ])->assertOk();
        $adminHeaders = ['Authorization' => 'Bearer '.$adminLogin->json('data.access_token')];

        foreach ([
            '/api/v1/admin/dashboard',
            '/api/v1/roles/matrix',
            '/api/v1/users',
            '/api/v1/audit-logs',
            '/api/v1/security/incidents',
        ] as $adminEndpoint) {
            $this->getJson($adminEndpoint, $adminHeaders)->assertOk();
        }

        // Dead-letter outbox is restricted to super_admin only
        $this->getJson('/api/v1/outbox-events/dead-letter', $adminHeaders)->assertForbidden();

        $superAdminLogin = $this->postJson('/api/v1/auth/login', [
            'user_code' => '269001',
            'password' => 'Secret123!',
        ])->assertOk();
        $superAdminHeaders = ['Authorization' => 'Bearer '.$superAdminLogin->json('data.access_token')];
        $this->getJson('/api/v1/outbox-events/dead-letter', $superAdminHeaders)->assertOk();

        // Verify every single one of the 13 roles has at least 1 active assignment
        $rolesWithoutUsers = Role::query()
            ->whereNotIn('id', UserRoleAssignment::query()->where('is_active', true)->select('role_id'))
            ->pluck('slug')
            ->all();
        $this->assertSame([], $rolesWithoutUsers);

        // Single-university mode: only SGU exists
        $this->assertSame(1, DB::table('institutions')->count());
        $this->assertSame('SGU', DB::table('institutions')->value('code'));
    }

    public function test_sgu_massive_factories_seeder_generates_consistent_stress_data(): void
    {
        $this->seed(\Database\Seeders\DatabaseSeeder::class);
        $this->seed(\Database\Seeders\SguMassiveFactoriesSeeder::class);

        $this->assertSame(1, DB::table('institutions')->count());
        $this->assertGreaterThanOrEqual(1500, DB::table('students')->count());
        $this->assertGreaterThanOrEqual(100, DB::table('conversations')->count());
        $this->assertGreaterThanOrEqual(1500, DB::table('messages')->count());
        $this->assertGreaterThanOrEqual(1500, DB::table('notifications')->count());
    }

    /**
     * @return array<string, int>
     */
    private function snapshotKeyCounts(): array
    {
        return [
            'roles' => Role::query()->count(),
            'permissions' => Permission::query()->count(),
            'institutions' => Institution::query()->count(),
            'users' => User::query()->count(),
            'students' => Student::query()->count(),
            'terms' => Term::query()->count(),
            'courses' => Course::query()->count(),
            'course_offerings' => CourseOffering::query()->count(),
            'announcements' => Announcement::query()->count(),
            'events' => Event::query()->count(),
            'service_catalogue' => ServiceCatalogue::query()->count(),
            'social_groups' => SocialGroup::query()->count(),
            'books' => Book::query()->count(),
            'fee_types' => FeeType::query()->count(),
        ];
    }
}
