<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class SocialPostResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $group = $this->resource->relationLoaded('group') ? $this->group : null;

        return [
            'id' => $this->public_id,
            'group_id' => $group?->public_id ?? $this->social_group_id,
            'social_group_id' => $this->social_group_id,
            'author_id' => $this->author_id,
            'content' => $this->body,
            'body' => $this->body,
            'status' => $this->status,
            'visibility' => $group?->is_private ? 'group' : 'public',
            'likes_count' => (int) ($this->reactions_count ?? $this->likes_count ?? 0),
            'comments_count' => (int) ($this->comments_count ?? 0),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
