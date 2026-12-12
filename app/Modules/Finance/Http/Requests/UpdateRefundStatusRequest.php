<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateRefundStatusRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'status' => ['required', 'string', 'in:approved,rejected,completed,processed'],
        ];
    }
}
