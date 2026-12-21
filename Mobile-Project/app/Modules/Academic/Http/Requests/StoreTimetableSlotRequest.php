<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Modules\Identity\Domain\Models\Employee;
use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Support\Facades\DB;

final class StoreTimetableSlotRequest extends BaseFormRequest
{
    protected function publicIdMap(): array
    {
        return [
            'institution_id' => 'institutions',
            'course_section_id' => 'course_sections',
            'course_offering_id' => 'course_offerings',
            'course_id' => 'courses',
            'room_id' => 'rooms',
        ];
    }

    protected function prepareForValidation(): void
    {
        if (! $this->has('institution_id') && $this->user()?->institution_id) {
            $this->merge(['institution_id' => (int) $this->user()->institution_id]);
        }
        parent::prepareForValidation();

        $institutionId = is_numeric($this->input('institution_id'))
            ? (int) $this->input('institution_id')
            : $this->scopedInstitutionId();

        $rawInst = $this->input('instructor_employee_id') ?? $this->input('instructor_id');
        if ($rawInst !== null && $rawInst !== '') {
            $resolvedEmp = self::resolveEmployeeId($rawInst, $institutionId);
            if ($resolvedEmp !== null) {
                $this->merge(['instructor_employee_id' => $resolvedEmp]);
            }
        }
    }

    public static function resolveEmployeeId(mixed $rawInst, ?int $institutionId): ?int
    {
        if (is_int($rawInst) || (is_string($rawInst) && ctype_digit(trim($rawInst)))) {
            $num = (int) $rawInst;
            if (DB::table('employees')->where('id', $num)->exists()) {
                return $num;
            }
            $byUser = DB::table('employees')->where('user_id', $num)->value('id');
            if ($byUser) {
                return (int) $byUser;
            }
        }

        $trimmed = trim((string) $rawInst);
        if ($trimmed === '') {
            return null;
        }

        $byEmpPub = DB::table('employees')
            ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId))
            ->where(fn ($q) => $q->where('public_id', $trimmed)->orWhere('employee_number', $trimmed))
            ->value('id');
        if ($byEmpPub) {
            return (int) $byEmpPub;
        }

        $userRow = DB::table('users')
            ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId))
            ->where(fn ($q) => $q->where('public_id', $trimmed)->orWhere('user_code', $trimmed))
            ->first();
        if (! $userRow) {
            return null;
        }

        $empId = DB::table('employees')->where('user_id', $userRow->id)->value('id');
        if ($empId) {
            return (int) $empId;
        }

        if ($institutionId !== null) {
            $emp = Employee::query()->firstOrCreate(
                ['institution_id' => $institutionId, 'user_id' => $userRow->id],
                [
                    'employee_number' => 'EMP-'.str_pad((string) $userRow->id, 4, '0', STR_PAD_LEFT),
                    'title' => 'Lecturer',
                    'status' => 'active',
                ]
            );

            return $emp->id;
        }

        return null;
    }

    /**
     * @return array<string, array<int, mixed>>
     */
    public function rules(): array
    {
        return [
            'institution_id' => ['required', 'integer', 'exists:institutions,id'],
            'course_section_id' => ['nullable', 'integer', $this->scopedExists('course_sections'), 'required_without_all:course_offering_id,course_id'],
            'course_offering_id' => ['nullable', 'integer', $this->scopedExists('course_offerings')],
            'course_id' => ['nullable', 'integer', $this->scopedExists('courses')],
            'room_id' => ['required', 'integer', $this->scopedExists('rooms')],
            'instructor_employee_id' => ['nullable', 'integer', $this->scopedExists('employees')],
            'day_of_week' => ['required', 'integer', 'between:0,6'],
            'starts_at' => ['required', 'date_format:H:i'],
            'ends_at' => ['required', 'date_format:H:i', 'after:starts_at'],
        ];
    }
}
