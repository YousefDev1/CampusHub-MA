<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class SubmitAttendanceExcuseRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'attendance_record_id' => ['required'],
            'student_id' => ['sometimes'],
            'reason' => ['required', 'string', 'max:1000'],
            'attachment_media_id' => ['sometimes', 'nullable'],
        ];
    }
}
