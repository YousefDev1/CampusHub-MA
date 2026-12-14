<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\Role;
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
            ->with(['institution', 'roles', 'profile'])
            ->latest('id');

        if ($institutionId !== null) {
            $query->where('institution_id', $institutionId);
        }

        return $query->paginate($perPage);
    }

    public function paginate(int $perPage = 15): LengthAwarePaginator
    {
        return $this->listUsers(null, $perPage);
    }

    public function createUser(array $data, ?int $institutionId = null, ?User $actor = null): User
    {
        if ($actor !== null && ! empty($data['role_slug'])) {
            $this->assertCanAssignRole($actor, (string) $data['role_slug']);
        }

        return DB::transaction(function () use ($data, $institutionId, $actor): User {
            $resolvedInstitutionId = ($actor !== null && ! $actor->hasRole('super_admin'))
                ? $actor->institution_id
                : ($institutionId ?? $data['institution_id'] ?? null);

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

            if (! empty($data['role_slug'])) {
                $role = Role::where('slug', $data['role_slug'])->first();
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

            return $user->load(['institution', 'roles', 'profile']);
        });
    }

    public function create(array $data): User
    {
        return $this->createUser($data, $data['institution_id'] ?? null);
    }

    public function assignRole(User $user, array $data, ?User $actor = null): User
    {
        if ($actor !== null) {
            $this->assertCanAssignRole($actor, (string) $data['role_slug']);
        }

        $role = Role::query()->where('slug', $data['role_slug'])->firstOrFail();
        $resolvedInstitutionId = ($actor !== null && ! $actor->hasRole('super_admin'))
            ? $actor->institution_id
            : ($data['institution_id'] ?? $user->institution_id);

        UserRoleAssignment::updateOrCreate(
            [
                'user_id' => $user->id,
                'role_id' => $role->id,
                'institution_id' => $resolvedInstitutionId,
                'scope_type' => isset($data['campus_id']) ? 'campus' : ($data['scope_type'] ?? 'institution'),
                'scope_id' => $data['campus_id'] ?? $data['scope_id'] ?? $user->institution_id,
            ],
            ['is_active' => true]
        );

        return $user->fresh(['institution', 'roles', 'profile']);
    }

    private function assertCanAssignRole(User $actor, string $roleSlug): void
    {
        if ($actor->hasRole('super_admin')) {
            return;
        }

        if (in_array($roleSlug, ['super_admin', 'university_admin'], true)) {
            abort(403, 'Only super administrators can assign this role.');
        }

        if (! $actor->hasRole('university_admin') && in_array($roleSlug, ['campus_admin', 'faculty_admin', 'registrar'], true)) {
            abort(403, 'Insufficient permissions to assign this administrative role.');
        }
    }
}

