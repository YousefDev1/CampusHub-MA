<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\AuthService;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Identity\Http\Requests\LoginRequest;
use App\Modules\Identity\Http\Requests\RefreshTokenRequest;
use App\Modules\Identity\Http\Requests\RegisterUserRequest;
use App\Modules\Identity\Http\Requests\UpdateProfileRequest;
use App\Modules\Identity\Http\Resources\UserResource;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Program;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Hash;

/**
 * Member 1: Handles JWT authentication (login, register, refresh, logout)
 * and authenticated user profile retrieval/updates (/users/me).
 */
final class AuthController extends BaseApiController
{
    public function __construct(
        private readonly AuthService $authService,
        private readonly JwtTokenService $jwtTokenService,
    ) {}

    /** POST /api/v1/auth/login — Authenticate user and issue JWT token pair. */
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

    /** POST /api/v1/auth/register — Create student account, assign role, and issue JWT pair. */
    public function register(RegisterUserRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $institutionId = Institution::query()->orderBy('id')->value('id');

        $user = User::create([
            'institution_id' => $institutionId,
            'name' => $validated['name'],
            'email' => strtolower(trim($validated['email'])),
            'phone' => $validated['phone'] ?? null,
            'password' => Hash::make($validated['password']),
            'status' => 'active',
        ]);

        Profile::create([
            'user_id' => $user->id,
            'preferred_locale' => 'en',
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
            $deptId = $validated['department_id'] ?? null;
            if ($deptId === null && ! empty($validated['faculty_id'])) {
                $deptId = Department::query()
                    ->where('institution_id', $institutionId)
                    ->where('faculty_id', (int) $validated['faculty_id'])
                    ->orderBy('id')
                    ->value('id');
            }
            $programId = $deptId
                ? Program::query()->where('department_id', (int) $deptId)->orderBy('id')->value('id')
                : null;

            Student::create([
                'institution_id' => $institutionId,
                'user_id' => $user->id,
                'department_id' => $deptId,
                'program_id' => $programId,
                'student_number' => 'STU-'.now()->format('Y').'-'.str_pad((string) $user->id, 6, '0', STR_PAD_LEFT),
                'total_required_credits' => 144.00,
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
        ]);

        return $this->created([
            'user' => UserResource::make($user),
            'access_token' => $tokens['access_token'],
            'refresh_token' => $tokens['refresh_token'],
            'token_type' => 'Bearer',
            'expires_in' => $tokens['expires_in'],
        ]);
    }

    /** POST /api/v1/auth/refresh — Rotate refresh token and issue a fresh token pair. */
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

    /** POST /api/v1/auth/logout — Revoke current access token and its refresh-token family. */
    public function logout(Request $request): Response
    {
        $this->authService->logout($request->bearerToken() ?? '');

        return $this->noContent();
    }

    /** GET /api/v1/users/me — Return authenticated user's profile, roles, and academic info. */
    public function me(Request $request): JsonResponse
    {
        $user = $request->user()->loadMissing([
            'institution',
            'roles',
            'profile',
            'student.department.faculty',
            'student.program',
            'student.advisor.user',
        ]);

        return $this->success(UserResource::make($user));
    }

    /** PUT/PATCH /api/v1/users/me — Update authenticated user's name, phone, bio, or avatar. */
    public function updateProfile(UpdateProfileRequest $request): JsonResponse
    {
        $validated = $request->validated();

        $user = $request->user();
        $allowedUserFields = ['name', 'phone', 'avatar_media_id'];

        $userFillable = array_intersect_key($validated, array_flip($allowedUserFields));
        if (! empty($userFillable)) {
            $user->fill($userFillable)->save();
        }

        $profileData = array_intersect_key($validated, array_flip(['bio', 'timezone']));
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
        ])));
    }
}
