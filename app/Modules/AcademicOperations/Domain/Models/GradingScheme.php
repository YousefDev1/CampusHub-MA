<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Domain\Models;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

class GradingScheme extends Model
{
    use HasPublicId;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'name',
        'scale_json',
        'is_default',
    ];

    protected $casts = [
        'scale_json' => 'array',
        'is_default' => 'boolean',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function components(): HasMany
    {
        return $this->hasMany(GradingComponent::class);
    }

    public function studentCourseGrades(): HasMany
    {
        return $this->hasMany(StudentCourseGrade::class);
    }
}
