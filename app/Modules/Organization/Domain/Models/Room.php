<?php

declare(strict_types=1);

namespace App\Modules\Organization\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use App\Modules\Identity\Domain\Models\Campus;
use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Domain\Traits\HasActiveScope;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Room extends Model
{
    use HasFactory;
    use HasActiveScope;
    use HasPublicId;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'campus_id',
        'building',
        'code',
        'capacity',
        'room_type',
        'is_active',
    ];

    protected $casts = [
        'capacity' => 'integer',
        'is_active' => 'boolean',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function campus(): BelongsTo
    {
        return $this->belongsTo(Campus::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\RoomFactory::new();
    }
}
