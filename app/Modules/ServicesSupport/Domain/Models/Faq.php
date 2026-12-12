<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\ScopedToInstitution;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Faq extends Model
{
    use HasFactory;
    use HasPublicId;
    use ScopedToInstitution;

    protected $table = 'faqs';

    protected $fillable = [
        'public_id',
        'institution_id',
        'category',
        'question',
        'answer',
        'display_order',
        'is_published',
        'helpful_count',
        'not_helpful_count',
    ];

    protected $casts = [
        'is_published' => 'boolean',
        'display_order' => 'integer',
        'helpful_count' => 'integer',
        'not_helpful_count' => 'integer',
    ];

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\FaqFactory::new();
    }
}
