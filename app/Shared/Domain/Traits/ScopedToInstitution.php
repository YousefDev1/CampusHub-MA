<?php

declare(strict_types=1);

namespace App\Shared\Domain\Traits;

use App\Shared\Domain\Context\InstitutionContext;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Scope;

/**
 * Applies a fail-closed global scope filtering by the active InstitutionContext.
 */
trait ScopedToInstitution
{
    public static function bootScopedToInstitution(): void
    {
        static::addGlobalScope('institution', new class implements Scope {
            public function apply(Builder $builder, Model $model): void
            {
                if (! app()->bound(InstitutionContext::class)) {
                    return;
                }

                $institutionId = app(InstitutionContext::class)->get();

                if ($institutionId !== null) {
                    $builder->where($model->qualifyColumn('institution_id'), $institutionId);
                }
            }
        });
    }

    public function scopeForInstitution(Builder $query, int $institutionId): Builder
    {
        return $query->withoutGlobalScope('institution')
            ->where($this->qualifyColumn('institution_id'), $institutionId);
    }
}
