<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CoursePrerequisite;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<CoursePrerequisite>
 */
class CoursePrerequisiteFactory extends Factory
{
    protected $model = CoursePrerequisite::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'course_id' => Course::factory(),
            'prerequisite_course_id' => Course::factory(),
            'min_grade' => $this->faker->randomElement(['D', 'C', 'C+', 'B-']),
        ];
    }
}
