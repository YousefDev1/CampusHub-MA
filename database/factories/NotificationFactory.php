<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Communications\Domain\Models\Notification;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Notification>
 */
class NotificationFactory extends Factory
{
    protected $model = Notification::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'institution_id' => 1,
            'type' => fake()->randomElement(['announcement.published', 'grade.posted', 'finance.invoice', 'event.reminder']),
            'title' => fake()->sentence(5),
            'body' => fake()->sentence(12),
            'data_json' => ['source' => 'sgu_seeder'],
            'read_at' => fake()->boolean(40) ? now()->subHours(fake()->numberBetween(1, 72)) : null,
            'created_at' => now()->subDays(fake()->numberBetween(0, 20)),
        ];
    }
}
