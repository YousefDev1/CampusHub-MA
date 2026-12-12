<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class MessageAttachment extends Model
{
    use HasFactory;
    protected $fillable = [
        'message_id',
        'media_file_id',
        'sort_order',
    ];

    public function message(): BelongsTo
    {
        return $this->belongsTo(Message::class);
    }

    public function mediaFile(): BelongsTo
    {
        return $this->belongsTo(MediaFile::class, 'media_file_id');
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\MessageAttachmentFactory::new();
    }
}
