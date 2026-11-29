<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\StudentPersonalDetail;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<StudentPersonalDetail>
 */
class StudentPersonalDetailFactory extends Factory
{
    protected $model = StudentPersonalDetail::class;

    public function definition(): array
    {
        return [
            'institution_id' => Institution::query()->value('id') ?? 1,
            'student_id' => Student::query()->value('id') ?? 1,
            'national_id' => $this->faker->numerify('3030512#######'),
            'date_of_birth' => $this->faker->date('Y-m-d', '-18 years'),
            'gender' => $this->faker->randomElement(['male', 'female']),
            'nationality' => 'Egyptian',
            'governorate' => $this->faker->randomElement(['Cairo', 'Giza', 'Sharqia', 'Alexandria']),
            'city' => $this->faker->city(),
            'address' => $this->faker->streetAddress(),
            'housing_type' => $this->faker->randomElement(['campus_dorm', 'off_campus', 'family']),
            'emergency_contact_name' => $this->faker->name(),
            'emergency_contact_relation' => $this->faker->randomElement(['Father', 'Mother', 'Brother']),
            'emergency_contact_phone' => $this->faker->numerify('+2010########'),
            'blood_type' => $this->faker->randomElement(['A+', 'A-', 'B+', 'O+', 'AB+']),
            'previous_school' => $this->faker->company().' Secondary School',
            'graduation_year' => (int) $this->faker->numberBetween(2020, 2026),
            'high_school_score' => $this->faker->randomFloat(2, 65, 99.5),
            'military_status' => $this->faker->randomElement(['postponed', 'exempted', 'completed']),
            'military_education_status' => $this->faker->randomElement(['not_started', 'registered', 'passed', 'exempted']),
            'military_education_batch' => 'BATCH-'.$this->faker->numerify('2026-##'),
            'military_education_grade' => $this->faker->randomElement(['Excellent', 'Very Good', 'Good']),
            'military_education_certificate_number' => 'ME-'.$this->faker->numerify('#####'),
        ];
    }
}
