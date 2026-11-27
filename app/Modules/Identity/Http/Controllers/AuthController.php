<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\AuthService;
use App\Modules\Identity\Http\Requests\LoginRequest;
use App\Modules\Identity\Http\Requests\RefreshTokenRequest;
use App\Modules\Identity\Http\Resources\UserResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;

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
        $user = $request->user()->loadMissing(['institution', 'roles']);

        return $this->success(UserResource::make($user));
    }
}
