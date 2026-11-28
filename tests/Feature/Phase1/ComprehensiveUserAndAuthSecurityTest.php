<?php

declare(strict_types=1);

namespace Tests\Feature\Phase1;

use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\RefreshToken;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use Database\Seeders\RolesAndPermissionsSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\TestCase;

class ComprehensiveUserAndAuthSecurityTest extends TestCase
{
    use RefreshDatabase;

    private Institution $institution;

    private User $adminUser;

    private User $studentUser;

    private string $adminToken;

    private string $studentToken;

    protected function setUp(): void
    {
        parent::setUp();

        $this->seed(RolesAndPermissionsSeeder::class);

        $private = RSA::createKey(2048);
        $privateKey = $private->toString('PKCS8');
        $publicKey = $private->getPublicKey()->toString('PKCS8');

        config([
            'jwt.active_kid' => 'k1',
            'jwt.keys' => [
                'k1' => [
                    'private' => $privateKey,
                    'public' => $publicKey,
                ],
            ],
        ]);

        $this->institution = Institution::create([
            'name' => 'Cairo University',
            'code' => 'CU',
            'status' => 'active',
        ]);

        $adminRole = Role::where('slug', 'university_admin')->firstOrFail();
        $studentRole = Role::where('slug', 'student')->firstOrFail();

        $this->adminUser = User::create([
            'user_code' => '265001',
            'institution_id' => $this->institution->id,
            'name' => 'Admin Khaled',
            'email' => 'admin@cu.edu.eg',
            'password' => Hash::make('Admin1234!'),
            'status' => 'active',
        ]);
        UserRoleAssignment::create([
            'institution_id' => $this->institution->id,
            'user_id' => $this->adminUser->id,
            'role_id' => $adminRole->id,
            'is_active' => true,
        ]);

        $this->studentUser = User::create([
            'user_code' => '265002',
            'institution_id' => $this->institution->id,
            'name' => 'Student Tamer',
            'email' => 'student@cu.edu.eg',
            'password' => Hash::make('Student1234!'),
            'status' => 'active',
        ]);
        UserRoleAssignment::create([
            'institution_id' => $this->institution->id,
            'user_id' => $this->studentUser->id,
            'role_id' => $studentRole->id,
            'is_active' => true,
        ]);

        $jwtService = app(JwtTokenService::class);
        $this->adminToken = $jwtService->issueTokenPair($this->adminUser, null, '127.0.0.1', 'AdminTester')['access_token'];
        $this->studentToken = $jwtService->issueTokenPair($this->studentUser, null, '127.0.0.1', 'StudentTester')['access_token'];
    }

    public function test_users_index_returns_paginated_envelope(): void
    {
        $response = $this->withHeader('Authorization', "Bearer {$this->adminToken}")
            ->getJson('/api/v1/users?per_page=10');

        $response->assertStatus(200)
            ->assertJsonStructure([
                'data',
                'meta' => [
                    'pagination' => [
                        'current_page',
                        'per_page',
                        'total',
                        'last_page',
                    ],
                    'request_id',
                    'timestamp',
                ],
            ]);

        $this->assertGreaterThanOrEqual(2, $response->json('meta.pagination.total'));
    }

    public function test_admin_can_create_user_with_automatic_profile(): void
    {
        $payload = [
            'name' => 'Prof Hany',
            'name_ar' => 'أ.د هاني',
            'email' => 'hany@cu.edu.eg',
            'password' => 'Password123!',
            'phone' => '+201099998888',
            'role_slug' => 'instructor',
            'status' => 'active',
        ];

        $response = $this->withHeader('Authorization', "Bearer {$this->adminToken}")
            ->postJson('/api/v1/users', $payload);

        $response->assertStatus(201)
            ->assertJsonPath('data.name', 'Prof Hany')
            ->assertJsonPath('data.name_ar', 'أ.د هاني')
            ->assertJsonPath('data.email', 'hany@cu.edu.eg');

        $newUser = User::where('email', 'hany@cu.edu.eg')->firstOrFail();
        $this->assertNotNull($newUser->profile);
        $this->assertEquals('ar', $newUser->profile->preferred_locale);
        $this->assertTrue($newUser->roles->contains('slug', 'instructor'));
    }

    public function test_non_admin_cannot_create_or_delete_users(): void
    {
        // Student tries to create a user -> 403 Forbidden
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->postJson('/api/v1/users', [
                'name' => 'Hacker User',
                'email' => 'hacker@cu.edu.eg',
                'password' => 'Hacker123!',
            ])
            ->assertStatus(403);

        // Student tries to delete admin -> 403 Forbidden
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->deleteJson("/api/v1/users/{$this->adminUser->public_id}")
            ->assertStatus(403);

        // Student tries to promote themselves to super_admin -> 403 Forbidden
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->postJson("/api/v1/users/{$this->studentUser->public_id}/roles", [
                'role_slug' => 'super_admin',
            ])
            ->assertStatus(403);
    }

    public function test_admin_can_assign_roles(): void
    {
        $response = $this->withHeader('Authorization', "Bearer {$this->adminToken}")
            ->postJson("/api/v1/users/{$this->studentUser->public_id}/roles", [
                'role_slug' => 'teaching_assistant',
            ]);

        $response->assertStatus(200);
        $this->assertTrue($this->studentUser->fresh()->roles->contains('slug', 'teaching_assistant'));
    }

    public function test_deactivated_or_suspended_user_cannot_authenticate_with_jwt(): void
    {
        // 1. Student works fine initially
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/auth/me')
            ->assertStatus(200);

        // 2. Admin suspends student
        $this->studentUser->forceFill(['status' => 'suspended'])->save();

        // 3. Subsequent request with student JWT must be rejected with 401
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/auth/me')
            ->assertStatus(401);
    }

    public function test_suspended_user_cannot_login(): void
    {
        $this->studentUser->forceFill(['status' => 'suspended'])->save();

        $response = $this->postJson('/api/v1/auth/login', ['user_code' => User::where('email', 'student@cu.edu.eg')->value('user_code'),
            'password' => 'Student1234!',
        ]);

        $response->assertStatus(401);
    }

    public function test_refresh_token_revoked_on_password_change(): void
    {
        // Login to get tokens
        $loginRes = $this->postJson('/api/v1/auth/login', ['user_code' => User::where('email', 'student@cu.edu.eg')->value('user_code'),
            'password' => 'Student1234!',
        ]);
        $loginRes->assertStatus(200);
        $accessToken = $loginRes->json('data.access_token');
        $refreshToken = $loginRes->json('data.refresh_token');

        // Change password
        $changeRes = $this->withHeader('Authorization', "Bearer {$accessToken}")
            ->postJson('/api/v1/auth/change-password', [
                'current_password' => 'Student1234!',
                'new_password' => 'BrandNewPassword123!',
            ]);
        $changeRes->assertStatus(200);

        // Old access token is now invalid (watermark)
        $this->withHeader('Authorization', "Bearer {$accessToken}")
            ->getJson('/api/v1/auth/me')
            ->assertStatus(401);

        // Attempting to rotate old refresh token must be rejected
        $refreshRes = $this->postJson('/api/v1/auth/refresh', [
            'refresh_token' => $refreshToken,
        ]);
        $refreshRes->assertStatus(401);

        // Login with new password works
        $newLogin = $this->postJson('/api/v1/auth/login', ['user_code' => User::where('email', 'student@cu.edu.eg')->value('user_code'),
            'password' => 'BrandNewPassword123!',
        ]);
        $newLogin->assertStatus(200);
    }

    public function test_single_logout_revokes_refresh_token_family(): void
    {
        $loginRes = $this->postJson('/api/v1/auth/login', ['user_code' => User::where('email', 'student@cu.edu.eg')->value('user_code'),
            'password' => 'Student1234!',
        ]);
        $loginRes->assertStatus(200);
        $accessToken = $loginRes->json('data.access_token');
        $refreshToken = $loginRes->json('data.refresh_token');

        // Single logout
        $logoutRes = $this->withHeader('Authorization', "Bearer {$accessToken}")
            ->postJson('/api/v1/auth/logout');
        $logoutRes->assertStatus(204);

        // Refresh token must now be revoked
        $refreshRes = $this->postJson('/api/v1/auth/refresh', [
            'refresh_token' => $refreshToken,
        ]);
        $refreshRes->assertStatus(401);
    }

    public function test_active_sessions_inspection_and_revocation(): void
    {
        // Login from Session 1
        $s1 = $this->postJson('/api/v1/auth/login', ['user_code' => User::where('email', 'student@cu.edu.eg')->value('user_code'),
            'password' => 'Student1234!',
            'device_name' => 'Pixel 8',
        ]);
        $token1 = $s1->json('data.access_token');
        $refresh1 = $s1->json('data.refresh_token');

        // Login from Session 2
        $s2 = $this->postJson('/api/v1/auth/login', ['user_code' => User::where('email', 'student@cu.edu.eg')->value('user_code'),
            'password' => 'Student1234!',
            'device_name' => 'iPad Pro',
        ]);
        $token2 = $s2->json('data.access_token');
        $refresh2 = $s2->json('data.refresh_token');

        // Inspect sessions
        $sessionsRes = $this->withHeader('Authorization', "Bearer {$token1}")
            ->getJson('/api/v1/auth/sessions');
        $sessionsRes->assertStatus(200)
            ->assertJsonStructure(['data' => [['session_id', 'device_id']]]);

        $sessions = $sessionsRes->json('data');
        $this->assertGreaterThanOrEqual(2, count($sessions));

        $targetSessionId = $sessions[0]['session_id'];

        // Revoke one session
        $this->withHeader('Authorization', "Bearer {$token1}")
            ->deleteJson("/api/v1/auth/sessions/{$targetSessionId}")
            ->assertStatus(204);
    }

    public function test_admin_destroy_deactivates_user_and_revokes_tokens(): void
    {
        $deleteRes = $this->withHeader('Authorization', "Bearer {$this->adminToken}")
            ->deleteJson("/api/v1/users/{$this->studentUser->public_id}");
        $deleteRes->assertStatus(200);

        $this->assertEquals('inactive', $this->studentUser->fresh()->status);

        // Student's token is immediately rejected
        $this->withHeader('Authorization', "Bearer {$this->studentToken}")
            ->getJson('/api/v1/auth/me')
            ->assertStatus(401);
    }
}
