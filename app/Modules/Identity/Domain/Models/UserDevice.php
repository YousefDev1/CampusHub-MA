<?php

declare(strict_types=1);

namespace App\Modules\Identity\Domain\Models;

use App\Shared\Domain\Traits\HasPublicId;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class UserDevice extends Model
{
    use HasPublicId;

    protected $fillable = [
        'public_id',
        'user_id',
        'device_uuid',
        'platform',
        'device_name',
        'push_token',
        'is_active',
        'last_seen_at',
    ];

    protected function casts(): array
    {
        return [
            'is_active' => 'boolean',
            'last_seen_at' => 'datetime',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

}
