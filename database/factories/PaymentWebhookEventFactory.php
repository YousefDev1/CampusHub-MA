<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Finance\Domain\Models\PaymentWebhookEvent;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<PaymentWebhookEvent>
 */
class PaymentWebhookEventFactory extends Factory
{
    protected $model = PaymentWebhookEvent::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'provider' => fake()->randomElement(['paymob', 'fawry', 'stripe']),
            'provider_event_id' => 'evt_' . Str::random(18),
            'payload_json' => ['type' => 'payment_intent.succeeded'],
            'processed_at' => now(),
        ];
    }
}
