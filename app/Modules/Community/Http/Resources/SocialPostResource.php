<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class SocialPostResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $group = $this->resource->relationLoaded('group') ? $this->group : null;
        $author = $this->resource->relationLoaded('author')
            ? $this->author
            : $this->author()->with('roles')->first();

        $userId = auth()->id();

        if ($userId !== null && $this->resource->relationLoaded('reactions')) {
            $isLiked = $this->reactions->contains(fn ($r): bool => (int) $r->user_id === (int) $userId);
        } elseif ($userId !== null) {
            $isLiked = DB::table('social_reactions')
                ->where('social_post_id', $this->id)
                ->where('user_id', $userId)
                ->exists();
        } else {
            $isLiked = false;
        }

        $attributes = $this->resource->getAttributes();
        if (array_key_exists('is_saved', $attributes)) {
            $isSaved = (bool) $attributes['is_saved'];
        } elseif ($userId !== null) {
            $isSaved = DB::table('social_post_saves')
                ->where('social_post_id', $this->id)
                ->where('user_id', $userId)
                ->exists();
        } else {
            $isSaved = false;
        }

        return [
            'id' => $this->public_id,
            'group_id' => $group?->public_id ?? $this->social_group_id,
            'social_group_id' => $group?->public_id ?? $this->social_group_id,
            'author_id' => $author?->public_id ?? $this->author_id,
            'author' => $author ? [
                'id' => $author->public_id,
                'name' => $author->name,
                'name_ar' => $author->name_ar,
                'avatar_media_id' => $author->avatar_media_id,
                'role' => $author->roles->first()?->slug,
            ] : null,
            'content' => $this->body,
            'body' => $this->body,
            'media_ids' => is_array($this->media_ids) ? array_values($this->media_ids) : [],
            'status' => $this->status,
            'visibility' => $this->visibility ?? ($group?->is_private ? 'group' : 'public'),
            'likes_count' => (int) ($this->reactions_count ?? $this->likes_count ?? 0),
            'comments_count' => (int) ($this->comments_count ?? 0),
            'is_liked' => $isLiked,
            'is_saved' => $isSaved,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
