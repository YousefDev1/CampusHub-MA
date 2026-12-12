<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Organization\Domain\Models\AcademicCohort;
use App\Modules\Organization\Domain\Models\Program;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<AcademicCohort>
 */
class AcademicCohortFactory extends Factory
{
    protected $model = AcademicCohort::class;

    protected static int $seq = 2024;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $year = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => Institution::factory(),
            'program_id' => Program::factory(),
            'name' => "Cohort {$year}",
            'entry_year' => $year,
        ];
    }
}
