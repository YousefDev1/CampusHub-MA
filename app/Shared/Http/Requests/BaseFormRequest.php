<?php

declare(strict_types=1);

namespace App\Shared\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;
use Illuminate\Validation\Rule;
use Illuminate\Validation\Rules\Exists;

/**
 * Base form request for API endpoints.
 * Automatically resolves 26-char ULID public_ids to internal integer IDs
 * when a subclass declares `publicIdMap()`.
 */
abstract class BaseFormRequest extends FormRequest
{
    /**
     * @var array<string, bool>
     */
    private static array $institutionColumnCache = [];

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

    /**
     * Returns an `exists` validation rule scoped to the authenticated user's institution
     * unless the user is a `super_admin` or has no `institution_id`.
     */
    protected function scopedExists(string $table, string $column = 'id'): Exists
    {
        $rule = Rule::exists($table, $column);
        $institutionId = $this->scopedInstitutionId();

        if ($institutionId !== null) {
            $rule->where('institution_id', $institutionId);
        }

        return $rule;
    }

    protected function scopedInstitutionId(): ?int
    {
        $user = $this->user();
        if ($user === null) {
            return null;
        }

        if (method_exists($user, 'hasRole') && $user->hasRole('super_admin')) {
            return null;
        }

        return $user->institution_id !== null ? (int) $user->institution_id : null;
    }

    private function tableHasInstitutionId(string $table): bool
    {
        if (! array_key_exists($table, self::$institutionColumnCache)) {
            self::$institutionColumnCache[$table] = Schema::hasColumn($table, 'institution_id');
        }

        return self::$institutionColumnCache[$table];
    }

    protected function prepareForValidation(): void
    {
        $map = $this->publicIdMap();
        if ($map === []) {
            return;
        }

        $institutionId = $this->scopedInstitutionId();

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
                    $query = DB::table($table)->where('public_id', $trimmed);
                    if ($institutionId !== null && $this->tableHasInstitutionId($table)) {
                        $query->where('institution_id', $institutionId);
                    }
                    $numericId = $query->value('id');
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
