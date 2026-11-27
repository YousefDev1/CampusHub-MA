<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class ClassSessionResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'course_section_id' => $this->course_section_id,
            'room_id' => $this->room_id,
            'instructor_employee_id' => $this->instructor_employee_id,
            'day_of_week' => $this->day_of_week,
            'starts_at' => $this->starts_at,
            'ends_at' => $this->ends_at,
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
