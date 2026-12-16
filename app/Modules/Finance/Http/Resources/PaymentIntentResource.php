<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class PaymentIntentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $amount = (float) ($this->amount ?? 0);
        $assessment = $this->resource->relationLoaded('assessment') ? $this->assessment : null;
        $user = $this->resource->relationLoaded('user') ? $this->user : null;
        $student = ($assessment !== null && $assessment->relationLoaded('student')) ? $assessment->student : null;

        return [
            'id' => $this->public_id,
            'assessment_id' => $assessment?->public_id ?? $this->assessment_id,
            'student_id' => $student?->public_id ?? $user?->public_id,
            'user_id' => $user?->public_id ?? $this->user_id,
            'provider' => $this->provider,
            'provider_intent_id' => $this->provider_intent_id,
            'provider_reference' => $this->provider_intent_id,
            'client_secret' => $this->client_secret,
            'amount' => $amount,
            'amount_cents' => (int) round($amount * 100),
            'currency' => $this->currency ?? 'EGP',
            'status' => $this->status,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
