<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Profile>
 */
class ProfileFactory extends Factory
{
    protected $model = Profile::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'user_id' => User::factory(),
            'preferred_locale' => 'en',
            'timezone' => 'Africa/Cairo',
            'bio' => fake()->sentence(),
            'privacy_settings' => ['show_email' => false, 'show_phone' => false],
        ];
    }

    public function arabic(): static
    {
        return $this->state(fn (): array => ['preferred_locale' => 'ar']);
    }
}
