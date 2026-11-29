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

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'institution_id' => 1,
            'body' => fake()->paragraph(2),
            'status' => 'published',
            'created_at' => now()->subHours(fake()->numberBetween(1, 720)),
        ];
    }
}
