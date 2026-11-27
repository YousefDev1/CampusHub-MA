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

    public function test_search_endpoint_returns_standard_envelope(): void
    {
        $response = $this->getJson('/api/v1/search?q=CS101');

        $response->assertStatus(200)
            ->assertJsonStructure([
                'data' => ['query', 'results'],
                'meta' => ['request_id', 'timestamp'],
            ])
            ->assertJsonPath('data.query', 'CS101');
    }

    public function test_media_upload_init_validates_via_form_request_and_returns_ulid(): void
    {
        $invalid = $this->postJson('/api/v1/media/upload-init', []);
        $invalid->assertStatus(422)
            ->assertJsonStructure(['error' => ['code', 'message', 'details', 'request_id']]);

        $valid = $this->postJson('/api/v1/media/upload-init', [
            'filename' => 'syllabus.pdf',
            'mime_type' => 'application/pdf',
            'size_bytes' => 2048,
        ]);

        $valid->assertStatus(201)
            ->assertJsonPath('data.scan_status', 'pending');

        $this->assertSame(26, strlen((string) $valid->json('data.id')));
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
