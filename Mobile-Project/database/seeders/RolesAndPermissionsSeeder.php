<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Identity\Domain\Models\Role;
use Illuminate\Database\Seeder;

class RolesAndPermissionsSeeder extends Seeder
{
    public function run(): void
    {
        $roles = [
            ['slug' => 'admin', 'name' => 'Admin', 'scope_level' => 'institution'],
            ['slug' => 'instructor', 'name' => 'Instructor', 'scope_level' => 'section'],
            ['slug' => 'student', 'name' => 'Student', 'scope_level' => 'self'],
        ];

        foreach ($roles as $role) {
            Role::query()->updateOrCreate(
                ['slug' => $role['slug']],
                [
                    'name' => $role['name'],
                    'scope_level' => $role['scope_level'],
                    'is_system' => true,
                ]
            );
        }
    }
}
