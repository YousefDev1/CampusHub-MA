<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Organization\Domain\Models\AcademicYear;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<AcademicYear>
 */
class AcademicYearFactory extends Factory
{
    protected $model = AcademicYear::class;

    protected static int $seq = 2025;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $year = static::$seq++;
        $nextYear = $year + 1;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => Institution::factory(),
            'name' => "{$year}-{$nextYear}",
            'starts_on' => "{$year}-09-01",
            'ends_on' => "{$nextYear}-06-30",
            'is_current' => false,
        ];
    }

    public function current(): static
    {
        return $this->state(fn (): array => ['is_current' => true]);
    }
}
