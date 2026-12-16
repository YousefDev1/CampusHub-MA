<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Application\Services;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Domain\Models\MessageAttachment;
use App\Modules\ServicesSupport\Domain\Models\MessageReaction;
use App\Modules\ServicesSupport\Events\MessageSent;
use App\Shared\Infrastructure\Models\MediaFile;
use App\Shared\Outbox\OutboxPublisher;
use Illuminate\Auth\Access\AuthorizationException;
use Illuminate\Database\Eloquent\Collection;
use Illuminate\Support\Facades\DB;
use Symfony\Component\HttpKernel\Exception\HttpException;

class MessagingService
{
    public function __construct(
        private readonly OutboxPublisher $outboxPublisher,
        private readonly UserBlockService $userBlockService,
        private readonly \App\Modules\Communications\Application\Services\FcmPushService $fcmPushService,
    ) {}

    /**
     * Send a message in a conversation and record an outbox event.
     *
     * @param  array<string, mixed>  $data
     */
    public function sendMessage(Conversation $conversation, User|int $sender, array $data): Message
    {
        $senderUser = $sender instanceof User ? $sender : User::query()->findOrFail($sender);
        $senderId = (int) $senderUser->id;

        $isMember = ConversationMember::query()
            ->where('conversation_id', $conversation->id)
            ->where('user_id', $senderId)
            ->whereNull('left_at')
            ->exists();

        if (! $isMember) {
            throw new AuthorizationException('You are not a member of this conversation.');
        }

        if ($conversation->type === 'direct') {
            $otherMember = ConversationMember::query()
                ->where('conversation_id', $conversation->id)
                ->where('user_id', '!=', $senderId)
                ->first();

            if ($otherMember && $this->userBlockService->isBlockedEitherWay($senderId, (int) $otherMember->user_id)) {
                throw new HttpException(403, 'USER_BLOCKED');
            }
        }

        if (! empty($data['client_message_id'])) {
            $existing = Message::query()
                ->where('conversation_id', $conversation->id)
                ->where('sender_id', $senderId)
                ->where('client_message_id', $data['client_message_id'])
                ->first();

            if ($existing) {
                return $existing->load(['sender', 'attachments.mediaFile', 'reactions', 'replyTo.sender']);
            }
        }

        $replyToMessageId = null;
        if (! empty($data['reply_to_message_id'])) {
            $replyVal = (string) $data['reply_to_message_id'];
            $targetReply = Message::query()
                ->where(function ($q) use ($replyVal): void {
                    $q->where('public_id', $replyVal);
                    if (ctype_digit($replyVal)) {
                        $q->orWhere('id', (int) $replyVal);
                    }
                })
                ->first();

            if (! $targetReply || (int) $targetReply->conversation_id !== (int) $conversation->id) {
                throw new HttpException(422, 'INVALID_REPLY_TARGET');
            }

            $replyToMessageId = $targetReply->id;
        }

        $mediaFiles = [];
        if (! empty($data['media_ids']) && is_array($data['media_ids'])) {
            $mediaFiles = MediaFile::query()
                ->where('institution_id', $conversation->institution_id)
                ->whereIn('public_id', $data['media_ids'])
                ->where('uploaded_by', $senderId)
                ->where(function ($q): void {
                    $q->whereNull('scan_status')->orWhere('scan_status', '!=', 'infected');
                })
                ->get();
        }

        return DB::transaction(function () use ($conversation, $senderUser, $senderId, $data, $replyToMessageId, $mediaFiles): Message {
            $hasMedia = $mediaFiles instanceof \Illuminate\Support\Collection
                ? $mediaFiles->isNotEmpty()
                : ! empty($mediaFiles);
            $messageType = $hasMedia ? 'media' : ($data['message_type'] ?? 'text');

            $message = Message::query()->create([
                'institution_id' => $conversation->institution_id,
                'conversation_id' => $conversation->id,
                'sender_id' => $senderId,
                'client_message_id' => $data['client_message_id'] ?? null,
                'message_type' => $messageType,
                'body' => $data['body'] ?? null,
                'reply_to_message_id' => $replyToMessageId,
                'created_at' => now(),
            ]);

            foreach ($mediaFiles as $idx => $media) {
                MessageAttachment::query()->create([
                    'message_id' => $message->id,
                    'media_file_id' => $media->id,
                    'sort_order' => $idx,
                ]);
            }

            $conversation->update([
                'last_message_id' => $message->id,
                'last_message_at' => $message->created_at,
            ]);

            ConversationMember::query()
                ->where('conversation_id', $conversation->id)
                ->where('user_id', $senderId)
                ->update(['last_read_message_id' => $message->id]);

            $this->outboxPublisher->record(
                aggregateType: 'message',
                aggregateId: (string) $message->public_id,
                eventType: 'message.sent',
                payload: [
                    'message_id' => $message->id,
                    'public_id' => $message->public_id,
                    'conversation_id' => $conversation->id,
                    'conversation_public_id' => $conversation->public_id,
                    'sender_id' => $senderId,
                    'sent_at' => $message->created_at?->toIso8601String(),
                ],
            );

            $message->load(['sender', 'attachments.mediaFile', 'reactions', 'replyTo.sender']);

            DB::afterCommit(function () use ($message, $conversation): void {
                try {
                    event(new MessageSent($message, $conversation));
                } catch (\Throwable) {
                    // Event dispatch failure should not affect message delivery
                }
            });

            try {
                $recipientIds = ConversationMember::query()
                    ->where('conversation_id', $conversation->id)
                    ->where('user_id', '!=', $senderId)
                    ->whereNull('left_at')
                    ->where(function ($q): void {
                        $q->whereNull('muted_until')->orWhere('muted_until', '<', now());
                    })
                    ->pluck('user_id');

                $preview = $message->body ?: 'Sent an attachment';
                DB::afterCommit(function () use ($recipientIds, $senderUser, $preview, $conversation, $message): void {
                    try {
                        foreach ($recipientIds as $recipientId) {
                            if (! $this->fcmPushService->isChannelEnabled((int) $recipientId, 'push', 'messages')) {
                                continue;
                            }

                            $this->fcmPushService->sendToUserDevices(
                                userId: (int) $recipientId,
                                title: $senderUser->name,
                                body: mb_strimwidth((string) $preview, 0, 120, '...'),
                                data: [
                                    'type' => 'chat_message',
                                    'conversation_id' => $conversation->public_id,
                                    'message_id' => $message->public_id,
                                ],
                            );
                        }
                    } catch (\Throwable) {
                        // Push failure should not affect message delivery
                    }
                });
            } catch (\Throwable) {
                // Push failure should not roll back message delivery
            }

            return $message;
        });
    }

    /**
     * List messages in a conversation using keyset cursor pagination.
     *
     * @return array{items: Collection<int, Message>, next_cursor: string|int|null, has_more: bool}
     */
    public function listMessages(
        Conversation $conversation,
        string|int|null $cursor = null,
        string|int|null $beforeId = null,
        int $limit = 30
    ): array {
        $limit = max(1, min($limit, 100));

        $targetBeforeId = null;
        if ($beforeId !== null) {
            if (ctype_digit((string) $beforeId)) {
                $targetBeforeId = (int) $beforeId;
            } else {
                $resolvedBeforeId = Message::query()
                    ->where('conversation_id', $conversation->id)
                    ->where('public_id', (string) $beforeId)
                    ->value('id');

                if ($resolvedBeforeId !== null) {
                    $targetBeforeId = (int) $resolvedBeforeId;
                }
            }
        }

        if ($cursor !== null) {
            if (ctype_digit((string) $cursor)) {
                $targetBeforeId = (int) $cursor;
            } else {
                $resolvedId = Message::query()
                    ->where('conversation_id', $conversation->id)
                    ->where('public_id', (string) $cursor)
                    ->value('id');

                if ($resolvedId !== null) {
                    $targetBeforeId = (int) $resolvedId;
                }
            }
        }

        $query = Message::query()
            ->where('conversation_id', $conversation->id);

        if ($targetBeforeId !== null) {
            $query->where('id', '<', $targetBeforeId);
        }

        $items = $query
            ->with(['sender', 'attachments.mediaFile', 'reactions', 'replyTo.sender'])
            ->orderByDesc('id')
            ->limit($limit + 1)
            ->get();

        $hasMore = $items->count() > $limit;
        if ($hasMore) {
            $items = $items->slice(0, $limit)->values();
        }

        $nextCursor = null;
        if ($hasMore && $items->isNotEmpty()) {
            $lastItem = $items->last();
            $nextCursor = $lastItem ? (string) $lastItem->public_id : null;
        }

        return [
            'items' => $items,
            'next_cursor' => $nextCursor,
            'has_more' => $hasMore,
        ];
    }

    public function editMessage(User $actor, Message $message, string $newBody): Message
    {
        if ((int) $message->sender_id !== (int) $actor->id) {
            throw new HttpException(403, 'You are not the author of this message.');
        }

        if ($message->isDeleted()) {
            throw new HttpException(422, 'Cannot edit a deleted message.');
        }

        $windowMinutes = (int) config('chat.message_edit_window_minutes', 15);
        if ($message->created_at->addMinutes($windowMinutes)->isPast()) {
            throw new HttpException(422, 'MESSAGE_EDIT_WINDOW_EXPIRED');
        }

        $message->update([
            'body' => $newBody,
            'edited_at' => now(),
        ]);

        $this->outboxPublisher->record(
            aggregateType: 'message',
            aggregateId: (string) $message->public_id,
            eventType: 'message.edited',
            payload: [
                'message_id' => $message->id,
                'public_id' => $message->public_id,
                'conversation_id' => $message->conversation_id,
                'edited_at' => $message->edited_at?->toIso8601String(),
            ],
        );

        return $message->fresh(['sender', 'attachments.mediaFile', 'reactions', 'replyTo.sender']);
    }

    public function deleteMessage(User $actor, Message $message): Message
    {
        $isAuthor = (int) $message->sender_id === (int) $actor->id;

        $isAdminOrOwner = ConversationMember::query()
            ->where('conversation_id', $message->conversation_id)
            ->where('user_id', $actor->id)
            ->whereIn('role', ['owner', 'admin'])
            ->whereNull('left_at')
            ->exists();

        if (! $isAuthor && ! $isAdminOrOwner) {
            throw new HttpException(403, 'You do not have permission to delete this message.');
        }

        $message->update([
            'deleted_at' => now(),
            'body' => null,
        ]);

        $this->outboxPublisher->record(
            aggregateType: 'message',
            aggregateId: (string) $message->public_id,
            eventType: 'message.deleted',
            payload: [
                'message_id' => $message->id,
                'public_id' => $message->public_id,
                'conversation_id' => $message->conversation_id,
                'deleted_at' => $message->deleted_at?->toIso8601String(),
            ],
        );

        return $message->fresh(['sender', 'attachments.mediaFile', 'reactions', 'replyTo.sender']);
    }

    public function react(User $actor, Message $message, string $emoji): MessageReaction
    {
        $isMember = ConversationMember::query()
            ->where('conversation_id', $message->conversation_id)
            ->where('user_id', $actor->id)
            ->whereNull('left_at')
            ->exists();

        if (! $isMember) {
            throw new HttpException(403, 'You are not a member of this conversation.');
        }

        return MessageReaction::query()->updateOrCreate(
            [
                'message_id' => $message->id,
                'user_id' => $actor->id,
                'emoji' => $emoji,
            ],
            [
                'created_at' => now(),
            ]
        );
    }

    public function removeReaction(User $actor, Message $message, string $emoji): void
    {
        $isMember = ConversationMember::query()
            ->where('conversation_id', $message->conversation_id)
            ->where('user_id', $actor->id)
            ->whereNull('left_at')
            ->exists();

        if (! $isMember) {
            throw new HttpException(403, 'You are not a member of this conversation.');
        }

        MessageReaction::query()
            ->where('message_id', $message->id)
            ->where('user_id', $actor->id)
            ->where('emoji', $emoji)
            ->delete();
    }
}
