<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\ProgramCurriculumCourse;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<ProgramCurriculumCourse>
 */
class ProgramCurriculumCourseFactory extends Factory
{
    protected $model = ProgramCurriculumCourse::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'program_id' => 1,
            'course_id' => Course::factory(),
            'academic_level_id' => 1,
            'is_mandatory' => true,
        ];
    }

    public function elective(): static
    {
        return $this->state(fn (): array => ['is_mandatory' => false]);
    }
}
