<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Institution;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Institution>
 */
class InstitutionFactory extends Factory
{
    protected $model = Institution::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'name' => "Salhia University {$seq}",
            'code' => "SGU-{$seq}",
            'status' => 'active',
            'timezone' => 'Africa/Cairo',
            'default_locale' => 'en',
            'settings_json' => null,
        ];
    }

    public function inactive(): static
    {
        return $this->state(fn (): array => ['status' => 'inactive']);
    }
}
