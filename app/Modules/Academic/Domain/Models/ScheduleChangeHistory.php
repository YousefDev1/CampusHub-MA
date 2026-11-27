<?php

declare(strict_types=1);

namespace App\Modules\Academic\Domain\Models;

use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class ScheduleChangeHistory extends Model
{
    public $timestamps = false;

    protected $table = 'schedule_change_history';

    protected $fillable = [
        'class_session_id',
        'changed_by',
        'change_summary',
        'created_at',
    ];

    protected $casts = [
        'change_summary' => 'array',
        'created_at' => 'datetime',
    ];

    public function classSession(): BelongsTo
    {
        return $this->belongsTo(ClassSession::class);
    }

    public function changedBy(): BelongsTo
    {
        return $this->belongsTo(User::class, 'changed_by');
    }
}
