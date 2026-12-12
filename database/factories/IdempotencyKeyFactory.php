<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Shared\Infrastructure\Models\IdempotencyKey;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<IdempotencyKey>
 */
class IdempotencyKeyFactory extends Factory
{
    protected $model = IdempotencyKey::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'key_hash' => hash('sha256', Str::uuid()->toString()),
            'request_fingerprint' => hash('sha256', Str::random(32)),
            'response_status' => 200,
            'response_body' => ['ok' => true],
            'expires_at' => now()->addDay(),
        ];
    }
}
