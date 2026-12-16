<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Events;

use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Http\Resources\MessageAttachmentResource;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcastNow;
use Illuminate\Foundation\Events\Dispatchable;
use Illuminate\Queue\SerializesModels;

class MessageSent implements ShouldBroadcastNow
{
    use Dispatchable, InteractsWithSockets, SerializesModels;

    public function __construct(
        public readonly Message $message,
        public readonly Conversation $conversation,
    ) {}

    /**
     * @return array<int, \Illuminate\Broadcasting\Channel>
     */
    public function broadcastOn(): array
    {
        return [
            new PrivateChannel('conversation.' . $this->conversation->public_id),
        ];
    }

    public function broadcastAs(): string
    {
        return 'message.sent';
    }

    /**
     * @return array<string, mixed>
     */
    public function broadcastWith(): array
    {
        $sender = $this->message->sender;

        return [
            'id' => $this->message->public_id,
            'conversation_id' => $this->conversation->public_id,
            'sender_id' => $sender?->public_id,
            'sender_name' => $sender?->name,
            'sender_avatar' => $sender?->avatar_media_id,
            'body' => $this->message->body,
            'message_type' => $this->message->message_type,
            'attachments' => MessageAttachmentResource::collection($this->message->attachments)->resolve(),
            'created_at' => $this->message->created_at?->toIso8601String(),
        ];
    }
}
