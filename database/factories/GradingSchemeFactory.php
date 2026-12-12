<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\AcademicOperations\Domain\Models\GradingScheme;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<GradingScheme>
 */
class GradingSchemeFactory extends Factory
{
    protected $model = GradingScheme::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'name' => 'Standard 4.0 Scale',
            'scale_json' => [
                ['letter' => 'A', 'min' => 90, 'points' => 4.0],
                ['letter' => 'B', 'min' => 80, 'points' => 3.0],
                ['letter' => 'C', 'min' => 70, 'points' => 2.0],
                ['letter' => 'D', 'min' => 60, 'points' => 1.0],
                ['letter' => 'F', 'min' => 0, 'points' => 0.0],
            ],
            'is_default' => false,
        ];
    }

    public function defaultScheme(): static
    {
        return $this->state(fn (): array => ['is_default' => true]);
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
