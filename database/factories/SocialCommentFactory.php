<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Community\Domain\Models\SocialComment;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<SocialComment>
 */
class SocialCommentFactory extends Factory
{
    protected $model = SocialComment::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;

        return [
            'body' => "Helpful update #{$n}, thanks for sharing with the SGU group!",
            'created_at' => now()->subHours(($n * 2) % 300),
        ];
    }
}
