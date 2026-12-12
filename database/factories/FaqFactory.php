<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\ServicesSupport\Domain\Models\Faq;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Faq>
 */
class FaqFactory extends Factory
{
    protected $model = Faq::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'category' => fake()->randomElement(['general', 'academic', 'financial', 'technical']),
            'question' => fake()->sentence().'?',
            'answer' => fake()->paragraph(),
            'display_order' => fake()->numberBetween(0, 50),
            'is_published' => true,
        ];
    }

    public function unpublished(): static
    {
        return $this->state(fn (): array => ['is_published' => false]);
    }
}
