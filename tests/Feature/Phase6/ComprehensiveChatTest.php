<?php

declare(strict_types=1);

namespace Tests\Feature\Phase6;

use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\ContentReport;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Domain\Models\UserBlock;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Broadcast;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\TestCase;

class ComprehensiveChatTest extends TestCase
{
    use RefreshDatabase;

    private Institution $inst1;

    private Institution $inst2;

    private User $userA;

    private User $userB;

    private User $userC;

    private User $userOtherInst;

    private string $tokenA;

    private string $tokenB;

    private string $tokenC;

    private string $tokenOther;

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
            'chat.message_edit_window_minutes' => 15,
        ]);

        $this->inst1 = Institution::create(['name' => 'Cairo University', 'code' => 'CU', 'status' => 'active']);
        $this->inst2 = Institution::create(['name' => 'Ain Shams University', 'code' => 'ASU', 'status' => 'active']);

        $this->userA = User::create(['institution_id' => $this->inst1->id, 'name' => 'Alice', 'email' => 'alice@cu.edu.eg', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->userB = User::create(['institution_id' => $this->inst1->id, 'name' => 'Bob', 'email' => 'bob@cu.edu.eg', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->userC = User::create(['institution_id' => $this->inst1->id, 'name' => 'Charlie', 'email' => 'charlie@cu.edu.eg', 'password' => Hash::make('Secret123!'), 'status' => 'active']);
        $this->userOtherInst = User::create(['institution_id' => $this->inst2->id, 'name' => 'Dan', 'email' => 'dan@asu.edu.eg', 'password' => Hash::make('Secret123!'), 'status' => 'active']);

        $jwt = app(JwtTokenService::class);
        $this->tokenA = $jwt->issueTokenPair($this->userA, null, '127.0.0.1', 'PHPUnit')['access_token'];
        $this->tokenB = $jwt->issueTokenPair($this->userB, null, '127.0.0.1', 'PHPUnit')['access_token'];
        $this->tokenC = $jwt->issueTokenPair($this->userC, null, '127.0.0.1', 'PHPUnit')['access_token'];
        $this->tokenOther = $jwt->issueTokenPair($this->userOtherInst, null, '127.0.0.1', 'PHPUnit')['access_token'];
    }

    public function test_direct_conversation_creation_and_deterministic_deduplication(): void
    {
        // Alice starts DM with Bob
        $res1 = $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson('/api/v1/conversations', [
                'type' => 'direct',
                'recipient_id' => $this->userB->public_id,
            ]);

        $res1->assertStatus(201);
        $convId1 = $res1->json('data.id');
        $this->assertNotNull($convId1);

        // Bob starts DM with Alice - must return the exact same conversation (no duplicate rows)
        $res2 = $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->postJson('/api/v1/conversations', [
                'type' => 'direct',
                'recipient_id' => $this->userA->public_id,
            ]);

        $res2->assertStatus(201);
        $convId2 = $res2->json('data.id');
        $this->assertEquals($convId1, $convId2);

        // Database must have only 1 conversation row
        $this->assertEquals(1, Conversation::query()->count());
    }

    public function test_cannot_create_direct_conversation_with_self_or_cross_institution(): void
    {
        // Self DM -> 422
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson('/api/v1/conversations', [
                'type' => 'direct',
                'recipient_id' => $this->userA->public_id,
            ])
            ->assertStatus(422);

        // Cross-institution DM -> 404
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson('/api/v1/conversations', [
                'type' => 'direct',
                'recipient_id' => $this->userOtherInst->public_id,
            ])
            ->assertStatus(404);
    }

    public function test_user_blocking_prevents_conversation_creation_and_messaging(): void
    {
        // Alice blocks Bob
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson("/api/v1/users/{$this->userB->public_id}/block")
            ->assertStatus(200)
            ->assertJsonPath('data.blocked', true);

        $this->assertDatabaseHas('user_blocks', [
            'blocker_user_id' => $this->userA->id,
            'blocked_user_id' => $this->userB->id,
        ]);

        // Alice's block list
        $blocksRes = $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->getJson('/api/v1/me/blocks')
            ->assertStatus(200);

        $blocksRes->assertJsonFragment(['user_id' => $this->userB->public_id]);

        // Bob trying to create DM with Alice -> 403 USER_BLOCKED
        $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->postJson('/api/v1/conversations', [
                'type' => 'direct',
                'recipient_id' => $this->userA->public_id,
            ])
            ->assertStatus(403);

        // Alice trying to create DM with Bob -> 403 USER_BLOCKED
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson('/api/v1/conversations', [
                'type' => 'direct',
                'recipient_id' => $this->userB->public_id,
            ])
            ->assertStatus(403);

        // Even in existing DM conversation, messaging is blocked
        $conv = Conversation::create([
            'institution_id' => $this->inst1->id,
            'type' => 'direct',
        ]);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userB->id, 'role' => 'member', 'joined_at' => now()]);

        $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->postJson("/api/v1/conversations/{$conv->public_id}/messages", ['body' => 'Hey Alice'])
            ->assertStatus(403);

        // Unblock Bob
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->deleteJson("/api/v1/users/{$this->userB->public_id}/block")
            ->assertStatus(200);

        // Now messaging succeeds
        $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->postJson("/api/v1/conversations/{$conv->public_id}/messages", ['body' => 'Hey Alice'])
            ->assertStatus(201);
    }

    public function test_self_blocking_is_forbidden(): void
    {
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson("/api/v1/users/{$this->userA->public_id}/block")
            ->assertStatus(422);
    }

    public function test_group_conversation_creation_membership_management_and_leave(): void
    {
        // Alice creates group with Bob
        $res = $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson('/api/v1/conversations', [
                'type' => 'group',
                'title' => 'Project Alpha',
                'member_ids' => [$this->userB->public_id],
            ])
            ->assertStatus(201);

        $convPublicId = $res->json('data.id');

        // Alice is owner, Bob is member
        $conv = Conversation::where('public_id', $convPublicId)->firstOrFail();
        $this->assertDatabaseHas('conversation_members', [
            'conversation_id' => $conv->id,
            'user_id' => $this->userA->id,
            'role' => 'owner',
        ]);
        $this->assertDatabaseHas('conversation_members', [
            'conversation_id' => $conv->id,
            'user_id' => $this->userB->id,
            'role' => 'member',
        ]);

        // Alice (owner) adds Charlie
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson("/api/v1/conversations/{$convPublicId}/members", [
                'user_id' => $this->userC->public_id,
            ])
            ->assertStatus(200);

        $this->assertDatabaseHas('conversation_members', [
            'conversation_id' => $conv->id,
            'user_id' => $this->userC->id,
            'role' => 'member',
        ]);

        // Bob (member) tries to add someone -> 403
        $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->postJson("/api/v1/conversations/{$convPublicId}/members", [
                'user_id' => $this->userC->public_id,
            ])
            ->assertStatus(403);

        // Charlie leaves group voluntarily
        $this->withHeader('Authorization', "Bearer {$this->tokenC}")
            ->deleteJson("/api/v1/conversations/{$convPublicId}/members/{$this->userC->public_id}")
            ->assertStatus(200);

        $this->assertNotNull(
            ConversationMember::where('conversation_id', $conv->id)->where('user_id', $this->userC->id)->value('left_at')
        );

        // Charlie is now inactive and cannot post message -> 403
        $this->withHeader('Authorization', "Bearer {$this->tokenC}")
            ->postJson("/api/v1/conversations/{$convPublicId}/messages", ['body' => 'I left!'])
            ->assertStatus(403);

        // Charlie cannot read messages -> 403
        $this->withHeader('Authorization', "Bearer {$this->tokenC}")
            ->getJson("/api/v1/conversations/{$convPublicId}/messages")
            ->assertStatus(403);
    }

    public function test_client_message_id_deduplication(): void
    {
        $conv = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);

        // First send
        $res1 = $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson("/api/v1/conversations/{$conv->public_id}/messages", [
                'body' => 'Hello!',
                'client_message_id' => 'client-msg-12345',
            ])
            ->assertStatus(201);

        $msgId1 = $res1->json('data.id');

        // Retry with same client_message_id -> returns same message without inserting duplicate
        $res2 = $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson("/api/v1/conversations/{$conv->public_id}/messages", [
                'body' => 'Hello!',
                'client_message_id' => 'client-msg-12345',
            ])
            ->assertStatus(201);

        $msgId2 = $res2->json('data.id');
        $this->assertEquals($msgId1, $msgId2);
        $this->assertEquals(1, Message::where('conversation_id', $conv->id)->count());
    }

    public function test_reply_to_validation_rejects_cross_conversation_targets(): void
    {
        $conv1 = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        $conv2 = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);

        ConversationMember::create(['conversation_id' => $conv1->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);
        ConversationMember::create(['conversation_id' => $conv2->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);

        // Message in conv2
        $msgInConv2 = Message::create([
            'institution_id' => $this->inst1->id,
            'conversation_id' => $conv2->id,
            'sender_id' => $this->userA->id,
            'body' => 'Conv 2 Message',
            'created_at' => now(),
        ]);

        // Replying in conv1 pointing to message in conv2 -> 422 INVALID_REPLY_TARGET
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson("/api/v1/conversations/{$conv1->public_id}/messages", [
                'body' => 'Cross reply',
                'reply_to_message_id' => $msgInConv2->public_id,
            ])
            ->assertStatus(422);
    }

    public function test_message_edit_within_and_past_window(): void
    {
        $conv = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userB->id, 'role' => 'member', 'joined_at' => now()]);

        $msg = Message::create([
            'institution_id' => $this->inst1->id,
            'conversation_id' => $conv->id,
            'sender_id' => $this->userA->id,
            'body' => 'Original text',
            'created_at' => now(),
        ]);

        // Bob tries to edit Alice's message -> 403
        $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->patchJson("/api/v1/messages/{$msg->public_id}", ['body' => 'Hacked edit'])
            ->assertStatus(403);

        // Alice edits within window -> 200
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->patchJson("/api/v1/messages/{$msg->public_id}", ['body' => 'Corrected text'])
            ->assertStatus(200)
            ->assertJsonPath('data.body', 'Corrected text');

        // Past 15 minutes window -> 422 MESSAGE_EDIT_WINDOW_EXPIRED
        $msg->update(['created_at' => now()->subMinutes(20)]);

        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->patchJson("/api/v1/messages/{$msg->public_id}", ['body' => 'Too late edit'])
            ->assertStatus(422);
    }

    public function test_message_deletion_creates_tombstone_preserving_db_row(): void
    {
        $conv = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);

        $msg = Message::create([
            'institution_id' => $this->inst1->id,
            'conversation_id' => $conv->id,
            'sender_id' => $this->userA->id,
            'body' => 'Sensitive message',
            'created_at' => now(),
        ]);

        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->deleteJson("/api/v1/messages/{$msg->public_id}")
            ->assertStatus(200)
            ->assertJsonPath('data.is_deleted', true)
            ->assertJsonPath('data.body', null);

        // Row is preserved in database for moderation evidence
        $dbMsg = Message::find($msg->id);
        $this->assertNotNull($dbMsg);
        $this->assertNotNull($dbMsg->deleted_at);
        $this->assertNull($dbMsg->body);
    }

    public function test_reactions_add_and_remove(): void
    {
        $conv = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);

        $msg = Message::create([
            'institution_id' => $this->inst1->id,
            'conversation_id' => $conv->id,
            'sender_id' => $this->userA->id,
            'body' => 'Great news!',
            'created_at' => now(),
        ]);

        // Add reaction
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson("/api/v1/messages/{$msg->public_id}/reactions", ['emoji' => '🔥'])
            ->assertStatus(200)
            ->assertJsonPath('data.emoji', '🔥');

        $this->assertDatabaseHas('message_reactions', [
            'message_id' => $msg->id,
            'user_id' => $this->userA->id,
            'emoji' => '🔥',
        ]);

        // Remove reaction
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->deleteJson("/api/v1/messages/{$msg->public_id}/reactions/🔥")
            ->assertStatus(200);

        $this->assertDatabaseMissing('message_reactions', [
            'message_id' => $msg->id,
            'user_id' => $this->userA->id,
            'emoji' => '🔥',
        ]);
    }

    public function test_mark_read_and_unread_counts(): void
    {
        $conv = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        $memA = ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);
        $memB = ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userB->id, 'role' => 'member', 'joined_at' => now()]);

        // Alice sends 3 messages
        $msg1 = Message::create(['institution_id' => $this->inst1->id, 'conversation_id' => $conv->id, 'sender_id' => $this->userA->id, 'body' => 'Msg 1', 'created_at' => now()]);
        $msg2 = Message::create(['institution_id' => $this->inst1->id, 'conversation_id' => $conv->id, 'sender_id' => $this->userA->id, 'body' => 'Msg 2', 'created_at' => now()]);
        $msg3 = Message::create(['institution_id' => $this->inst1->id, 'conversation_id' => $conv->id, 'sender_id' => $this->userA->id, 'body' => 'Msg 3', 'created_at' => now()]);

        $conv->update(['last_message_id' => $msg3->id, 'last_message_at' => $msg3->created_at]);

        // Bob checks inbox: unread count should be 3
        $listRes = $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->getJson('/api/v1/conversations')
            ->assertStatus(200);

        $convData = collect($listRes->json('data'))->firstWhere('id', $conv->public_id);
        $this->assertEquals(3, $convData['unread_count']);

        // Bob marks read up to msg2
        $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->postJson("/api/v1/conversations/{$conv->public_id}/read", [
                'last_message_id' => $msg2->public_id,
            ])
            ->assertStatus(200);

        $this->assertEquals($msg2->id, $memB->fresh()->last_read_message_id);

        // Bob checks inbox again: unread count should now be 1 (only msg3)
        $listRes2 = $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->getJson('/api/v1/conversations')
            ->assertStatus(200);

        $convData2 = collect($listRes2->json('data'))->firstWhere('id', $conv->public_id);
        $this->assertEquals(1, $convData2['unread_count']);
    }

    public function test_keyset_cursor_pagination(): void
    {
        $conv = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);

        for ($i = 1; $i <= 5; $i++) {
            Message::create([
                'institution_id' => $this->inst1->id,
                'conversation_id' => $conv->id,
                'sender_id' => $this->userA->id,
                'body' => "Message {$i}",
                'created_at' => now()->addSeconds($i),
            ]);
        }

        // Fetch page 1 (limit 2)
        $page1 = $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->getJson("/api/v1/conversations/{$conv->public_id}/messages?limit=2")
            ->assertStatus(200)
            ->assertJsonCount(2, 'data');

        $this->assertTrue($page1->json('meta.has_more'));
        $nextCursor = $page1->json('meta.next_cursor');
        $this->assertNotNull($nextCursor);

        // Fetch page 2 with cursor
        $page2 = $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->getJson("/api/v1/conversations/{$conv->public_id}/messages?limit=2&cursor={$nextCursor}")
            ->assertStatus(200)
            ->assertJsonCount(2, 'data');

        $this->assertTrue($page2->json('meta.has_more'));
        $nextCursor2 = $page2->json('meta.next_cursor');

        // Fetch page 3 (remaining 1)
        $page3 = $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->getJson("/api/v1/conversations/{$conv->public_id}/messages?limit=2&cursor={$nextCursor2}")
            ->assertStatus(200)
            ->assertJsonCount(1, 'data');

        $this->assertFalse($page3->json('meta.has_more'));
        $this->assertNull($page3->json('meta.next_cursor'));
    }

    public function test_content_moderation_freezes_snapshot_and_enforces_membership(): void
    {
        $conv = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userB->id, 'role' => 'member', 'joined_at' => now()]);

        $msg = Message::create([
            'institution_id' => $this->inst1->id,
            'conversation_id' => $conv->id,
            'sender_id' => $this->userB->id,
            'body' => 'Offensive content',
            'created_at' => now(),
        ]);

        // Outsider Charlie tries to report Bob's private message -> 403
        $this->withHeader('Authorization', "Bearer {$this->tokenC}")
            ->postJson('/api/v1/content-reports', [
                'target_type' => 'message',
                'target_id' => $msg->public_id,
                'reason' => 'harassment',
                'details' => 'Probing report',
            ])
            ->assertStatus(403);

        // Active member Alice reports message -> 201
        $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->postJson('/api/v1/content-reports', [
                'target_type' => 'message',
                'target_id' => $msg->public_id,
                'reason' => 'harassment',
                'details' => 'Bob insulted me',
            ])
            ->assertStatus(201);

        $report = ContentReport::where('target_id', $msg->public_id)->firstOrFail();
        $this->assertNotNull($report->target_snapshot_json);
        $this->assertEquals('Offensive content', $report->target_snapshot_json['body']);

        // Bob tries to destroy evidence by deleting his message
        $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->deleteJson("/api/v1/messages/{$msg->public_id}")
            ->assertStatus(200);

        // Moderator still has the frozen snapshot intact!
        $this->assertEquals('Offensive content', $report->fresh()->target_snapshot_json['body']);
    }

    public function test_broadcasting_channel_authorization(): void
    {
        $conv = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);

        $channelCallback = function (User $user, string $conversationPublicId): bool {
            return ConversationMember::query()
                ->whereHas('conversation', fn ($q) => $q->where('public_id', $conversationPublicId)->where('institution_id', $user->institution_id))
                ->where('user_id', $user->id)
                ->whereNull('left_at')
                ->exists();
        };

        // Alice is member in same institution -> authorized
        $this->assertTrue($channelCallback($this->userA, $conv->public_id));

        // Bob is not member -> unauthorized
        $this->assertFalse($channelCallback($this->userB, $conv->public_id));

        // Dan is from another institution -> unauthorized
        $this->assertFalse($channelCallback($this->userOtherInst, $conv->public_id));

        // If Alice leaves conversation, access is revoked
        ConversationMember::where('conversation_id', $conv->id)->where('user_id', $this->userA->id)->update(['left_at' => now()]);
        $this->assertFalse($channelCallback($this->userA, $conv->public_id));
    }

    public function test_broadcasting_auth_endpoint_with_jwt(): void
    {
        config([
            'broadcasting.default' => 'pusher',
            'broadcasting.connections.pusher.key' => '88321de31184cf847d98',
            'broadcasting.connections.pusher.secret' => 'd6979cdb776ad17e0600',
            'broadcasting.connections.pusher.app_id' => '2216035',
            'broadcasting.connections.pusher.options.cluster' => 'eu',
        ]);
        require base_path('routes/channels.php');

        $conv = Conversation::create(['institution_id' => $this->inst1->id, 'type' => 'direct']);
        ConversationMember::create(['conversation_id' => $conv->id, 'user_id' => $this->userA->id, 'role' => 'member', 'joined_at' => now()]);

        // Alice (active member) -> 200 with Pusher HMAC auth signature
        $resp = $this->withHeader('Authorization', "Bearer {$this->tokenA}")
            ->post('/api/v1/broadcasting/auth', [
                'channel_name' => 'private-conversation.' . $conv->public_id,
                'socket_id' => '1234.5678',
            ]);

        $resp->assertStatus(200);
        $this->assertArrayHasKey('auth', $resp->json());

        // Bob (non-member) -> 403 Forbidden
        $this->withHeader('Authorization', "Bearer {$this->tokenB}")
            ->post('/api/v1/broadcasting/auth', [
                'channel_name' => 'private-conversation.' . $conv->public_id,
                'socket_id' => '1234.5678',
            ])
            ->assertStatus(403);
    }
}
