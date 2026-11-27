<?php

declare(strict_types=1);

namespace App\Modules\Library\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class ReturnBookRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'loan_id' => ['sometimes', 'string'],
            'id' => ['sometimes', 'string'],
        ];
    }
}
