<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class GradeStatusHistory extends Model
{
    use HasFactory;
    public $timestamps = false;

    protected $table = 'grade_status_history';

    protected $fillable = [
        'student_course_grade_id',
        'from_status',
        'to_status',
        'changed_by',
        'reason',
        'created_at',
    ];

    protected $casts = [
        'created_at' => 'datetime',
    ];

    public function studentCourseGrade(): BelongsTo
    {
        return $this->belongsTo(StudentCourseGrade::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\GradeStatusHistoryFactory::new();
    }
}
