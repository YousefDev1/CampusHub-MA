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
        $employee = $this->resource->relationLoaded('employee') ? $this->employee : null;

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
            $department = $student->relationLoaded('department') ? $student->department : null;
            $faculty = ($department && $department->relationLoaded('faculty')) ? $department->faculty : null;
            $advisorName = $student->relationLoaded('advisor') && $student->advisor?->relationLoaded('user')
                ? $student->advisor->user?->name
                : null;

            $data = array_merge($data, [
                'student_id' => $student->public_id,
                'student_numeric_id' => $student->id,
                'university_id' => $student->student_number,
                'academic_level' => $student->academic_level,
                'gpa' => $student->gpa !== null ? (float) $student->gpa : null,
                'completed_credits' => (int) round((float) ($student->completed_credits ?? 0)),
                'total_required_credits' => (int) round((float) ($student->total_required_credits ?? 0)),
                'advisor_name' => $advisorName,
                'faculty_id' => $faculty?->public_id,
                'faculty_name' => $faculty?->name,
                'department_id' => $department?->public_id,
                'department_name' => $department?->name,
            ]);
        }

        if ($employee !== null) {
            $data['employee_id'] = $employee->id;
            $data['employee_number'] = $employee->employee_number;
            $data['employee_title'] = $employee->title;
        }

        return $data;
    }
}
