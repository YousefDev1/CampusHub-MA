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

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;
        $priorities = ['normal', 'normal', 'high', 'urgent'];

        return [
            'institution_id' => 1,
            'title' => "SGU Campus Announcement #{$n}",
            'body' => "Official academic and administrative update #{$n} for Al-Saleheya Al-Gadida University (SGU).",
            'priority' => $priorities[$n % count($priorities)],
            'status' => 'published',
            'published_at' => now()->subDays(($n % 30) + 1),
        ];
    }
}
