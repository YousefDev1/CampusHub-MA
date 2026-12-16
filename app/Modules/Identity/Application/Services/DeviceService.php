<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\RefreshToken;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserDevice;
use Illuminate\Database\Eloquent\Collection;

final class DeviceService
{
    public function listForUser(User $user): Collection
    {
        return UserDevice::query()
            ->where('user_id', $user->id)
            ->latest('id')
            ->get();
    }

    public function register(User $user, array $data, ?string $currentFamilyId = null): UserDevice
    {
        $deviceUuid = $data['device_uuid'] ?? $data['device_token'];

        $attributes = [
            'platform' => $data['platform'],
            'push_token' => $data['push_token'] ?? $data['device_token'] ?? null,
            'is_active' => true,
            'last_seen_at' => now(),
        ];

        if (array_key_exists('device_name', $data)) {
            $attributes['device_name'] = $data['device_name'];
        }

        $device = UserDevice::updateOrCreate(
            [
                'user_id' => $user->id,
                'device_uuid' => $deviceUuid,
            ],
            $attributes
        );

        $familyId = $currentFamilyId ?? request()?->attributes->get('jwt_fam');
        if (is_string($familyId) && $familyId !== '') {
            RefreshToken::query()
                ->where('user_id', $user->id)
                ->where('family_id', $familyId)
                ->whereNull('device_id')
                ->update(['device_id' => $device->id]);
        }

        return $device;
    }

    public function revoke(User $user, UserDevice $device): void
    {
        if ((int) $device->user_id !== (int) $user->id) {
            abort(403, 'Forbidden.');
        }

        $device->forceFill(['is_active' => false])->save();
    }
}
