<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Application\Services;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Domain\Models\MessageReceipt;
use Illuminate\Database\Eloquent\Collection;
use Illuminate\Support\Facades\DB;
use Symfony\Component\HttpKernel\Exception\HttpException;

class ConversationService
{
    public function __construct(
        private readonly UserBlockService $userBlockService,
    ) {}

    public function createOrGetDirect(User $actor, User $recipient): Conversation
    {
        if ((int) $actor->institution_id !== (int) $recipient->institution_id) {
            throw new HttpException(404, 'User not found in your institution.');
        }

        if ($actor->id === $recipient->id) {
            throw new HttpException(422, 'Cannot start a direct conversation with yourself.');
        }

        if ($this->userBlockService->isBlockedEitherWay((int) $actor->id, (int) $recipient->id)) {
            throw new HttpException(403, 'USER_BLOCKED');
        }

        $minId = min($actor->id, $recipient->id);
        $maxId = max($actor->id, $recipient->id);
        $directPairHash = hash('sha256', "{$actor->institution_id}:{$minId}:{$maxId}");

        return DB::transaction(function () use ($actor, $recipient, $directPairHash): Conversation {
            $conversation = Conversation::query()
                ->where('direct_pair_hash', $directPairHash)
                ->first();

            if (! $conversation) {
                try {
                    $conversation = Conversation::query()->create([
                        'institution_id' => $actor->institution_id,
                        'type' => 'direct',
                        'direct_pair_hash' => $directPairHash,
                        'created_by' => $actor->id,
                        'title' => null,
                    ]);

                    ConversationMember::query()->create([
                        'conversation_id' => $conversation->id,
                        'user_id' => $actor->id,
                        'role' => 'member',
                        'joined_at' => now(),
                    ]);

                    ConversationMember::query()->create([
                        'conversation_id' => $conversation->id,
                        'user_id' => $recipient->id,
                        'role' => 'member',
                        'joined_at' => now(),
                    ]);
                } catch (\Throwable) {
                    $conversation = Conversation::query()
                        ->where('direct_pair_hash', $directPairHash)
                        ->firstOrFail();
                }
            }

            // Ensure both are active members
            ConversationMember::query()->updateOrCreate(
                ['conversation_id' => $conversation->id, 'user_id' => $actor->id],
                ['left_at' => null, 'role' => 'member', 'joined_at' => now()]
            );

            ConversationMember::query()->updateOrCreate(
                ['conversation_id' => $conversation->id, 'user_id' => $recipient->id],
                ['left_at' => null, 'role' => 'member', 'joined_at' => now()]
            );

            return $conversation->load(['members.user.roles', 'lastMessage.sender', 'lastMessage.replyTo.sender']);
        });
    }

    /**
     * @param  array<int, User>  $memberUsers
     */
    public function createGroup(User $actor, string $title, array $memberUsers): Conversation
    {
        foreach ($memberUsers as $user) {
            if ((int) $user->institution_id !== (int) $actor->institution_id) {
                throw new HttpException(404, 'All group members must belong to the same institution.');
            }

            if ($this->userBlockService->isBlockedEitherWay((int) $actor->id, (int) $user->id)) {
                throw new HttpException(403, 'USER_BLOCKED');
            }
        }

        return DB::transaction(function () use ($actor, $title, $memberUsers): Conversation {
            $conversation = Conversation::query()->create([
                'institution_id' => $actor->institution_id,
                'type' => 'group',
                'title' => $title,
                'created_by' => $actor->id,
            ]);

            ConversationMember::query()->create([
                'conversation_id' => $conversation->id,
                'user_id' => $actor->id,
                'role' => 'owner',
                'joined_at' => now(),
            ]);

            foreach ($memberUsers as $user) {
                if ($user->id !== $actor->id) {
                    ConversationMember::query()->create([
                        'conversation_id' => $conversation->id,
                        'user_id' => $user->id,
                        'role' => 'member',
                        'joined_at' => now(),
                    ]);
                }
            }

            return $conversation->load(['members.user.roles']);
        });
    }

    /**
     * @param  array<int, User>  $staffUsers
     */
    public function createDepartmentSupport(User $actor, Department $department, array $staffUsers, ?string $title = null): Conversation
    {
        return DB::transaction(function () use ($actor, $department, $staffUsers, $title): Conversation {
            $conversation = Conversation::query()->create([
                'institution_id' => $actor->institution_id,
                'type' => 'department_support',
                'title' => $title ?: ($department->name.' Support'),
                'department_id' => $department->id,
                'created_by' => $actor->id,
            ]);

            ConversationMember::query()->create([
                'conversation_id' => $conversation->id,
                'user_id' => $actor->id,
                'role' => 'member',
                'joined_at' => now(),
            ]);

            foreach ($staffUsers as $staff) {
                if ((int) $staff->id !== (int) $actor->id) {
                    ConversationMember::query()->create([
                        'conversation_id' => $conversation->id,
                        'user_id' => $staff->id,
                        'role' => 'admin',
                        'joined_at' => now(),
                    ]);
                }
            }

            return $conversation->load(['members.user.roles', 'department']);
        });
    }

    /**
     * List conversations for an actor.
     *
     * @return Collection<int, Conversation>
     */
    public function listUserConversations(User $actor, int $limit = 50): Collection
    {
        $conversations = Conversation::query()
            ->where('institution_id', $actor->institution_id)
            ->whereHas('members', function ($q) use ($actor): void {
                $q->where('user_id', $actor->id)->whereNull('left_at');
            })
            ->with([
                'lastMessage.sender',
                'lastMessage.replyTo.sender',
                'members' => function ($q): void {
                    $q->whereNull('left_at')->with('user.roles');
                },
                'department',
            ])
            ->orderByDesc(DB::raw('COALESCE(last_message_at, conversations.created_at)'))
            ->limit(min(100, max(1, $limit)))
            ->get();

        if ($conversations->isNotEmpty()) {
            $lastReadByConv = [];
            foreach ($conversations as $conv) {
                $member = $conv->members->firstWhere('user_id', $actor->id);
                $lastReadByConv[$conv->id] = $member?->last_read_message_id ?? 0;
            }

            $unreadCounts = Message::query()
                ->select('conversation_id', DB::raw('COUNT(*) as aggregate'))
                ->whereIn('conversation_id', array_keys($lastReadByConv))
                ->where('sender_id', '!=', $actor->id)
                ->whereNull('deleted_at')
                ->where(function ($q) use ($lastReadByConv): void {
                    foreach ($lastReadByConv as $convId => $lastReadId) {
                        $q->orWhere(function ($sub) use ($convId, $lastReadId): void {
                            $sub->where('conversation_id', $convId)
                                ->where('id', '>', $lastReadId);
                        });
                    }
                })
                ->groupBy('conversation_id')
                ->pluck('aggregate', 'conversation_id');

            foreach ($conversations as $conv) {
                $conv->setAttribute('unread_count', (int) ($unreadCounts[$conv->id] ?? 0));
            }
        }

        return $conversations;
    }

    public function addMember(User $actor, Conversation $conversation, User $target): ConversationMember
    {
        if ($conversation->type !== 'group') {
            throw new HttpException(422, 'Members can only be added to group conversations.');
        }

        $actorMembership = ConversationMember::query()
            ->where('conversation_id', $conversation->id)
            ->where('user_id', $actor->id)
            ->whereNull('left_at')
            ->first();

        if (! $actorMembership || ! in_array($actorMembership->role, ['owner', 'admin'], true)) {
            throw new HttpException(403, 'Only conversation owners or admins can add members.');
        }

        if ((int) $target->institution_id !== (int) $conversation->institution_id) {
            throw new HttpException(404, 'User does not belong to this institution.');
        }

        if ($this->userBlockService->isBlockedEitherWay((int) $actor->id, (int) $target->id)) {
            throw new HttpException(403, 'USER_BLOCKED');
        }

        return ConversationMember::query()->updateOrCreate(
            ['conversation_id' => $conversation->id, 'user_id' => $target->id],
            ['role' => 'member', 'joined_at' => now(), 'left_at' => null]
        );
    }

    public function removeMember(User $actor, Conversation $conversation, User $target): void
    {
        if ($conversation->type !== 'group') {
            throw new HttpException(422, 'Members can only be removed from group conversations.');
        }

        $targetMembership = ConversationMember::query()
            ->where('conversation_id', $conversation->id)
            ->where('user_id', $target->id)
            ->whereNull('left_at')
            ->firstOrFail();

        if ($actor->id === $target->id) {
            // User is leaving
            $targetMembership->update(['left_at' => now()]);

            return;
        }

        // Kick member: actor must be owner or admin
        $actorMembership = ConversationMember::query()
            ->where('conversation_id', $conversation->id)
            ->where('user_id', $actor->id)
            ->whereNull('left_at')
            ->first();

        if (! $actorMembership || ! in_array($actorMembership->role, ['owner', 'admin'], true)) {
            throw new HttpException(403, 'Only conversation owners or admins can remove members.');
        }

        if ($targetMembership->role === 'owner') {
            throw new HttpException(403, 'The conversation owner cannot be removed.');
        }

        $targetMembership->update(['left_at' => now()]);
    }

    public function markRead(User $actor, Conversation $conversation, ?string $lastMessagePublicId = null): void
    {
        $member = ConversationMember::query()
            ->where('conversation_id', $conversation->id)
            ->where('user_id', $actor->id)
            ->whereNull('left_at')
            ->first();

        if (! $member) {
            throw new HttpException(403, 'You are not an active member of this conversation.');
        }

        $targetMessage = null;
        if ($lastMessagePublicId !== null) {
            $targetMessage = Message::query()
                ->where('conversation_id', $conversation->id)
                ->where('public_id', $lastMessagePublicId)
                ->first();
        }

        if (! $targetMessage && $conversation->last_message_id) {
            $targetMessage = Message::query()->find($conversation->last_message_id);
        }

        if (! $targetMessage) {
            return;
        }

        $targetId = (int) $targetMessage->id;

        DB::transaction(function () use ($conversation, $actor, $targetId): void {
            $member = ConversationMember::query()
                ->where('conversation_id', $conversation->id)
                ->where('user_id', $actor->id)
                ->whereNull('left_at')
                ->first();

            if ($member) {
                $newReadId = max((int) ($member->last_read_message_id ?? 0), $targetId);
                $member->update(['last_read_message_id' => $newReadId]);
            }

            $activeCount = ConversationMember::query()
                ->where('conversation_id', $conversation->id)
                ->whereNull('left_at')
                ->count();

            if ($conversation->type === 'direct' || $activeCount <= 25) {
                MessageReceipt::query()->updateOrCreate(
                    [
                        'message_id' => $targetId,
                        'user_id' => $actor->id,
                    ],
                    [
                        'delivered_at' => now(),
                        'read_at' => now(),
                    ]
                );
            }
        });
    }
}
