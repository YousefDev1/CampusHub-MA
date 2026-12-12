<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<StudentFeeAssessment>
 */
class StudentFeeAssessmentFactory extends Factory
{
    protected $model = StudentFeeAssessment::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;
        $total = fake()->randomFloat(2, 1000, 20000);

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'student_id' => $n,
            'fee_type_id' => FeeType::factory(),
            'total_amount' => $total,
            'paid_amount' => 0.00,
            'currency' => 'EGP',
            'status' => 'unpaid',
            'due_date' => now()->addDays(30)->toDateString(),
        ];
    }

    public function paid(): static
    {
        return $this->state(fn (array $attributes) => [
            'paid_amount' => $attributes['total_amount'] ?? 5000.00,
            'status' => 'paid',
        ]);
    }

    public function partial(): static
    {
        return $this->state(fn (array $attributes) => [
            'paid_amount' => round((float) ($attributes['total_amount'] ?? 5000.00) / 2, 2),
            'status' => 'partial',
        ]);
    }
}
