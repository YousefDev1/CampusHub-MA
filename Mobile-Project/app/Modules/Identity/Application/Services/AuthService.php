<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\RefreshToken;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Auth\AuthenticationException;
use Illuminate\Support\Facades\Hash;
use Lcobucci\JWT\Encoding\JoseEncoder;
use Lcobucci\JWT\Token\Parser;
use Throwable;

/**
 * Core authentication service: verifies credentials, rotates refresh tokens, and revokes sessions.
 */
final class AuthService
{
    public function __construct(
        private readonly JwtTokenService $jwtTokenService,
    ) {}

    /**
     * Verifies email or user_code + hashed password and returns user + JWT pair.
     *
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
            throw new AuthenticationException('Invalid credentials.');
        }

        if ($user->status !== 'active') {
            throw new AuthenticationException('Account is not active.');
        }

        return $this->completeLogin($user, $credentials['device_id'] ?? null);
    }

    /** Rotates a valid refresh token into a new access/refresh pair. */
    public function refresh(string $refreshToken): array
    {
        return $this->jwtTokenService->rotateRefreshToken(
            $refreshToken,
            request()->ip() ?? '127.0.0.1',
            request()->userAgent()
        );
    }

    /** Blacklists the current access token JTI and revokes all refresh tokens in its family. */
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
        ]);

        return array_merge(['user' => $user], $tokens);
    }
}
