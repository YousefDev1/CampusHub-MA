<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Models\User;
use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookReservation;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<BookReservation>
 */
class BookReservationFactory extends Factory
{
    protected $model = BookReservation::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'book_id' => Book::factory(),
            'user_id' => User::factory(),
            'status' => 'reserved',
            'expires_at' => now()->addDays(3),
        ];
    }

    public function fulfilled(): static
    {
        return $this->state(fn (array $attributes) => [
            'status' => 'fulfilled',
        ]);
    }

    public function cancelled(): static
    {
        return $this->state(fn (array $attributes) => [
            'status' => 'cancelled',
        ]);
    }
}
