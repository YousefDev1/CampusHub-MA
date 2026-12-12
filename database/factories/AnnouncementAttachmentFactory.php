<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\AnnouncementAttachment;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<AnnouncementAttachment>
 */
class AnnouncementAttachmentFactory extends Factory
{
    protected $model = AnnouncementAttachment::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'announcement_id' => Announcement::factory(),
            'media_file_id' => fake()->numberBetween(1, 1000),
        ];
    }
}
