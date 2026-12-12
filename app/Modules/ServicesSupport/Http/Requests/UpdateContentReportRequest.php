<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateContentReportRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'status' => ['sometimes', 'required', 'string', 'in:open,in_review,resolved,dismissed,closed'],
            'moderation_action' => ['sometimes', 'nullable', 'string', 'max:64'],
            'review_note' => ['sometimes', 'nullable', 'string', 'max:2000'],
        ];
    }
}
