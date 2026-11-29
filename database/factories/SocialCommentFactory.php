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

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'body' => fake()->sentence(10),
            'created_at' => now()->subHours(fake()->numberBetween(1, 300)),
        ];
    }
}
