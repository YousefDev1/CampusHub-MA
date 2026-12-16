<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class RefundResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $transaction = $this->resource->relationLoaded('paymentTransaction') ? $this->paymentTransaction : null;
        $paymentIntent = ($transaction !== null && $transaction->relationLoaded('paymentIntent'))
            ? $transaction->paymentIntent
            : null;
        $assessment = ($paymentIntent !== null && $paymentIntent->relationLoaded('assessment'))
            ? $paymentIntent->assessment
            : null;
        $requester = $this->resource->relationLoaded('requester') ? $this->requester : null;

        return [
            'id' => $this->public_id,
            'payment_transaction_id' => $transaction?->public_id ?? $this->payment_transaction_id,
            'payment_intent_id' => $paymentIntent?->public_id,
            'assessment_id' => $assessment?->public_id,
            'requested_by' => $requester?->public_id ?? $this->requested_by,
            'amount' => (float) ($this->amount ?? 0),
            'currency' => $transaction?->currency ?? $paymentIntent?->currency ?? 'EGP',
            'reason' => $this->reason,
            'status' => $this->status,
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
