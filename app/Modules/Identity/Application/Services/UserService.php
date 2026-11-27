<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use Illuminate\Contracts\Pagination\LengthAwarePaginator;
use Illuminate\Support\Facades\Hash;

final class UserService
{
    public function paginate(int $perPage = 15): LengthAwarePaginator
    {
        return User::query()->with('roles')->latest('id')->paginate($perPage);
    }

    public function create(array $data): User
    {
        if (isset($data['password'])) {
            $data['password'] = Hash::make($data['password']);
        }

        return User::create($data);
    }

    public function assignRole(User $user, array $data): User
    {
        $role = Role::query()->where('slug', $data['role_slug'])->firstOrFail();

        UserRoleAssignment::updateOrCreate(
            [
                'user_id' => $user->id,
                'role_id' => $role->id,
                'institution_id' => $data['institution_id'] ?? $user->institution_id,
                'scope_type' => isset($data['campus_id']) ? 'campus' : ($data['scope_type'] ?? 'institution'),
                'scope_id' => $data['campus_id'] ?? $data['scope_id'] ?? $user->institution_id,
            ],
            ['is_active' => true]
        );

        return $user->fresh(['institution', 'roles']);
    }
}
