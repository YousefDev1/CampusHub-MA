<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Controllers;

use App\Modules\Community\Domain\Models\SocialComment;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialGroupMember;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Community\Http\Requests\StoreGroupPostRequest;
use App\Modules\Community\Http\Requests\StorePostRequest;
use App\Modules\Community\Http\Requests\StoreSocialCommentRequest;
use App\Modules\Community\Http\Requests\StoreSocialGroupRequest;
use App\Modules\Community\Http\Requests\UpdatePostRequest;
use App\Modules\Community\Http\Requests\UpdateSocialGroupRequest;
use App\Modules\Community\Http\Resources\SocialCommentResource;
use App\Modules\Community\Http\Resources\SocialGroupResource;
use App\Modules\Community\Http\Resources\SocialPostResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class CommunityController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $query = SocialPost::query()
            ->with(['group', 'author.roles', 'reactions'])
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

        $paginator = $query->latest('id')->paginate($perPage);

        return $this->paginated($paginator, SocialPostResource::class);
    }

    public function show(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->with(['group', 'author.roles', 'reactions'])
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

        return $this->created(new SocialPostResource(
            $post->load(['group', 'author.roles', 'reactions'])->loadCount(['reactions', 'comments'])
        ));
    }

    public function update(UpdatePostRequest $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', $post)->orWhere('id', is_numeric($post) ? (int) $post : 0))
            ->firstOrFail();

        if ((int) $model->author_id !== (int) $user->id && ! $user->hasRole('super_admin', 'university_admin')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $validated = $request->validated();
        $payload = [];
        if (array_key_exists('content', $validated)) {
            $payload['body'] = $validated['content'];
        }
        if (array_key_exists('status', $validated) && $user->hasRole('super_admin', 'university_admin')) {
            $payload['status'] = $validated['status'];
        }

        if ($payload !== []) {
            $model->fill($payload)->save();
        }

        return $this->success(new SocialPostResource(
            $model->fresh(['group', 'author.roles', 'reactions'])->loadCount(['reactions', 'comments'])
        ));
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
            'type' => $validated['type'] ?? 'group',
            'is_private' => $validated['is_private'] ?? false,
        ]);

        SocialGroupMember::query()->firstOrCreate(
            ['social_group_id' => $group->id, 'user_id' => $user->id],
            ['role' => 'owner']
        );

        return $this->created(new SocialGroupResource($group));
    }

    public function storeClub(StoreSocialGroupRequest $request): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();

        $slug = Str::slug($validated['name']) . '-' . Str::lower(Str::random(6));

        $club = SocialGroup::query()->create([
            'institution_id' => $user->institution_id,
            'name' => $validated['name'],
            'slug' => $slug,
            'type' => 'club',
            'is_private' => $validated['is_private'] ?? false,
        ]);

        SocialGroupMember::query()->firstOrCreate(
            ['social_group_id' => $club->id, 'user_id' => $user->id],
            ['role' => 'owner']
        );

        return $this->created(new SocialGroupResource($club));
    }

    public function updateGroup(UpdateSocialGroupRequest $request, string $group): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', $group)->orWhere('id', is_numeric($group) ? (int) $group : 0))
            ->firstOrFail();

        if (! $this->canManageGroup($user, $model)) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $model->fill($request->validated())->save();

        return $this->success(new SocialGroupResource($model->fresh()));
    }

    public function destroyGroup(Request $request, string $group): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', $group)->orWhere('id', is_numeric($group) ? (int) $group : 0))
            ->firstOrFail();

        if (! $this->canManageGroup($user, $model)) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        try {
            $model->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete group because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Group deleted successfully.']);
    }

    public function updateClub(UpdateSocialGroupRequest $request, string $club): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('type', 'club')
            ->where(fn ($q) => $q->where('public_id', $club)->orWhere('id', is_numeric($club) ? (int) $club : 0))
            ->firstOrFail();

        if (! $this->canManageGroup($user, $model)) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $data = $request->validated();
        unset($data['type']); // Clubs stay type=club
        $model->fill($data)->save();

        return $this->success(new SocialGroupResource($model->fresh()));
    }

    public function destroyClub(Request $request, string $club): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('type', 'club')
            ->where(fn ($q) => $q->where('public_id', $club)->orWhere('id', is_numeric($club) ? (int) $club : 0))
            ->firstOrFail();

        if (! $this->canManageGroup($user, $model)) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        try {
            $model->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete club because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Club deleted successfully.']);
    }

    public function joinClub(Request $request, string $club): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('type', 'club')
            ->where(fn ($q) => $q->where('public_id', $club)->orWhere('id', is_numeric($club) ? (int) $club : 0))
            ->firstOrFail();

        SocialGroupMember::query()->firstOrCreate(
            ['social_group_id' => $model->id, 'user_id' => $user->id],
            ['role' => 'member']
        );

        return $this->success([
            'club_id' => $model->public_id,
            'joined' => true,
            'message' => 'Joined club successfully.',
        ]);
    }

    public function leaveClub(Request $request, string $club): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('type', 'club')
            ->where(fn ($q) => $q->where('public_id', $club)->orWhere('id', is_numeric($club) ? (int) $club : 0))
            ->firstOrFail();

        SocialGroupMember::query()
            ->where('social_group_id', $model->id)
            ->where('user_id', $user->id)
            ->delete();

        return $this->success([
            'club_id' => $model->public_id,
            'joined' => false,
            'message' => 'Left club successfully.',
        ]);
    }

    private function canManageGroup($user, SocialGroup $group): bool
    {
        if ($user->hasRole('super_admin', 'university_admin', 'student_affairs_staff')) {
            return true;
        }

        return SocialGroupMember::query()
            ->where('social_group_id', $group->id)
            ->where('user_id', $user->id)
            ->whereIn('role', ['owner', 'admin'])
            ->exists();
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
            ['role' => 'member']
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
        $perPage = min(100, max(1, $request->integer('per_page', 20)));
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $group)
            ->firstOrFail();

        $posts = SocialPost::query()
            ->with(['group', 'author.roles', 'reactions'])
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id)
            ->where('social_group_id', $model->id)
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($posts, SocialPostResource::class);
    }

    public function storeGroupPost(StoreGroupPostRequest $request, string $group): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $group)
            ->firstOrFail();

        if ($model->is_private) {
            $isMember = SocialGroupMember::query()
                ->where('social_group_id', $model->id)
                ->where('user_id', $user->id)
                ->exists();

            if (! $isMember && ! $user->hasRole('super_admin', 'university_admin')) {
                return $this->error('You must be a member of this group to post.', 403, 'NOT_A_MEMBER');
            }
        }

        $validated = $request->validated();
        $body = (string) ($validated['content'] ?? $validated['body']);

        $post = SocialPost::query()->create([
            'institution_id' => $user->institution_id,
            'author_id' => $user->id,
            'social_group_id' => $model->id,
            'body' => $body,
            'status' => 'published',
        ]);

        return $this->created(new SocialPostResource(
            $post->load(['group', 'author.roles', 'reactions'])->loadCount(['reactions', 'comments'])
        ));
    }

    public function clubs(Request $request): JsonResponse
    {
        $user = $request->user();

        $clubs = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('type', 'club')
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
            'is_liked' => $liked,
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

        $paginator = SocialPost::query()
            ->with(['group', 'author.roles', 'reactions'])
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id)
            ->whereIn('id', function ($query) use ($user): void {
                $query->select('social_post_id')
                    ->from('social_post_saves')
                    ->where('user_id', $user->id);
            })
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
            ->with('author.roles')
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

        $comment->load('author.roles');

        return $this->created(array_merge(
            (new SocialCommentResource($comment))->resolve($request),
            ['post_id' => $model->public_id]
        ));
    }
}
