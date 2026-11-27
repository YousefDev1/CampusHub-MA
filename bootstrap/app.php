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

return Application::configure(basePath: dirname(__DIR__))
    ->withRouting(
        web: __DIR__.'/../routes/web.php',
        api: __DIR__.'/../routes/api.php',
        apiPrefix: env('API_PREFIX', 'api/v1'),
        commands: __DIR__.'/../routes/console.php',
        health: '/up',
    )
    ->withMiddleware(function (Middleware $middleware): void {
        $middleware->prependToGroup('api', RequestIdMiddleware::class);
        $middleware->alias([
            'idempotency' => IdempotencyMiddleware::class,
            'jwt.auth' => JwtAuthenticate::class,
            'permission' => RequirePermission::class,
        ]);
    })
    ->withExceptions(function (Exceptions $exceptions): void {
        $exceptions->shouldRenderJsonWhen(
            fn (Request $request) => $request->is('api/*') || $request->expectsJson(),
        );

        $exceptions->render(function (Throwable $e, Request $request) {
            if ($request->is('api/*')) {
                return ApiExceptionHandler::render($e, $request);
            }

            return null;
        });
    })->create();
