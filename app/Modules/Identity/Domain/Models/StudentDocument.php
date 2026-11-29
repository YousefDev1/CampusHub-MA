<?php

declare(strict_types=1);

namespace App\Modules\Identity\Domain\Models;

use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use App\Shared\EventSourcing\RecordsDomainEvents;
use Database\Factories\StudentDocumentFactory;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\SoftDeletes;

class StudentDocument extends Model
{
    use HasFactory;
    use HasPublicId;
    use RecordsDomainEvents;
    use ScopedToInstitution;
    use SoftDeletes;

    protected $fillable = [
        'public_id',
        'institution_id',
        'student_id',
        'document_type',
        'title',
        'disk',
        'file_path',
        'mime_type',
        'file_size',
        'status',
        'rejection_reason',
        'verified_by',
        'verified_at',
        'expires_at',
    ];

    protected function casts(): array
    {
        return [
            'file_size' => 'integer',
            'verified_at' => 'datetime',
            'expires_at' => 'date',
        ];
    }

    public function student(): BelongsTo
    {
        return $this->belongsTo(Student::class);
    }

    protected static function newFactory(): StudentDocumentFactory
    {
        return StudentDocumentFactory::new();
    }
}
