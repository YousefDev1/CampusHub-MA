<?php

declare(strict_types=1);

namespace App\Shared\EventSourcing;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\Model;
use LogicException;

/**
 * Append-only immutable domain event record.
 */
final class DomainEvent extends Model
{
    use HasFactory;
    public $timestamps = false;

    protected $table = 'domain_events';

    protected $fillable = [
        'event_id',
        'stream_name',
        'stream_id',
        'event_type',
        'version',
        'institution_id',
        'actor_id',
        'actor_type',
        'request_id',
        'message',
        'payload',
        'metadata',
        'occurred_at',
    ];

    protected function casts(): array
    {
        return [
            'payload' => 'array',
            'metadata' => 'array',
            'occurred_at' => 'datetime',
            'version' => 'integer',
        ];
    }

    protected static function booted(): void
    {
        static::updating(function (): void {
            throw new LogicException('Domain events are immutable and cannot be updated.');
        });

        static::deleting(function (): void {
            throw new LogicException('Domain events are immutable and cannot be deleted.');
        });
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\DomainEventFactory::new();
    }
}
