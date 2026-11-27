<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class ExamSessionResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'course_offering_id' => $this->course_offering_id,
            'room_id' => $this->room_id,
            'exam_type' => $this->exam_type,
            'starts_at' => $this->formatTimestamp($this->starts_at),
            'ends_at' => $this->formatTimestamp($this->ends_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
