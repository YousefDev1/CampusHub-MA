<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\AcademicOperations\Domain\Models\AttendanceExcuseRequest;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<AttendanceExcuseRequest>
 */
class AttendanceExcuseRequestFactory extends Factory
{
    protected $model = AttendanceExcuseRequest::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'attendance_record_id' => AttendanceRecord::factory(),
            'student_id' => 1,
            'reason' => $this->faker->sentence(),
            'status' => 'pending',
            'reviewed_by' => null,
        ];
    }

    public function approved(): static
    {
        return $this->state(fn (): array => [
            'status' => 'approved',
            'reviewed_by' => User::factory(),
        ]);
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
