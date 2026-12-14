<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Domain\Models;

use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class SubmissionAttachment extends Model
{
    use HasFactory;
    protected $fillable = [
        'submission_id',
        'media_file_id',
    ];

    public function submission(): BelongsTo
    {
        return $this->belongsTo(Submission::class);
    }

    public function mediaFile(): BelongsTo
    {
        return $this->belongsTo(MediaFile::class, 'media_file_id');
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\SubmissionAttachmentFactory::new();
    }
}
