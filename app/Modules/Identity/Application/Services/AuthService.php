<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\LoginAudit;
use App\Modules\Identity\Domain\Models\RefreshToken;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Auth\AuthenticationException;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use Lcobucci\JWT\Encoding\JoseEncoder;
use Lcobucci\JWT\Token\Parser;
use Throwable;

final class AuthService
{
    public function __construct(
        private readonly JwtTokenService $jwtTokenService,
    ) {}

    /**
     * @param  array<string, mixed>  $credentials
     * @return array<string, mixed>
     */
    public function login(array $credentials): array
    {
        $rawIdentifier = trim((string) ($credentials['identifier'] ?? $credentials['user_code'] ?? $credentials['email'] ?? ''));

        $user = User::withoutGlobalScopes()
            ->where(function ($query) use ($rawIdentifier): void {
                if (filter_var($rawIdentifier, FILTER_VALIDATE_EMAIL)) {
                    $query->whereRaw('LOWER(email) = ?', [strtolower($rawIdentifier)]);
                } else {
                    $query->where('user_code', $rawIdentifier)
                        ->orWhereRaw('LOWER(email) = ?', [strtolower($rawIdentifier)]);
                }
            })
            ->first();

        if (! $user || ! Hash::check((string) $credentials['password'], $user->password)) {
            LoginAudit::create([
                'institution_id' => $user?->institution_id,
                'user_id' => $user?->id,
                'email' => $user?->email ?? $rawIdentifier,
                'event_type' => 'login_failed',
                'ip_address' => request()->ip(),
                'user_agent' => request()->userAgent(),
                'occurred_at' => now(),
            ]);

            throw new AuthenticationException('Invalid credentials.');
        }

        if ($user->status !== 'active') {
            LoginAudit::create([
                'institution_id' => $user->institution_id,
                'user_id' => $user->id,
                'email' => $user->email ?? $rawIdentifier,
                'event_type' => 'login_blocked_inactive',
                'ip_address' => request()->ip(),
                'user_agent' => request()->userAgent(),
                'occurred_at' => now(),
            ]);

            throw new AuthenticationException('Account is not active.');
        }

        if ($user->two_factor_enabled && ! empty($user->two_factor_secret)) {
            $totpCode = trim((string) ($credentials['totp_code'] ?? $credentials['code'] ?? ''));

            if ($totpCode === '') {
                $challengeToken = Str::random(64);
                Cache::put("auth:2fa_challenge:{$challengeToken}", [
                    'user_id' => $user->id,
                    'device_id' => $credentials['device_id'] ?? null,
                ], now()->addMinutes(5));

                return [
                    'two_factor_required' => true,
                    'challenge_token' => $challengeToken,
                    'temp_token' => $challengeToken,
                    'user_id' => $user->public_id,
                    'message' => 'Two-factor authentication code required.',
                ];
            }

            if (! $this->verifyTotpCode((string) $user->two_factor_secret, $totpCode)) {
                LoginAudit::create([
                    'institution_id' => $user->institution_id,
                    'user_id' => $user->id,
                    'email' => $user->email,
                    'event_type' => 'login_2fa_failed',
                    'ip_address' => request()->ip(),
                    'user_agent' => request()->userAgent(),
                    'occurred_at' => now(),
                ]);

                throw new AuthenticationException('Invalid two-factor authentication code.');
            }
        }

        return $this->completeLogin($user, $credentials['device_id'] ?? null);
    }

    /**
     * Verify a pending 2FA login challenge and issue tokens.
     *
     * @return array<string, mixed>
     */
    public function verifyLogin2Fa(string $challengeToken, string $code, ?string $deviceId = null): array
    {
        $cacheKey = "auth:2fa_challenge:{$challengeToken}";
        $attemptsKey = "auth:2fa_challenge_attempts:{$challengeToken}";
        $payload = Cache::get($cacheKey);
        if (! is_array($payload) || empty($payload['user_id'])) {
            throw new AuthenticationException('Two-factor login challenge is invalid or has expired.');
        }

        $attempts = (int) Cache::get($attemptsKey, 0);
        if ($attempts >= 5) {
            Cache::forget($cacheKey);
            Cache::forget($attemptsKey);
            throw new AuthenticationException('Too many invalid two-factor attempts. Please log in again.');
        }

        /** @var User|null $user */
        $user = User::withoutGlobalScopes()->find((int) $payload['user_id']);
        if (! $user || $user->status !== 'active') {
            throw new AuthenticationException('Account is not active.');
        }

        if (empty($user->two_factor_secret) || ! $this->verifyTotpCode((string) $user->two_factor_secret, $code)) {
            $nextAttempts = $attempts + 1;
            if ($nextAttempts >= 5) {
                Cache::forget($cacheKey);
                Cache::forget($attemptsKey);
            } else {
                Cache::put($attemptsKey, $nextAttempts, now()->addMinutes(10));
            }
            throw new AuthenticationException('Invalid two-factor authentication code.');
        }

        Cache::forget($cacheKey);
        Cache::forget($attemptsKey);

        return $this->completeLogin($user, $deviceId ?? ($payload['device_id'] ?? null));
    }

    public function refresh(string $refreshToken): array
    {
        return $this->jwtTokenService->rotateRefreshToken(
            $refreshToken,
            request()->ip() ?? '127.0.0.1',
            request()->userAgent()
        );
    }

    public function logout(string $bearerToken): void
    {
        if ($bearerToken === '') {
            return;
        }

        try {
            $token = (new Parser(new JoseEncoder()))->parse($bearerToken);
            $jti = (string) $token->claims()->get('jti', '');
            $fam = (string) $token->claims()->get('fam', '');
            $exp = $token->claims()->get('exp');
            $ttl = $exp ? max(1, $exp->getTimestamp() - time()) : 900;

            if ($jti !== '') {
                $this->jwtTokenService->revokeAccessToken($jti, $ttl);
            }

            if ($fam !== '') {
                RefreshToken::query()
                    ->where('family_id', $fam)
                    ->whereNull('revoked_at')
                    ->update([
                        'revoked_at' => now(),
                        'revoked_reason' => 'logout',
                    ]);
            }
        } catch (Throwable) {
            // Ignore malformed token on logout
        }
    }

    public function logoutAll(User $user): int
    {
        return $this->jwtTokenService->revokeAllUserTokens($user, 'logout_all');
    }

    public function verifyTotpCode(string $base32Secret, string $code): bool
    {
        $code = preg_replace('/\s+/', '', $code) ?? '';
        if (! preg_match('/^\d{6}$/', $code)) {
            return false;
        }

        $binaryKey = $this->base32Decode($base32Secret);
        if ($binaryKey === '') {
            return false;
        }

        $currentStep = (int) floor(time() / 30);
        for ($offset = -1; $offset <= 1; $offset++) {
            $counter = pack('N*', 0) . pack('N*', $currentStep + $offset);
            $hash = hash_hmac('sha1', $counter, $binaryKey, true);
            $offsetByte = ord($hash[19]) & 0x0F;
            $truncated = (
                ((ord($hash[$offsetByte]) & 0x7F) << 24) |
                ((ord($hash[$offsetByte + 1]) & 0xFF) << 16) |
                ((ord($hash[$offsetByte + 2]) & 0xFF) << 8) |
                (ord($hash[$offsetByte + 3]) & 0xFF)
            ) % 1000000;

            if (hash_equals(str_pad((string) $truncated, 6, '0', STR_PAD_LEFT), $code)) {
                return true;
            }
        }

        return false;
    }

    /**
     * @return array<string, mixed>
     */
    private function completeLogin(User $user, ?string $deviceId): array
    {
        $tokens = $this->jwtTokenService->issueTokenPair(
            $user,
            $deviceId,
            request()->ip() ?? '127.0.0.1',
            request()->userAgent()
        );

        $user->forceFill(['last_login_at' => now()])->save();
        $user->loadMissing([
            'institution',
            'roles',
            'profile',
            'student.department.faculty',
            'student.program',
            'student.advisor.user',
            'student.academicStandings',
        ]);

        LoginAudit::create([
            'institution_id' => $user->institution_id,
            'user_id' => $user->id,
            'email' => $user->email,
            'event_type' => 'login_success',
            'ip_address' => request()->ip(),
            'user_agent' => request()->userAgent(),
            'occurred_at' => now(),
        ]);

        return array_merge(['user' => $user], $tokens);
    }

    private function base32Decode(string $secret): string
    {
        $alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
        $secret = strtoupper(rtrim($secret, '='));
        $bits = '';
        $output = '';

        for ($i = 0, $len = strlen($secret); $i < $len; $i++) {
            $pos = strpos($alphabet, $secret[$i]);
            if ($pos === false) {
                return '';
            }
            $bits .= str_pad(decbin($pos), 5, '0', STR_PAD_LEFT);
            while (strlen($bits) >= 8) {
                $output .= chr((int) bindec(substr($bits, 0, 8)));
                $bits = substr($bits, 8);
            }
        }

        return $output;
    }
}
