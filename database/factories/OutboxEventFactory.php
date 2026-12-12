<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Shared\Infrastructure\Models\OutboxEvent;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<OutboxEvent>
 */
class OutboxEventFactory extends Factory
{
    protected $model = OutboxEvent::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'event_id' => (string) Str::ulid(),
            'aggregate_type' => 'Student',
            'aggregate_id' => (string) fake()->numberBetween(1, 1000),
            'event_type' => 'student.enrolled',
            'payload' => ['course_id' => 1],
            'available_at' => now(),
            'published_at' => null,
            'failed_at' => null,
            'attempts' => 0,
            'last_error' => null,
        ];
    }

    public function published(): static
    {
        return $this->state(fn (): array => [
            'published_at' => now(),
            'attempts' => 1,
        ]);
    }
}
