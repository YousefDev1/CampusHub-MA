<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Term;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Term>
 */
class TermFactory extends Factory
{
    protected $model = Term::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => Institution::factory(),
            'academic_year_id' => AcademicYear::factory(),
            'name' => "Fall Term {$seq}",
            'code' => "TERM-{$seq}",
            'starts_on' => now()->startOfMonth()->toDateString(),
            'ends_on' => now()->addMonths(4)->endOfMonth()->toDateString(),
            'registration_starts_at' => now()->subWeeks(2),
            'registration_ends_at' => now()->addWeeks(2),
            'add_drop_ends_at' => now()->addWeeks(3),
            'is_current' => false,
        ];
    }

    public function current(): static
    {
        return $this->state(fn (): array => ['is_current' => true]);
    }
}
