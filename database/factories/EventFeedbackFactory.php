<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Models\User;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventFeedback;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<EventFeedback>
 */
class EventFeedbackFactory extends Factory
{
    protected $model = EventFeedback::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'event_id' => Event::factory(),
            'user_id' => User::factory(),
            'rating' => fake()->numberBetween(3, 5),
            'comment' => fake()->optional()->sentence(),
        ];
    }
}
