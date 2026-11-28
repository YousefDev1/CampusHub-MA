<?php

declare(strict_types=1);

namespace App\Shared\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Support\Facades\DB;

/**
 * Base form request for API endpoints.
 * Automatically resolves 26-char ULID public_ids to internal integer IDs
 * when a subclass declares `publicIdMap()`.
 */
abstract class BaseFormRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }

    /**
     * Map of request field => database table name for automatic ULID-to-integer resolution.
     *
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [];
    }

    protected function prepareForValidation(): void
    {
        $map = $this->publicIdMap();
        if ($map === []) {
            return;
        }

        $resolved = [];
        foreach ($map as $field => $table) {
            if (! $this->has($field)) {
                continue;
            }

            $value = $this->input($field);
            if (is_string($value)) {
                $trimmed = trim($value);
                if ($trimmed !== '' && ! ctype_digit($trimmed)) {
                    $numericId = DB::table($table)->where('public_id', $trimmed)->value('id');
                    if ($numericId !== null) {
                        $resolved[$field] = (int) $numericId;
                    }
                }
            }
        }

        if ($resolved !== []) {
            $this->merge($resolved);
        }
    }
}
