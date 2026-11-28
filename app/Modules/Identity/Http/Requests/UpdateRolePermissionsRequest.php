<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Requests;

use App\Modules\Identity\Domain\Models\Permission;
use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateRolePermissionsRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'permission_ids' => ['required', 'array'],
            'permission_ids.*' => ['integer', 'exists:permissions,id'],
        ];
    }

    protected function prepareForValidation(): void
    {
        $raw = $this->input('permission_ids') ?? $this->input('permissions');
        if (! is_array($raw)) {
            return;
        }

        $resolved = [];
        $slugs = [];

        foreach ($raw as $item) {
            if (is_int($item) || (is_string($item) && ctype_digit($item))) {
                $resolved[] = (int) $item;
            } elseif (is_string($item) && $item !== '') {
                $slugs[] = $item;
            }
        }

        if ($slugs !== []) {
            $slugIds = Permission::query()->whereIn('slug', $slugs)->pluck('id')->all();
            $resolved = array_merge($resolved, $slugIds);
        }

        $this->merge(['permission_ids' => array_values(array_unique($resolved))]);
    }
}
