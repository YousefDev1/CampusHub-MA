<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Rule;

final class UpdateServiceCatalogueRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        $institutionId = $this->user()?->institution_id;
        $param = $this->route('serviceCatalogue');
        $existingId = null;
        if (is_string($param)) {
            $existingId = ServiceCatalogue::query()
                ->when($institutionId, fn ($q) => $q->where('institution_id', $institutionId))
                ->where(fn ($q) => $q->where('public_id', $param)->orWhere('id', is_numeric($param) ? (int) $param : 0))
                ->value('id');
        }

        return [
            'name' => ['sometimes', 'required', 'string', 'max:255'],
            'code' => [
                'sometimes',
                'required',
                'string',
                'max:64',
                Rule::unique('service_catalogue', 'code')
                    ->where(fn ($q) => $institutionId ? $q->where('institution_id', $institutionId) : $q)
                    ->ignore($existingId),
            ],
            'fee_amount' => ['sometimes', 'numeric', 'min:0'],
            'is_active' => ['sometimes', 'boolean'],
        ];
    }
}
