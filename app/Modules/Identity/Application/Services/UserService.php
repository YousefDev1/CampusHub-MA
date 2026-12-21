<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use Illuminate\Contracts\Pagination\LengthAwarePaginator;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;

final class UserService
{
    public function listUsers(?int $institutionId = null, int $perPage = 15): LengthAwarePaginator
    {
        $query = User::query()
            ->with(['institution', 'roles', 'profile', 'student.department.faculty', 'employee'])
            ->latest('id');

        if ($institutionId !== null) {
            $query->where('institution_id', $institutionId);
        }

        return $query->paginate($perPage);
    }

    public function createUser(array $data, ?int $institutionId = null, ?User $actor = null): User
    {
        return DB::transaction(function () use ($data, $institutionId, $actor): User {
            $resolvedInstitutionId = $actor?->institution_id ?? $institutionId ?? $data['institution_id'] ?? null;

            $user = User::create([
                'institution_id' => $resolvedInstitutionId,
                'name' => $data['name'],
                'name_ar' => $data['name_ar'] ?? null,
                'email' => strtolower(trim($data['email'])),
                'phone' => $data['phone'] ?? null,
                'password' => Hash::make($data['password']),
                'status' => $data['status'] ?? 'active',
            ]);

            Profile::create([
                'user_id' => $user->id,
                'preferred_locale' => $data['preferred_locale'] ?? 'ar',
                'timezone' => $data['timezone'] ?? 'Africa/Cairo',
            ]);

            $roleSlug = $data['role_slug'] ?? null;
            if (! empty($roleSlug)) {
                $role = Role::where('slug', $roleSlug)->first();
                if ($role) {
                    UserRoleAssignment::create([
                        'user_id' => $user->id,
                        'role_id' => $role->id,
                        'institution_id' => $user->institution_id,
                        'scope_type' => 'institution',
                        'scope_id' => $user->institution_id,
                        'is_active' => true,
                    ]);
                }
            }

            if ($resolvedInstitutionId !== null && $roleSlug === 'student') {
                Student::query()->firstOrCreate(
                    ['institution_id' => $resolvedInstitutionId, 'user_id' => $user->id],
                    [
                        'department_id' => $data['department_id'] ?? null,
                        'student_number' => 'STU-'.now()->format('Y').'-'.str_pad((string) $user->id, 6, '0', STR_PAD_LEFT),
                        'total_required_credits' => 144.00,
                        'status' => 'active',
                    ]
                );
            } elseif ($resolvedInstitutionId !== null && $roleSlug === 'instructor') {
                Employee::query()->firstOrCreate(
                    ['institution_id' => $resolvedInstitutionId, 'user_id' => $user->id],
                    [
                        'employee_number' => 'EMP-'.str_pad((string) $user->id, 4, '0', STR_PAD_LEFT),
                        'title' => 'Lecturer',
                        'status' => 'active',
                    ]
                );
            }

            return $user->load(['institution', 'roles', 'profile', 'student.department.faculty', 'employee']);
        });
    }

    public function assignRole(User $user, array $data, ?User $actor = null): User
    {
        $role = Role::query()->where('slug', $data['role_slug'])->firstOrFail();
        $resolvedInstitutionId = $actor?->institution_id ?? $data['institution_id'] ?? $user->institution_id;

        UserRoleAssignment::updateOrCreate(
            [
                'user_id' => $user->id,
                'role_id' => $role->id,
                'institution_id' => $resolvedInstitutionId,
                'scope_type' => 'institution',
                'scope_id' => $resolvedInstitutionId,
            ],
            ['is_active' => true]
        );

        return $user->fresh(['institution', 'roles', 'profile', 'student.department.faculty', 'employee']);
    }
}
