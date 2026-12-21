<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Application\Services\UserService;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Identity\Http\Requests\AssignRoleRequest;
use App\Modules\Identity\Http\Requests\StoreUserRequest;
use App\Modules\Identity\Http\Requests\UpdateUserRequest;
use App\Modules\Identity\Http\Resources\UserResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class UserController extends BaseApiController
{
    public function __construct(
        private readonly UserService $userService,
        private readonly JwtTokenService $jwtTokenService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        if (! $this->isAdmin($request->user())) {
            abort(403, 'Insufficient permissions to list users.');
        }

        $institutionId = $request->user()->institution_id;
        $perPage = max(1, min((int) $request->input('per_page', 15), 100));
        $users = $this->userService->listUsers($institutionId, $perPage);

        return $this->paginated($users, UserResource::class);
    }

    public function store(StoreUserRequest $request): JsonResponse
    {
        $actor = $request->user();
        if (! $this->isAdmin($actor)) {
            abort(403, 'Insufficient permissions to create users.');
        }

        $validated = $request->validated();
        $validated['institution_id'] = $actor->institution_id;

        $user = $this->userService->createUser(
            $validated,
            $actor->institution_id,
            $actor,
        );

        return $this->created(UserResource::make($user));
    }

    public function show(Request $request, User $user): JsonResponse
    {
        $actor = $request->user();
        $this->ensureSameInstitution($actor, $user);
        if ((int) $actor->id !== (int) $user->id && ! $this->isAdmin($actor)) {
            abort(403, 'Insufficient permissions.');
        }

        return $this->success(UserResource::make($user->loadMissing(['institution', 'roles', 'profile', 'student.department.faculty', 'employee'])));
    }

    public function assignRole(AssignRoleRequest $request, User $user): JsonResponse
    {
        $actor = $request->user();
        $this->ensureSameInstitution($actor, $user);
        if (! $this->isAdmin($actor)) {
            abort(403, 'Insufficient permissions to assign roles.');
        }

        $validated = $request->validated();
        $validated['institution_id'] = $actor->institution_id;

        $updatedUser = $this->userService->assignRole($user, $validated, $actor);

        return $this->success(UserResource::make($updatedUser->loadMissing(['institution', 'roles', 'profile', 'student.department.faculty', 'employee'])));
    }

    public function update(UpdateUserRequest $request, User $user): JsonResponse
    {
        $actor = $request->user();
        $this->ensureSameInstitution($actor, $user);
        $isSelf = (int) $actor->id === (int) $user->id;
        if (! $isSelf && ! $this->isAdmin($actor)) {
            abort(403, 'Insufficient permissions to update users.');
        }

        $validated = $request->validated();
        if ($isSelf && ! $this->isAdmin($actor)) {
            unset($validated['status'], $validated['email'], $validated['user_code']);
        }

        $user->fill($validated)->save();

        if (isset($validated['status']) && in_array($validated['status'], ['inactive', 'suspended', 'deactivated'], true)) {
            $user->forceFill(['tokens_invalid_before' => now()])->save();
            $this->jwtTokenService->revokeAllUserTokens($user, 'admin_status_change');
        }

        return $this->success(UserResource::make($user->fresh(['institution', 'roles', 'profile', 'student.department.faculty', 'employee'])));
    }

    public function destroy(Request $request, User $user): JsonResponse
    {
        $actor = $request->user();
        $this->ensureSameInstitution($actor, $user);
        if (! $this->isAdmin($actor)) {
            abort(403, 'Insufficient permissions to delete users.');
        }

        $user->forceFill([
            'status' => 'suspended',
            'tokens_invalid_before' => now(),
        ])->save();

        $this->jwtTokenService->revokeAllUserTokens($user, 'admin_suspended');

        return $this->success(['message' => 'User suspended successfully.']);
    }

    private function ensureSameInstitution(User $actor, User $target): void
    {
        if ($actor->institution_id !== null && (int) $actor->institution_id !== (int) $target->institution_id) {
            abort(403, 'Cross-institution access is forbidden.');
        }
    }

    private function isAdmin(User $user): bool
    {
        if ($user->hasRole('admin')) {
            return true;
        }

        return UserRoleAssignment::where('user_id', $user->id)
            ->where('is_active', true)
            ->whereHas('role', fn ($q) => $q->where('slug', 'admin'))
            ->exists();
    }
}
