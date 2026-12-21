<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateTimetableSlotRequest extends BaseFormRequest
{
    protected function publicIdMap(): array
    {
        return [
            'course_section_id' => 'course_sections',
            'course_offering_id' => 'course_offerings',
            'course_id' => 'courses',
            'room_id' => 'rooms',
        ];
    }

    protected function prepareForValidation(): void
    {
        parent::prepareForValidation();

        $institutionId = $this->scopedInstitutionId();
        $rawInst = $this->input('instructor_employee_id') ?? $this->input('instructor_id');
        if ($rawInst !== null && $rawInst !== '') {
            $resolvedEmp = StoreTimetableSlotRequest::resolveEmployeeId($rawInst, $institutionId);
            if ($resolvedEmp !== null) {
                $this->merge(['instructor_employee_id' => $resolvedEmp]);
            }
        }
    }

    /**
     * @return array<string, array<int, mixed>>
     */
    public function rules(): array
    {
        return [
            'course_section_id' => ['sometimes', 'integer', $this->scopedExists('course_sections')],
            'course_offering_id' => ['sometimes', 'integer', $this->scopedExists('course_offerings')],
            'course_id' => ['sometimes', 'integer', $this->scopedExists('courses')],
            'room_id' => ['sometimes', 'integer', $this->scopedExists('rooms')],
            'instructor_employee_id' => ['sometimes', 'nullable', 'integer', $this->scopedExists('employees')],
            'day_of_week' => ['sometimes', 'integer', 'between:0,6'],
            'starts_at' => ['sometimes', 'date_format:H:i'],
            'ends_at' => ['sometimes', 'date_format:H:i'],
        ];
    }
}
