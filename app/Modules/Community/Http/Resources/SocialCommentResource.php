<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class SocialCommentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $author = $this->resource->relationLoaded('author')
            ? $this->author
            : $this->author()->with('roles')->first();
        $post = $this->resource->relationLoaded('post') ? $this->post : null;

        return [
            'id' => $this->public_id,
            'post_id' => $post?->public_id ?? $this->social_post_id,
            'author_id' => $author?->public_id ?? $this->author_id,
            'author' => $author ? [
                'id' => $author->public_id,
                'name' => $author->name,
                'name_ar' => $author->name_ar,
                'avatar_media_id' => $author->avatar_media_id,
                'role' => $author->roles->first()?->slug,
            ] : null,
            'body' => $this->body,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
