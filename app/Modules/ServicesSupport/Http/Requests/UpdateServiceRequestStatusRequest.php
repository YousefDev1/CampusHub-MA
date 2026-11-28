<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateServiceRequestStatusRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'status' => ['required', 'string', 'in:pending,submitted,in_review,payment_pending,approved,rejected,completed,cancelled'],
            'staff_note' => ['nullable', 'string', 'max:2000'],
        ];
    }
}
