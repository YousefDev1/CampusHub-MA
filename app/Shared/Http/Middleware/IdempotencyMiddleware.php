<?php

declare(strict_types=1);

namespace App\Shared\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Symfony\Component\HttpFoundation\Response;

/**
 * Enforces idempotency for mutating requests carrying an Idempotency-Key header.
 */
final class IdempotencyMiddleware
{
    private const array MUTATING_METHODS = ['POST', 'PUT', 'PATCH'];

    public function handle(Request $request, Closure $next): Response
    {
        if (! in_array($request->method(), self::MUTATING_METHODS, true)) {
            return $next($request);
        }

        $key = $request->header('Idempotency-Key');

        if (! is_string($key) || $key === '') {
            return $next($request);
        }

        $user = $request->user();
        $scope = ($user?->institution_id ?? '0') . '|' . ($user?->id ?? 'anon');
        $keyHash = hash('sha256', $scope . '|' . $key);
        $fingerprint = hash('sha256', $request->method() . '|' . $request->path() . '|' . $request->getContent());

        return \Illuminate\Support\Facades\Cache::lock('idempotency:' . $keyHash, 10)->block(5, function () use ($request, $next, $keyHash, $fingerprint): Response {
            $existing = DB::table('idempotency_keys')->useWritePdo()->where('key_hash', $keyHash)->first();

            if ($existing !== null) {
                if ($existing->request_fingerprint !== $fingerprint) {
                    return response()->json([
                        'error' => [
                            'code' => 'IDEMPOTENCY_CONFLICT',
                            'message' => 'Idempotency-Key was already used with a different request payload.',
                            'details' => null,
                            'request_id' => $request->attributes->get('request_id'),
                        ],
                    ], 409);
                }

                if ($existing->response_status !== null) {
                    $decoded = json_decode((string) $existing->response_body, true);

                    return response()->json($decoded, (int) $existing->response_status);
                }
            }

            /** @var Response $response */
            $response = $next($request);

            if ($response->getStatusCode() < 400) {
                DB::table('idempotency_keys')->updateOrInsert(
                    ['key_hash' => $keyHash],
                    [
                        'request_fingerprint' => $fingerprint,
                        'response_status' => $response->getStatusCode(),
                        'response_body' => $response->getContent(),
                        'expires_at' => now()->addHours(24),
                        'updated_at' => now(),
                        'created_at' => $existing->created_at ?? now(),
                    ]
                );
            }

            return $response;
        });
    }
}
