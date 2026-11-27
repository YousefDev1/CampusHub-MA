<?php

declare(strict_types=1);

namespace App\Modules\Library\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class BookResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $authors = $this->resource->relationLoaded('authors')
            ? $this->authors->pluck('name')->values()->all()
            : [];

        return [
            'id' => $this->public_id,
            'isbn' => $this->isbn,
            'title' => $this->title,
            'author' => $authors[0] ?? null,
            'authors' => $authors,
            'total_copies' => (int) ($this->total_copies ?? 0),
            'available_copies' => (int) ($this->available_copies ?? 0),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
