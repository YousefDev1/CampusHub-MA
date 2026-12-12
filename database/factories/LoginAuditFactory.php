<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\LoginAudit;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<LoginAudit>
 */
class LoginAuditFactory extends Factory
{
    protected $model = LoginAudit::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'institution_id' => 1,
            'user_id' => User::factory(),
            'email' => fake()->safeEmail(),
            'event_type' => 'login_success',
            'ip_address' => fake()->ipv4(),
            'user_agent' => fake()->userAgent(),
            'occurred_at' => now(),
        ];
    }

    public function failed(): static
    {
        return $this->state(fn (): array => ['event_type' => 'login_failed']);
    }
}
