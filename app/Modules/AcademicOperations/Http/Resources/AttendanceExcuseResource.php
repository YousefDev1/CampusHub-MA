<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class AttendanceExcuseResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $student = $this->resource->relationLoaded('student') ? $this->student : null;
        $studentUser = ($student && $student->relationLoaded('user')) ? $student->user : null;
        $record = $this->resource->relationLoaded('attendanceRecord') ? $this->attendanceRecord : null;
        $session = ($record && $record->relationLoaded('classSession')) ? $record->classSession : null;
        $section = ($session && $session->relationLoaded('courseSection')) ? $session->courseSection : null;
        $offering = ($section && $section->relationLoaded('courseOffering')) ? $section->courseOffering : null;
        $course = ($offering && $offering->relationLoaded('course')) ? $offering->course : null;
        $attachmentMedia = $this->resource->relationLoaded('attachmentMedia') ? $this->attachmentMedia : null;

        return [
            'id' => $this->public_id,
            'attendance_record_id' => $record?->public_id ?? $this->attendance_record_id,
            'student_id' => $student?->public_id ?? $this->student_id,
            'student_name' => $studentUser?->name,
            'student_number' => $student?->student_number,
            'course_code' => $course?->code,
            'course_title' => $course?->title,
            'session_date' => $record?->recorded_at?->toDateString(),
            'recorded_at' => $this->formatTimestamp($record?->recorded_at),
            'reason' => $this->reason,
            'attachment_media_id' => $attachmentMedia?->public_id,
            'status' => $this->status,
            'reviewed_by' => $this->reviewed_by,
            'review_note' => $this->review_note,
            'reviewed_at' => $this->formatTimestamp($this->reviewed_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
