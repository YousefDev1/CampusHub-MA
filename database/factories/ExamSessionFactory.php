<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\ExamSession;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<ExamSession>
 */
class ExamSessionFactory extends Factory
{
    protected $model = ExamSession::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $startsAt = now()->addDays($this->faker->numberBetween(7, 60))->setTime(9, 0);

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'course_offering_id' => CourseOffering::factory(),
            'room_id' => 1,
            'exam_type' => $this->faker->randomElement(['midterm', 'final', 'quiz']),
            'starts_at' => $startsAt,
            'ends_at' => $startsAt->copy()->addHours(2),
        ];
    }

    public function midterm(): static
    {
        return $this->state(fn (): array => ['exam_type' => 'midterm']);
    }

    public function finalExam(): static
    {
        return $this->state(fn (): array => ['exam_type' => 'final']);
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
