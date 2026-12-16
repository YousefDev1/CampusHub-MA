<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Rule;

class CreatePaymentIntentRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'assessment_id' => ['required'],
            'amount_cents' => ['sometimes', 'integer', 'min:1'],
            'amount' => ['sometimes', 'numeric', 'min:0.01'],
            'currency' => ['sometimes', 'string', 'size:3'],
            'provider' => ['sometimes', 'string', Rule::in(['stripe', 'stripe_like'])],
        ];
    }
}
