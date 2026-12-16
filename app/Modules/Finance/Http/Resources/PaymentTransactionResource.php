<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class PaymentTransactionResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $paymentIntent = $this->resource->relationLoaded('paymentIntent') ? $this->paymentIntent : null;
        $assessment = ($paymentIntent !== null && $paymentIntent->relationLoaded('assessment'))
            ? $paymentIntent->assessment
            : null;

        return [
            'id' => $this->public_id,
            'payment_intent_id' => $paymentIntent?->public_id ?? $this->payment_intent_id,
            'assessment_id' => $assessment?->public_id,
            'provider' => $paymentIntent?->provider,
            'provider_transaction_id' => $this->provider_transaction_id,
            'amount' => (float) ($this->amount ?? 0),
            'currency' => $this->currency ?? 'EGP',
            'type' => $this->type ?? 'charge',
            'status' => $this->status,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
