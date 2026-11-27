<?php

declare(strict_types=1);

namespace App\Modules\Library\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class ReserveBookRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'book_id' => ['required', 'string'],
        ];
    }
}
