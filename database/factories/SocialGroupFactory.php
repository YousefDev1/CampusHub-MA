<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Community\Domain\Models\SocialGroup;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<SocialGroup>
 */
class SocialGroupFactory extends Factory
{
    protected $model = SocialGroup::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;
        $name = "SGU Study Group #{$n}";

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'name' => $name,
            'slug' => Str::slug($name),
            'is_private' => false,
        ];
    }

    public function private(): static
    {
        return $this->state(fn (array $attributes) => [
            'is_private' => true,
        ]);
    }
}
