<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Shared\Infrastructure\Models\AuditLog;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<AuditLog>
 */
class AuditLogFactory extends Factory
{
    protected $model = AuditLog::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'actor_id' => 1,
            'action' => 'user.updated',
            'subject_type' => 'user',
            'subject_id' => (string) fake()->numberBetween(1, 1000),
            'metadata_json' => ['changed' => ['status']],
            'ip_address' => fake()->ipv4(),
            'created_at' => now(),
        ];
    }
}
