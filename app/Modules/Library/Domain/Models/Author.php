<?php

declare(strict_types=1);

namespace App\Modules\Library\Domain\Models;

use App\Shared\Domain\Traits\HasPublicId;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsToMany;

class Author extends Model
{
    use HasPublicId;

    protected $fillable = [
        'public_id',
        'name',
    ];

    public function books(): BelongsToMany
    {
        return $this->belongsToMany(Book::class, 'book_authors');
    }
}
