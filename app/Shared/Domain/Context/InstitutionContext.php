<?php

declare(strict_types=1);

namespace App\Shared\Domain\Context;

/**
 * Holds the active institution ID for the current request or job lifecycle.
 */
final class InstitutionContext
{
    private ?int $institutionId = null;

    public function get(): ?int
    {
        return $this->institutionId;
    }

    public function set(?int $id): void
    {
        $this->institutionId = $id;
    }

    public function clear(): void
    {
        $this->institutionId = null;
    }
}
