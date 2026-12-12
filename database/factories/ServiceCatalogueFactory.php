<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<ServiceCatalogue>
 */
class ServiceCatalogueFactory extends Factory
{
    protected $model = ServiceCatalogue::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'name' => fake()->words(3, true),
            'code' => 'SRV-'.str_pad((string) $seq, 4, '0', STR_PAD_LEFT),
            'fee_amount' => fake()->randomElement([0.00, 50.00, 100.00, 250.00]),
            'is_active' => true,
        ];
    }

    public function inactive(): static
    {
        return $this->state(fn (): array => ['is_active' => false]);
    }

    public function free(): static
    {
        return $this->state(fn (): array => ['fee_amount' => 0.00]);
    }
}
