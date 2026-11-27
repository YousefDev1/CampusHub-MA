<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class SubmitEventFeedbackRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'rating' => ['required', 'integer', 'min:1', 'max:5'],
            'comment' => ['sometimes', 'nullable', 'string', 'max:1000'],
        ];
    }
}
