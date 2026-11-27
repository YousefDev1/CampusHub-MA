<?php

declare(strict_types=1);

namespace App\Modules\Finance\Domain\Models;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Refund extends Model
{
    use HasPublicId;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'payment_transaction_id',
        'amount',
        'reason',
        'status',
        'requested_by',
    ];

    protected $casts = [
        'amount' => 'decimal:2',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function paymentTransaction(): BelongsTo
    {
        return $this->belongsTo(PaymentTransaction::class);
    }

    public function requester(): BelongsTo
    {
        return $this->belongsTo(User::class, 'requested_by');
    }
}
