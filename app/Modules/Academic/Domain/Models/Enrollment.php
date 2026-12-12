<?php

declare(strict_types=1);

namespace App\Modules\Academic\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\SoftDeletes;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use App\Shared\EventSourcing\RecordsDomainEvents;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

class Enrollment extends Model
{
    use HasFactory;
    use SoftDeletes;
    use HasPublicId;
    use RecordsDomainEvents;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'student_id',
        'course_offering_id',
        'course_section_id',
        'status',
        'enrolled_at',
        'dropped_at',
    ];

    protected $casts = [
        'enrolled_at' => 'datetime',
        'dropped_at' => 'datetime',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function student(): BelongsTo
    {
        return $this->belongsTo(Student::class);
    }

    public function courseOffering(): BelongsTo
    {
        return $this->belongsTo(CourseOffering::class);
    }

    public function courseSection(): BelongsTo
    {
        return $this->belongsTo(CourseSection::class);
    }

    public function statusHistory(): HasMany
    {
        return $this->hasMany(EnrollmentStatusHistory::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\EnrollmentFactory::new();
    }
}
