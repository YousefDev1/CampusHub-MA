<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Models\User;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialGroupMember;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<SocialGroupMember>
 */
class SocialGroupMemberFactory extends Factory
{
    protected $model = SocialGroupMember::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'social_group_id' => SocialGroup::factory(),
            'user_id' => User::factory(),
            'role' => 'member',
            'created_at' => now(),
        ];
    }

    public function admin(): static
    {
        return $this->state(fn (array $attributes) => [
            'role' => 'admin',
        ]);
    }
}
