<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Role;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Role>
 */
class RoleFactory extends Factory
{
    protected $model = Role::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'slug' => "role-{$seq}",
            'name' => "Role {$seq}",
            'scope_level' => 'institution',
            'is_system' => true,
        ];
    }

    public function custom(): static
    {
        return $this->state(fn (): array => ['is_system' => false]);
    }
}
