<?php

namespace Tests\Feature\Phase6;

use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\TestCase;

class ServicesAndMessagingTest extends TestCase
{
    use RefreshDatabase;

    private string $token;

    private int $institutionId;

    private string $servicePublicId;

    private string $conversationPublicId;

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

        $user = User::create([
            'institution_id' => $inst->id,
            'name' => 'Student',
            'email' => 's@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
        $this->token = app(JwtTokenService::class)->issueTokenPair($user, null, '127.0.0.1', 'PHPUnit')['access_token'];

        $service = ServiceCatalogue::create([
            'institution_id' => $inst->id,
            'name' => 'Enrollment Certificate',
            'code' => 'ENROLL_CERT',
            'fee_amount' => '50.00',
        ]);
        $this->servicePublicId = $service->public_id;

        $conv = Conversation::create([
            'institution_id' => $inst->id,
            'type' => 'direct',
            'title' => 'Advisor Chat',
        ]);
        \App\Modules\ServicesSupport\Domain\Models\ConversationMember::create([
            'conversation_id' => $conv->id,
            'user_id' => $user->id,
            'role' => 'member',
            'joined_at' => now(),
        ]);
        $this->conversationPublicId = $conv->public_id;
    }

    public function test_service_request_and_cursor_paginated_messaging(): void
    {
        $req = $this->withHeader('Authorization', "Bearer {$this->token}")
            ->postJson('/api/v1/service-requests', [
                'service_catalogue_id' => $this->servicePublicId,
                'payload' => ['copies' => 2],
            ]);

        $req->assertStatus(201)->assertJsonPath('data.status', 'submitted');

        $msg = $this->withHeader('Authorization', "Bearer {$this->token}")
            ->postJson("/api/v1/conversations/{$this->conversationPublicId}/messages", [
                'body' => 'Hello advisor!',
            ]);

        $msg->assertStatus(201)->assertJsonPath('data.body', 'Hello advisor!');
        $this->assertDatabaseHas('outbox_events', ['event_type' => 'message.sent']);

        $list = $this->withHeader('Authorization', "Bearer {$this->token}")
            ->getJson("/api/v1/conversations/{$this->conversationPublicId}/messages");

        $list->assertStatus(200)->assertJsonCount(1, 'data');
    }
}
