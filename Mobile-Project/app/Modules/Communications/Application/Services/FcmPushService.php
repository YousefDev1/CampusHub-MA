<?php

declare(strict_types=1);

namespace App\Modules\Communications\Application\Services;

use App\Modules\Identity\Domain\Models\UserDevice;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Log;
use Throwable;

/**
 * Dispatches Firebase Cloud Messaging (FCM HTTP v1) push notifications to registered user devices.
 */
final class FcmPushService
{
    private const FCM_SCOPE = 'https://www.googleapis.com/auth/firebase.messaging';

    /**
     * Send an FCM push to all active devices with a valid push_token for a user.
     *
     * @param  array<string, mixed>  $data
     */
    public function sendToUserDevices(
        int $userId,
        string $title,
        string $body,
        array $data = [],
    ): int {
        $tokens = UserDevice::query()
            ->where('user_id', $userId)
            ->where('is_active', true)
            ->whereNotNull('push_token')
            ->where('push_token', '!=', '')
            ->pluck('push_token')
            ->unique()
            ->values()
            ->all();

        if ($tokens === []) {
            return 0;
        }

        $credentials = $this->loadCredentials();
        if ($credentials === null) {
            return 0;
        }

        $accessToken = $this->getAccessToken($credentials);
        if ($accessToken === null) {
            return 0;
        }

        $projectId = (string) (config('services.firebase.project_id') ?: ($credentials['project_id'] ?? ''));
        if ($projectId === '') {
            return 0;
        }

        $stringData = [];
        foreach ($data as $k => $v) {
            $stringData[(string) $k] = is_scalar($v) ? (string) $v : (string) json_encode($v);
        }

        $sentCount = 0;
        $endpoint = "https://fcm.googleapis.com/v1/projects/{$projectId}/messages:send";

        foreach ($tokens as $deviceToken) {
            try {
                $response = Http::withToken($accessToken)
                    ->timeout(5)
                    ->post($endpoint, [
                        'message' => [
                            'token' => $deviceToken,
                            'notification' => [
                                'title' => $title,
                                'body' => $body,
                            ],
                            'data' => $stringData,
                            'android' => [
                                'priority' => 'high',
                            ],
                        ],
                    ]);

                if ($response->successful()) {
                    $sentCount++;
                } elseif ($response->status() === 404 || str_contains($response->body(), 'UNREGISTERED')) {
                    UserDevice::query()
                        ->where('user_id', $userId)
                        ->where('push_token', $deviceToken)
                        ->update(['is_active' => false]);
                }
            } catch (Throwable $e) {
                Log::warning('FCM push failed', ['user_id' => $userId, 'error' => $e->getMessage()]);
            }
        }

        return $sentCount;
    }

    /**
     * @return array<string, mixed>|null
     */
    private function loadCredentials(): ?array
    {
        if (! config('services.firebase.enabled', false) && empty(config('services.firebase.credentials_json'))) {
            $path = (string) config('services.firebase.credentials_path', '');
            if ($path === '' || ! is_file($path)) {
                return null;
            }
        }

        $rawJson = config('services.firebase.credentials_json');
        if (is_string($rawJson) && trim($rawJson) !== '') {
            $decoded = json_decode($rawJson, true);

            return is_array($decoded) ? $decoded : null;
        }

        $path = (string) config('services.firebase.credentials_path', '');
        if ($path !== '' && ! str_starts_with($path, '/') && ! preg_match('/^[A-Za-z]:[\\\\\/]/', $path)) {
            $path = base_path($path);
        }

        if ($path !== '' && is_file($path)) {
            $decoded = json_decode((string) file_get_contents($path), true);

            return is_array($decoded) ? $decoded : null;
        }

        return null;
    }

    /**
     * @param  array<string, mixed>  $credentials
     */
    private function getAccessToken(array $credentials): ?string
    {
        $clientEmail = (string) ($credentials['client_email'] ?? '');
        $privateKey = (string) ($credentials['private_key'] ?? '');
        $tokenUri = (string) ($credentials['token_uri'] ?? 'https://oauth2.googleapis.com/token');

        if ($clientEmail === '' || $privateKey === '') {
            return null;
        }

        $cacheKey = 'fcm:oauth_token:'.sha1($clientEmail);

        try {
            $cached = Cache::get($cacheKey);
            if (is_string($cached) && $cached !== '') {
                return $cached;
            }
        } catch (Throwable) {
            // Proceed without cache on transient cache failure
        }

        $now = time();
        $header = $this->base64UrlEncode((string) json_encode(['alg' => 'RS256', 'typ' => 'JWT']));
        $claims = $this->base64UrlEncode((string) json_encode([
            'iss' => $clientEmail,
            'scope' => self::FCM_SCOPE,
            'aud' => $tokenUri,
            'iat' => $now,
            'exp' => $now + 3600,
        ]));

        $signatureInput = "{$header}.{$claims}";
        $signature = '';
        if (! @openssl_sign($signatureInput, $signature, $privateKey, OPENSSL_ALGO_SHA256)) {
            return null;
        }

        $jwt = $signatureInput.'.'.$this->base64UrlEncode($signature);

        try {
            $response = Http::asForm()->timeout(5)->post($tokenUri, [
                'grant_type' => 'urn:ietf:params:oauth:grant-type:jwt-bearer',
                'assertion' => $jwt,
            ]);

            if (! $response->successful()) {
                return null;
            }

            $token = $response->json('access_token');
            if (! is_string($token) || $token === '') {
                return null;
            }

            try {
                Cache::put($cacheKey, $token, now()->addMinutes(50));
            } catch (Throwable) {
                // Ignore cache write errors
            }

            return $token;
        } catch (Throwable) {
            return null;
        }
    }

    private function base64UrlEncode(string $data): string
    {
        return rtrim(strtr(base64_encode($data), '+/', '-_'), '=');
    }
}
