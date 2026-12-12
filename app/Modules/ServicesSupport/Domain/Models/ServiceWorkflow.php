<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use App\Shared\Domain\Traits\HasPublicId;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class ServiceWorkflow extends Model
{
    use HasFactory;
    use HasPublicId;

    protected $fillable = [
        'public_id',
        'service_catalogue_id',
        'version',
        'steps_json',
        'is_active',
    ];

    protected $casts = [
        'version' => 'integer',
        'steps_json' => 'array',
        'is_active' => 'boolean',
    ];

    public function serviceCatalogue(): BelongsTo
    {
        return $this->belongsTo(ServiceCatalogue::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\ServiceWorkflowFactory::new();
    }
}
