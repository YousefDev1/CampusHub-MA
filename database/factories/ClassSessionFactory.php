<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\CourseSection;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<ClassSession>
 */
class ClassSessionFactory extends Factory
{
    protected $model = ClassSession::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'course_section_id' => CourseSection::factory(),
            'room_id' => 1,
            'instructor_employee_id' => 1,
            'day_of_week' => $this->faker->numberBetween(0, 4),
            'starts_at' => '09:00:00',
            'ends_at' => '10:30:00',
        ];
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
