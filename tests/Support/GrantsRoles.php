<?php

declare(strict_types=1);

namespace Tests\Support;

use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;

trait GrantsRoles
{
    protected function grantRole(User $user, string $slug = 'university_admin'): void
    {
        $role = Role::query()->firstOrCreate(
            ['slug' => $slug],
            ['name' => ucwords(str_replace('_', ' ', $slug)), 'scope_level' => 'institution']
        );

        UserRoleAssignment::query()->firstOrCreate(
            ['user_id' => $user->id, 'role_id' => $role->id],
            [
                'institution_id' => $user->institution_id,
                'scope_type' => 'institution',
                'scope_id' => $user->institution_id,
                'is_active' => true,
            ]
        );
    }
}
