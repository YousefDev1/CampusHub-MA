<?php

declare(strict_types=1);

namespace Tests\Feature\MobileParity;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Hash;
use Tests\TestCase;

final class ProfileAndAuthParityTest extends TestCase
{
    use RefreshDatabase;

    private Institution $institution;

    protected function setUp(): void
    {
        parent::setUp();
        $this->institution = Institution::create([
            'name' => 'State University',
            'code' => 'SGU',
            'slug' => 'sgu',
            'is_active' => true,
        ]);
    }

    public function test_can_register_new_student_account(): void
    {
        $response = $this->postJson('/api/v1/auth/register', [
            'name' => 'Ahmed Ali',
            'name_ar' => 'أحمد علي',
            'email' => 'ahmed.ali@example.com',
            'password' => 'secret1234',
            'phone' => '+201012345678',
        ]);

        $response->assertStatus(201)
            ->assertJsonPath('data.user.name', 'Ahmed Ali')
            ->assertJsonPath('data.user.name_ar', 'أحمد علي')
            ->assertJsonStructure(['data' => ['user', 'access_token', 'refresh_token']]);

        $this->assertDatabaseHas('users', ['email' => 'ahmed.ali@example.com', 'name_ar' => 'أحمد علي']);
    }

    public function test_can_update_profile_and_read_new_fields(): void
    {
        $user = User::create([
            'institution_id' => $this->institution->id,
            'name' => 'Old Name',
            'email' => 'student@example.com',
            'password' => Hash::make('password123'),
            'status' => 'active',
        ]);

        $token = $this->actingAsJwtUser($user);

        $response = $this->withHeader('Authorization', 'Bearer '.$token)
            ->patchJson('/api/v1/auth/me', [
                'name' => 'Updated Name',
                'name_ar' => 'اسم محدث',
                'email' => 'hacked@example.com',
                'user_code' => '999999',
                'bio' => 'Computer Science senior.',
                'phone' => '+201112223334',
                'avatar_media_id' => '01JEXAMPLEAVATARMEDIA00001',
            ]);

        // Normal users cannot alter identity fields (name, name_ar, email, user_code)
        $response->assertStatus(200)
            ->assertJsonPath('data.name', 'Old Name')
            ->assertJsonPath('data.name_ar', null)
            ->assertJsonPath('data.email', 'student@example.com')
            ->assertJsonPath('data.bio', 'Computer Science senior.')
            ->assertJsonPath('data.avatar_media_id', '01JEXAMPLEAVATARMEDIA00001');
    }

    public function test_forgot_password_and_otp_verification_flow(): void
    {
        $user = User::create([
            'institution_id' => $this->institution->id,
            'name' => 'Forgot Student',
            'user_code' => '260101',
            'email' => 'forgot@example.com',
            'password' => Hash::make('oldpassword'),
            'status' => 'active',
        ]);

        $forgotRes = $this->postJson('/api/v1/auth/forgot-password', [
            'email' => 'forgot@example.com',
        ]);
        $forgotRes->assertStatus(200);

        $otp = Cache::get('pwd_otp_forgot@example.com');
        $this->assertNotEmpty($otp);

        $verifyRes = $this->postJson('/api/v1/auth/verify-otp', [
            'email' => 'forgot@example.com',
            'otp' => $otp,
        ]);
        $verifyRes->assertStatus(200)
            ->assertJsonStructure(['data' => ['reset_token']]);

        $resetToken = $verifyRes->json('data.reset_token');

        $resetRes = $this->postJson('/api/v1/auth/reset-password', [
            'reset_token' => $resetToken,
            'password' => 'brandnewpass123',
        ]);
        $resetRes->assertStatus(200);

        $loginRes = $this->postJson('/api/v1/auth/login', [
            'user_code' => '260101',
            'password' => 'brandnewpass123',
        ]);
        $loginRes->assertStatus(200);
    }

    private function actingAsJwtUser(User $user): string
    {
        $jwtService = app(\App\Modules\Identity\Application\Services\JwtTokenService::class);
        $pair = $jwtService->issueTokenPair($user, null, '127.0.0.1', 'UnitTester');

        return $pair['access_token'];
    }
}
