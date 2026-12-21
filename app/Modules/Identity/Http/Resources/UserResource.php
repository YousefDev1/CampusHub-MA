<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class UserResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $profile = $this->resource->relationLoaded('profile') ? $this->profile : null;
        $student = $this->resource->relationLoaded('student') ? $this->student : null;

        $data = [
            'id' => $this->public_id,
            'user_code' => $this->user_code,
            'name' => $this->name,
            'name_ar' => $this->name_ar,
            'email' => $this->email,
            'phone' => $this->phone,
            'avatar_media_id' => $this->avatar_media_id,
            'bio' => $profile?->bio,
            'preferred_locale' => $profile?->preferred_locale ?? 'en',
            'timezone' => $profile?->timezone ?? 'UTC',
            'status' => $this->status,
            'institution' => $this->whenLoaded('institution', fn (): array => [
                'id' => $this->institution->public_id,
                'name' => $this->institution->name,
                'code' => $this->institution->code,
            ]),
            'roles' => $this->whenLoaded('roles', fn (): array => $this->roles->map(static fn ($role): array => [
                'id' => $role->id,
                'slug' => $role->slug,
                'name' => $role->name,
            ])->values()->all()),
            'last_login_at' => $this->formatTimestamp($this->last_login_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];

        if ($student !== null) {
            $facultyName = $student->relationLoaded('department') && $student->department?->relationLoaded('faculty')
                ? $student->department->faculty?->name
                : null;
            $departmentName = $student->relationLoaded('department') ? $student->department?->name : null;
            $advisorName = $student->relationLoaded('advisor') && $student->advisor?->relationLoaded('user')
                ? $student->advisor->user?->name
                : null;

            $data = array_merge($data, [
                'student_id' => $student->public_id,
                'university_id' => $student->student_number,
                'academic_level' => $student->academic_level,
                'gpa' => $student->gpa !== null ? (float) $student->gpa : null,
                'completed_credits' => (int) round((float) ($student->completed_credits ?? 0)),
                'total_required_credits' => (int) round((float) ($student->total_required_credits ?? 0)),
                'advisor_name' => $advisorName,
                'faculty_name' => $facultyName,
                'department_name' => $departmentName,
            ]);
        }

        return $data;
    }
}
