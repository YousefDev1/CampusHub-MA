<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\UserService;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Http\Requests\AssignRoleRequest;
use App\Modules\Identity\Http\Requests\StoreUserRequest;
use App\Modules\Identity\Http\Resources\UserResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class UserController extends BaseApiController
{
    public function __construct(
        private readonly UserService $userService,
    ) {}

    public function index(): JsonResponse
    {
        $users = $this->userService->paginate();

        return $this->paginated($users, UserResource::class);
    }

    public function store(StoreUserRequest $request): JsonResponse
    {
        $user = $this->userService->create($request->validated());

        return $this->created(UserResource::make($user->loadMissing(['institution', 'roles'])));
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
}
