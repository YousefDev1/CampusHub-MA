<?php

namespace Tests\Feature\Phase7;

use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\TestCase;

class HardeningAndDashboardsTest extends TestCase
{
    use RefreshDatabase;

    private string $token;

    protected function setUp(): void
    {
        parent::setUp();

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

        $inst = Institution::create(['name' => 'CU', 'code' => 'CU', 'status' => 'active']);

        $user = User::create([
            'institution_id' => $inst->id,
            'name' => 'Student',
            'email' => 's@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);

        $this->token = app(JwtTokenService::class)->issueTokenPair($user, null, '127.0.0.1', 'PHPUnit')['access_token'];
    }

    public function test_me_dashboard_returns_etag_and_supports_if_none_match(): void
    {
        $res = $this->withToken($this->token)->getJson('/api/v1/me/dashboard');
        $res->assertOk();
        $res->assertHeader('ETag');

        $etag = $res->headers->get('ETag');

        $notModified = $this->withToken($this->token)
            ->withHeaders(['If-None-Match' => $etag])
            ->getJson('/api/v1/me/dashboard');

        $notModified->assertStatus(304);
    }

    public function test_sync_delta_returns_200_with_etag(): void
    {
        $res = $this->withToken($this->token)->getJson('/api/v1/sync/delta');
        $res->assertOk();
        $res->assertHeader('ETag');
    }

    public function test_observability_endpoints_are_forbidden_for_non_admins_and_open_for_admins(): void
    {
        foreach (['/api/v1/metrics', '/api/v1/audit-logs', '/api/v1/security/incidents', '/api/v1/analytics'] as $uri) {
            $this->withToken($this->token)->getJson($uri)->assertStatus(403);
        }

        $user = User::query()->where('email', 's@cu.edu.eg')->firstOrFail();
        $role = \App\Modules\Identity\Domain\Models\Role::query()->create([
            'slug' => 'university_admin',
            'name' => 'University Admin',
            'scope_level' => 'institution',
        ]);
        \App\Modules\Identity\Domain\Models\UserRoleAssignment::create([
            'institution_id' => $user->institution_id,
            'user_id' => $user->id,
            'role_id' => $role->id,
            'scope_type' => 'institution',
            'scope_id' => $user->institution_id,
            'is_active' => true,
        ]);

        $metrics = $this->withToken($this->token)->get('/api/v1/metrics');
        $metrics->assertOk();
        $this->assertStringContainsString('text/plain', (string) $metrics->headers->get('Content-Type'));

        $this->withToken($this->token)->getJson('/api/v1/audit-logs')->assertOk();
        $this->withToken($this->token)->getJson('/api/v1/security/incidents')->assertOk();
    }

    public function test_admin_mutations_are_forbidden_for_students(): void
    {
        $this->withToken($this->token)->putJson('/api/v1/system-settings/maintenance_mode', ['value' => true])->assertStatus(403);
        $this->withToken($this->token)->postJson('/api/v1/faculties', ['institution_id' => 1, 'name' => 'X', 'code' => 'X'])->assertStatus(403);
        $this->withToken($this->token)->postJson('/api/v1/courses', [])->assertStatus(403);
        $this->withToken($this->token)->postJson('/api/v1/exam-sessions', [])->assertStatus(403);
        $this->withToken($this->token)->postJson('/api/v1/outbox-events/1/replay')->assertStatus(403);
    }

    public function test_login_is_rate_limited(): void
    {
        $last = null;
        for ($i = 0; $i < 12; $i++) {
            $last = $this->postJson('/api/v1/auth/login', ['user_code' => '269999', 'password' => 'wrong-password']);
        }

        $last->assertStatus(429);
    }

    public function test_otp_verification_is_locked_after_too_many_attempts(): void
    {
        \Illuminate\Support\Facades\Cache::put('pwd_otp_s@cu.edu.eg', '123456', now()->addMinutes(10));

        for ($i = 0; $i < 5; $i++) {
            $this->postJson('/api/v1/auth/verify-otp', ['email' => 's@cu.edu.eg', 'otp' => '000000'])->assertStatus(422);
        }

        // Even the correct code is rejected once the attempt budget is spent.
        $this->travel(61)->seconds();
        $this->postJson('/api/v1/auth/verify-otp', ['email' => 's@cu.edu.eg', 'otp' => '123456'])->assertStatus(422);
        $this->assertNull(\Illuminate\Support\Facades\Cache::get('pwd_otp_s@cu.edu.eg'));
    }

    public function test_payment_webhook_fails_closed_without_valid_signature(): void
    {
        config(['services.stripe.webhook_secret' => '', 'services.stripe_like.webhook_secret' => '']);
        $this->postJson('/api/v1/webhooks/payments/stripe', ['id' => 'evt_1'])->assertStatus(401);
        $this->postJson('/api/v1/webhooks/payments/unknown', ['id' => 'evt_1'])->assertStatus(404);

        config(['services.stripe.webhook_secret' => 'whsec_test', 'services.stripe_like.webhook_secret' => 'whsec_test']);
        $this->postJson('/api/v1/webhooks/payments/stripe', ['id' => 'evt_1'], ['X-Webhook-Signature' => 'bad'])->assertStatus(401);
    }
}