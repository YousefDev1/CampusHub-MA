<?php

declare(strict_types=1);

namespace App\Shared\Infrastructure\Models;

use Illuminate\Database\Eloquent\Model;

class EventDelivery extends Model
{
    protected $table = 'event_deliveries';

    protected $fillable = [
        'event_id',
        'consumer',
        'status',
        'attempts',
        'available_at',
        'processed_at',
        'last_error',
    ];

    protected function casts(): array
    {
        return [
            'attempts' => 'integer',
            'available_at' => 'datetime',
            'processed_at' => 'datetime',
        ];
    }
}
