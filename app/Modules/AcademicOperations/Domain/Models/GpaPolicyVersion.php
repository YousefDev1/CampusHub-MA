<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class GpaPolicyVersion extends Model
{
    use HasFactory;
    use HasPublicId;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'institution_id',
        'name',
        'rules_json',
        'is_active',
    ];

    protected $casts = [
        'rules_json' => 'array',
        'is_active' => 'boolean',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\GpaPolicyVersionFactory::new();
    }
}
