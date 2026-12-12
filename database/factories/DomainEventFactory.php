<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Shared\EventSourcing\DomainEvent;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<DomainEvent>
 */
class DomainEventFactory extends Factory
{
    protected $model = DomainEvent::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'event_id' => (string) Str::ulid(),
            'stream_name' => 'identity',
            'stream_id' => (string) Str::ulid(),
            'event_type' => 'user.registered',
            'version' => 1,
            'institution_id' => 1,
            'actor_id' => 1,
            'actor_type' => 'user',
            'request_id' => (string) Str::uuid(),
            'message' => 'User registered successfully',
            'payload' => ['source' => 'api'],
            'metadata' => ['ip' => fake()->ipv4()],
            'occurred_at' => now(),
        ];
    }
}
