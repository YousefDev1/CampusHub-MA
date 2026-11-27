<?php

declare(strict_types=1);

namespace App\Shared\Domain\Traits;

use Illuminate\Database\Eloquent\Builder;

/**
 * Provides a local scope to filter active records.
 */
trait HasActiveScope
{
    public function scopeActive(Builder $query): Builder
    {
        $column = property_exists($this, 'activeColumn') ? $this->activeColumn : 'is_active';

        if ($column === 'status') {
            return $query->where($this->qualifyColumn('status'), 'active');
        }

        return $query->where($this->qualifyColumn($column), true);
    }
}
