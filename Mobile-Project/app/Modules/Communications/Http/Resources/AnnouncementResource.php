<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class AnnouncementResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $author = $this->resource->relationLoaded('author')
            ? $this->author
            : ($this->author_id ? $this->author()->first() : null);

        $offering = $this->resource->relationLoaded('courseOffering')
            ? $this->courseOffering
            : ($this->course_offering_id ? $this->courseOffering()->with('course')->first() : null);

        $scope = $this->scope;
        if ($scope === null && $this->resource->relationLoaded('audiences')) {
            $scope = $this->audiences->first()?->target_type;
        }

        $attributes = $this->resource->getAttributes();
        $userId = $request->user()?->id;
        if (array_key_exists('is_read', $attributes)) {
            $isRead = (bool) $attributes['is_read'];
        } elseif ($userId !== null && $this->resource->relationLoaded('reads')) {
            $isRead = $this->reads->contains(fn ($r): bool => (int) $r->user_id === (int) $userId);
        } elseif ($userId !== null) {
            $isRead = DB::table('announcement_reads')
                ->where('announcement_id', $this->id)
                ->where('user_id', $userId)
                ->exists();
        } else {
            $isRead = false;
        }

        return [
            'id' => $this->public_id,
            'author_id' => $author?->public_id ?? $this->author_id,
            'author_name' => $author?->name,
            'author_name_ar' => $author?->name_ar,
            'title' => $this->title,
            'title_ar' => $this->title_ar,
            'body' => $this->body,
            'body_ar' => $this->body_ar,
            'priority' => $this->priority,
            'scope' => $scope ?? 'institution',
            'course_code' => $offering?->course?->code,
            'status' => $this->status,
            'is_pinned' => (bool) ($this->is_pinned ?? false),
            'is_read' => $isRead,
            'published_at' => $this->formatTimestamp($this->published_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
