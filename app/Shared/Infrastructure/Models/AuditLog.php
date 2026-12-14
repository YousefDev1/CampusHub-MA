<?php

declare(strict_types=1);

namespace App\Shared\Infrastructure\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\Model;
use RuntimeException;

class AuditLog extends Model
{
    use HasFactory;
    protected $table = 'audit_logs';

    public const UPDATED_AT = null;

    protected $fillable = [
        'public_id',
        'institution_id',
        'actor_id',
        'action',
        'subject_type',
        'subject_id',
        'metadata_json',
        'ip_address',
        'created_at',
    ];

    protected static function booted(): void
    {
        static::updating(function (): void {
            throw new RuntimeException('AuditLog records are immutable and cannot be updated.');
        });

        static::deleting(function (): void {
            throw new RuntimeException('AuditLog records are immutable and cannot be deleted.');
        });
    }

    protected function casts(): array
    {
        return [
            'metadata_json' => 'array',
            'created_at' => 'datetime',
        ];
    }

    public function actor(): \Illuminate\Database\Eloquent\Relations\BelongsTo
    {
        return $this->belongsTo(\App\Modules\Identity\Domain\Models\User::class, 'actor_id');
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\AuditLogFactory::new();
    }
}
