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
        return [
            'id' => $this->public_id,
            'group_id' => $this->group_id,
            'author_id' => $this->author_id,
            'content' => $this->content,
            'visibility' => $this->visibility,
            'likes_count' => (int) ($this->likes_count ?? 0),
            'comments_count' => (int) ($this->comments_count ?? 0),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
