<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class SaveAttendanceSessionRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'class_session_id' => ['required'],
            'records' => ['required', 'array'],
            'records.*.student_id' => ['required'],
            'records.*.status' => ['required', 'string', 'in:present,absent,late,excused'],
            'records.*.remarks' => ['sometimes', 'nullable', 'string', 'max:255'],
        ];
    }
}
