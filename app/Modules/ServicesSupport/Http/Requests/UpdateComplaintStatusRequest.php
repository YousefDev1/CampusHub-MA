<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateComplaintStatusRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'status' => ['required', 'string', 'in:open,under_review,investigating,resolved,dismissed,closed'],
            'resolution_note' => ['nullable', 'string', 'max:2000'],
        ];
    }
}
