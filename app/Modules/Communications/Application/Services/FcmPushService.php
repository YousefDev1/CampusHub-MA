<?php

declare(strict_types=1);

namespace App\Modules\Communications\Application\Services;

use App\Mail\UserNotificationMail;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Communications\Domain\Models\NotificationDelivery;
use App\Modules\Communications\Domain\Models\NotificationPreference;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserDevice;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Mail;
use Throwable;

/**
 * Dispatches multi-channel user notifications:
 * 1. Persists in-app notification row
 * 2. Sends Firebase Cloud Messaging (FCM HTTP v1) push notification
 * 3. Sends Email notification via configured SMTP mailer (respecting preferences)
 */
final class FcmPushService
{
    private const FCM_SCOPE = 'https://www.googleapis.com/auth/firebase.messaging';

    /**
     * Create an in-app notification and dispatch push + email notifications.
     *
     * @param  array<string, mixed>  $data
     */
    public function notifyUser(
        int $institutionId,
        int $userId,
        string $type,
        string $title,
        string $body,
        array $data = [],
        bool $persistNotification = true,
        ?string $operationKey = null,
    ): ?Notification {
        $notification = null;

        if ($persistNotification) {
            if ($operationKey !== null) {
                $notification = Notification::query()->firstOrCreate(
                    ['operation_key' => $operationKey],
                    [
                        'institution_id' => $institutionId,
                        'user_id' => $userId,
                        'type' => $type,
                        'title' => $title,
                        'body' => $body,
                        'data_json' => $data,
                        'created_at' => now(),
                    ],
                );

                if (! $notification->wasRecentlyCreated) {
                    return $notification;
                }
            } else {
                $notification = Notification::query()->create([
                    'institution_id' => $institutionId,
                    'user_id' => $userId,
                    'type' => $type,
                    'title' => $title,
                    'body' => $body,
                    'data_json' => $data,
                    'created_at' => now(),
                ]);
            }
        }

        if ($this->isChannelEnabled($userId, 'push', $type)) {
            $this->sendToUserDevices($userId, $title, $body, $data, $notification);
        } elseif ($notification !== null) {
            NotificationDelivery::query()->create([
                'notification_id' => $notification->id,
                'channel' => 'push',
                'status' => 'skipped',
                'error_message' => 'Disabled by user push preference.',
            ]);
        }

        if ($this->isChannelEnabled($userId, 'email', $type)) {
            $this->sendEmailToUser($userId, $type, $title, $body, $data, $notification);
        } elseif ($notification !== null) {
            NotificationDelivery::query()->create([
                'notification_id' => $notification->id,
                'channel' => 'email',
                'status' => 'skipped',
                'error_message' => 'Disabled by user email preference.',
            ]);
        }

        return $notification;
    }

    /**
     * Send an email notification to a user and log delivery status.
     *
     * @param  array<string, mixed>  $data
     */
    public function sendEmailToUser(
        int $userId,
        string $type,
        string $title,
        string $body,
        array $data = [],
        ?Notification $notification = null,
    ): bool {
        $user = User::withoutGlobalScopes()->with(['institution', 'student:id,user_id'])->find($userId);
        $targetEmail = $user?->routableNotificationEmail();
        if (! $user || $targetEmail === null) {
            return false;
        }

        try {
            $institutionName = $user->institution?->name ?? (string) config('app.name', 'Campus Hub');

            Mail::to($targetEmail)->send(new UserNotificationMail(
                recipientName: $user->name ?: $user->email,
                notificationTitle: $title,
                notificationBody: $body,
                notificationType: $type,
                data: $data,
                institutionName: $institutionName,
            ));

            if ($notification !== null) {
                NotificationDelivery::query()->create([
                    'notification_id' => $notification->id,
                    'channel' => 'email',
                    'status' => 'sent',
                    'sent_at' => now(),
                ]);
            }

            return true;
        } catch (Throwable $e) {
            Log::warning('Notification email failed', [
                'user_id' => $userId,
                'email' => $user->email,
                'error' => $e->getMessage(),
            ]);

            if ($notification !== null) {
                NotificationDelivery::query()->create([
                    'notification_id' => $notification->id,
                    'channel' => 'email',
                    'status' => 'failed',
                    'error_message' => $e->getMessage(),
                ]);
            }

            return false;
        }
    }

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
        ?Notification $notification = null,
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
            if ($notification !== null) {
                NotificationDelivery::query()->create([
                    'notification_id' => $notification->id,
                    'channel' => 'push',
                    'status' => 'skipped',
                    'error_message' => 'Firebase credentials not configured.',
                ]);
            }

            return 0;
        }

        $accessToken = $this->getAccessToken($credentials);
        if ($accessToken === null) {
            if ($notification !== null) {
                NotificationDelivery::query()->create([
                    'notification_id' => $notification->id,
                    'channel' => 'push',
                    'status' => 'failed',
                    'error_message' => 'Failed to mint Firebase OAuth2 access token.',
                ]);
            }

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
        $lastError = null;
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
                } else {
                    $lastError = $response->body();
                    if ($response->status() === 404 || str_contains($lastError, 'UNREGISTERED')) {
                        UserDevice::query()
                            ->where('user_id', $userId)
                            ->where('push_token', $deviceToken)
                            ->update(['is_active' => false]);
                    }
                }
            } catch (Throwable $e) {
                $lastError = $e->getMessage();
                Log::warning('FCM push failed', ['user_id' => $userId, 'error' => $lastError]);
            }
        }

        if ($notification !== null) {
            NotificationDelivery::query()->create([
                'notification_id' => $notification->id,
                'channel' => 'push',
                'status' => $sentCount > 0 ? 'sent' : 'failed',
                'sent_at' => $sentCount > 0 ? now() : null,
                'error_message' => $sentCount > 0 ? null : $lastError,
            ]);
        }

        return $sentCount;
    }

    public function isChannelEnabled(int $userId, string $channel, string $category): bool
    {
        $mappedCategory = $this->resolvePreferenceCategory($category);

        $preferences = NotificationPreference::query()
            ->where('user_id', $userId)
            ->where('channel', $channel)
            ->get()
            ->keyBy('category');

        $matched = $preferences->get($category)
            ?? ($mappedCategory !== $category ? $preferences->get($mappedCategory) : null)
            ?? $preferences->get('general');

        if ($matched !== null && ! (bool) $matched->is_enabled) {
            return false;
        }

        $quietStart = $matched?->quiet_hours_start;
        $quietEnd = $matched?->quiet_hours_end;

        if (($quietStart === null || $quietEnd === null) && $channel === 'push') {
            $withQuiet = $preferences->first(
                fn (NotificationPreference $pref): bool => (bool) $pref->is_enabled
                    && ! empty($pref->quiet_hours_start)
                    && ! empty($pref->quiet_hours_end)
            );
            if ($withQuiet !== null) {
                $quietStart = $withQuiet->quiet_hours_start;
                $quietEnd = $withQuiet->quiet_hours_end;
            }
        }

        if (! empty($quietStart) && ! empty($quietEnd) && $this->isWithinQuietHours($userId, (string) $quietStart, (string) $quietEnd)) {
            return false;
        }

        return true;
    }

    private function resolvePreferenceCategory(string $type): string
    {
        $normalized = strtolower(trim($type));

        if (str_starts_with($normalized, 'service_request')
            || str_starts_with($normalized, 'support_ticket')
            || str_starts_with($normalized, 'complaint')) {
            return 'services';
        }

        if ($normalized === 'chat_message' || str_starts_with($normalized, 'message')) {
            return 'messages';
        }

        if (str_starts_with($normalized, 'grade')) {
            return 'grades';
        }

        if (str_starts_with($normalized, 'attendance')) {
            return 'attendance';
        }

        if (str_starts_with($normalized, 'announcement')) {
            return 'announcements';
        }

        if (str_starts_with($normalized, 'event')) {
            return 'events';
        }

        if (str_starts_with($normalized, 'post') || str_starts_with($normalized, 'comment')) {
            return 'social';
        }

        return $normalized;
    }

    private function isWithinQuietHours(int $userId, string $start, string $end): bool
    {
        $timezone = User::withoutGlobalScopes()
            ->with('profile:id,user_id,timezone')
            ->find($userId)
            ?->profile?->timezone;

        if (! is_string($timezone) || trim($timezone) === '') {
            $timezone = (string) config('app.timezone', 'Africa/Cairo');
        }

        try {
            $nowTime = now($timezone)->format('H:i:s');
        } catch (Throwable) {
            $nowTime = now('UTC')->format('H:i:s');
        }

        $startTime = strlen($start) === 5 ? $start.':00' : $start;
        $endTime = strlen($end) === 5 ? $end.':00' : $end;

        if ($startTime === $endTime) {
            return false;
        }

        // Same-day window (e.g. 13:00:00 -> 15:00:00)
        if ($startTime < $endTime) {
            return $nowTime >= $startTime && $nowTime < $endTime;
        }

        // Overnight wrap window (e.g. 22:00:00 -> 07:00:00)
        return $nowTime >= $startTime || $nowTime < $endTime;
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
