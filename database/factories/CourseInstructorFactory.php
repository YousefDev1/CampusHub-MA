<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\CourseInstructor;
use App\Modules\Academic\Domain\Models\CourseSection;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<CourseInstructor>
 */
class CourseInstructorFactory extends Factory
{
    protected $model = CourseInstructor::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'course_section_id' => CourseSection::factory(),
            'employee_id' => 1,
            'role' => 'primary',
        ];
    }

    public function assistant(): static
    {
        return $this->state(fn (): array => ['role' => 'assistant']);
    }
}
