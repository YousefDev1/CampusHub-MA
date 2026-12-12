<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<AttendanceRecord>
 */
class AttendanceRecordFactory extends Factory
{
    protected $model = AttendanceRecord::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'class_session_id' => ClassSession::factory(),
            'student_id' => 1,
            'status' => 'present',
            'recorded_at' => now(),
        ];
    }

    public function absent(): static
    {
        return $this->state(fn (): array => ['status' => 'absent']);
    }

    public function excused(): static
    {
        return $this->state(fn (): array => ['status' => 'excused']);
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
