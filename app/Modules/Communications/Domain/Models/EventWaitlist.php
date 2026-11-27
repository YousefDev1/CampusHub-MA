<?php

declare(strict_types=1);

namespace App\Modules\Communications\Domain\Models;

use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class EventWaitlist extends Model
{
    protected $table = 'event_waitlist';

    public $timestamps = false;

    protected $fillable = [
        'event_id',
        'user_id',
        'position',
        'created_at',
    ];

    protected $casts = [
        'position' => 'integer',
        'created_at' => 'datetime',
    ];

    public function event(): BelongsTo
    {
        return $this->belongsTo(Event::class);
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
