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
        return [
            'id' => $this->public_id,
            'student_id' => $this->student_id,
            'term_id' => $this->term_id,
            'total_amount_cents' => (int) ($this->total_amount_cents ?? 0),
            'paid_amount_cents' => (int) ($this->paid_amount_cents ?? 0),
            'currency' => $this->currency ?? 'USD',
            'status' => $this->status,
            'due_at' => $this->formatTimestamp($this->due_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
