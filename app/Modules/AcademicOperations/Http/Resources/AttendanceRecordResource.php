<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class AttendanceRecordResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'class_session_id' => $this->class_session_id,
            'student_id' => $this->student_id,
            'status' => $this->status,
            'remarks' => $this->remarks,
            'recorded_by' => $this->recorded_by,
            'recorded_at' => $this->formatTimestamp($this->recorded_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
