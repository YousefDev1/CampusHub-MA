<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class CreatePaymentIntentRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'assessment_id' => ['required', 'integer'],
            'amount_cents' => ['required', 'integer', 'min:1'],
            'currency' => ['sometimes', 'string', 'size:3'],
            'provider' => ['required', 'string', 'max:50'],
        ];
    }
}
