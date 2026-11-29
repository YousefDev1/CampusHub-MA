<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Communications\Domain\Models\Announcement;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Announcement>
 */
class AnnouncementFactory extends Factory
{
    protected $model = Announcement::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'institution_id' => 1,
            'title' => fake()->sentence(6),
            'body' => fake()->paragraphs(2, true),
            'priority' => fake()->randomElement(['normal', 'normal', 'high', 'urgent']),
            'status' => 'published',
            'published_at' => now()->subDays(fake()->numberBetween(1, 30)),
        ];
    }
}
