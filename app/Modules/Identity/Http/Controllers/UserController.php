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
        if (! $this->canManageUsers($request->user())) {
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
        if (! $this->canManageUsers($actor)) {
            abort(403, 'Insufficient permissions to create users.');
        }

        $validated = $request->validated();
        if (! $actor->hasRole('super_admin')) {
            $validated['institution_id'] = $actor->institution_id;
        }
        if (! empty($validated['role_slug'])) {
            $this->ensureCanAssignRole($actor, (string) $validated['role_slug']);
        }

        $user = $this->userService->createUser(
            $validated,
            $actor->hasRole('super_admin') ? ($validated['institution_id'] ?? $actor->institution_id) : $actor->institution_id,
            $actor,
        );

        return $this->created(UserResource::make($user));
    }

    public function show(Request $request, User $user): JsonResponse
    {
        $actor = $request->user();
        $this->ensureSameInstitution($actor, $user);
        if ((int) $actor->id !== (int) $user->id && ! $this->canManageUsers($actor)) {
            abort(403, 'Insufficient permissions.');
        }

        return $this->success(UserResource::make($user->loadMissing(['institution', 'roles', 'profile'])));
    }

    public function assignRole(AssignRoleRequest $request, User $user): JsonResponse
    {
        $actor = $request->user();
        $this->ensureSameInstitution($actor, $user);
        if (! $this->canManageRoles($actor)) {
            abort(403, 'Insufficient permissions to assign roles.');
        }

        $validated = $request->validated();
        $this->ensureCanAssignRole($actor, (string) $validated['role_slug']);
        if (! $actor->hasRole('super_admin')) {
            $validated['institution_id'] = $actor->institution_id;
        }

        $updatedUser = $this->userService->assignRole($user, $validated, $actor);

        return $this->success(UserResource::make($updatedUser->loadMissing(['institution', 'roles', 'profile'])));
    }

    public function update(UpdateUserRequest $request, User $user): JsonResponse
    {
        $actor = $request->user();
        $this->ensureSameInstitution($actor, $user);
        $isSelf = (int) $actor->id === (int) $user->id;
        if (! $isSelf && ! $this->canManageUsers($actor)) {
            abort(403, 'Insufficient permissions to update users.');
        }
        if (! $isSelf) {
            $this->ensureCanManageTarget($actor, $user);
        }

        $validated = $request->validated();
        if ($isSelf && ! $this->canManageUsers($actor)) {
            unset($validated['status'], $validated['name'], $validated['name_ar'], $validated['email'], $validated['user_code']);
        }

        $user->fill($validated)->save();

        if (isset($validated['status']) && in_array($validated['status'], ['inactive', 'suspended', 'deactivated'], true)) {
            $user->forceFill(['tokens_invalid_before' => now()])->save();
            $this->jwtTokenService->revokeAllUserTokens($user, 'admin_status_change');
        }

        return $this->success(UserResource::make($user->fresh(['institution', 'roles', 'profile'])));
    }

    public function destroy(Request $request, User $user): JsonResponse
    {
        $actor = $request->user();
        $this->ensureSameInstitution($actor, $user);
        if (! $this->canManageUsers($actor)) {
            abort(403, 'Insufficient permissions to delete users.');
        }
        $this->ensureCanManageTarget($actor, $user);

        $user->forceFill([
            'status' => 'inactive',
            'tokens_invalid_before' => now(),
        ])->save();

        $this->jwtTokenService->revokeAllUserTokens($user, 'admin_deleted');

        return $this->success(['message' => 'User deleted successfully.']);
    }

    private function ensureSameInstitution(User $actor, User $target): void
    {
        if (! $actor->hasRole('super_admin') && (int) $actor->institution_id !== (int) $target->institution_id) {
            abort(403, 'Cross-institution access is forbidden.');
        }
    }

    private function ensureCanManageTarget(User $actor, User $target): void
    {
        if ($actor->hasRole('super_admin')) {
            return;
        }

        if ($target->hasRole('super_admin')) {
            abort(403, 'Insufficient permissions to modify a super administrator.');
        }

        if ($target->hasRole('university_admin') && ! $actor->hasRole('university_admin')) {
            abort(403, 'Insufficient permissions to modify a university administrator.');
        }
    }

    private function ensureCanAssignRole(User $actor, string $roleSlug): void
    {
        if ($actor->hasRole('super_admin')) {
            return;
        }

        if ($roleSlug === 'super_admin') {
            abort(403, 'Only super administrators can assign the super_admin role.');
        }

        if ($roleSlug === 'university_admin') {
            abort(403, 'Only super administrators can assign the university_admin role.');
        }

        if (! $actor->hasRole('university_admin') && in_array($roleSlug, ['campus_admin', 'faculty_admin', 'registrar'], true)) {
            abort(403, 'Insufficient permissions to assign this administrative role.');
        }
    }

    private function canManageUsers(User $user): bool
    {
        if ($user->hasRole('super_admin', 'university_admin', 'campus_admin', 'registrar')) {
            return true;
        }

        return UserRoleAssignment::where('user_id', $user->id)
            ->where('is_active', true)
            ->whereHas('role', fn ($q) => $q->whereIn('slug', ['super_admin', 'university_admin', 'campus_admin', 'registrar']))
            ->exists();
    }

    private function canManageRoles(User $user): bool
    {
        if ($user->hasRole('super_admin', 'university_admin')) {
            return true;
        }

        return UserRoleAssignment::where('user_id', $user->id)
            ->where('is_active', true)
            ->whereHas('role', fn ($q) => $q->whereIn('slug', ['super_admin', 'university_admin']))
            ->exists();
    }
}

