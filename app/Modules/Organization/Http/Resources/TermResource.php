<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class TermResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'academic_year_id' => $this->academic_year_id,
            'name' => $this->name,
            'code' => $this->code,
            'starts_on' => $this->starts_on,
            'ends_on' => $this->ends_on,
            'registration_starts_at' => $this->formatTimestamp($this->registration_starts_at),
            'registration_ends_at' => $this->formatTimestamp($this->registration_ends_at),
            'add_drop_ends_at' => $this->formatTimestamp($this->add_drop_ends_at),
            'is_current' => $this->is_current,
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
