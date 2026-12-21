<?php

declare(strict_types=1);

namespace App\Shared\Exceptions;

use Illuminate\Auth\Access\AuthorizationException;
use Illuminate\Auth\AuthenticationException;
use Illuminate\Database\Eloquent\ModelNotFoundException;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\ValidationException;
use InvalidArgumentException;
use Symfony\Component\HttpKernel\Exception\HttpExceptionInterface;
use Throwable;

/**
 * Renders exceptions into the standard API error envelope.
 */
final class ApiExceptionHandler
{
    public static function render(Throwable $e, Request $request): ?JsonResponse
    {
        $apiPrefix = trim((string) env('API_PREFIX', 'v1'), '/');
        $isApiRoute = $request->is('api/*')
            || $request->is('v1/*')
            || ($apiPrefix !== '' && $request->is($apiPrefix . '/*'))
            || in_array('api', $request->route()?->gatherMiddleware() ?? [], true);

        if (! $request->expectsJson() && ! $isApiRoute) {
            return null;
        }

        [$status, $code, $message, $details] = match (true) {
            $e instanceof ValidationException => [
                422,
                'VALIDATION_ERROR',
                'The given data was invalid.',
                $e->errors(),
            ],
            $e instanceof InvalidArgumentException => [
                422,
                'VALIDATION_ERROR',
                $e->getMessage() !== '' ? $e->getMessage() : 'The given data was invalid.',
                null,
            ],
            $e instanceof QueryException && self::isIntegrityConstraintViolation($e) => [
                409,
                'CONFLICT',
                'The operation could not be completed due to a data conflict or constraint violation.',
                null,
            ],
            $e instanceof AuthenticationException => [
                401,
                'UNAUTHENTICATED',
                $e->getMessage() !== '' ? $e->getMessage() : 'Unauthenticated.',
                null,
            ],
            $e instanceof AuthorizationException => [
                403,
                'FORBIDDEN',
                $e->getMessage() !== '' ? $e->getMessage() : 'This action is unauthorized.',
                null,
            ],
            $e instanceof ModelNotFoundException => [
                404,
                'NOT_FOUND',
                'Resource not found.',
                null,
            ],
            $e instanceof HttpExceptionInterface => [
                $e->getStatusCode(),
                self::httpCodeToErrorCode($e->getStatusCode()),
                $e->getMessage() !== '' ? $e->getMessage() : 'HTTP error.',
                null,
            ],
            default => [
                500,
                'INTERNAL_SERVER_ERROR',
                config('app.debug') ? $e->getMessage() : 'An unexpected error occurred.',
                null,
            ],
        };

        return response()->json([
            'error' => [
                'code' => $code,
                'message' => $message,
                'details' => $details,
                'request_id' => $request->attributes->get('request_id'),
            ],
        ], $status);
    }

    private static function isIntegrityConstraintViolation(QueryException $e): bool
    {
        $sqlState = (string) ($e->errorInfo[0] ?? $e->getCode());

        return in_array($sqlState, ['23000', '23503', '23505'], true);
    }

    private static function httpCodeToErrorCode(int $status): string
    {
        return match ($status) {
            400 => 'BAD_REQUEST',
            401 => 'UNAUTHENTICATED',
            403 => 'FORBIDDEN',
            404 => 'NOT_FOUND',
            405 => 'METHOD_NOT_ALLOWED',
            409 => 'CONFLICT',
            422 => 'VALIDATION_ERROR',
            429 => 'TOO_MANY_REQUESTS',
            default => 'HTTP_ERROR',
        };
    }
}
