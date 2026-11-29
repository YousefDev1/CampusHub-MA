<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

final class UpsertStudentPersonalDetailsRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'national_id' => ['nullable', 'string', 'max:50'],
            'passport_number' => ['nullable', 'string', 'max:50'],
            'date_of_birth' => ['nullable', 'date'],
            'gender' => ['nullable', 'string', 'in:male,female'],
            'nationality' => ['nullable', 'string', 'max:80'],
            'governorate' => ['nullable', 'string', 'max:80'],
            'city' => ['nullable', 'string', 'max:80'],
            'address' => ['nullable', 'string', 'max:500'],
            'housing_type' => ['nullable', 'string', 'in:campus_dorm,off_campus,family'],
            'emergency_contact_name' => ['nullable', 'string', 'max:120'],
            'emergency_contact_relation' => ['nullable', 'string', 'max:60'],
            'emergency_contact_phone' => ['nullable', 'string', 'max:40'],
            'blood_type' => ['nullable', 'string', 'max:10'],
            'medical_notes' => ['nullable', 'string', 'max:1000'],
            'accessibility_needs' => ['nullable', 'string', 'max:500'],
            'previous_school' => ['nullable', 'string', 'max:160'],
            'graduation_year' => ['nullable', 'integer', 'min:1980', 'max:2100'],
            'high_school_score' => ['nullable', 'numeric', 'min:0', 'max:100'],
            'scholarship_type' => ['nullable', 'string', 'max:80'],
            'military_status' => ['nullable', 'string', 'max:40'],
            'military_education_status' => ['nullable', 'string', 'in:not_started,registered,passed,exempted'],
            'military_education_batch' => ['nullable', 'string', 'max:64'],
            'military_education_grade' => ['nullable', 'string', 'max:32'],
            'military_education_certificate_number' => ['nullable', 'string', 'max:80'],
            'military_education_completed_at' => ['nullable', 'date'],
        ];
    }
}
