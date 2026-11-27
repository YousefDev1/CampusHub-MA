<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Controllers;

use App\Modules\Community\Domain\Models\SocialComment;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Community\Http\Requests\StorePostRequest;
use App\Modules\Community\Http\Resources\SocialCommentResource;
use App\Modules\Community\Http\Resources\SocialGroupResource;
use App\Modules\Community\Http\Resources\SocialPostResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class CommunityController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();

        $paginator = SocialPost::query()
            ->where('institution_id', $user->institution_id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($paginator, SocialPostResource::class);
    }

    public function store(StorePostRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $groupId = null;
        if (! empty($data['group_id'])) {
            $group = SocialGroup::query()
                ->where('institution_id', $user->institution_id)
                ->where(function ($q) use ($data) {
                    $q->where('public_id', $data['group_id'])
                        ->orWhere('id', $data['group_id']);
                })
                ->first();
            $groupId = $group?->id;
        }

        $post = SocialPost::query()->create([
            'institution_id' => $user->institution_id,
            'author_id' => $user->id,
            'social_group_id' => $groupId,
            'body' => $data['content'],
            'status' => 'published',
        ]);

        return $this->created(new SocialPostResource($post));
    }

    public function groups(Request $request): JsonResponse
    {
        $user = $request->user();

        $groups = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($groups, SocialGroupResource::class);
    }

    public function storeGroup(Request $request): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validate([
            'name' => ['required', 'string', 'max:255'],
            'is_private' => ['nullable', 'boolean'],
        ]);

        $slug = Str::slug($validated['name']) . '-' . Str::lower(Str::random(6));

        $group = SocialGroup::query()->create([
            'institution_id' => $user->institution_id,
            'name' => $validated['name'],
            'slug' => $slug,
            'is_private' => $validated['is_private'] ?? false,
        ]);

        return $this->created(new SocialGroupResource($group));
    }

    public function clubs(Request $request): JsonResponse
    {
        $user = $request->user();

        $clubs = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($clubs, SocialGroupResource::class);
    }

    public function toggleLike(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $post)
            ->firstOrFail();

        $existing = DB::table('social_reactions')
            ->where('social_post_id', $model->id)
            ->where('user_id', $user->id)
            ->first();

        if ($existing) {
            DB::table('social_reactions')
                ->where('social_post_id', $model->id)
                ->where('user_id', $user->id)
                ->delete();
            $liked = false;
        } else {
            DB::table('social_reactions')->insert([
                'social_post_id' => $model->id,
                'user_id' => $user->id,
                'type' => 'like',
                'created_at' => now(),
            ]);
            $liked = true;
        }

        $likesCount = DB::table('social_reactions')
            ->where('social_post_id', $model->id)
            ->count();

        return response()->json([
            'data' => [
                'liked' => $liked,
                'likes_count' => $likesCount,
            ],
        ]);
    }

    public function comments(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $post)
            ->firstOrFail();

        $comments = SocialComment::query()
            ->where('social_post_id', $model->id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($comments, SocialCommentResource::class);
    }

    public function storeComment(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $post)
            ->firstOrFail();

        $validated = $request->validate([
            'body' => ['required', 'string', 'max:2000'],
        ]);

        $comment = SocialComment::query()->create([
            'social_post_id' => $model->id,
            'author_id' => $user->id,
            'body' => $validated['body'],
        ]);

        return $this->created([
            'id' => $comment->public_id,
            'post_id' => $model->public_id,
            'author_id' => $user->id,
            'body' => $comment->body,
            'created_at' => $comment->created_at?->toIso8601String(),
        ]);
    }
}
