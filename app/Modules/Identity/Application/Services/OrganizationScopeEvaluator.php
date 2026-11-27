<?php

declare(strict_types=1);

namespace App\Modules\Identity\Application\Services;

use App\Modules\Identity\Domain\Models\User;

final class OrganizationScopeEvaluator
{
    /**
     * Hierarchical rank of organizational scopes from broadest to narrowest.
     *
     * @var array<string, int>
     */
    private const array SCOPE_HIERARCHY = [
        'global' => 0,
        'institution' => 1,
        'campus' => 2,
        'faculty' => 3,
        'department' => 4,
    ];

    /**
     * Determine whether the user holds the given permission slug within the target scope.
     */
    public function hasPermission(
        User $user,
        string $permissionSlug,
        string $targetScopeType = 'global',
        ?int $targetScopeId = null,
    ): bool {
        $assignments = $user->roleAssignments()
            ->with('role.permissions')
            ->get();

        foreach ($assignments as $assignment) {
            $role = $assignment->role;
            if ($role === null) {
                continue;
            }

            $hasSlug = $role->permissions->contains('slug', $permissionSlug);
            if (! $hasSlug) {
                continue;
            }

            if ($this->scopeContains(
                (string) $assignment->scope_type,
                $assignment->scope_id !== null ? (int) $assignment->scope_id : null,
                $targetScopeType,
                $targetScopeId,
            )) {
                return true;
            }
        }

        return false;
    }

    /**
     * Check if an assigned scope contains the target scope in the hierarchy:
     * global -> institution -> campus -> faculty -> department.
     */
    public function scopeContains(
        string $assignedScopeType,
        ?int $assignedScopeId,
        string $targetScopeType,
        ?int $targetScopeId,
    ): bool {
        if (! isset(self::SCOPE_HIERARCHY[$assignedScopeType], self::SCOPE_HIERARCHY[$targetScopeType])) {
            return false;
        }

        if ($assignedScopeType === 'global') {
            return true;
        }

        $assignedRank = self::SCOPE_HIERARCHY[$assignedScopeType];
        $targetRank = self::SCOPE_HIERARCHY[$targetScopeType];

        if ($assignedRank > $targetRank) {
            return false;
        }

        if ($assignedRank === $targetRank) {
            return $assignedScopeId === $targetScopeId;
        }

        // Broader scope (e.g. institution) contains narrower scopes (campus, faculty, department)
        // when the assignment is scoped to a valid parent entity.
        return $assignedScopeId !== null;
    }
}
