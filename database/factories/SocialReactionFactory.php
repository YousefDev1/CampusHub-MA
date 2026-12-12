<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Models\User;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Community\Domain\Models\SocialReaction;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<SocialReaction>
 */
class SocialReactionFactory extends Factory
{
    protected $model = SocialReaction::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'social_post_id' => SocialPost::factory(),
            'user_id' => User::factory(),
            'type' => fake()->randomElement(['like', 'love', 'celebrate', 'insightful']),
            'created_at' => now(),
        ];
    }
}
