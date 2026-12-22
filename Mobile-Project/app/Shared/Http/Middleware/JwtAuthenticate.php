<?php

declare(strict_types=1);

namespace App\Shared\Http\Middleware;

use App\Modules\Identity\Domain\Models\User;
use App\Shared\Auth\DatabaseTokenBlacklist;
use App\Shared\Domain\Context\InstitutionContext;
use Closure;
use DateInterval;
use DateTimeImmutable;
use DateTimeZone;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Lcobucci\JWT\Encoding\JoseEncoder;
use Lcobucci\JWT\Exception as JwtException;
use Lcobucci\JWT\Signer\Key\InMemory;
use Lcobucci\JWT\Signer\Rsa\Sha256;
use Lcobucci\JWT\Token\Parser;
use Lcobucci\JWT\UnencryptedToken;
use Lcobucci\JWT\Validation\Constraint\LooseValidAt;
use Lcobucci\JWT\Validation\Constraint\SignedWith;
use Lcobucci\JWT\Validation\Validator;
use Psr\Clock\ClockInterface;
use Symfony\Component\HttpFoundation\Response;

/**
 * Middleware (`jwt.auth`) that validates RS256 Bearer JWTs, checks revocation/blacklist,
 * verifies active account status, and binds the authenticated user & institution context.
 */
final class JwtAuthenticate
{
    public function __construct(
        private readonly DatabaseTokenBlacklist $blacklist,
        private readonly InstitutionContext $institutionContext,
    ) {
    }

    public function handle(Request $request, Closure $next): Response
    {
        // 1. Extract and parse the Bearer token
        $bearer = $request->bearerToken();
        if (! is_string($bearer) || $bearer === '') {
            return $this->unauthorized($request, 'Missing bearer token.');
        }

        try {
            $parser = new Parser(new JoseEncoder());
            $token = $parser->parse($bearer);
        } catch (JwtException) {
            return $this->unauthorized($request, 'Invalid or malformed token.');
        }

        if (! $token instanceof UnencryptedToken) {
            return $this->unauthorized($request, 'Invalid token format.');
        }

        $kid = $token->headers()->get('kid');
        if (! is_string($kid) || $kid === '') {
            return $this->unauthorized($request, 'Missing key identifier.');
        }

        $publicKey = config("jwt.keys.{$kid}.public");
        if (! is_string($publicKey) || $publicKey === '') {
            return $this->unauthorized($request, 'Unknown key identifier.');
        }

        $leewaySeconds = (int) config('jwt.leeway_seconds', 5);
        $clock = new class implements ClockInterface {
            public function now(): DateTimeImmutable
            {
                return new DateTimeImmutable('now', new DateTimeZone('UTC'));
            }
        };

        // 2. Verify RS256 signature and expiration window
        $validator = new Validator();
        try {
            $valid = $validator->validate(
                $token,
                new SignedWith(new Sha256(), InMemory::plainText($publicKey)),
                new LooseValidAt($clock, new DateInterval("PT{$leewaySeconds}S")),
            );
        } catch (JwtException) {
            return $this->unauthorized($request, 'Invalid or expired token.');
        }

        if (! $valid) {
            return $this->unauthorized($request, 'Token signature or validity check failed.');
        }

        // 3. Check token type, required claims, and revocation blacklist
        $claims = $token->claims();
        if ($claims->get('typ') !== 'access') {
            return $this->unauthorized($request, 'Invalid token type.');
        }

        $jti = (string) $claims->get('jti', '');
        $sub = (string) $claims->get('sub', '');
        $iat = $claims->get('iat');
        $exp = $claims->get('exp');

        if ($jti === '' || $sub === '' || $iat === null || $exp === null) {
            return $this->unauthorized($request, 'Missing required token claims.');
        }

        $fam = (string) $claims->get('fam', '');
        if ($fam !== '' && \Illuminate\Support\Facades\Cache::has("auth:revoked_family:{$fam}")) {
            return $this->unauthorized($request, 'Session has been revoked.');
        }

        if ($this->blacklist->isBlacklisted($jti)) {
            return $this->unauthorized($request, 'Token has been revoked.');
        }

        if ($this->blacklist->isBeforeUserWatermark($sub, $iat->getTimestamp())) {
            return $this->unauthorized($request, 'Token invalidated by user watermark.');
        }

        // 4. Load active user and attach to request/auth context
        /** @var User|null $user */
        $user = User::query()->with('roles')->where('public_id', $sub)->first();
        if ($user === null) {
            return $this->unauthorized($request, 'Authenticated user not found.');
        }

        if ($user->tokens_invalid_before !== null && $iat->getTimestamp() <= $user->tokens_invalid_before->getTimestamp()) {
            return $this->unauthorized($request, 'Token invalidated by user watermark.');
        }

        if ($user->status !== 'active') {
            return $this->unauthorized($request, 'User account is not active.');
        }

        $this->institutionContext->set($user->institution_id !== null ? (int) $user->institution_id : null);

        auth()->setUser($user);
        $request->setUserResolver(static fn (): User => $user);

        $request->attributes->set('jwt_jti', $jti);
        $request->attributes->set('jwt_exp', $exp->getTimestamp());
        $request->attributes->set('jwt_fam', $fam !== '' ? $fam : null);

        return $next($request);
    }

    private function unauthorized(Request $request, string $message): JsonResponse
    {
        return response()->json([
            'error' => [
                'code' => 'UNAUTHENTICATED',
                'message' => $message,
                'details' => null,
                'request_id' => $request->attributes->get('request_id'),
            ],
        ], 401);
    }
}
