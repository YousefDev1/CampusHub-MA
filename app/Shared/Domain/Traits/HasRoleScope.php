<?php

declare(strict_types=1);

namespace App\Shared\Domain\Traits;

use Illuminate\Database\Eloquent\Builder;

/**
 * Provides a local scope to filter models by an assigned role slug.
 */
trait HasRoleScope
{
    public function scopeWithRole(Builder $query, string $roleSlug): Builder
    {
        return $query->whereHas('roleAssignments', function (Builder $q) use ($roleSlug): void {
            $q->whereHas('role', function (Builder $roleQuery) use ($roleSlug): void {
                $roleQuery->where('slug', $roleSlug);
            });
        });
    }
}
