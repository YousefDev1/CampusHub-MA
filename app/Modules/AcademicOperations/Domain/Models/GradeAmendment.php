<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\SoftDeletes;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class GradeAmendment extends Model
{
    use HasFactory;
    use SoftDeletes;
    use HasPublicId;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'student_course_grade_id',
        'previous_score',
        'new_score',
        'reason',
        'status',
        'requested_by',
        'approved_by',
        'approved_at',
    ];

    protected $casts = [
        'previous_score' => 'decimal:2',
        'new_score' => 'decimal:2',
        'approved_at' => 'datetime',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function studentCourseGrade(): BelongsTo
    {
        return $this->belongsTo(StudentCourseGrade::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\GradeAmendmentFactory::new();
    }
}
