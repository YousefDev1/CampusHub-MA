<?php

declare(strict_types=1);

namespace App\Modules\Academic\Domain\Models;

use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Organization\Domain\Models\Room;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

class ClassSession extends Model
{
    use HasPublicId;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'course_section_id',
        'room_id',
        'instructor_employee_id',
        'day_of_week',
        'starts_at',
        'ends_at',
    ];

    protected $casts = [
        'day_of_week' => 'integer',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function courseSection(): BelongsTo
    {
        return $this->belongsTo(CourseSection::class);
    }

    public function room(): BelongsTo
    {
        return $this->belongsTo(Room::class);
    }

    public function instructor(): BelongsTo
    {
        return $this->belongsTo(Employee::class, 'instructor_employee_id');
    }

    public function scheduleChangeHistory(): HasMany
    {
        return $this->hasMany(ScheduleChangeHistory::class);
    }
}
