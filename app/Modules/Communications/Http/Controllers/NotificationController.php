<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Communications\Domain\Models\NotificationPreference;
use App\Modules\Communications\Http\Requests\UpdateNotificationPreferencesRequest;
use App\Modules\Communications\Http\Resources\NotificationResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class NotificationController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();

        $perPage = max(1, min($request->integer('per_page', 20), 100));

        $notifications = Notification::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($notifications, NotificationResource::class);
    }

    public function unreadCount(Request $request): JsonResponse
    {
        $user = $request->user();

        $count = Notification::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->whereNull('read_at')
            ->count();

        return $this->success([
            'unread_count' => $count,
        ]);
    }

    public function markRead(Request $request, string $notification): JsonResponse
    {
        $user = $request->user();

        $model = Notification::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->where('public_id', $notification)
            ->firstOrFail();

        if ($model->read_at === null) {
            $model->update(['read_at' => now()]);
        }

        return $this->success(new NotificationResource($model));
    }

    public function preferences(Request $request): JsonResponse
    {
        $user = $request->user();
        $prefs = NotificationPreference::query()
            ->where('user_id', $user->id)
            ->get();

        return $this->success($prefs);
    }

    public function updatePreferences(UpdateNotificationPreferencesRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $channel = $data['channel'] ?? 'push';
        $category = $data['category'] ?? 'general';
        $isEnabled = $data['is_enabled'] ?? $data['push_enabled'] ?? true;

        $preferences = NotificationPreference::query()->updateOrCreate(
            [
                'user_id' => $user->id,
                'channel' => $channel,
                'category' => $category,
            ],
            [
                'is_enabled' => (bool) $isEnabled,
                'quiet_hours_start' => $data['quiet_hours_start'] ?? null,
                'quiet_hours_end' => $data['quiet_hours_end'] ?? null,
            ],
        );

        foreach (['email' => 'email_enabled', 'sms' => 'sms_enabled'] as $extraChannel => $flagKey) {
            if (array_key_exists($flagKey, $data)) {
                NotificationPreference::query()->updateOrCreate(
                    [
                        'user_id' => $user->id,
                        'channel' => $extraChannel,
                        'category' => $category,
                    ],
                    [
                        'is_enabled' => (bool) $data[$flagKey],
                        'quiet_hours_start' => $data['quiet_hours_start'] ?? null,
                        'quiet_hours_end' => $data['quiet_hours_end'] ?? null,
                    ],
                );
            }
        }

        return $this->success($preferences);
    }

    public function markAllRead(Request $request): JsonResponse
    {
        $user = $request->user();

        $updated = Notification::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->whereNull('read_at')
            ->update(['read_at' => now()]);

        return $this->success([
            'updated_count' => $updated,
            'message'       => 'All notifications marked as read.',
        ]);
    }

    public function destroy(Request $request, string $notification): JsonResponse
    {
        $user  = $request->user();
        $model = Notification::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->where('public_id', $notification)
            ->firstOrFail();

        $model->delete();

        return $this->success(['deleted' => true, 'id' => $notification]);
    }
}
