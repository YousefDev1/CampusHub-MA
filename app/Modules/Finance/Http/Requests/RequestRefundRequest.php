<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class RequestRefundRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'payment_intent_id' => ['required_without:payment_transaction_id'],
            'payment_transaction_id' => ['required_without:payment_intent_id'],
            'amount' => ['sometimes', 'numeric', 'min:0.01'],
            'amount_cents' => ['sometimes', 'integer', 'min:1'],
            'reason' => ['required', 'string', 'max:1000'],
        ];
    }
}
