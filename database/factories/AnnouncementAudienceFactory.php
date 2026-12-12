<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\AnnouncementAudience;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<AnnouncementAudience>
 */
class AnnouncementAudienceFactory extends Factory
{
    protected $model = AnnouncementAudience::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'announcement_id' => Announcement::factory(),
            'target_type' => fake()->randomElement(['all', 'faculty', 'program', 'role']),
            'target_id' => null,
        ];
    }

    public function forTarget(string $type, int $id): static
    {
        return $this->state(fn (array $attributes) => [
            'target_type' => $type,
            'target_id' => $id,
        ]);
    }
}
