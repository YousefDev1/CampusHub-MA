<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\RequestStatusHistory;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<RequestStatusHistory>
 */
class RequestStatusHistoryFactory extends Factory
{
    protected $model = RequestStatusHistory::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'service_request_id' => ServiceRequest::factory(),
            'from_status' => 'submitted',
            'to_status' => 'in_review',
            'changed_by' => User::factory(),
            'note' => fake()->sentence(),
            'created_at' => now(),
        ];
    }
}
