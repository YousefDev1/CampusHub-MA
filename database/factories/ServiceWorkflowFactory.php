<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceWorkflow;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<ServiceWorkflow>
 */
class ServiceWorkflowFactory extends Factory
{
    protected $model = ServiceWorkflow::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'service_catalogue_id' => ServiceCatalogue::factory(),
            'version' => 1,
            'steps_json' => [
                ['step' => 1, 'name' => 'Submitted', 'role' => 'student'],
                ['step' => 2, 'name' => 'Under Review', 'role' => 'staff'],
                ['step' => 3, 'name' => 'Completed', 'role' => 'staff'],
            ],
            'is_active' => true,
        ];
    }

    public function inactive(): static
    {
        return $this->state(fn (): array => ['is_active' => false]);
    }
}
