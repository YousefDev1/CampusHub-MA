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
     * Format a DateTimeInterface as a UTC ISO 8601 string.
     */
    protected function formatTimestamp(?DateTimeInterface $dt): ?string
    {
        if ($dt === null) {
            return null;
        }

        return (clone $dt)->setTimezone(new DateTimeZone('UTC'))->format('Y-m-d\TH:i:s\Z');
    }
}
