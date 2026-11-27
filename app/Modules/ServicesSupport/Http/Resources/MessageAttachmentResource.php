<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class MessageAttachmentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'media_id' => $this->mediaFile?->public_id,
            'original_name' => $this->mediaFile?->original_name,
            'mime_type' => $this->mediaFile?->mime_type,
            'size_bytes' => $this->mediaFile?->size_bytes,
            'sort_order' => $this->sort_order,
        ];
    }
}
