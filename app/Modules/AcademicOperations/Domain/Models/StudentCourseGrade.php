<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\SoftDeletes;

use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use App\Shared\EventSourcing\RecordsDomainEvents;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

class StudentCourseGrade extends Model
{
    use HasFactory;
    use SoftDeletes;
    use HasPublicId;
    use RecordsDomainEvents;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'enrollment_id',
        'grading_scheme_id',
        'total_score',
        'letter_grade',
        'grade_points',
        'status',
        'published_at',
    ];

    protected $casts = [
        'total_score' => 'decimal:2',
        'grade_points' => 'decimal:3',
        'published_at' => 'datetime',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function enrollment(): BelongsTo
    {
        return $this->belongsTo(Enrollment::class);
    }

    public function gradingScheme(): BelongsTo
    {
        return $this->belongsTo(GradingScheme::class);
    }

    public function componentGrades(): HasMany
    {
        return $this->hasMany(StudentComponentGrade::class);
    }

    public function statusHistory(): HasMany
    {
        return $this->hasMany(GradeStatusHistory::class);
    }

    public function amendments(): HasMany
    {
        return $this->hasMany(GradeAmendment::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\StudentCourseGradeFactory::new();
    }
}
