<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class CheckInEventRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'user_id' => ['sometimes'],
            'student_id' => ['sometimes'],
            'registration_id' => ['sometimes', 'string'],
            'qr_code' => ['sometimes', 'string'],
        ];
    }
}
