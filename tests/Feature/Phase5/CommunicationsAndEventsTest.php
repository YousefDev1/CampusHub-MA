<?php

namespace Tests\Feature\Phase5;

use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

class CommunicationsAndEventsTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private string $token1;

    private string $token2;

    private int $institutionId;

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
        $this->institutionId = $inst->id;

        $u1 = User::create(['institution_id' => $inst->id, 'name' => 'U1', 'email' => 'u1@cu.edu.eg', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($u1, 'university_admin');
        $u2 = User::create(['institution_id' => $inst->id, 'name' => 'U2', 'email' => 'u2@cu.edu.eg', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->grantRole($u2, 'student');

        $jwt = app(JwtTokenService::class);
        $this->token1 = $jwt->issueTokenPair($u1, null, '127.0.0.1', 'PHPUnit')['access_token'];
        $this->token2 = $jwt->issueTokenPair($u2, null, '127.0.0.1', 'PHPUnit')['access_token'];
    }

    public function test_announcement_publish_and_event_capacity_waitlist(): void
    {
        $ann = $this->withHeader('Authorization', "Bearer {$this->token1}")
            ->postJson('/api/v1/announcements', [
                'institution_id' => $this->institutionId,
                'title' => 'Midterm Schedule',
                'body' => 'Midterms start next week.',
                'priority' => 'high',
            ]);

        $ann->assertStatus(201)->assertJsonPath('data.status', 'draft');
        $annId = $ann->json('data.id');

        $pub = $this->withHeader('Authorization', "Bearer {$this->token1}")
            ->postJson("/api/v1/announcements/{$annId}/publish");
        $pub->assertStatus(200)->assertJsonPath('data.status', 'published');

        $this->assertDatabaseHas('outbox_events', ['event_type' => 'announcement.published']);

        $event = $this->withHeader('Authorization', "Bearer {$this->token1}")
            ->postJson('/api/v1/events', [
                'institution_id' => $this->institutionId,
                'title' => 'AI Hackathon',
                'capacity' => 1,
                'starts_at' => now()->addDays(5)->toIso8601ZuluString(),
                'ends_at' => now()->addDays(6)->toIso8601ZuluString(),
            ]);

        $event->assertStatus(201);
        $eventId = $event->json('data.id');

        $r1 = $this->withHeader('Authorization', "Bearer {$this->token1}")
            ->postJson("/api/v1/events/{$eventId}/register");
        $r1->assertStatus(201);

        $r2 = $this->withHeader('Authorization', "Bearer {$this->token2}")
            ->postJson("/api/v1/events/{$eventId}/register");
        $r2->assertStatus(201);

        $this->assertDatabaseHas('event_waitlist', ['position' => 1]);
    }
}
