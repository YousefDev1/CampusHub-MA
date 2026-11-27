<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Domain\Models;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

class ServiceCatalogue extends Model
{
    use HasPublicId;
    use ScopedToInstitution;

    protected $table = 'service_catalogue';

    protected $fillable = [
        'public_id',
        'institution_id',
        'name',
        'code',
        'fee_amount',
        'is_active',
    ];

    protected $casts = [
        'fee_amount' => 'decimal:2',
        'is_active' => 'boolean',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function workflows(): HasMany
    {
        return $this->hasMany(ServiceWorkflow::class);
    }

    public function requests(): HasMany
    {
        return $this->hasMany(ServiceRequest::class);
    }
}
