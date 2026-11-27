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
        return [
            'id' => $this->public_id,
            'author_id' => $this->author_id,
            'body' => $this->body,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
