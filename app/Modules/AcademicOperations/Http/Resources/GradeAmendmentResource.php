<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class GradeAmendmentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'student_course_grade_id' => $this->student_course_grade_id,
            'previous_numeric_score' => $this->previous_numeric_score,
            'proposed_numeric_score' => $this->proposed_numeric_score,
            'previous_letter_grade' => $this->previous_letter_grade,
            'proposed_letter_grade' => $this->proposed_letter_grade,
            'reason' => $this->reason,
            'status' => $this->status,
            'requested_by' => $this->requested_by,
            'reviewed_by' => $this->reviewed_by,
            'reviewed_at' => $this->formatTimestamp($this->reviewed_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
