<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Campus;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Organization\Domain\Models\Room;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Room>
 */
class RoomFactory extends Factory
{
    protected $model = Room::class;

    protected static int $seq = 101;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => Institution::factory(),
            'campus_id' => Campus::factory(),
            'building' => 'Engineering Building',
            'code' => "RM-{$seq}",
            'capacity' => fake()->numberBetween(25, 120),
            'room_type' => 'classroom',
            'is_active' => true,
        ];
    }

    public function lab(): static
    {
        return $this->state(fn (): array => ['room_type' => 'lab']);
    }

    public function inactive(): static
    {
        return $this->state(fn (): array => ['is_active' => false]);
    }
}
