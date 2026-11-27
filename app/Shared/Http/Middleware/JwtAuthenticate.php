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
use Lcobucci\JWT\Signer\Key\InMemory;
use Lcobucci\JWT\Signer\Rsa\Sha256;
use Lcobucci\JWT\Token\Parser;
use Lcobucci\JWT\UnencryptedToken;
use Lcobucci\JWT\Validation\Constraint\LooseValidAt;
use Lcobucci\JWT\Validation\Constraint\SignedWith;
use Lcobucci\JWT\Validation\Validator;
use Psr\Clock\ClockInterface;
use Symfony\Component\HttpFoundation\Response;
use Throwable;

final class JwtAuthenticate
{
    public function __construct(
        private readonly DatabaseTokenBlacklist $blacklist,
        private readonly InstitutionContext $institutionContext,
    ) {
    }

    public function handle(Request $request, Closure $next): Response
    {
        $bearer = $request->bearerToken();
        if (! is_string($bearer) || $bearer === '') {
            return $this->unauthorized($request, 'Missing bearer token.');
        }

        try {
            $parser = new Parser(new JoseEncoder());
            $token = $parser->parse($bearer);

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
            $validator = new Validator();
            $valid = $validator->validate(
                $token,
                new SignedWith(new Sha256(), InMemory::plainText($publicKey)),
                new LooseValidAt($clock, new DateInterval("PT{$leewaySeconds}S")),
            );

            if (! $valid) {
                return $this->unauthorized($request, 'Token signature or validity check failed.');
            }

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

            if ($this->blacklist->isBlacklisted($jti)) {
                return $this->unauthorized($request, 'Token has been revoked.');
            }

            if ($this->blacklist->isBeforeUserWatermark($sub, $iat->getTimestamp())) {
                return $this->unauthorized($request, 'Token invalidated by user watermark.');
            }

            /** @var User|null $user */
            $user = User::query()->where('public_id', $sub)->first();
            if ($user === null) {
                return $this->unauthorized($request, 'Authenticated user not found.');
            }

            if ($user->tokens_invalid_before !== null && $iat->getTimestamp() <= $user->tokens_invalid_before->getTimestamp()) {
                return $this->unauthorized($request, 'Token invalidated by user watermark.');
            }

            if ($user->status !== 'active') {
                return $this->unauthorized($request, 'User account is not active.');
            }

            if ($user->tokens_invalid_before !== null && $iat->getTimestamp() <= $user->tokens_invalid_before->getTimestamp()) {
                return $this->unauthorized($request, 'Token invalidated by user watermark.');
            }

            $this->institutionContext->set($user->institution_id !== null ? (int) $user->institution_id : null);

            auth()->setUser($user);
            $request->setUserResolver(static fn (): User => $user);

            $request->attributes->set('jwt_jti', $jti);
            $request->attributes->set('jwt_exp', $exp->getTimestamp());
        } catch (Throwable) {
            return $this->unauthorized($request, 'Invalid or expired token.');
        }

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
