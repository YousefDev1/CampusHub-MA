<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;

/**
 * @extends Factory<User>
 */
class UserFactory extends Factory
{
    protected $model = User::class;

    protected static ?string $password;

    protected static int $seq = 500000;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $seq = static::$seq++;

        return [
            'institution_id' => 1,
            'user_code' => (string) $seq,
            'name' => "SGU Member {$seq}",
            'name_ar' => "عضو الصالحية {$seq}",
            'email' => "user{$seq}@sgu.edu.eg",
            'phone' => '+2010'.str_pad((string) $seq, 8, '0', STR_PAD_LEFT),
            'email_verified_at' => now(),
            'password' => static::$password ??= Hash::make('Secret123!'),
            'status' => 'active',
            'remember_token' => Str::random(10),
        ];
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
