<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\UserService;
use App\Modules\Identity\Domain\Models\User;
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
    ) {}

    public function index(Request $request): JsonResponse
    {
        $institutionId = $request->user()->institution_id;
        $users = $this->userService->listUsers($institutionId);

        return $this->success(UserResource::collection($users)->resolve($request));
    }

    public function store(StoreUserRequest $request): JsonResponse
    {
        $user = $this->userService->createUser(
            $request->validated(),
            $request->user()->institution_id,
        );

        return $this->created(UserResource::make($user));
    }

    public function show(User $user): JsonResponse
    {
        return $this->success(UserResource::make($user->loadMissing(['institution', 'roles'])));
    }

    public function assignRole(AssignRoleRequest $request, User $user): JsonResponse
    {
        $updatedUser = $this->userService->assignRole($user, $request->validated());

        return $this->success(UserResource::make($updatedUser->loadMissing(['institution', 'roles'])));
    }

    public function update(UpdateUserRequest $request, User $user): JsonResponse
    {
        $user->fill($request->validated())->save();

        return $this->success(UserResource::make($user->fresh(['institution', 'roles', 'profile'])));
    }

    public function destroy(User $user): JsonResponse
    {
        $user->forceFill(['status' => 'inactive'])->save();

        return $this->success(['message' => 'User deleted successfully.']);
    }
}
