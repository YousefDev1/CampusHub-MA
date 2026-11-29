<?php

use App\Shared\Http\Middleware\JwtAuthenticate;
use App\Shared\Http\Middleware\RequirePermission;
use App\Shared\Exceptions\ApiExceptionHandler;
use App\Shared\Http\Middleware\IdempotencyMiddleware;
use App\Shared\Http\Middleware\RequestIdMiddleware;
use Illuminate\Foundation\Application;
use Illuminate\Foundation\Configuration\Exceptions;
use Illuminate\Foundation\Configuration\Middleware;
use Illuminate\Http\Request;

$apiPrefix = 'api/v1';
$envPath = dirname(__DIR__).'/.env';
if (file_exists($envPath)) {
    $envContent = file_get_contents($envPath);
    if (preg_match('/^API_PREFIX=(.*)$/m', $envContent, $matches)) {
        $parsed = trim($matches[1], " \t\n\r\0\x0B\"'");
        if ($parsed !== '') {
            $apiPrefix = $parsed;
        }
    }
}

return Application::configure(basePath: dirname(__DIR__))
    ->withRouting(
        web: __DIR__.'/../routes/web.php',
        api: __DIR__.'/../routes/api.php',
        apiPrefix: $apiPrefix,
        commands: __DIR__.'/../routes/console.php',
        channels: __DIR__.'/../routes/channels.php',
        health: '/up',
    )
    ->withMiddleware(function (Middleware $middleware): void {
        $middleware->prependToGroup('api', RequestIdMiddleware::class);
        $middleware->appendToGroup('api', \App\Shared\Http\Middleware\SecurityHeadersMiddleware::class);
        $middleware->appendToGroup('api', \App\Shared\Http\Middleware\DomainEventAuditMiddleware::class);
        $middleware->throttleApi();
        $middleware->alias([
            'role' => \App\Shared\Http\Middleware\RequireRole::class,
            'idempotency' => IdempotencyMiddleware::class,
            'jwt.auth' => JwtAuthenticate::class,
            'permission' => RequirePermission::class,
        ]);
    })
    ->withExceptions(function (Exceptions $exceptions) use ($apiPrefix): void {
        $apiPattern = trim($apiPrefix, '/').'/*';

        $exceptions->shouldRenderJsonWhen(
            fn (Request $request) => $request->is($apiPattern) || $request->is('api/*') || $request->expectsJson(),
        );

        $exceptions->render(function (Throwable $e, Request $request) use ($apiPattern) {
            if ($request->is($apiPattern) || $request->is('api/*') || $request->expectsJson()) {
                return ApiExceptionHandler::render($e, $request);
            }

            return null;
        });
    })->create();
