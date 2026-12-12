<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Library\Domain\Models\Book;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Book>
 */
class BookFactory extends Factory
{
    protected $model = Book::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'isbn' => fake()->isbn13(),
            'title' => "Academic Reference Book #{$n}",
            'total_copies' => 5,
            'available_copies' => 5,
        ];
    }
}
