<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class StudentFeeAssessmentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $total = (float) ($this->total_amount ?? 0);
        $paid = (float) ($this->paid_amount ?? 0);
        $feeType = $this->resource->relationLoaded('feeType') ? $this->feeType : null;

        return [
            'id' => $this->public_id,
            'student_id' => $this->student_id,
            'fee_type_id' => $this->fee_type_id,
            'fee_type_name' => $feeType?->name,
            'fee_type_name_ar' => $feeType?->getAttribute('name_ar'),
            'total_amount' => $total,
            'paid_amount' => $paid,
            'total_amount_cents' => (int) round($total * 100),
            'paid_amount_cents' => (int) round($paid * 100),
            'currency' => $this->currency ?? 'EGP',
            'status' => $this->status,
            'due_date' => $this->due_date?->format('Y-m-d'),
            'due_at' => $this->formatTimestamp($this->due_date),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
