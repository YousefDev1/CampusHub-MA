<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Platform\Domain\Models\SecurityIncident;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<SecurityIncident>
 */
class SecurityIncidentFactory extends Factory
{
    protected $model = SecurityIncident::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'user_id' => null,
            'incident_type' => 'brute_force_detected',
            'severity' => 'medium',
            'metadata_json' => ['attempts' => 5],
            'ip_address' => fake()->ipv4(),
            'created_at' => now(),
        ];
    }

    public function highSeverity(): static
    {
        return $this->state(fn (): array => ['severity' => 'high']);
    }
}
