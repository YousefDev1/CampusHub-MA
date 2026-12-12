<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Student>
 */
class StudentFactory extends Factory
{
    protected $model = Student::class;

    protected static int $seq = 100001;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => Institution::factory(),
            'user_id' => User::factory(),
            'student_number' => "STU-{$seq}",
            'status' => 'active',
        ];
    }

    public function graduated(): static
    {
        return $this->state(fn (): array => ['status' => 'graduated']);
    }

    public function suspended(): static
    {
        return $this->state(fn (): array => ['status' => 'suspended']);
    }
}
