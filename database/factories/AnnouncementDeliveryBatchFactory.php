<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\AnnouncementDeliveryBatch;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<AnnouncementDeliveryBatch>
 */
class AnnouncementDeliveryBatchFactory extends Factory
{
    protected $model = AnnouncementDeliveryBatch::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $total = fake()->numberBetween(10, 500);

        return [
            'announcement_id' => Announcement::factory(),
            'total_recipients' => $total,
            'processed_count' => 0,
            'status' => 'pending',
        ];
    }

    public function completed(): static
    {
        return $this->state(fn (array $attributes) => [
            'processed_count' => $attributes['total_recipients'] ?? 100,
            'status' => 'completed',
        ]);
    }
}
