<?php

declare(strict_types=1);

namespace App\Shared\Http\Middleware;

use App\Modules\Identity\Application\Services\OrganizationScopeEvaluator;
use App\Modules\Identity\Domain\Models\User;
use Closure;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

final class RequirePermission
{
    public function __construct(
        private readonly OrganizationScopeEvaluator $evaluator,
    ) {
    }

    public function handle(
        Request $request,
        Closure $next,
        string $permission,
        string $scopeType = 'global',
        ?string $scopeIdParam = null,
    ): Response {
        $user = $request->user();
        if (! $user instanceof User) {
            return $this->forbidden($request, 'This action is unauthorized.');
        }

        $scopeId = null;
        if ($scopeIdParam !== null && $scopeIdParam !== '') {
            $routeValue = $request->route($scopeIdParam);
            if ($routeValue !== null && is_numeric($routeValue)) {
                $scopeId = (int) $routeValue;
            }
        }

        if (! $this->evaluator->hasPermission($user, $permission, $scopeType, $scopeId)) {
            return $this->forbidden($request, 'Insufficient permissions for this action.');
        }

        return $next($request);
    }

    private function forbidden(Request $request, string $message): JsonResponse
    {
        return response()->json([
            'error' => [
                'code' => 'FORBIDDEN',
                'message' => $message,
                'details' => null,
                'request_id' => $request->attributes->get('request_id'),
            ],
        ], 403);
    }
}
