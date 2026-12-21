<?php

declare(strict_types=1);

namespace App\Shared\Infrastructure\Models;

use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;

class MediaFile extends Model
{
    use HasPublicId;
    use ScopedToInstitution;

    protected $table = 'media_files';

    protected $fillable = [
        'public_id',
        'institution_id',
        'uploaded_by',
        'disk',
        'object_key',
        'original_name',
        'mime_type',
        'size_bytes',
        'scan_status',
    ];

    protected function casts(): array
    {
        return [
            'size_bytes' => 'integer',
        ];
    }

}
