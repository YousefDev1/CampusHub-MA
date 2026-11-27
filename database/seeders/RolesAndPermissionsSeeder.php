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
            ['slug' => 'super_admin', 'name' => 'Super Admin', 'scope_level' => 'platform'],
            ['slug' => 'university_admin', 'name' => 'University Admin', 'scope_level' => 'institution'],
            ['slug' => 'campus_admin', 'name' => 'Campus Admin', 'scope_level' => 'campus'],
            ['slug' => 'faculty_admin', 'name' => 'Faculty Admin', 'scope_level' => 'faculty'],
            ['slug' => 'department_head', 'name' => 'Department Head', 'scope_level' => 'department'],
            ['slug' => 'instructor', 'name' => 'Instructor', 'scope_level' => 'section'],
            ['slug' => 'teaching_assistant', 'name' => 'Teaching Assistant', 'scope_level' => 'section'],
            ['slug' => 'academic_advisor', 'name' => 'Academic Advisor', 'scope_level' => 'department'],
            ['slug' => 'student', 'name' => 'Student', 'scope_level' => 'self'],
            ['slug' => 'registrar', 'name' => 'Registrar', 'scope_level' => 'institution'],
            ['slug' => 'finance_officer', 'name' => 'Finance Officer', 'scope_level' => 'institution'],
            ['slug' => 'student_affairs_staff', 'name' => 'Student Affairs Staff', 'scope_level' => 'campus'],
            ['slug' => 'support_agent', 'name' => 'Support Agent', 'scope_level' => 'institution'],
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
