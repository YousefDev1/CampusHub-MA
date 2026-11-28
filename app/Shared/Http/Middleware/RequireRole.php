<?php

declare(strict_types=1);

namespace App\Shared\Http\Middleware;

use App\Modules\Identity\Domain\Models\User;
use Closure;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/**
 * Restricts a route to users holding at least one of the given role slugs
 * (usage: ->middleware('role:super_admin,university_admin')).
 *
 * It also prevents tenant escape: non super-admins cannot submit an
 * institution_id different from their own.
 */
final class RequireRole
{
    public function handle(Request $request, Closure $next, string ...$roles): Response
    {
        $user = $request->user();
        if (! $user instanceof User) {
            return $this->forbidden($request, 'This action is unauthorized.');
        }

        $user->loadMissing('roles');

        if (! $user->hasRole(...$roles)) {
            return $this->forbidden($request, 'Insufficient permissions for this action.');
        }

        $submitted = $request->input('institution_id');
        if ($submitted !== null && $submitted !== ''
            && ! $user->hasRole('super_admin')
            && $user->institution_id !== null) {
            $submittedNumericId = is_numeric($submitted)
                ? (int) $submitted
                : \App\Modules\Identity\Domain\Models\Institution::query()
                    ->where('public_id', (string) $submitted)
                    ->value('id');

            if ((int) $submittedNumericId !== (int) $user->institution_id) {
                return $this->forbidden($request, 'Cross-institution access is not allowed.');
            }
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
