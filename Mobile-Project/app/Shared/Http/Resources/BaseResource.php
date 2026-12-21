<?php

declare(strict_types=1);

namespace App\Shared\Http\Resources;

use DateTimeInterface;
use DateTimeZone;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * Base JSON resource with shared formatting helpers.
 */
abstract class BaseResource extends JsonResource
{
    /**
     * Format a DateTimeInterface or timestamp string as a UTC ISO 8601 string.
     */
    protected function formatTimestamp(\DateTimeInterface|string|null $dt): ?string
    {
        if ($dt === null || $dt === '') {
            return null;
        }

        if (is_string($dt)) {
            try {
                $dt = new \DateTimeImmutable($dt);
            } catch (\Throwable) {
                return $dt;
            }
        }

        return (clone $dt)->setTimezone(new DateTimeZone('UTC'))->format('Y-m-d\TH:i:s\Z');
    }
}
