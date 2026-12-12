<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\AcademicOperations\Domain\Models\GradingComponent;
use App\Modules\AcademicOperations\Domain\Models\StudentComponentGrade;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<StudentComponentGrade>
 */
class StudentComponentGradeFactory extends Factory
{
    protected $model = StudentComponentGrade::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'student_course_grade_id' => StudentCourseGrade::factory(),
            'grading_component_id' => GradingComponent::factory(),
            'score' => 85.00,
            'graded_by' => User::factory(),
        ];
    }
}
