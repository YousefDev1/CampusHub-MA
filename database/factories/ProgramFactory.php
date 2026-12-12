<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Program;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Program>
 */
class ProgramFactory extends Factory
{
    protected $model = Program::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => Institution::factory(),
            'department_id' => Department::factory(),
            'name' => "B.Sc. Computer Science {$seq}",
            'code' => "PRG-{$seq}",
            'degree_type' => 'bachelor',
            'total_credits' => 144.00,
            'is_active' => true,
        ];
    }

    public function inactive(): static
    {
        return $this->state(fn (): array => ['is_active' => false]);
    }
}
