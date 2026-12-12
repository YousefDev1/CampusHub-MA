<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Models\User;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventWaitlist;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<EventWaitlist>
 */
class EventWaitlistFactory extends Factory
{
    protected $model = EventWaitlist::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'event_id' => Event::factory(),
            'user_id' => User::factory(),
            'position' => static::$seq++,
            'created_at' => now(),
        ];
    }
}
