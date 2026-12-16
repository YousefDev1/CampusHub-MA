<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\AuthService;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Application\Services\StudentAcademicProfileService;
use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\RefreshToken;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Identity\Http\Requests\ChangePasswordRequest;
use App\Modules\Identity\Http\Requests\DeactivateAccountRequest;
use App\Modules\Identity\Http\Requests\Disable2FaRequest;
use App\Modules\Identity\Http\Requests\ForgotPasswordRequest;
use App\Modules\Identity\Http\Requests\Login2FaRequest;
use App\Modules\Identity\Http\Requests\LoginRequest;
use App\Modules\Identity\Http\Requests\RefreshTokenRequest;
use App\Modules\Identity\Http\Requests\RegisterUserRequest;
use App\Modules\Identity\Http\Requests\ResetPasswordRequest;
use App\Modules\Identity\Http\Requests\UpdatePrivacyRequest;
use App\Modules\Identity\Http\Requests\UpdateProfileRequest;
use App\Modules\Identity\Http\Requests\Verify2FaRequest;
use App\Modules\Identity\Http\Requests\VerifyOtpRequest;
use App\Modules\Identity\Http\Resources\UserResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use Illuminate\Validation\ValidationException;

final class AuthController extends BaseApiController
{
    public function __construct(
        private readonly AuthService $authService,
        private readonly JwtTokenService $jwtTokenService,
    ) {}

    public function login(LoginRequest $request): JsonResponse
    {
        $result = $this->authService->login($request->validated());

        if (! empty($result['two_factor_required'])) {
            return $this->success([
                'two_factor_required' => true,
                'challenge_token' => $result['challenge_token'],
                'temp_token' => $result['temp_token'],
                'user_id' => $result['user_id'],
                'message' => $result['message'],
            ]);
        }

        return $this->success([
            'user' => UserResource::make($result['user']),
            'access_token' => $result['access_token'],
            'refresh_token' => $result['refresh_token'],
            'token_type' => 'Bearer',
            'expires_in' => $result['expires_in'],
        ]);
    }

    public function login2fa(Login2FaRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $challengeToken = (string) ($validated['challenge_token'] ?? $validated['temp_token']);

        $result = $this->authService->verifyLogin2Fa(
            $challengeToken,
            (string) $validated['code'],
            $validated['device_id'] ?? null,
        );

        return $this->success([
            'user' => UserResource::make($result['user']),
            'access_token' => $result['access_token'],
            'refresh_token' => $result['refresh_token'],
            'token_type' => 'Bearer',
            'expires_in' => $result['expires_in'],
        ]);
    }

    public function register(RegisterUserRequest $request): JsonResponse
    {
        $validated = $request->validated();

        // Self-registration always joins the default institution: a client-supplied
        // institution_id is ignored to prevent joining arbitrary tenants.
        $institutionId = \App\Modules\Identity\Domain\Models\Institution::query()->orderBy('id')->value('id');

        $user = User::create([
            'institution_id' => $institutionId,
            'name' => $validated['name'],
            'name_ar' => $validated['name_ar'] ?? null,
            'email' => strtolower(trim($validated['email'])),
            'phone' => $validated['phone'] ?? null,
            'password' => Hash::make($validated['password']),
            'status' => 'active',
        ]);

        Profile::create([
            'user_id' => $user->id,
            'preferred_locale' => 'ar',
            'timezone' => 'Africa/Cairo',
        ]);

        $studentRole = Role::query()
            ->where('slug', 'student')
            ->orWhere('name', 'Student')
            ->first();

        if ($studentRole && $institutionId) {
            UserRoleAssignment::create([
                'institution_id' => $institutionId,
                'user_id' => $user->id,
                'role_id' => $studentRole->id,
                'scope_type' => 'institution',
                'scope_id' => $institutionId,
                'is_active' => true,
            ]);
        }

        if ($institutionId) {
            Student::create([
                'institution_id' => $institutionId,
                'user_id' => $user->id,
                'student_number' => 'STU-'.now()->format('Y').'-'.str_pad((string) $user->id, 6, '0', STR_PAD_LEFT),
                'status' => 'active',
            ]);
        }

        $tokens = $this->jwtTokenService->issueTokenPair(
            $user,
            null,
            $request->ip() ?? '127.0.0.1',
            $request->userAgent(),
        );
        $user->loadMissing([
            'institution',
            'roles',
            'profile',
            'student.department.faculty',
            'student.program',
            'student.advisor.user',
            'student.academicStandings',
        ]);

        return $this->created([
            'user' => UserResource::make($user),
            'access_token' => $tokens['access_token'],
            'refresh_token' => $tokens['refresh_token'],
            'token_type' => 'Bearer',
            'expires_in' => $tokens['expires_in'],
        ]);
    }

    public function refresh(RefreshTokenRequest $request): JsonResponse
    {
        $result = $this->authService->refresh($request->validated('refresh_token'));

        return $this->success([
            'access_token' => $result['access_token'],
            'refresh_token' => $result['refresh_token'],
            'token_type' => 'Bearer',
            'expires_in' => $result['expires_in'],
        ]);
    }

    public function logout(Request $request): Response
    {
        $this->authService->logout($request->bearerToken() ?? '');

        return $this->noContent();
    }

    public function logoutAll(Request $request): Response
    {
        $this->authService->logoutAll($request->user());

        return $this->noContent();
    }

    public function me(Request $request): JsonResponse
    {
        $user = $request->user()->loadMissing([
            'institution',
            'roles',
            'profile',
            'student.department.faculty',
            'student.program',
            'student.advisor.user',
            'student.academicStandings',
        ]);

        return $this->success(UserResource::make($user));
    }

    public function academicProfile(Request $request, StudentAcademicProfileService $profileService): JsonResponse
    {
        $user = $request->user()->loadMissing([
            'student.department.faculty',
            'student.program',
            'student.advisor.user',
            'student.academicStandings',
        ]);

        $profile = $profileService->forUser($user);
        if ($profile === null) {
            return $this->error('Student academic profile not found for this account.', 404, 'STUDENT_PROFILE_NOT_FOUND');
        }

        return $this->success($profile);
    }

    public function updateProfile(UpdateProfileRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $user = $request->user();
        $isAdmin = $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'registrar');
        $allowedUserFields = $isAdmin
            ? ['name', 'name_ar', 'phone', 'avatar_media_id']
            : ['phone', 'avatar_media_id'];

        $userFillable = array_intersect_key($validated, array_flip($allowedUserFields));
        if (! empty($userFillable)) {
            $user->fill($userFillable)->save();
        }

        $profileData = array_intersect_key($validated, array_flip(['bio', 'preferred_locale', 'timezone']));
        if (! empty($profileData)) {
            Profile::updateOrCreate(
                ['user_id' => $user->id],
                $profileData
            );
        }

        return $this->success(UserResource::make($user->fresh([
            'institution',
            'roles',
            'profile',
            'student.department.faculty',
            'student.program',
            'student.advisor.user',
            'student.academicStandings',
        ])));
    }

    public function forgotPassword(ForgotPasswordRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $email = strtolower(trim((string) $validated['email']));

        $user = User::withoutGlobalScopes()->whereRaw('LOWER(email) = ?', [$email])->first();
        if ($user) {
            $otp = (string) random_int(100000, 999999);
            Cache::put('pwd_otp_'.$email, $otp, now()->addMinutes(10));
            Cache::forget('pwd_otp_attempts_'.$email);

            try {
                $targetEmail = $user->routableNotificationEmail() ?? $user->email;
                \Illuminate\Support\Facades\Mail::raw(
                    "Your Campus Hub verification code is {$otp}. It expires in 10 minutes. If you did not request it, ignore this message.",
                    fn ($message) => $message->to($targetEmail)->subject('Campus Hub password reset code')
                );
            } catch (\Throwable $e) {
                report($e);
            }
        }

        return $this->success([
            'message' => 'Verification code sent if email exists.',
            'expires_in_minutes' => 10,
        ]);
    }

    public function verifyOtp(VerifyOtpRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $email = strtolower(trim((string) $validated['email']));

        $attemptsKey = 'pwd_otp_attempts_'.$email;
        $attempts = (int) Cache::get($attemptsKey, 0);
        if ($attempts >= 5) {
            Cache::forget('pwd_otp_'.$email);
            Cache::forget($attemptsKey);
            throw ValidationException::withMessages([
                'otp' => ['Too many invalid attempts. Please request a new verification code.'],
            ]);
        }

        $cachedOtp = Cache::get('pwd_otp_'.$email);
        if (! $cachedOtp || ! hash_equals((string) $cachedOtp, (string) $validated['otp'])) {
            Cache::put($attemptsKey, $attempts + 1, now()->addMinutes(10));
            throw ValidationException::withMessages([
                'otp' => ['The provided verification code is invalid or has expired.'],
            ]);
        }

        Cache::forget('pwd_otp_'.$email);
        Cache::forget($attemptsKey);
        $resetToken = Str::random(48);
        Cache::put('pwd_reset_token_'.$resetToken, $email, now()->addMinutes(15));

        return $this->success([
            'reset_token' => $resetToken,
            'message' => 'Code verified successfully.',
        ]);
    }

    public function resetPassword(ResetPasswordRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $email = Cache::get('pwd_reset_token_'.$validated['reset_token']);
        if (! $email) {
            throw ValidationException::withMessages([
                'reset_token' => ['Reset token is invalid or has expired.'],
            ]);
        }

        $user = User::withoutGlobalScopes()
            ->whereRaw('LOWER(email) = ?', [strtolower(trim((string) $email))])
            ->firstOrFail();
        $user->forceFill([
            'password' => Hash::make($validated['password']),
            'tokens_invalid_before' => now(),
        ])->save();

        $this->jwtTokenService->revokeAllUserTokens($user, 'password_reset');
        Cache::forget('pwd_reset_token_'.$validated['reset_token']);

        return $this->success([
            'message' => 'Password reset successfully. Please login with your new password.',
        ]);
    }

    public function changePassword(ChangePasswordRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $user = $request->user();
        if (! Hash::check($validated['current_password'], $user->password)) {
            throw ValidationException::withMessages([
                'current_password' => ['The current password is incorrect.'],
            ]);
        }

        $user->forceFill([
            'password' => Hash::make($validated['new_password']),
            'tokens_invalid_before' => now(),
        ])->save();

        $this->jwtTokenService->revokeAllUserTokens($user, 'password_change');

        return $this->success([
            'message' => 'Password updated successfully.',
        ]);
    }

    public function status2fa(Request $request): JsonResponse
    {
        $user = $request->user();

        return $this->success([
            'two_factor_enabled' => (bool) $user->two_factor_enabled,
            'has_secret' => ! empty($user->two_factor_secret),
        ]);
    }

    public function setup2fa(Request $request): JsonResponse
    {
        $user = $request->user();
        $alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
        $secret = '';
        for ($i = 0; $i < 16; $i++) {
            $secret .= $alphabet[random_int(0, 31)];
        }

        // Store pending secret in cache until verified so an active 2FA secret is never overwritten prematurely.
        Cache::put("auth:2fa_pending:{$user->id}", $secret, now()->addMinutes(15));

        $issuer = rawurlencode((string) config('app.name', 'CampusHub'));
        $label = rawurlencode((string) $user->email);

        return $this->success([
            'secret' => $secret,
            'otpauth_uri' => "otpauth://totp/{$issuer}:{$label}?secret={$secret}&issuer={$issuer}",
            'status' => 'pending_verification',
        ]);
    }

    public function verify2fa(Verify2FaRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $user = $request->user();

        $pendingSecret = Cache::get("auth:2fa_pending:{$user->id}");
        $secretToVerify = is_string($pendingSecret) && $pendingSecret !== ''
            ? $pendingSecret
            : (string) ($user->two_factor_secret ?? '');

        if ($secretToVerify === '') {
            throw ValidationException::withMessages([
                'code' => ['Two-factor authentication has not been initialized.'],
            ]);
        }

        if (! $this->verifyTotpCode($secretToVerify, (string) $validated['code'])) {
            throw ValidationException::withMessages([
                'code' => ['The provided two-factor authentication code is invalid.'],
            ]);
        }

        $user->forceFill([
            'two_factor_secret' => $secretToVerify,
            'two_factor_enabled' => true,
        ])->save();

        Cache::forget("auth:2fa_pending:{$user->id}");

        return $this->success([
            'two_factor_enabled' => true,
            'message' => 'Two-factor authentication enabled successfully.',
        ]);
    }

    public function disable2fa(Disable2FaRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $user = $request->user();
        if (! Hash::check($validated['password'], $user->password)) {
            throw ValidationException::withMessages([
                'password' => ['Incorrect password confirmation.'],
            ]);
        }

        $user->forceFill([
            'two_factor_enabled' => false,
            'two_factor_secret' => null,
        ])->save();

        return $this->success([
            'two_factor_enabled' => false,
            'message' => 'Two-factor authentication disabled.',
        ]);
    }

    public function updatePrivacy(UpdatePrivacyRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $settings = $validated['privacy_settings'] ?? \Illuminate\Support\Arr::except($validated, ['privacy_settings']);

        $user = $request->user();
        $profile = Profile::updateOrCreate(
            ['user_id' => $user->id],
            ['privacy_settings' => $settings]
        );

        return $this->success([
            'privacy_settings' => $profile->privacy_settings,
            'message' => 'Privacy settings updated successfully.',
        ]);
    }

    public function exportData(Request $request): JsonResponse
    {
        $user = $request->user()->loadMissing(['profile', 'roles', 'devices']);

        return $this->success([
            'exported_at' => now()->toIso8601ZuluString(),
            'user' => [
                'public_id' => $user->public_id,
                'name' => $user->name,
                'name_ar' => $user->name_ar,
                'email' => $user->email,
                'phone' => $user->phone,
                'created_at' => $user->created_at?->toIso8601ZuluString(),
            ],
            'profile' => $user->profile?->toArray(),
            'roles' => $user->roles->pluck('name'),
        ]);
    }

    public function deactivate(DeactivateAccountRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $user = $request->user();
        if (! Hash::check($validated['password'], $user->password)) {
            throw ValidationException::withMessages([
                'password' => ['Incorrect password.'],
            ]);
        }

        $user->forceFill([
            'status' => 'deactivated',
            'tokens_invalid_before' => now(),
        ])->save();

        $this->jwtTokenService->revokeAllUserTokens($user, 'account_deactivated');

        return $this->success([
            'message' => 'Account deactivated successfully.',
        ]);
    }

    public function sessions(Request $request): JsonResponse
    {
        $user = $request->user();
        $currentFamilyId = $request->attributes->get('jwt_fam');

        $sessions = RefreshToken::query()
            ->with('device')
            ->where('user_id', $user->id)
            ->whereNull('revoked_at')
            ->where('expires_at', '>', now())
            ->orderByDesc('id')
            ->get()
            ->unique('family_id')
            ->values()
            ->map(fn (RefreshToken $token): array => [
                'session_id' => $token->family_id,
                'device_id' => $token->device?->public_id,
                'device_public_id' => $token->device?->public_id,
                'device_uuid' => $token->device?->device_uuid,
                'device_name' => $token->device?->device_name ?? $token->device?->platform,
                'ip_address' => $token->ip_address,
                'is_current' => is_string($currentFamilyId) && $currentFamilyId !== '' && $token->family_id === $currentFamilyId,
                'last_active_at' => ($token->last_used_at ?? $token->created_at)?->toIso8601ZuluString(),
                'expires_at' => $token->expires_at?->toIso8601ZuluString(),
            ]);

        return $this->success($sessions);
    }

    public function revokeSession(Request $request, string $sessionId): Response|JsonResponse
    {
        $user = $request->user();

        $updated = RefreshToken::query()
            ->where('user_id', $user->id)
            ->where('family_id', $sessionId)
            ->whereNull('revoked_at')
            ->update([
                'revoked_at' => now(),
                'revoked_reason' => 'session_revoked',
            ]);

        if ($updated === 0) {
            return $this->error('Session not found.', 404, 'SESSION_NOT_FOUND');
        }

        // Immediately block any active access tokens belonging to this revoked session family until TTL expiry.
        Cache::put("auth:revoked_family:{$sessionId}", true, now()->addMinutes(16));

        return $this->noContent();
    }

    private function verifyTotpCode(string $base32Secret, string $code): bool
    {
        $code = preg_replace('/\s+/', '', $code) ?? '';
        if (! preg_match('/^\d{6}$/', $code)) {
            return false;
        }

        $binaryKey = $this->base32Decode($base32Secret);
        if ($binaryKey === '') {
            return false;
        }

        $currentStep = (int) floor(time() / 30);
        for ($offset = -1; $offset <= 1; $offset++) {
            $counter = pack('N*', 0) . pack('N*', $currentStep + $offset);
            $hash = hash_hmac('sha1', $counter, $binaryKey, true);
            $offsetByte = ord($hash[19]) & 0x0F;
            $truncated = (
                ((ord($hash[$offsetByte]) & 0x7F) << 24) |
                ((ord($hash[$offsetByte + 1]) & 0xFF) << 16) |
                ((ord($hash[$offsetByte + 2]) & 0xFF) << 8) |
                (ord($hash[$offsetByte + 3]) & 0xFF)
            ) % 1000000;

            if (hash_equals(str_pad((string) $truncated, 6, '0', STR_PAD_LEFT), $code)) {
                return true;
            }
        }

        return false;
    }

    private function base32Decode(string $secret): string
    {
        $alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
        $secret = strtoupper(rtrim($secret, '='));
        $bits = '';
        $output = '';

        for ($i = 0, $len = strlen($secret); $i < $len; $i++) {
            $pos = strpos($alphabet, $secret[$i]);
            if ($pos === false) {
                return '';
            }
            $bits .= str_pad(decbin($pos), 5, '0', STR_PAD_LEFT);
            while (strlen($bits) >= 8) {
                $output .= chr((int) bindec(substr($bits, 0, 8)));
                $bits = substr($bits, 8);
            }
        }

        return $output;
    }
}
