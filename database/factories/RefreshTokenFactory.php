<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\RefreshToken;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<RefreshToken>
 */
class RefreshTokenFactory extends Factory
{
    protected $model = RefreshToken::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'user_id' => User::factory(),
            'family_id' => (string) Str::ulid(),
            'jti' => (string) Str::ulid(),
            'token_hash' => hash('sha256', Str::random(64)),
            'parent_id' => null,
            'replaced_by_id' => null,
            'device_id' => null,
            'ip_address' => fake()->ipv4(),
            'last_used_at' => now(),
            'revoked_at' => null,
            'revoked_reason' => null,
            'expires_at' => now()->addDays(30),
        ];
    }

    public function revoked(string $reason = 'user_logout'): static
    {
        return $this->state(fn (): array => [
            'revoked_at' => now(),
            'revoked_reason' => $reason,
        ]);
    }
}
