<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\AcademicOperations\Domain\Models\GradingComponent;
use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<GradingComponent>
 */
class GradingComponentFactory extends Factory
{
    protected $model = GradingComponent::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'grading_scheme_id' => GradingScheme::factory(),
            'name' => $this->faker->randomElement(['Midterm Exam', 'Final Exam', 'Assignments', 'Quizzes', 'Lab Work']),
            'weight_percent' => 25.00,
            'max_score' => 100.00,
        ];
    }
}
