<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<MediaFile>
 */
class MediaFileFactory extends Factory
{
    protected $model = MediaFile::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $filename = fake()->slug(2).'.pdf';

        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'uploaded_by' => 1,
            'disk' => 'local',
            'object_key' => 'uploads/'.Str::ulid()."/{$filename}",
            'original_name' => $filename,
            'mime_type' => 'application/pdf',
            'size_bytes' => fake()->numberBetween(1024, 5242880),
            'scan_status' => 'clean',
        ];
    }

    public function pendingScan(): static
    {
        return $this->state(fn (): array => ['scan_status' => 'pending']);
    }
}
