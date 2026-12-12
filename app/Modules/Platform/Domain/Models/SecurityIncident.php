<?php

declare(strict_types=1);

namespace App\Modules\Platform\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use App\Shared\Domain\Traits\HasPublicId;
use Illuminate\Database\Eloquent\Model;

/**
 * Immutable security incident record for observability and auditing.
 */
class SecurityIncident extends Model
{
    use HasFactory;
    use HasPublicId;

    public const UPDATED_AT = null;

    protected $table = 'security_incidents';

    /**
     * @var list<string>
     */
    protected $fillable = [
        'public_id',
        'institution_id',
        'user_id',
        'incident_type',
        'severity',
        'metadata_json',
        'ip_address',
        'created_at',
    ];

    /**
     * @return array<string, string>
     */
    protected function casts(): array
    {
        return [
            'metadata_json' => 'array',
            'created_at' => 'datetime',
        ];
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\SecurityIncidentFactory::new();
    }
}
