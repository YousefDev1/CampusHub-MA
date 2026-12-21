<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\RefreshToken;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserDevice;
use App\Shared\Auth\DatabaseTokenBlacklist;
use DateTimeImmutable;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use Lcobucci\JWT\Configuration;
use Lcobucci\JWT\Signer\Key\InMemory;
use Lcobucci\JWT\Signer\Rsa\Sha256;
use RuntimeException;

final class JwtTokenService
{
    public function __construct(
        private readonly DatabaseTokenBlacklist $blacklist,
    ) {
    }

    /**
     * Issue a new RS256 access token and opaque refresh token pair.
     *
     * @return array{access_token: string, refresh_token: string, token_type: string, expires_in: int}
     */
    public function issueTokenPair(
        User $user,
        ?string $deviceId,
        string $ip,
        ?string $userAgent,
        ?string $familyId = null,
    ): array {
        $familyId ??= (string) Str::ulid();
        $accessJti = (string) Str::ulid();
        $refreshJti = (string) Str::ulid();
        $secret = bin2hex(random_bytes(32));

        $accessTtl = (int) config('jwt.access_ttl', 900);
        $refreshTtlDays = (int) config('jwt.refresh_ttl_days', 14);
        $kid = (string) config('jwt.active_kid', 'k1');

        $accessToken = $this->signAccessToken($user, $accessJti, $familyId, $kid, $accessTtl);

        $numericDeviceId = null;
        if ($deviceId !== null && $deviceId !== '') {
            if (ctype_digit($deviceId)) {
                $numericDeviceId = (int) $deviceId;
            } else {
                $device = UserDevice::query()->firstOrCreate(
                    [
                        'user_id' => $user->id,
                        'device_uuid' => substr($deviceId, 0, 128),
                    ],
                    [
                        'platform' => 'android',
                        'is_active' => true,
                        'last_seen_at' => now(),
                    ]
                );
                $numericDeviceId = (int) $device->id;
            }
        }

        RefreshToken::query()->create([
            'jti' => $refreshJti,
            'family_id' => $familyId,
            'user_id' => $user->id,
            'token_hash' => hash('sha256', $secret),
            'device_id' => $numericDeviceId,
            'ip_address' => $ip,
            'expires_at' => now()->addDays($refreshTtlDays),
        ]);

        Cache::put("jwt:family_latest:{$familyId}", $accessJti, $accessTtl);

        return [
            'access_token' => $accessToken,
            'refresh_token' => "{$refreshJti}.{$secret}",
            'token_type' => 'Bearer',
            'expires_in' => $accessTtl,
        ];
    }

    /**
     * Rotate a presented refresh token, detecting reuse and revoking the family on compromise.
     *
     * @return array{access_token: string, refresh_token: string, token_type: string, expires_in: int}
     */
    public function rotateRefreshToken(string $presentedToken, string $ip, ?string $userAgent): array
    {
        $parts = explode('.', $presentedToken, 2);
        if (count($parts) !== 2 || $parts[0] === '' || $parts[1] === '') {
            throw new \Illuminate\Auth\AuthenticationException('AUTH_TOKEN_INVALID');
        }

        [$jti, $secret] = $parts;

        return DB::transaction(function () use ($jti, $secret, $ip, $userAgent): array {
            /** @var RefreshToken|null $token */
            $token = RefreshToken::query()
                ->where('jti', $jti)
                ->lockForUpdate()
                ->first();

            if ($token === null || ! hash_equals((string) $token->token_hash, hash('sha256', $secret))) {
                throw new \Illuminate\Auth\AuthenticationException('AUTH_TOKEN_INVALID');
            }

            if ($token->last_used_at !== null || $token->revoked_at !== null) {
                RefreshToken::query()
                    ->where('family_id', $token->family_id)
                    ->whereNull('revoked_at')
                    ->update([
                        'revoked_at' => now(),
                        'revoked_reason' => 'token_reuse',
                    ]);

                $latestAccessJti = Cache::get("jwt:family_latest:{$token->family_id}");
                if (is_string($latestAccessJti) && $latestAccessJti !== '') {
                    $accessTtl = (int) config('jwt.access_ttl', 900);
                    $this->blacklist->blacklistJti($latestAccessJti, now()->addSeconds($accessTtl), 'token_reuse');
                }

                throw new \Illuminate\Auth\AuthenticationException('AUTH_TOKEN_REUSED');
            }

            if ($token->expires_at->isPast()) {
                throw new \Illuminate\Auth\AuthenticationException('AUTH_TOKEN_EXPIRED');
            }

            /** @var User $user */
            $user = $token->user()->firstOrFail();

            if ($user->status !== 'active') {
                $token->forceFill([
                    'revoked_at' => now(),
                    'revoked_reason' => 'user_inactive',
                ])->save();

                throw new \Illuminate\Auth\AuthenticationException('USER_INACTIVE');
            }

            if ($user->tokens_invalid_before !== null && $token->created_at <= $user->tokens_invalid_before) {
                $token->forceFill([
                    'revoked_at' => now(),
                    'revoked_reason' => 'watermark_invalidated',
                ])->save();

                throw new \Illuminate\Auth\AuthenticationException('AUTH_TOKEN_REVOKED');
            }

            $token->forceFill(['last_used_at' => now()])->save();

            return $this->issueTokenPair(
                user: $user,
                deviceId: $token->device_id !== null ? (string) $token->device_id : null,
                ip: $ip,
                userAgent: $userAgent,
                familyId: $token->family_id,
            );
        });
    }

    public function revokeAccessToken(string $jti, int $remainingTtlSeconds): void
    {
        $this->blacklist->blacklistJti(
            $jti,
            now()->addSeconds(max(1, $remainingTtlSeconds)),
            'revoked',
        );
    }

    public function revokeAllUserTokens(User $user, string $reason): int
    {
        $revokedCount = RefreshToken::query()
            ->where('user_id', $user->id)
            ->whereNull('revoked_at')
            ->update([
                'revoked_at' => now(),
                'revoked_reason' => $reason,
            ]);

        $this->blacklist->setUserWatermark((string) $user->public_id, now());

        return $revokedCount;
    }

    private function signAccessToken(
        User $user,
        string $jti,
        string $familyId,
        string $kid,
        int $ttlSeconds,
    ): string {
        $keys = config("jwt.keys.{$kid}");
        if (! is_array($keys) || empty($keys['private']) || empty($keys['public'])) {
            throw new RuntimeException("JWT key pair not configured for kid: {$kid}", 500);
        }

        $config = Configuration::forAsymmetricSigner(
            new Sha256(),
            InMemory::plainText((string) $keys['private']),
            InMemory::plainText((string) $keys['public']),
        );

        $now = new DateTimeImmutable();
        $issuer = (string) config('jwt.issuer', 'http://localhost');

        return $config->builder()
            ->issuedBy($issuer)
            ->permittedFor($issuer)
            ->relatedTo((string) $user->public_id)
            ->identifiedBy($jti)
            ->issuedAt($now)
            ->canOnlyBeUsedAfter($now)
            ->expiresAt($now->modify("+{$ttlSeconds} seconds"))
            ->withHeader('kid', $kid)
            ->withClaim('inst', $user->institution_id)
            ->withClaim('fam', $familyId)
            ->withClaim('typ', 'access')
            ->getToken($config->signer(), $config->signingKey())
            ->toString();
    }
}
