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
            if (is_string($value) || is_int($value)) {
                $trimmed = trim((string) $value);
                if ($trimmed === '') {
                    continue;
                }

                $institutionId = $this->user()?->institution_id;

                if ($table === 'users') {
                    $numericId = DB::table('users')
                        ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId))
                        ->where(fn ($q) => $q->where('user_code', $trimmed)->orWhere('public_id', $trimmed))
                        ->value('id');
                    if ($numericId === null && str_contains($trimmed, '@')) {
                        $numericId = DB::table('users')
                            ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId))
                            ->whereRaw('LOWER(email) = ?', [strtolower($trimmed)])
                            ->value('id');
                    }
                    if ($numericId !== null) {
                        $resolved[$field] = (int) $numericId;
                    }
                } elseif ($table === 'students') {
                    $numericId = DB::table('students')
                        ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId))
                        ->where(fn ($q) => $q->where('student_number', $trimmed)->orWhere('public_id', $trimmed))
                        ->value('id');
                    if ($numericId === null) {
                        $numericId = DB::table('students')
                            ->join('users', 'users.id', '=', 'students.user_id')
                            ->when($institutionId !== null, fn ($q) => $q->where('students.institution_id', $institutionId))
                            ->where('users.user_code', $trimmed)
                            ->value('students.id');
                    }
                    if ($numericId !== null) {
                        $resolved[$field] = (int) $numericId;
                    }
                } elseif (! ctype_digit($trimmed)) {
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
