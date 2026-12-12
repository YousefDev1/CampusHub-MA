<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreFeeAssessmentRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'student_id' => 'students',
            'fee_type_id' => 'fee_types',
        ];
    }

    protected function prepareForValidation(): void
    {
        if (! $this->has('total_amount') && $this->has('amount')) {
            $this->merge(['total_amount' => $this->input('amount')]);
        }
        parent::prepareForValidation();
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'student_id' => ['required', 'integer', 'exists:students,id'],
            'fee_type_id' => ['required', 'integer', 'exists:fee_types,id'],
            'total_amount' => ['required', 'numeric', 'min:0.01'],
            'currency' => ['sometimes', 'string', 'size:3'],
            'due_date' => ['sometimes', 'nullable', 'date'],
            'status' => ['sometimes', 'string', 'in:unpaid,partial,paid,waived'],
        ];
    }
}
