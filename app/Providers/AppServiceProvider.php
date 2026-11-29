<?php

namespace App\Providers;

use Illuminate\Cache\RateLimiting\Limit;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Support\ServiceProvider;

class AppServiceProvider extends ServiceProvider
{
    /**
     * Register any application services.
     */
    public function register(): void
    {
        //
    }

    /**
     * Bootstrap any application services.
     */
    public function boot(): void
    {
        Model::preventLazyLoading(! app()->isProduction());

        // Ensure tenant context never leaks across requests in long-lived workers (Octane/Swoole/FrankenPHP).
        app()->terminating(function (): void {
            app(\App\Shared\Domain\Context\InstitutionContext::class)->clear();
        });

        // Global API limiter: per authenticated user, otherwise per IP.
        RateLimiter::for('api', fn (Request $request) => Limit::perMinute(300)
            ->by($request->user()?->getAuthIdentifier() ?: $request->ip()));

        // Credential endpoints (login/register/refresh): strict, per IP + email.
        RateLimiter::for('auth', fn (Request $request) => [
            Limit::perMinute(10)->by('auth|'.$request->ip().'|'.strtolower((string) $request->input('email'))),
            Limit::perMinute(60)->by('auth-ip|'.$request->ip()),
        ]);

        // Password reset / OTP endpoints: very strict.
        RateLimiter::for('otp', fn (Request $request) => [
            Limit::perMinute(5)->by('otp|'.$request->ip().'|'.strtolower((string) $request->input('email'))),
            Limit::perHour(30)->by('otp-ip|'.$request->ip()),
        ]);

        // Anonymous/untrusted-ish uploads and webhooks.
        RateLimiter::for('uploads', fn (Request $request) => Limit::perMinute(30)
            ->by('upload|'.($request->user()?->getAuthIdentifier() ?: $request->ip())));
    }
}
