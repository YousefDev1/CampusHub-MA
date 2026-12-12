<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Organization\Domain\Models\Term;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class AcademicStanding extends Model
{
    use HasFactory;
    use HasPublicId;
    use ScopedToInstitution;

    protected $table = 'academic_standing';

    protected $fillable = [
        'public_id',
        'institution_id',
        'student_id',
        'term_id',
        'term_gpa',
        'cumulative_gpa',
        'standing',
    ];

    protected $casts = [
        'term_gpa' => 'decimal:3',
        'cumulative_gpa' => 'decimal:3',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function student(): BelongsTo
    {
        return $this->belongsTo(Student::class);
    }

    public function term(): BelongsTo
    {
        return $this->belongsTo(Term::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\AcademicStandingFactory::new();
    }
}
