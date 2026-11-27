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
        $institutionId = $request->user()->institution_id;
        $perPage = (int) $request->input('per_page', 15);
        $users = $this->userService->listUsers($institutionId, $perPage);

        return $this->paginated($users, UserResource::class);
    }

    public function store(StoreUserRequest $request): JsonResponse
    {
        if (! $this->canManageUsers($request->user())) {
            abort(403, 'Insufficient permissions to create users.');
        }

        $user = $this->userService->createUser(
            $request->validated(),
            $request->user()->institution_id,
        );

        return $this->created(UserResource::make($user));
    }

    public function show(Request $request, User $user): JsonResponse
    {
        $actor = $request->user();
        if ((int) $actor->id !== (int) $user->id && ! $this->canManageUsers($actor)) {
            abort(403, 'Insufficient permissions.');
        }

        return $this->success(UserResource::make($user->loadMissing(['institution', 'roles', 'profile'])));
    }

    public function assignRole(AssignRoleRequest $request, User $user): JsonResponse
    {
        if (! $this->canManageRoles($request->user())) {
            abort(403, 'Insufficient permissions to assign roles.');
        }

        $updatedUser = $this->userService->assignRole($user, $request->validated());

        return $this->success(UserResource::make($updatedUser->loadMissing(['institution', 'roles', 'profile'])));
    }

    public function update(UpdateUserRequest $request, User $user): JsonResponse
    {
        $actor = $request->user();
        $isSelf = (int) $actor->id === (int) $user->id;
        if (! $isSelf && ! $this->canManageUsers($actor)) {
            abort(403, 'Insufficient permissions to update users.');
        }

        $validated = $request->validated();
        if ($isSelf && ! $this->canManageUsers($actor)) {
            unset($validated['status']);
        }

        $user->fill($validated)->save();

        if (isset($validated['status']) && in_array($validated['status'], ['inactive', 'suspended', 'deactivated'], true)) {
            $user->forceFill(['tokens_invalid_before' => now()])->save();
            $this->jwtTokenService->revokeAllUserTokens($user, 'admin_status_change');
        }

        return $this->success(UserResource::make($user->fresh(['institution', 'roles', 'profile'])));
    }

    public function destroy(User $user): JsonResponse
    {
        if (! $this->canManageUsers(request()->user())) {
            abort(403, 'Insufficient permissions to delete users.');
        }

        $user->forceFill([
            'status' => 'inactive',
            'tokens_invalid_before' => now(),
        ])->save();

        $this->jwtTokenService->revokeAllUserTokens($user, 'admin_deleted');

        return $this->success(['message' => 'User deleted successfully.']);
    }

    private function canManageUsers(User $user): bool
    {
        if ($user->hasRole('super_admin', 'university_admin', 'campus_admin', 'registrar')) {
            return true;
        }

        return UserRoleAssignment::where('user_id', $user->id)
            ->whereHas('role', fn ($q) => $q->whereIn('slug', ['super_admin', 'university_admin', 'campus_admin', 'registrar']))
            ->exists();
    }

    private function canManageRoles(User $user): bool
    {
        if ($user->hasRole('super_admin', 'university_admin')) {
            return true;
        }

        return UserRoleAssignment::where('user_id', $user->id)
            ->whereHas('role', fn ($q) => $q->whereIn('slug', ['super_admin', 'university_admin']))
            ->exists();
    }
}

