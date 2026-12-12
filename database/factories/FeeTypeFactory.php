<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Finance\Domain\Models\FeeType;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<FeeType>
 */
class FeeTypeFactory extends Factory
{
    protected $model = FeeType::class;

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
            'code' => sprintf('FEE-%04d', $n),
            'name' => "University Fee Type #{$n}",
            'default_amount' => fake()->randomFloat(2, 500, 15000),
        ];
    }
}
