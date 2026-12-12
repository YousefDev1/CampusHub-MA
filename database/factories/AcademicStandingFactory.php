<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\AcademicOperations\Domain\Models\AcademicStanding;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<AcademicStanding>
 */
class AcademicStandingFactory extends Factory
{
    protected $model = AcademicStanding::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'student_id' => 1,
            'term_id' => 1,
            'term_gpa' => 3.250,
            'cumulative_gpa' => 3.150,
            'standing' => 'good_standing',
        ];
    }

    public function probation(): static
    {
        return $this->state(fn (): array => [
            'term_gpa' => 1.750,
            'cumulative_gpa' => 1.850,
            'standing' => 'probation',
        ]);
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
