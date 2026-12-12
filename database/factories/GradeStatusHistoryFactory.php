<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\AcademicOperations\Domain\Models\GradeStatusHistory;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<GradeStatusHistory>
 */
class GradeStatusHistoryFactory extends Factory
{
    protected $model = GradeStatusHistory::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'student_course_grade_id' => StudentCourseGrade::factory(),
            'from_status' => 'draft',
            'to_status' => 'published',
            'changed_by' => User::factory(),
            'reason' => $this->faker->sentence(),
            'created_at' => now(),
        ];
    }
}
