<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class ConversationResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $title = $this->title;
        $otherMember = null;
        if ($this->type === 'direct' && $this->relationLoaded('members')) {
            $otherMember = $this->members->firstWhere('user_id', '!=', $request->user()?->id);
            if (! $title) {
                $title = $otherMember?->user?->name;
            }
        }

        return [
            'id' => $this->public_id,
            'type' => $this->type,
            'title' => $title,
            'subject' => $title,
            'participant_id' => $otherMember?->user?->public_id,
            'participant_role' => $otherMember?->user?->roles?->first()?->slug ?? $otherMember?->role,
            'unread_count' => (int) ($this->unread_count ?? 0),
            'last_message' => $this->lastMessage ? new MessageResource($this->lastMessage) : null,
            'members' => ConversationMemberResource::collection($this->whenLoaded('members')),
            'last_message_at' => $this->formatTimestamp($this->last_message_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
