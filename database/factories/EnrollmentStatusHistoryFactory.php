<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Domain\Models\EnrollmentStatusHistory;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<EnrollmentStatusHistory>
 */
class EnrollmentStatusHistoryFactory extends Factory
{
    protected $model = EnrollmentStatusHistory::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'enrollment_id' => Enrollment::factory(),
            'from_status' => 'pending',
            'to_status' => 'enrolled',
            'changed_by' => User::factory(),
            'reason' => $this->faker->sentence(),
            'created_at' => now(),
        ];
    }
}
