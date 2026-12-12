<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Models\User;
use App\Modules\Communications\Domain\Models\NotificationPreference;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<NotificationPreference>
 */
class NotificationPreferenceFactory extends Factory
{
    protected $model = NotificationPreference::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'user_id' => User::factory(),
            'channel' => fake()->randomElement(['push', 'email', 'in_app', 'sms']),
            'category' => fake()->randomElement(['academic', 'finance', 'events', 'social', 'system']),
            'is_enabled' => true,
            'quiet_hours_start' => null,
            'quiet_hours_end' => null,
        ];
    }

    public function disabled(): static
    {
        return $this->state(fn (array $attributes) => [
            'is_enabled' => false,
        ]);
    }
}
