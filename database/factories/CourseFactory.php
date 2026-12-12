<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\Course;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Course>
 */
class CourseFactory extends Factory
{
    protected $model = Course::class;

    protected static int $seq = 100;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'department_id' => 1,
            'code' => 'CS'.$seq,
            'title' => $this->faker->sentence(3),
            'credits' => $this->faker->randomElement([2.00, 3.00, 4.00]),
            'is_active' => true,
        ];
    }

    public function inactive(): static
    {
        return $this->state(fn (): array => ['is_active' => false]);
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
