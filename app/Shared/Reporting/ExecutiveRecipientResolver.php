<?php

declare(strict_types=1);

namespace App\Shared\Reporting;

use App\Modules\Identity\Domain\Models\User;
use Illuminate\Support\Collection;

class ExecutiveRecipientResolver
{
    /**
     * Resolve active users assigned to any of the given role slugs within an institution
     * and optional organizational scope (e.g., faculty or department).
     *
     * @param  array<int, string>  $roleSlugs
     * @return Collection<int, User>
     */
    public function resolve(
        int $institutionId,
        array $roleSlugs,
        ?string $scopeType = null,
        ?int $scopeId = null,
    ): Collection {
        if ($roleSlugs === []) {
            return collect();
        }

        $query = User::query()
            ->withoutGlobalScope('institution')
            ->select('users.*')
            ->join('user_role_assignments as ura', 'ura.user_id', '=', 'users.id')
            ->join('roles as r', 'r.id', '=', 'ura.role_id')
            ->where('users.status', 'active')
            ->where('ura.institution_id', $institutionId)
            ->where('ura.is_active', true)
            ->whereIn('r.slug', $roleSlugs);

        if ($scopeType !== null) {
            $query->where('ura.scope_type', $scopeType);
        }

        if ($scopeId !== null) {
            $query->where('ura.scope_id', $scopeId);
        }

        return $query->with('student:id,user_id')->distinct()->orderBy('users.id')->get();
    }
}
