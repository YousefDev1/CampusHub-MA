<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class SocialGroupResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'name' => $this->name,
            'slug' => $this->slug,
            'type' => $this->type ?? 'group',
            'is_private' => (bool) $this->is_private,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
