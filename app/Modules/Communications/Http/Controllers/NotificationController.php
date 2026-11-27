<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Http\Controllers\Controller;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Communications\Domain\Models\NotificationPreference;
use App\Modules\Communications\Http\Requests\UpdateNotificationPreferencesRequest;
use App\Modules\Communications\Http\Resources\NotificationResource;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;

class NotificationController extends Controller
{
    public function index(Request $request): AnonymousResourceCollection
    {
        $user = $request->user();

        $notifications = Notification::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->latest('id')
            ->paginate(20);

        return NotificationResource::collection($notifications);
    }

    public function markRead(Request $request, string $notification): NotificationResource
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

        return new NotificationResource($model);
    }

    public function updatePreferences(UpdateNotificationPreferencesRequest $request): JsonResponse
    {
        $user = $request->user();

        $preferences = NotificationPreference::query()->updateOrCreate(
            [
                'institution_id' => $user->institution_id,
                'user_id' => $user->id,
            ],
            $request->validated(),
        );

        return response()->json(['data' => $preferences]);
    }

    public function markAllRead(Request $request): JsonResponse
    {
        $user = $request->user();

        $updated = Notification::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->whereNull('read_at')
            ->update(['read_at' => now()]);

        return response()->json([
            'data' => [
                'updated_count' => $updated,
                'message' => 'All notifications marked as read.',
            ],
        ]);
    }
}
