<?php

declare(strict_types=1);

namespace App\Modules\Identity\Domain\Models;

use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use App\Shared\EventSourcing\RecordsDomainEvents;
use Database\Factories\StudentPersonalDetailFactory;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\SoftDeletes;

class StudentPersonalDetail extends Model
{
    use HasFactory;
    use HasPublicId;
    use RecordsDomainEvents;
    use ScopedToInstitution;
    use SoftDeletes;

    protected $fillable = [
        'public_id',
        'institution_id',
        'student_id',
        'national_id',
        'passport_number',
        'date_of_birth',
        'gender',
        'nationality',
        'governorate',
        'city',
        'address',
        'housing_type',
        'emergency_contact_name',
        'emergency_contact_relation',
        'emergency_contact_phone',
        'blood_type',
        'medical_notes',
        'accessibility_needs',
        'previous_school',
        'graduation_year',
        'high_school_score',
        'scholarship_type',
        'military_status',
        'military_education_status',
        'military_education_batch',
        'military_education_grade',
        'military_education_certificate_number',
        'military_education_completed_at',
    ];

    protected function casts(): array
    {
        return [
            'national_id' => 'encrypted',
            'passport_number' => 'encrypted',
            'emergency_contact_phone' => 'encrypted',
            'medical_notes' => 'encrypted',
            'date_of_birth' => 'date:Y-m-d',
            'military_education_completed_at' => 'date:Y-m-d',
            'graduation_year' => 'integer',
            'high_school_score' => 'decimal:2',
        ];
    }

    public function student(): BelongsTo
    {
        return $this->belongsTo(Student::class);
    }

    protected static function newFactory(): StudentPersonalDetailFactory
    {
        return StudentPersonalDetailFactory::new();
    }
}
