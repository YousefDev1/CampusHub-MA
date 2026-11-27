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
        return [
            'id' => $this->public_id,
            'assessment_id' => $this->assessment_id,
            'student_id' => $this->student_id,
            'provider' => $this->provider,
            'provider_reference' => $this->provider_reference,
            'amount_cents' => (int) ($this->amount_cents ?? 0),
            'currency' => $this->currency ?? 'USD',
            'status' => $this->status,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
