<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class MessageResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $isDeleted = $this->isDeleted();

        $reactions = [];
        if ($this->relationLoaded('reactions')) {
            $currentUserId = $request->user()?->id;
            $grouped = $this->reactions->groupBy('emoji');
            foreach ($grouped as $emoji => $group) {
                $reactions[] = [
                    'emoji' => $emoji,
                    'count' => $group->count(),
                    'reacted_by_me' => $currentUserId ? $group->contains('user_id', $currentUserId) : false,
                ];
            }
        }

        $replyToData = null;
        if ($this->relationLoaded('replyTo') && $this->replyTo) {
            $replySender = $this->replyTo->relationLoaded('sender') ? $this->replyTo->sender : null;
            $replyToData = [
                'id' => $this->replyTo->public_id,
                'sender_name' => $replySender?->name,
                'body' => $this->replyTo->isDeleted() ? null : $this->replyTo->body,
            ];
        }

        $sender = $this->relationLoaded('sender') ? $this->sender : null;

        return [
            'id' => $this->public_id,
            'cursor_id' => $this->id,
            'sender_id' => $sender?->public_id ?? $this->sender_id,
            'sender' => $sender ? [
                'id' => $sender->public_id,
                'name' => $sender->name,
                'email' => $sender->email,
            ] : null,
            'message_type' => $this->message_type ?? 'text',
            'body' => $isDeleted ? null : $this->body,
            'is_deleted' => $isDeleted,
            'attachments' => $isDeleted ? [] : MessageAttachmentResource::collection($this->whenLoaded('attachments')),
            'reactions' => $reactions,
            'reply_to' => $replyToData,
            'sent_at' => $this->formatTimestamp($this->created_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'edited_at' => $this->formatTimestamp($this->edited_at),
        ];
    }
}
