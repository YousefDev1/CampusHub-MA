<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<PaymentTransaction>
 */
class PaymentTransactionFactory extends Factory
{
    protected $model = PaymentTransaction::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'payment_intent_id' => PaymentIntent::factory(),
            'provider_transaction_id' => 'txn_' . Str::random(18),
            'amount' => fake()->randomFloat(2, 100, 10000),
            'currency' => 'EGP',
            'type' => 'charge',
            'status' => 'succeeded',
            'created_at' => now(),
        ];
    }
}
