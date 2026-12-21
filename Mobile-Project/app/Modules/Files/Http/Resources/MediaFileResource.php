<?php

namespace App\Modules\Files\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class MediaFileResource extends BaseResource
{
    protected ?string $uploadUrl = null;
    protected ?int $expiresInSeconds = null;

    public function withUploadUrl(string $url, int $expiresInSeconds = 900): self
    {
        $this->uploadUrl = $url;
        $this->expiresInSeconds = $expiresInSeconds;

        return $this;
    }

    public function toArray(Request $request): array
    {
        $data = [
            'id' => $this->public_id,
            'media_public_id' => $this->public_id,
            'original_name' => $this->original_name,
            'mime_type' => $this->mime_type,
            'size_bytes' => (int) $this->size_bytes,
            'scan_status' => $this->scan_status,
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];

        if ($this->uploadUrl !== null) {
            $data['upload_url'] = $this->uploadUrl;
            $data['expires_in_seconds'] = $this->expiresInSeconds;
        }

        return $data;
    }
}

