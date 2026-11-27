<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class EnrollmentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'student_id' => $this->student_id,
            'course_offering_id' => $this->course_offering_id,
            'course_section_id' => $this->course_section_id,
            'status' => $this->status,
            'enrolled_at' => $this->formatTimestamp($this->enrolled_at),
            'dropped_at' => $this->formatTimestamp($this->dropped_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
