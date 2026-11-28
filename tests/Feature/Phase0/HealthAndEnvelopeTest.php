<?php

namespace Tests\Feature\Phase0;

use App\Shared\Auth\DatabaseTokenBlacklist;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

class HealthAndEnvelopeTest extends TestCase
{
    use RefreshDatabase;

    public function test_health_liveness_returns_ok_and_request_id(): void
    {
        $response = $this->getJson('/api/v1/health');

        $response->assertStatus(200)
            ->assertHeader('X-Request-Id')
            ->assertJsonPath('status', 'ok');
    }

    public function test_health_readiness_checks_database_and_cache(): void
    {
        $response = $this->getJson('/api/v1/health/ready');

        $response->assertStatus(200)
            ->assertJsonPath('checks.database', 'ok')
            ->assertJsonPath('checks.cache', 'ok');
    }

    public function test_search_endpoint_requires_authentication(): void
    {
        $this->getJson('/api/v1/search?q=CS101')
            ->assertStatus(401)
            ->assertJsonStructure(['error' => ['code', 'message', 'details', 'request_id']]);
    }

    public function test_media_endpoints_require_authentication(): void
    {
        $payload = ['filename' => 'syllabus.pdf', 'mime_type' => 'application/pdf', 'size_bytes' => 2048];

        $this->postJson('/api/v1/media/upload-init', $payload)->assertStatus(401);
        $this->putJson('/api/v1/media/01JEXAMPLE0000000000000000/upload')->assertStatus(401);
        $this->postJson('/api/v1/media/confirm', ['media_public_id' => 'x'])->assertStatus(401);
        $this->getJson('/api/v1/media/01JEXAMPLE0000000000000000')->assertStatus(401);
    }
    public function test_database_token_blacklist_records_and_detects_revoked_jti(): void
    {
        $blacklist = app(DatabaseTokenBlacklist::class);
        $jti = '01JEXAMPLET0KENJTI00000001';

        $this->assertFalse($blacklist->isBlacklisted($jti));

        $blacklist->blacklistJti($jti, now()->addMinutes(15), 'logout');

        $this->assertTrue($blacklist->isBlacklisted($jti));
    }
}
