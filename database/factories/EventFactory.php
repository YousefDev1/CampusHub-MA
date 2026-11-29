<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Communications\Domain\Models\Event;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Event>
 */
class EventFactory extends Factory
{
    protected $model = Event::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $startsAt = now()->addDays(fake()->numberBetween(1, 45))->setHour(10)->setMinute(0);

        return [
            'institution_id' => 1,
            'title' => fake()->sentence(5),
            'description' => fake()->paragraph(3),
            'location' => fake()->randomElement(['SGU Main Auditorium', 'FCI Lab 1', 'Dentistry Amphitheater', 'MIE Hall B']),
            'starts_at' => $startsAt,
            'ends_at' => (clone $startsAt)->addHours(2),
            'capacity' => fake()->numberBetween(50, 300),
            'status' => 'published',
        ];
    }
}
