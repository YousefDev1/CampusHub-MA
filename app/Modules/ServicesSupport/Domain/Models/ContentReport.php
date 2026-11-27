<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Domain\Models;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class ContentReport extends Model
{
    use HasPublicId;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'reporter_user_id',
        'target_type',
        'target_id',
        'reason',
        'details',
        'target_snapshot_json',
        'status',
        'moderation_action',
        'reviewed_by',
        'reviewed_at',
        'review_note',
    ];

    protected $casts = [
        'target_snapshot_json' => 'array',
        'reviewed_at' => 'datetime',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function reporter(): BelongsTo
    {
        return $this->belongsTo(User::class, 'reporter_user_id');
    }

    public function reviewer(): BelongsTo
    {
        return $this->belongsTo(User::class, 'reviewed_by');
    }
}
