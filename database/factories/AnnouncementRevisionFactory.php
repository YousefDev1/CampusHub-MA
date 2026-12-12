<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Models\User;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\AnnouncementRevision;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<AnnouncementRevision>
 */
class AnnouncementRevisionFactory extends Factory
{
    protected $model = AnnouncementRevision::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;

        return [
            'announcement_id' => Announcement::factory(),
            'edited_by' => User::factory(),
            'title' => "Revised Announcement #{$n}",
            'body' => "Updated academic and administrative notice #{$n}.",
            'created_at' => now(),
        ];
    }
}
