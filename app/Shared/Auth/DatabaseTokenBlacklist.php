<?php

declare(strict_types=1);

namespace App\Shared\Auth;

use App\Shared\Infrastructure\Models\JwtRevokedToken;
use Carbon\CarbonInterface;
use Illuminate\Support\Facades\Cache;
use Throwable;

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
        try {
            Cache::put(self::CACHE_PREFIX . $jti, true, $ttlSeconds);
        } catch (Throwable) {
            // DB record is already persisted as source of truth
        }
    }

    public function isBlacklisted(string $jti): bool
    {
        $cacheKey = self::CACHE_PREFIX . $jti;

        try {
            if (Cache::has($cacheKey)) {
                return true;
            }
        } catch (Throwable) {
            // Fall through to indexed DB lookup on transient cache contention
        }

        return JwtRevokedToken::query()
            ->where('jti', $jti)
            ->where('expires_at', '>', now())
            ->exists();
    }

    public function setUserWatermark(int|string $userId, CarbonInterface $watermark): void
    {
        try {
            Cache::forever(self::WATERMARK_PREFIX . $userId, $watermark->getTimestamp());
        } catch (Throwable) {
            // User model tokens_invalid_before column also enforces watermark
        }
    }

    public function isBeforeUserWatermark(int|string $userId, int $issuedAtTimestamp): bool
    {
        try {
            $watermark = Cache::get(self::WATERMARK_PREFIX . $userId);
        } catch (Throwable) {
            return false;
        }

        if ($watermark === null) {
            return false;
        }

        return $issuedAtTimestamp <= (int) $watermark;
    }
}
