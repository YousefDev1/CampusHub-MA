<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Shared\Infrastructure\Models\JwtRevokedToken;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<JwtRevokedToken>
 */
class JwtRevokedTokenFactory extends Factory
{
    protected $model = JwtRevokedToken::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'jti' => (string) Str::ulid(),
            'reason' => 'user_logout',
            'expires_at' => now()->addHours(2),
            'created_at' => now(),
        ];
    }
}
