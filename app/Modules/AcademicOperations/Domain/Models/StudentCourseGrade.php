<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Domain\Models;

use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\SoftDeletes;

class StudentCourseGrade extends Model
{
    use HasFactory;
    use SoftDeletes;
    use HasPublicId;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'enrollment_id',
        'grading_scheme_id',
        'coursework_score',
        'final_score',
        'total_score',
        'letter_grade',
        'grade_points',
        'status',
        'published_at',
    ];

    protected $casts = [
        'coursework_score' => 'decimal:2',
        'final_score' => 'decimal:2',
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

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\StudentCourseGradeFactory::new();
    }
}
