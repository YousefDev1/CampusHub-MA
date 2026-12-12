<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Finance\Domain\Models\FinancialHold;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<FinancialHold>
 */
class FinancialHoldFactory extends Factory
{
    protected $model = FinancialHold::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'student_id' => $n,
            'reason' => 'Outstanding tuition balance',
            'is_active' => true,
        ];
    }

    public function released(): static
    {
        return $this->state(fn (array $attributes) => [
            'is_active' => false,
        ]);
    }
}
