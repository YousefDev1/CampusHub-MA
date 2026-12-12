<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Enrollment>
 */
class EnrollmentFactory extends Factory
{
    protected $model = Enrollment::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'student_id' => 1,
            'course_offering_id' => CourseOffering::factory(),
            'course_section_id' => CourseSection::factory(),
            'status' => 'enrolled',
            'enrolled_at' => now(),
            'dropped_at' => null,
        ];
    }

    public function dropped(): static
    {
        return $this->state(fn (): array => [
            'status' => 'dropped',
            'dropped_at' => now(),
        ]);
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
