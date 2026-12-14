<?php

declare(strict_types=1);

namespace App\Shared\Infrastructure\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\Model;

class PlatformSetting extends Model
{
    use HasFactory;
    protected $table = 'platform_settings';

    protected $fillable = [
        'public_id',
        'institution_id',
        'key',
        'value_json',
        'is_public',
        'description',
    ];

    protected function casts(): array
    {
        return [
            'value_json' => 'array',
            'is_public' => 'boolean',
        ];
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\PlatformSettingFactory::new();
    }
}
