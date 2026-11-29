<?php

declare(strict_types=1);

namespace App\Shared\Http\Middleware;

use App\Shared\EventSourcing\EventRecorder;
use Closure;
use Illuminate\Http\Request;
use Illuminate\Support\Arr;
use Symfony\Component\HttpFoundation\Response;

/**
 * Records mutating HTTP requests and error responses into the Event Store
 * so no action or failure in the system goes unrecorded.
 */
final class DomainEventAuditMiddleware
{
    /** @var array<int, string> */
    private const MUTATING_METHODS = ['POST', 'PUT', 'PATCH', 'DELETE'];

    /** @var array<int, string> */
    private const SENSITIVE_KEYS = [
        'password',
        'password_confirmation',
        'current_password',
        'new_password',
        'token',
        'refresh_token',
        'access_token',
        'secret',
        'otp',
        'code',
        'pin',
    ];

    public function __construct(
        private readonly EventRecorder $recorder,
    ) {}

    public function handle(Request $request, Closure $next): Response
    {
        $startedAt = microtime(true);

        /** @var Response $response */
        $response = $next($request);

        $status = $response->getStatusCode();
        $method = $request->method();

        if (! in_array($method, self::MUTATING_METHODS, true) && $status < 400) {
            return $response;
        }

        $durationMs = (int) round((microtime(true) - $startedAt) * 1000);
        $path = '/'.ltrim($request->path(), '/');
        $outcome = $status >= 400 ? 'failed' : 'succeeded';
        $eventType = sprintf('http.%s.%s', strtolower($method), $outcome);
        $message = sprintf('%s %s %s with HTTP %d (%dms)', $method, $path, $outcome, $status, $durationMs);

        $sanitizedInput = $this->sanitize($request->except(['_token']));

        $this->recorder->record(
            streamName: 'http_request',
            streamId: (string) ($request->attributes->get('request_id') ?? 'unknown'),
            eventType: $eventType,
            message: $message,
            payload: [
                'status_code' => $status,
                'duration_ms' => $durationMs,
                'input' => $sanitizedInput,
            ],
        );

        return $response;
    }

    /**
     * @param  array<string, mixed>  $data
     * @return array<string, mixed>
     */
    private function sanitize(array $data): array
    {
        foreach ($data as $key => $value) {
            if (in_array(strtolower((string) $key), self::SENSITIVE_KEYS, true)) {
                $data[$key] = '[REDACTED]';
            } elseif (is_array($value)) {
                $data[$key] = $this->sanitize($value);
            }
        }

        return Arr::take($data, 50);
    }
}
