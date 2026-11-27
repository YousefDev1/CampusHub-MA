<?php

declare(strict_types=1);

namespace App\Shared\Auth;

use App\Shared\Infrastructure\Models\JwtRevokedToken;
use Carbon\CarbonInterface;
use Illuminate\Support\Facades\Cache;

class DatabaseTokenBlacklist
{
    private const CACHE_PREFIX = 'jwt_blacklist:';
    private const WATERMARK_PREFIX = 'jwt_user_watermark:';

    public function blacklistJti(string $jti, CarbonInterface $expiresAt, ?string $reason = null): void
    {
        JwtRevokedToken::query()->updateOrCreate(
            ['jti' => $jti],
            [
                'reason' => $reason,
                'expires_at' => $expiresAt,
                'created_at' => now(),
            ]
        );

        $ttlSeconds = max(1, (int) now()->diffInSeconds($expiresAt, false));
        Cache::put(self::CACHE_PREFIX . $jti, true, $ttlSeconds);
    }

    public function isBlacklisted(string $jti): bool
    {
        $cacheKey = self::CACHE_PREFIX . $jti;

        if (Cache::has($cacheKey)) {
            return true;
        }

        $exists = JwtRevokedToken::query()
            ->where('jti', $jti)
            ->where('expires_at', '>', now())
            ->exists();

        if ($exists) {
            Cache::put($cacheKey, true, now()->addMinutes(15));
        }

        return $exists;
    }

    public function setUserWatermark(int|string $userId, CarbonInterface $watermark): void
    {
        Cache::forever(self::WATERMARK_PREFIX . $userId, $watermark->getTimestamp());
    }

    public function isBeforeUserWatermark(int|string $userId, int $issuedAtTimestamp): bool
    {
        $watermark = Cache::get(self::WATERMARK_PREFIX . $userId);

        if ($watermark === null) {
            return false;
        }

        return $issuedAtTimestamp <= (int) $watermark;
    }
}
