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

    public function test_observability_endpoints_return_expected_responses(): void
    {
        $metrics = $this->withToken($this->token)->get('/api/v1/metrics');
        $metrics->assertOk();
        $this->assertStringContainsString('text/plain', (string) $metrics->headers->get('Content-Type'));

        $this->withToken($this->token)
            ->getJson('/api/v1/audit-logs')
            ->assertOk();

        $this->withToken($this->token)
            ->getJson('/api/v1/security/incidents')
            ->assertOk();
    }
}
