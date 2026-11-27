<?php

namespace Tests\Feature\Phase6;

use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\TestCase;

class ChatSecurityAndIsolationTest extends TestCase
{
    use RefreshDatabase;

    private string $memberToken;

    private string $intruderSameInstToken;

    private string $intruderOtherInstToken;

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

        $inst1 = Institution::create(['name' => 'CU', 'code' => 'CU', 'status' => 'active']);
        $inst2 = Institution::create(['name' => 'ASU', 'code' => 'ASU', 'status' => 'active']);

        $member = User::create(['institution_id' => $inst1->id, 'name' => 'Member', 'email' => 'm@cu.edu.eg', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $intruderSame = User::create(['institution_id' => $inst1->id, 'name' => 'Intruder', 'email' => 'i@cu.edu.eg', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $intruderOther = User::create(['institution_id' => $inst2->id, 'name' => 'Other', 'email' => 'o@asu.edu.eg', 'password' => Hash::make('Secret123!'), 'status' => 'active']);

        $jwt = app(JwtTokenService::class);
        $this->memberToken = $jwt->issueTokenPair($member, null, '127.0.0.1', 'PHPUnit')['access_token'];
        $this->intruderSameInstToken = $jwt->issueTokenPair($intruderSame, null, '127.0.0.1', 'PHPUnit')['access_token'];
        $this->intruderOtherInstToken = $jwt->issueTokenPair($intruderOther, null, '127.0.0.1', 'PHPUnit')['access_token'];

        $conv = Conversation::create(['institution_id' => $inst1->id, 'type' => 'direct', 'title' => 'Private Chat']);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $member->id, 'role' => 'member', 'joined_at' => now()]);
        $this->conversationPublicId = $conv->public_id;
    }

    public function test_chat_enforces_membership_and_tenant_isolation(): void
    {
        // Unauthenticated -> 401
        $this->getJson("/api/v1/conversations/{$this->conversationPublicId}/messages")->assertStatus(401);

        // Non-member in same institution -> 403 Forbidden
        $this->withHeader('Authorization', "Bearer {$this->intruderSameInstToken}")
            ->getJson("/api/v1/conversations/{$this->conversationPublicId}/messages")
            ->assertStatus(403);

        $this->withHeader('Authorization', "Bearer {$this->intruderSameInstToken}")
            ->postJson("/api/v1/conversations/{$this->conversationPublicId}/messages", ['body' => 'Hacked'])
            ->assertStatus(403);

        // User from another institution -> 404 Not Found
        $this->withHeader('Authorization', "Bearer {$this->intruderOtherInstToken}")
            ->getJson("/api/v1/conversations/{$this->conversationPublicId}/messages")
            ->assertStatus(404);

        // Authorized member -> 201 & 200
        $this->withHeader('Authorization', "Bearer {$this->memberToken}")
            ->postJson("/api/v1/conversations/{$this->conversationPublicId}/messages", ['body' => 'Secure message'])
            ->assertStatus(201);

        $this->withHeader('Authorization', "Bearer {$this->memberToken}")
            ->getJson("/api/v1/conversations/{$this->conversationPublicId}/messages")
            ->assertStatus(200)
            ->assertJsonCount(1, 'data');
    }
}
