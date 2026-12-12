<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\SoftDeletes;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class StudentComponentGrade extends Model
{
    use HasFactory;
    use SoftDeletes;
    protected $fillable = [
        'student_course_grade_id',
        'grading_component_id',
        'score',
        'graded_by',
    ];

    protected $casts = [
        'score' => 'decimal:2',
    ];

    public function studentCourseGrade(): BelongsTo
    {
        return $this->belongsTo(StudentCourseGrade::class);
    }

    public function gradingComponent(): BelongsTo
    {
        return $this->belongsTo(GradingComponent::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\StudentComponentGradeFactory::new();
    }
}
