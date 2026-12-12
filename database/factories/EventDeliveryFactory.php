<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Shared\Infrastructure\Models\EventDelivery;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<EventDelivery>
 */
class EventDeliveryFactory extends Factory
{
    protected $model = EventDelivery::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'event_id' => (string) Str::ulid(),
            'consumer' => 'notifications-service',
            'status' => 'pending',
            'attempts' => 0,
            'available_at' => now(),
            'processed_at' => null,
            'last_error' => null,
        ];
    }

    public function processed(): static
    {
        return $this->state(fn (): array => [
            'status' => 'processed',
            'attempts' => 1,
            'processed_at' => now(),
        ]);
    }
}
