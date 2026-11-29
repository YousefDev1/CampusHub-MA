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

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;
        $locations = ['SGU Main Auditorium', 'FCI Lab 1', 'Dentistry Amphitheater', 'MIE Hall B'];
        $startsAt = now()->addDays(($n % 45) + 1)->setHour(10)->setMinute(0);

        return [
            'institution_id' => 1,
            'title' => "SGU Campus Event #{$n}",
            'description' => "Academic seminar, workshop, or student activity #{$n} at Al-Saleheya Al-Gadida University.",
            'location' => $locations[$n % count($locations)],
            'starts_at' => $startsAt,
            'ends_at' => (clone $startsAt)->addHours(2),
            'capacity' => 50 + (($n * 25) % 250),
            'status' => 'published',
        ];
    }
}
