<?php

declare(strict_types=1);

namespace App\Modules\Community\Domain\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;

use App\Modules\Identity\Domain\Models\User;
use App\Shared\Domain\Traits\HasPublicId;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class SocialComment extends Model
{
    use HasFactory;
    use HasPublicId;

    protected $fillable = [
        'public_id',
        'social_post_id',
        'author_id',
        'body',
    ];

    public function post(): BelongsTo
    {
        return $this->belongsTo(SocialPost::class, 'social_post_id');
    }

    public function author(): BelongsTo
    {
        return $this->belongsTo(User::class, 'author_id');
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\SocialCommentFactory::new();
    }
}
