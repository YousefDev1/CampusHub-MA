<?php

declare(strict_types=1);

namespace App\Modules\Finance\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\Model;

class PaymentWebhookEvent extends Model
{
    use HasFactory;
    public $timestamps = false;

    protected $fillable = [
        'provider',
        'provider_event_id',
        'payload_json',
        'processed_at',
    ];

    protected $casts = [
        'payload_json' => 'array',
        'processed_at' => 'datetime',
    ];

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\PaymentWebhookEventFactory::new();
    }
}
