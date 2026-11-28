<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class UserResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $profile = $this->resource->relationLoaded('profile') ? $this->profile : null;

        return [
            'id' => $this->public_id,
            'user_code' => $this->user_code,
            'name' => $this->name,
            'name_ar' => $this->name_ar,
            'email' => $this->email,
            'phone' => $this->phone,
            'avatar_media_id' => $this->avatar_media_id,
            'bio' => $profile?->bio,
            'preferred_locale' => $profile?->preferred_locale ?? 'en',
            'timezone' => $profile?->timezone ?? 'UTC',
            'status' => $this->status,
            'two_factor_enabled' => (bool) $this->two_factor_enabled,
            'privacy_settings' => $profile?->privacy_settings,
            'institution' => InstitutionResource::make($this->whenLoaded('institution')),
            'roles' => RoleResource::collection($this->whenLoaded('roles')),
            'last_login_at' => $this->formatTimestamp($this->last_login_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
