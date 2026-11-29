<?php

declare(strict_types=1);

namespace App\Shared\Domain\Context;

use App\Modules\Identity\Domain\Models\Institution;

/**
 * Holds the active institution ID for the current request or job lifecycle.
 * In single_institution_mode, falls back to the configured default institution (e.g. SGU).
 */
final class InstitutionContext
{
    private ?int $institutionId = null;

    private ?int $resolvedDefaultId = null;

    public function get(): ?int
    {
        if ($this->institutionId !== null) {
            return $this->institutionId;
        }

        if (! config('app.single_institution_mode', true)) {
            return null;
        }

        if ($this->resolvedDefaultId !== null) {
            return $this->resolvedDefaultId;
        }

        $configuredId = config('app.default_institution_id');
        if (is_int($configuredId) && $configuredId > 0) {
            return $this->resolvedDefaultId = $configuredId;
        }

        $code = (string) config('app.default_institution_code', 'SGU');
        $id = Institution::query()->where('code', $code)->value('id')
            ?? Institution::query()->orderBy('id')->value('id');

        return $this->resolvedDefaultId = $id !== null ? (int) $id : null;
    }

    public function set(?int $id): void
    {
        $this->institutionId = $id;
    }

    public function clear(): void
    {
        $this->institutionId = null;
        $this->resolvedDefaultId = null;
    }
}
