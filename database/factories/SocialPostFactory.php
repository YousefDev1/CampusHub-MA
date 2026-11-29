<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Community\Domain\Models\SocialPost;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<SocialPost>
 */
class SocialPostFactory extends Factory
{
    protected $model = SocialPost::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;

        return [
            'institution_id' => 1,
            'body' => "SGU Student Community Post #{$n}: Sharing study notes, campus updates, and upcoming project milestones.",
            'status' => 'published',
            'created_at' => now()->subHours(($n * 3) % 720),
        ];
    }
}
