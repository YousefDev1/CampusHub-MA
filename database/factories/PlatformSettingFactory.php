<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Shared\Infrastructure\Models\PlatformSetting;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<PlatformSetting>
 */
class PlatformSettingFactory extends Factory
{
    protected $model = PlatformSetting::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'key' => "platform.setting.{$seq}",
            'value_json' => ['enabled' => true],
            'is_public' => false,
        ];
    }

    public function public(): static
    {
        return $this->state(fn (): array => ['is_public' => true]);
    }
}
