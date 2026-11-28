<?php

namespace Tests\Feature\Phase1;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use Database\Seeders\RolesAndPermissionsSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\TestCase;

class JwtAuthAndRbacTest extends TestCase
{
    use RefreshDatabase;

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
    }

    private function createActiveUser(): User
    {
        $institution = Institution::create([
            'name' => 'Cairo University',
            'code' => 'CU',
            'status' => 'active',
        ]);

        return User::create([
            'institution_id' => $institution->id,
            'user_code' => '260001',
            'name' => 'Ahmed Ali',
            'email' => 'ahmed@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
    }

    public function test_stateless_jwt_login_me_refresh_reuse_detection_and_logout(): void
    {
        $this->createActiveUser();

        // 1. Login
        $login = $this->postJson('/api/v1/auth/login', [
            'user_code' => '260001',
            'password' => 'Secret123!',
        ]);

        $login->assertStatus(200)
            ->assertJsonStructure([
                'data' => ['access_token', 'refresh_token', 'token_type', 'expires_in'],
                'meta' => ['request_id', 'timestamp'],
            ]);

        $accessToken = $login->json('data.access_token');
        $refreshToken1 = $login->json('data.refresh_token');

        // 2. Access /auth/me with RS256 Bearer token
        $me = $this->withHeader('Authorization', "Bearer {$accessToken}")
            ->getJson('/api/v1/auth/me');

        $me->assertStatus(200)
            ->assertJsonPath('data.email', 'ahmed@cu.edu.eg')
            ->assertJsonMissingPath('data.password');

        // 3. Rotate refresh token
        $refresh = $this->postJson('/api/v1/auth/refresh', [
            'refresh_token' => $refreshToken1,
        ]);

        $refresh->assertStatus(200);
        $accessToken2 = $refresh->json('data.access_token');

        // 4. Reuse detection: presenting old refreshToken1 must fail with 401 AND blacklist accessToken2
        $reuse = $this->postJson('/api/v1/auth/refresh', [
            'refresh_token' => $refreshToken1,
        ]);
        $reuse->assertStatus(401);

        $compromisedAccess = $this->withHeader('Authorization', "Bearer {$accessToken2}")
            ->getJson('/api/v1/auth/me');
        $compromisedAccess->assertStatus(401);

        // 5. Fresh login & Logout blacklists JTI in MySQL jwt_revoked_tokens
        $login2 = $this->postJson('/api/v1/auth/login', [
            'user_code' => '260001',
            'password' => 'Secret123!',
        ]);
        $accessToken3 = $login2->json('data.access_token');

        $logout = $this->withHeader('Authorization', "Bearer {$accessToken3}")
            ->postJson('/api/v1/auth/logout');
        $logout->assertStatus(204);

        // 6. Reusing blacklisted accessToken3 must fail with 401
        $afterLogout = $this->withHeader('Authorization', "Bearer {$accessToken3}")
            ->getJson('/api/v1/auth/me');
        $afterLogout->assertStatus(401);
    }
}
