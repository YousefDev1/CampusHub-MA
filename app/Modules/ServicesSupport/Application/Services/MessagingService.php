<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Application\Services;

use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Shared\Outbox\OutboxPublisher;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class MessagingService
{
    public function __construct(
        private readonly OutboxPublisher $outboxPublisher,
    ) {}

    /**
     * Send a message in a conversation and record an outbox event.
     *
     * @param  array<string, mixed>  $data
     */
    public function sendMessage(Conversation $conversation, int $senderId, array $data): Message
    {
        return DB::transaction(function () use ($conversation, $senderId, $data): Message {
            $message = Message::query()->create([
                'conversation_id' => $conversation->id,
                'sender_id' => $senderId,
                'body' => $data['body'],
                'created_at' => now(),
            ]);

            $conversation->touch();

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
                    'sent_at' => $message->sent_at?->toIso8601String(),
                ],
            );

            return $message->fresh();
        });
    }

    /**
     * List messages in a conversation using keyset cursor pagination.
     *
     * @return array{items: Collection<int, Message>, next_cursor: int|null}
     */
    public function listMessages(Conversation $conversation, ?int $beforeId = null, int $limit = 30): array
    {
        $limit = max(1, min($limit, 100));

        $query = Message::query()
            ->where('conversation_id', $conversation->id);

        if ($beforeId !== null) {
            $query->where('id', '<', $beforeId);
        }

        $items = $query
            ->orderByDesc('id')
            ->limit($limit + 1)
            ->get();

        $hasMore = $items->count() > $limit;
        if ($hasMore) {
            $items = $items->slice(0, $limit)->values();
        }

        $nextCursor = $hasMore && $items->isNotEmpty() ? (int) $items->last()->id : null;

        return [
            'items' => $items,
            'next_cursor' => $nextCursor,
        ];
    }
}
