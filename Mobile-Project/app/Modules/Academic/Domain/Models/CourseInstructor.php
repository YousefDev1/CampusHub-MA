<?php

declare(strict_types=1);

namespace App\Modules\Academic\Domain\Models;

use App\Modules\Identity\Domain\Models\Employee;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class CourseInstructor extends Model
{
    protected $fillable = [
        'course_section_id',
        'employee_id',
        'role',
    ];

    public function courseSection(): BelongsTo
    {
        return $this->belongsTo(CourseSection::class);
    }

    public function employee(): BelongsTo
    {
        return $this->belongsTo(Employee::class);
    }

}
