<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class ServiceRequestDocument extends Model
{
    use HasFactory;
    protected $fillable = [
        'service_request_id',
        'media_file_id',
    ];

    public function serviceRequest(): BelongsTo
    {
        return $this->belongsTo(ServiceRequest::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\ServiceRequestDocumentFactory::new();
    }
}
