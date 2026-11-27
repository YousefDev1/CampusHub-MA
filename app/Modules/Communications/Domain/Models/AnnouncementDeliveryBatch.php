<?php

declare(strict_types=1);

namespace App\Modules\Communications\Domain\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class AnnouncementDeliveryBatch extends Model
{
    protected $fillable = [
        'announcement_id',
        'total_recipients',
        'processed_count',
        'status',
    ];

    protected $casts = [
        'total_recipients' => 'integer',
        'processed_count' => 'integer',
    ];

    public function announcement(): BelongsTo
    {
        return $this->belongsTo(Announcement::class);
    }
}
