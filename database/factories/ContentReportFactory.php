<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\ContentReport;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<ContentReport>
 */
class ContentReportFactory extends Factory
{
    protected $model = ContentReport::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'reporter_user_id' => User::factory(),
            'target_type' => fake()->randomElement(['post', 'comment', 'message']),
            'target_id' => (string) Str::ulid(),
            'reason' => fake()->sentence(),
            'details' => fake()->paragraph(),
            'target_snapshot_json' => null,
            'status' => 'pending',
            'moderation_action' => null,
            'reviewed_by' => null,
            'reviewed_at' => null,
            'review_note' => null,
        ];
    }

    public function reviewed(): static
    {
        return $this->state(fn (): array => [
            'status' => 'reviewed',
            'moderation_action' => 'dismissed',
            'reviewed_by' => User::factory(),
            'reviewed_at' => now(),
            'review_note' => fake()->sentence(),
        ]);
    }
}
