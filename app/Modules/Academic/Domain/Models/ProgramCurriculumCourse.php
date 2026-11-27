<?php

declare(strict_types=1);

namespace App\Modules\Academic\Domain\Models;

use App\Modules\Organization\Domain\Models\AcademicLevel;
use App\Modules\Organization\Domain\Models\Program;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class ProgramCurriculumCourse extends Model
{
    protected $fillable = [
        'program_id',
        'course_id',
        'academic_level_id',
        'is_mandatory',
    ];

    protected $casts = [
        'is_mandatory' => 'boolean',
    ];

    public function program(): BelongsTo
    {
        return $this->belongsTo(Program::class);
    }

    public function course(): BelongsTo
    {
        return $this->belongsTo(Course::class);
    }

    public function academicLevel(): BelongsTo
    {
        return $this->belongsTo(AcademicLevel::class);
    }
}
