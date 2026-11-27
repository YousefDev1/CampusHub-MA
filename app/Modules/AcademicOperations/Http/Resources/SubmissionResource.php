<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class SubmissionResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'assignment_id' => $this->assignment_id,
            'student_id' => $this->student_id,
            'content' => $this->content,
            'attachment_media_id' => $this->attachment_media_id,
            'score' => $this->score !== null ? (float) $this->score : null,
            'status' => $this->status ?? ($this->score !== null ? 'graded' : 'submitted'),
            'submitted_at' => $this->formatTimestamp($this->submitted_at),
            'graded_at' => $this->formatTimestamp($this->graded_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
