<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\LoginAudit;
use App\Modules\Identity\Domain\Models\RefreshToken;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Auth\AuthenticationException;
use Illuminate\Support\Facades\Hash;
use Lcobucci\JWT\Encoding\JoseEncoder;
use Lcobucci\JWT\Token\Parser;
use Throwable;

final class AuthService
{
    public function __construct(
        private readonly JwtTokenService $jwtTokenService,
    ) {}

    public function login(array $credentials): array
    {
        $userCode = trim((string) $credentials['user_code']);
        $user = User::withoutGlobalScopes()
            ->where('user_code', $userCode)
            ->first();

        if (! $user || ! Hash::check($credentials['password'], $user->password)) {
            LoginAudit::create([
                'institution_id' => $user?->institution_id,
                'user_id' => $user?->id,
                'email' => $user?->email ?? $userCode,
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
                'email' => $user->email ?? $userCode,
                'event_type' => 'login_blocked_inactive',
                'ip_address' => request()->ip(),
                'user_agent' => request()->userAgent(),
                'occurred_at' => now(),
            ]);

            throw new AuthenticationException('Account is not active.');
        }

        $tokens = $this->jwtTokenService->issueTokenPair(
            $user,
            $credentials['device_id'] ?? null,
            request()->ip() ?? '127.0.0.1',
            request()->userAgent()
        );

        $user->forceFill(['last_login_at' => now()])->save();
        $user->loadMissing(['institution', 'roles', 'profile']);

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
}
