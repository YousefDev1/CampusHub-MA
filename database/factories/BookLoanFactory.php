<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Models\User;
use App\Modules\Library\Domain\Models\BookCopy;
use App\Modules\Library\Domain\Models\BookLoan;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<BookLoan>
 */
class BookLoanFactory extends Factory
{
    protected $model = BookLoan::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $borrowedAt = now()->subDays(3);

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'book_copy_id' => BookCopy::factory(),
            'user_id' => User::factory(),
            'borrowed_at' => $borrowedAt,
            'due_at' => $borrowedAt->copy()->addDays(14),
            'returned_at' => null,
            'status' => 'active',
        ];
    }

    public function returned(): static
    {
        return $this->state(fn (array $attributes) => [
            'returned_at' => now(),
            'status' => 'returned',
        ]);
    }

    public function overdue(): static
    {
        return $this->state(fn (array $attributes) => [
            'borrowed_at' => now()->subDays(20),
            'due_at' => now()->subDays(6),
            'status' => 'overdue',
        ]);
    }
}
