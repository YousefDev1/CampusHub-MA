<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class AddReactionRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'emoji' => ['required', 'string', 'max:32'],
        ];
    }
}
