<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Models\User;
use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<PaymentIntent>
 */
class PaymentIntentFactory extends Factory
{
    protected $model = PaymentIntent::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'assessment_id' => StudentFeeAssessment::factory(),
            'user_id' => User::factory(),
            'provider' => fake()->randomElement(['paymob', 'fawry', 'stripe']),
            'provider_intent_id' => 'pi_' . Str::random(16),
            'idempotency_key' => (string) Str::uuid(),
            'amount' => fake()->randomFloat(2, 100, 10000),
            'currency' => 'EGP',
            'status' => 'pending',
            'client_secret' => 'cs_' . Str::random(24),
        ];
    }

    public function succeeded(): static
    {
        return $this->state(fn (array $attributes) => [
            'status' => 'succeeded',
        ]);
    }

    public function failed(): static
    {
        return $this->state(fn (array $attributes) => [
            'status' => 'failed',
        ]);
    }
}
