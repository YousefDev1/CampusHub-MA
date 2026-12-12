<?php

declare(strict_types=1);

namespace App\Modules\Organization\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use Illuminate\Database\Eloquent\SoftDeletes;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Domain\Traits\HasActiveScope;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

class Program extends Model
{
    use HasFactory;
    use SoftDeletes;
    use HasActiveScope;
    use HasPublicId;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'department_id',
        'name',
        'code',
        'degree_type',
        'total_credits',
        'is_active',
    ];

    protected $casts = [
        'total_credits' => 'decimal:2',
        'is_active' => 'boolean',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function department(): BelongsTo
    {
        return $this->belongsTo(Department::class);
    }

    public function academicCohorts(): HasMany
    {
        return $this->hasMany(AcademicCohort::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\ProgramFactory::new();
    }
}
