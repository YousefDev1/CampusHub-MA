<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\AcademicOperations\Domain\Models\GradeAmendment;
use App\Modules\AcademicOperations\Domain\Models\StudentCourseGrade;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<GradeAmendment>
 */
class GradeAmendmentFactory extends Factory
{
    protected $model = GradeAmendment::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'student_course_grade_id' => StudentCourseGrade::factory(),
            'previous_score' => 75.00,
            'new_score' => 82.00,
            'reason' => $this->faker->sentence(),
            'status' => 'pending',
            'requested_by' => User::factory(),
            'approved_by' => null,
            'approved_at' => null,
        ];
    }

    public function approved(): static
    {
        return $this->state(fn (): array => [
            'status' => 'approved',
            'approved_by' => User::factory(),
            'approved_at' => now(),
        ]);
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
