<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Controllers;

use App\Modules\Community\Domain\Models\SocialComment;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialGroupMember;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Community\Http\Requests\StorePostRequest;
use App\Modules\Community\Http\Requests\StoreSocialCommentRequest;
use App\Modules\Community\Http\Requests\StoreSocialGroupRequest;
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

        $query = SocialPost::query()
            ->with('group')
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id);

        if ($request->filled('group_id')) {
            $gid = (string) $request->query('group_id');
            $group = SocialGroup::query()
                ->where('institution_id', $user->institution_id)
                ->where(fn ($q) => $q->where('public_id', $gid)->orWhere('id', is_numeric($gid) ? (int) $gid : 0))
                ->first();
            $query->where('social_group_id', $group?->id ?? 0);
        }

        $paginator = $query->latest('id')->paginate(20);

        return $this->paginated($paginator, SocialPostResource::class);
    }

    public function show(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->with('group')
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $post)
            ->firstOrFail();

        return $this->success(new SocialPostResource($model));
    }

    public function store(StorePostRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $groupId = null;
        if (! empty($data['group_id'])) {
            $gid = $data['group_id'];
            $group = SocialGroup::query()
                ->where('institution_id', $user->institution_id)
                ->where(fn ($q) => $q->where('public_id', (string) $gid)->orWhere('id', is_numeric($gid) ? (int) $gid : 0))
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

        return $this->created(new SocialPostResource($post->load('group')->loadCount(['reactions', 'comments'])));
    }

    public function destroy(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $post)
            ->firstOrFail();

        if ((int) $model->author_id !== (int) $user->id && ! $user->hasRole('super_admin', 'university_admin')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $model->delete();

        return $this->success(['message' => 'Post deleted successfully.']);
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

    public function storeGroup(StoreSocialGroupRequest $request): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();

        $slug = Str::slug($validated['name']) . '-' . Str::lower(Str::random(6));

        $group = SocialGroup::query()->create([
            'institution_id' => $user->institution_id,
            'name' => $validated['name'],
            'slug' => $slug,
            'is_private' => $validated['is_private'] ?? false,
        ]);

        SocialGroupMember::query()->firstOrCreate(
            ['social_group_id' => $group->id, 'user_id' => $user->id],
            ['role' => 'admin', 'joined_at' => now()]
        );

        return $this->created(new SocialGroupResource($group));
    }

    public function joinGroup(Request $request, string $group): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $group)
            ->firstOrFail();

        SocialGroupMember::query()->firstOrCreate(
            ['social_group_id' => $model->id, 'user_id' => $user->id],
            ['role' => 'member', 'joined_at' => now()]
        );

        return $this->success([
            'group_id' => $model->public_id,
            'joined' => true,
            'message' => 'Joined group successfully.',
        ]);
    }

    public function leaveGroup(Request $request, string $group): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $group)
            ->firstOrFail();

        SocialGroupMember::query()
            ->where('social_group_id', $model->id)
            ->where('user_id', $user->id)
            ->delete();

        return $this->success([
            'group_id' => $model->public_id,
            'joined' => false,
            'message' => 'Left group successfully.',
        ]);
    }

    public function groupPosts(Request $request, string $group): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $group)
            ->firstOrFail();

        $posts = SocialPost::query()
            ->with('group')
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id)
            ->where('social_group_id', $model->id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($posts, SocialPostResource::class);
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

        return $this->success([
            'liked' => $liked,
            'likes_count' => $likesCount,
        ]);
    }

    public function toggleSave(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $post)
            ->firstOrFail();

        $existing = DB::table('social_post_saves')
            ->where('social_post_id', $model->id)
            ->where('user_id', $user->id)
            ->first();

        if ($existing) {
            DB::table('social_post_saves')
                ->where('social_post_id', $model->id)
                ->where('user_id', $user->id)
                ->delete();
            $saved = false;
        } else {
            DB::table('social_post_saves')->insert([
                'social_post_id' => $model->id,
                'user_id' => $user->id,
                'created_at' => now(),
            ]);
            $saved = true;
        }

        return $this->success([
            'saved' => $saved,
            'message' => $saved ? 'Post saved.' : 'Post removed from saved items.',
        ]);
    }

    public function savedPosts(Request $request): JsonResponse
    {
        $user = $request->user();
        $postIds = DB::table('social_post_saves')
            ->where('user_id', $user->id)
            ->pluck('social_post_id')
            ->all();

        $paginator = SocialPost::query()
            ->with('group')
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id)
            ->whereIn('id', $postIds)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($paginator, SocialPostResource::class);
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

    public function storeComment(StoreSocialCommentRequest $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $post)
            ->firstOrFail();

        $validated = $request->validated();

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
