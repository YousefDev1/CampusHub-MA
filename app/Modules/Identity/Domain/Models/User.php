<?php

declare(strict_types=1);

namespace App\Modules\Identity\Domain\Models;

use Illuminate\Database\Eloquent\SoftDeletes;

use App\Shared\Domain\Traits\HasActiveScope;
use App\Shared\Domain\Traits\HasPublicId;
use App\Shared\Domain\Traits\HasRoleScope;
use App\Shared\Domain\Traits\ScopedToInstitution;
use App\Shared\EventSourcing\RecordsDomainEvents;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Database\Eloquent\Relations\HasOne;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Illuminate\Notifications\Notifiable;

class User extends Authenticatable
{
    use SoftDeletes;
    use HasActiveScope;
    use HasFactory;
    use HasPublicId;
    use HasRoleScope;
    use Notifiable;
    use RecordsDomainEvents;
    use ScopedToInstitution;

    protected $fillable = [
        'public_id',
        'user_code',
        'institution_id',
        'name',
        'name_ar',
        'email',
        'phone',
        'avatar_media_id',
        'password',
        'status',
        'two_factor_enabled',
        'two_factor_secret',
        'tokens_invalid_before',
        'last_login_at',
    ];

    protected $hidden = [
        'password',
        'remember_token',
        'two_factor_secret',
    ];

    protected function casts(): array
    {
        return [
            'email_verified_at' => 'datetime',
            'password' => 'hashed',
            'two_factor_enabled' => 'boolean',
            'tokens_invalid_before' => 'datetime',
            'last_login_at' => 'datetime',
        ];
    }

    protected function twoFactorSecret(): \Illuminate\Database\Eloquent\Casts\Attribute
    {
        return \Illuminate\Database\Eloquent\Casts\Attribute::make(
            get: static function (?string $value): ?string {
                if ($value === null || $value === '') {
                    return $value;
                }
                try {
                    return \Illuminate\Support\Facades\Crypt::decryptString($value);
                } catch (\Illuminate\Contracts\Encryption\DecryptException) {
                    return $value;
                }
            },
            set: static function (?string $value): ?string {
                if ($value === null || $value === '') {
                    return $value;
                }

                return \Illuminate\Support\Facades\Crypt::encryptString($value);
            },
        );
    }

    public function institution(): BelongsTo
    {
        return $this->belongsTo(Institution::class);
    }

    public function profile(): HasOne
    {
        return $this->hasOne(Profile::class);
    }

    public function student(): HasOne
    {
        return $this->hasOne(Student::class);
    }

    public function employee(): HasOne
    {
        return $this->hasOne(Employee::class);
    }

    public function roleAssignments(): HasMany
    {
        return $this->hasMany(UserRoleAssignment::class);
    }

    public function roles(): \Illuminate\Database\Eloquent\Relations\BelongsToMany
    {
        return $this->belongsToMany(Role::class, 'user_role_assignments')
            ->withPivot(['institution_id', 'scope_type', 'scope_id', 'is_active'])
            ->wherePivot('is_active', true)
            ->withTimestamps();
    }

    public function hasRole(string ...$roleSlugs): bool
    {
        return $this->roles->contains(fn ($role) => in_array($role->slug, $roleSlugs, true));
    }

    public function refreshTokens(): HasMany
    {
        return $this->hasMany(RefreshToken::class);
    }

    public function devices(): HasMany
    {
        return $this->hasMany(UserDevice::class);
    }

    /**
     * Resolve the outbound email destination, routing non-student accounts to the override address when configured.
     */
    public function routableNotificationEmail(): ?string
    {
        if (blank($this->email)) {
            return null;
        }

        $override = config('mail.non_student_override_to');
        $isStudent = $this->relationLoaded('student')
            ? $this->student !== null
            : $this->student()->exists();

        if (is_string($override) && trim($override) !== '' && ! $isStudent) {
            return trim($override);
        }

        return (string) $this->email;
    }

    protected static function newFactory(): \Illuminate\Database\Eloquent\Factories\Factory
    {
        return \Database\Factories\UserFactory::new();
    }
}
