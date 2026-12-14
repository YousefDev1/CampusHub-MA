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
        $assignment = $this->resource->relationLoaded('assignment') ? $this->assignment : null;
        $student = $this->resource->relationLoaded('student') ? $this->student : null;
        $studentUser = ($student && $student->relationLoaded('user')) ? $student->user : null;
        $attachments = $this->resource->relationLoaded('attachments')
            ? $this->attachments->map(static function ($attachment): array {
                $media = $attachment->relationLoaded('mediaFile') ? $attachment->mediaFile : null;

                return [
                    'id' => $attachment->id,
                    'media_id' => $media?->public_id,
                    'original_name' => $media?->original_name,
                    'mime_type' => $media?->mime_type,
                ];
            })->values()->all()
            : [];
        $firstMediaId = $attachments[0]['media_id'] ?? null;

        return [
            'id' => $this->public_id,
            'assignment_id' => $assignment?->public_id ?? $this->assignment_id,
            'student_id' => $this->student_id,
            'student_name' => $studentUser?->name,
            'student_number' => $student?->student_number,
            'content' => $this->content,
            'attachment_media_id' => $firstMediaId,
            'attachments' => $attachments,
            'score' => $this->score !== null ? (float) $this->score : null,
            'feedback' => $this->feedback,
            'status' => $this->status ?? ($this->score !== null ? 'graded' : 'submitted'),
            'submitted_at' => $this->formatTimestamp($this->submitted_at),
            'graded_at' => $this->formatTimestamp($this->graded_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
