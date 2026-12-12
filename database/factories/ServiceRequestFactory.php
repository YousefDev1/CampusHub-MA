<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<ServiceRequest>
 */
class ServiceRequestFactory extends Factory
{
    protected $model = ServiceRequest::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'service_catalogue_id' => ServiceCatalogue::factory(),
            'requester_user_id' => User::factory(),
            'status' => 'submitted',
            'payload_json' => ['reason' => fake()->sentence()],
        ];
    }

    public function inReview(): static
    {
        return $this->state(fn (): array => ['status' => 'in_review']);
    }

    public function approved(): static
    {
        return $this->state(fn (): array => ['status' => 'approved']);
    }

    public function rejected(): static
    {
        return $this->state(fn (): array => ['status' => 'rejected']);
    }

    public function completed(): static
    {
        return $this->state(fn (): array => ['status' => 'completed']);
    }
}
