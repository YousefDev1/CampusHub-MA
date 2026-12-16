<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class AssignmentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $offering = $this->resource->relationLoaded('courseOffering') ? $this->courseOffering : null;

        $data = [
            'id' => $this->public_id,
            'course_offering_id' => $offering?->public_id ?? $this->course_offering_id,
            'title' => $this->title,
            'description' => $this->description,
            'max_score' => $this->max_score !== null ? (float) $this->max_score : null,
            'weight' => $this->weight !== null ? (float) $this->weight : null,
            'due_at' => $this->formatTimestamp($this->due_at),
            'is_published' => (bool) ($this->is_published ?? true),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];

        if ($this->resource->relationLoaded('submissions')) {
            $latestSubmission = $this->submissions->first();
            if ($latestSubmission) {
                $data['status'] = ($latestSubmission->status === 'graded' || $latestSubmission->graded_at !== null || $latestSubmission->score !== null)
                    ? 'graded'
                    : 'submitted';
            } elseif ($this->due_at !== null && $this->due_at->isPast()) {
                $data['status'] = 'overdue';
            } else {
                $data['status'] = 'pending';
            }
        }

        return $data;
    }
}
