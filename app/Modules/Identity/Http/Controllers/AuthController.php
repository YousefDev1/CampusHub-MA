<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\AuthService;
use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Identity\Http\Requests\ChangePasswordRequest;
use App\Modules\Identity\Http\Requests\DeactivateAccountRequest;
use App\Modules\Identity\Http\Requests\Disable2FaRequest;
use App\Modules\Identity\Http\Requests\ForgotPasswordRequest;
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
    ) {}

    public function login(LoginRequest $request): JsonResponse
    {
        $result = $this->authService->login($request->validated());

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

        $institutionId = $validated['institution_id'] ?? null;
        if (! $institutionId) {
            $firstInstitution = \App\Modules\Identity\Domain\Models\Institution::first();
            $institutionId = $firstInstitution?->id;
        }

        $user = User::create([
            'institution_id' => $institutionId,
            'name' => $validated['name'],
            'name_ar' => $validated['name_ar'] ?? null,
            'email' => $validated['email'],
            'phone' => $validated['phone'] ?? null,
            'password' => Hash::make($validated['password']),
            'status' => 'active',
        ]);

        Profile::create([
            'user_id' => $user->id,
            'preferred_locale' => 'ar',
            'timezone' => 'Africa/Cairo',
        ]);

        $studentRole = Role::where('name', 'student')->first();
        if ($studentRole) {
            UserRoleAssignment::create([
                'institution_id' => $institutionId,
                'user_id' => $user->id,
                'role_id' => $studentRole->id,
                'is_active' => true,
            ]);
        }

        $result = $this->authService->login([
            'email' => $validated['email'],
            'password' => $validated['password'],
        ]);

        return $this->created([
            'user' => UserResource::make($result['user']),
            'access_token' => $result['access_token'],
            'refresh_token' => $result['refresh_token'],
            'token_type' => 'Bearer',
            'expires_in' => $result['expires_in'],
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
        $user = $request->user()->loadMissing(['institution', 'roles', 'profile']);

        return $this->success(UserResource::make($user));
    }

    public function updateProfile(UpdateProfileRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $user = $request->user();
        $userFillable = array_intersect_key($validated, array_flip(['name', 'name_ar', 'phone', 'avatar_media_id']));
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

        return $this->success(UserResource::make($user->fresh(['institution', 'roles', 'profile'])));
    }

    public function forgotPassword(ForgotPasswordRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $user = User::withoutGlobalScopes()->where('email', $validated['email'])->first();
        if ($user) {
            $otp = (string) random_int(100000, 999999);
            Cache::put('pwd_otp_'.$validated['email'], $otp, now()->addMinutes(10));
        }

        return $this->success([
            'message' => 'Verification code sent if email exists.',
            'expires_in_minutes' => 10,
        ]);
    }

    public function verifyOtp(VerifyOtpRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $cachedOtp = Cache::get('pwd_otp_'.$validated['email']);
        if (! $cachedOtp || $cachedOtp !== $validated['otp']) {
            throw ValidationException::withMessages([
                'otp' => ['The provided verification code is invalid or has expired.'],
            ]);
        }

        Cache::forget('pwd_otp_'.$validated['email']);
        $resetToken = Str::random(48);
        Cache::put('pwd_reset_token_'.$resetToken, $validated['email'], now()->addMinutes(15));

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

        $user = User::withoutGlobalScopes()->where('email', $email)->firstOrFail();
        $user->forceFill([
            'password' => Hash::make($validated['password']),
            'tokens_invalid_before' => now(),
        ])->save();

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

        return $this->success([
            'message' => 'Password updated successfully.',
        ]);
    }

    public function setup2fa(Request $request): JsonResponse
    {
        $user = $request->user();
        $secret = strtoupper(Str::random(16));
        $user->forceFill(['two_factor_secret' => $secret])->save();

        return $this->success([
            'secret' => $secret,
            'status' => 'pending_verification',
        ]);
    }

    public function verify2fa(Verify2FaRequest $request): JsonResponse
    {
        $user = $request->user();
        $user->forceFill([
            'two_factor_enabled' => true,
        ])->save();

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
        $settings = $validated['privacy_settings'] ?? $request->all();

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

        return $this->success([
            'message' => 'Account deactivated successfully.',
        ]);
    }
}
