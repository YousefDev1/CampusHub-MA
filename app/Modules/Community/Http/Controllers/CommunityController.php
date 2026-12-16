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
        $isAdmin = $this->isCommunityAdmin($user);

        $query = SocialPost::query()
            ->with(['group', 'author.roles', 'reactions'])
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id);

        if (! $isAdmin) {
            $query->where('status', 'published');
        }

        if ($request->filled('group_id')) {
            $gid = (string) $request->query('group_id');
            $group = SocialGroup::query()
                ->where('institution_id', $user->institution_id)
                ->where(fn ($q) => $q->where('public_id', $gid)->orWhere('id', is_numeric($gid) ? (int) $gid : 0))
                ->first();

            if ($group !== null && ! $this->canAccessGroup($user, $group)) {
                return $this->error('You must be a member of this private group.', 403, 'NOT_A_MEMBER');
            }

            $query->where('social_group_id', $group?->id ?? 0);
        } elseif (! $isAdmin) {
            $this->excludeInaccessiblePrivateGroups($query, (int) $user->id);
        }

        $this->applySavedFlag($query, (int) $user->id);

        $paginator = $query->latest('id')->paginate($perPage);

        return $this->paginated($paginator, SocialPostResource::class);
    }

    public function show(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $isAdmin = $this->isCommunityAdmin($user);

        $query = SocialPost::query()
            ->with(['group', 'author.roles', 'reactions'])
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id)
            ->when(! $isAdmin, fn ($q) => $q->where('status', 'published'))
            ->where('public_id', $post);

        $this->applySavedFlag($query, (int) $user->id);

        $model = $query->firstOrFail();

        if ($model->group !== null && ! $this->canAccessGroup($user, $model->group)) {
            return $this->error('You must be a member of this private group.', 403, 'NOT_A_MEMBER');
        }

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

            if ($group === null) {
                return $this->error('Group not found.', 404, 'NOT_FOUND');
            }

            if (! $this->canAccessGroup($user, $group)) {
                return $this->error('You must be a member of this group to post.', 403, 'NOT_A_MEMBER');
            }

            $groupId = $group->id;
        }

        $post = SocialPost::query()->create([
            'institution_id' => $user->institution_id,
            'author_id' => $user->id,
            'social_group_id' => $groupId,
            'body' => $data['content'],
            'media_ids' => ! empty($data['media_ids']) ? array_values($data['media_ids']) : null,
            'visibility' => $data['visibility'] ?? ($groupId !== null ? 'group' : 'public'),
            'status' => 'published',
        ]);

        $post->load(['group', 'author.roles', 'reactions'])->loadCount(['reactions', 'comments']);
        $post->setAttribute('is_saved', false);

        return $this->created(new SocialPostResource($post));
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

        if ($model->is_private && ! $this->isCommunityAdmin($user)) {
            return $this->error('This club is private and requires an invitation to join.', 403, 'PRIVATE_GROUP');
        }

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

    private function isCommunityAdmin($user): bool
    {
        return $user->hasRole('super_admin', 'university_admin');
    }

    private function canAccessGroup($user, SocialGroup $group): bool
    {
        if (! $group->is_private || $this->isCommunityAdmin($user)) {
            return true;
        }

        return SocialGroupMember::query()
            ->where('social_group_id', $group->id)
            ->where('user_id', $user->id)
            ->exists();
    }

    private function excludeInaccessiblePrivateGroups($query, int $userId): void
    {
        $query->where(function ($q) use ($userId): void {
            $q->whereNull('social_group_id')
                ->orWhereHas('group', function ($gq) use ($userId): void {
                    $gq->where('is_private', false)
                        ->orWhereExists(function ($mq) use ($userId): void {
                            $mq->select(DB::raw(1))
                                ->from('social_group_members')
                                ->whereColumn('social_group_members.social_group_id', 'social_groups.id')
                                ->where('social_group_members.user_id', $userId);
                        });
                });
        });
    }

    private function applySavedFlag($query, int $userId): void
    {
        $query->selectSub(
            DB::table('social_post_saves')
                ->selectRaw('COUNT(*)')
                ->whereColumn('social_post_saves.social_post_id', 'social_posts.id')
                ->where('social_post_saves.user_id', $userId),
            'is_saved'
        );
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

        if ($model->is_private && ! $this->isCommunityAdmin($user)) {
            return $this->error('This group is private and requires an invitation to join.', 403, 'PRIVATE_GROUP');
        }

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

        if (! $this->canAccessGroup($user, $model)) {
            return $this->error('You must be a member of this private group.', 403, 'NOT_A_MEMBER');
        }

        $query = SocialPost::query()
            ->with(['group', 'author.roles', 'reactions'])
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id)
            ->where('social_group_id', $model->id)
            ->when(! $this->isCommunityAdmin($user), fn ($q) => $q->where('status', 'published'));

        $this->applySavedFlag($query, (int) $user->id);

        $posts = $query->latest('id')->paginate($perPage);

        return $this->paginated($posts, SocialPostResource::class);
    }

    public function storeGroupPost(StoreGroupPostRequest $request, string $group): JsonResponse
    {
        $user = $request->user();
        $model = SocialGroup::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $group)
            ->firstOrFail();

        if (! $this->canAccessGroup($user, $model)) {
            return $this->error('You must be a member of this group to post.', 403, 'NOT_A_MEMBER');
        }

        $validated = $request->validated();
        $body = (string) ($validated['content'] ?? $validated['body']);

        $post = SocialPost::query()->create([
            'institution_id' => $user->institution_id,
            'author_id' => $user->id,
            'social_group_id' => $model->id,
            'body' => $body,
            'media_ids' => ! empty($validated['media_ids']) ? array_values($validated['media_ids']) : null,
            'visibility' => $validated['visibility'] ?? ($model->is_private ? 'group' : 'public'),
            'status' => 'published',
        ]);

        $post->load(['group', 'author.roles', 'reactions'])->loadCount(['reactions', 'comments']);
        $post->setAttribute('is_saved', false);

        return $this->created(new SocialPostResource($post));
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
            ->with('group')
            ->where('institution_id', $user->institution_id)
            ->when(! $this->isCommunityAdmin($user), fn ($q) => $q->where('status', 'published'))
            ->where('public_id', $post)
            ->firstOrFail();

        if ($model->group !== null && ! $this->canAccessGroup($user, $model->group)) {
            return $this->error('You must be a member of this private group.', 403, 'NOT_A_MEMBER');
        }

        $result = DB::transaction(function () use ($model, $user): array {
            $deleted = DB::table('social_reactions')
                ->where('social_post_id', $model->id)
                ->where('user_id', $user->id)
                ->delete();

            if ($deleted > 0) {
                $liked = false;
            } else {
                DB::table('social_reactions')->insertOrIgnore([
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

            return [
                'liked' => $liked,
                'is_liked' => $liked,
                'likes_count' => $likesCount,
            ];
        });

        return $this->success($result);
    }

    public function toggleSave(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->with('group')
            ->where('institution_id', $user->institution_id)
            ->when(! $this->isCommunityAdmin($user), fn ($q) => $q->where('status', 'published'))
            ->where('public_id', $post)
            ->firstOrFail();

        if ($model->group !== null && ! $this->canAccessGroup($user, $model->group)) {
            return $this->error('You must be a member of this private group.', 403, 'NOT_A_MEMBER');
        }

        $saved = DB::transaction(function () use ($model, $user): bool {
            $deleted = DB::table('social_post_saves')
                ->where('social_post_id', $model->id)
                ->where('user_id', $user->id)
                ->delete();

            if ($deleted > 0) {
                return false;
            }

            DB::table('social_post_saves')->insertOrIgnore([
                'social_post_id' => $model->id,
                'user_id' => $user->id,
                'created_at' => now(),
            ]);

            return true;
        });

        return $this->success([
            'saved' => $saved,
            'message' => $saved ? 'Post saved.' : 'Post removed from saved items.',
        ]);
    }

    public function savedPosts(Request $request): JsonResponse
    {
        $user = $request->user();
        $isAdmin = $this->isCommunityAdmin($user);

        $query = SocialPost::query()
            ->with(['group', 'author.roles', 'reactions'])
            ->withCount(['reactions', 'comments'])
            ->where('institution_id', $user->institution_id)
            ->when(! $isAdmin, fn ($q) => $q->where('status', 'published'))
            ->whereIn('id', function ($sub) use ($user): void {
                $sub->select('social_post_id')
                    ->from('social_post_saves')
                    ->where('user_id', $user->id);
            });

        if (! $isAdmin) {
            $this->excludeInaccessiblePrivateGroups($query, (int) $user->id);
        }

        $this->applySavedFlag($query, (int) $user->id);

        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);
        $paginator = $query->latest('id')->paginate($perPage);

        return $this->paginated($paginator, SocialPostResource::class);
    }

    public function comments(Request $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->with('group')
            ->where('institution_id', $user->institution_id)
            ->when(! $this->isCommunityAdmin($user), fn ($q) => $q->where('status', 'published'))
            ->where('public_id', $post)
            ->firstOrFail();

        if ($model->group !== null && ! $this->canAccessGroup($user, $model->group)) {
            return $this->error('You must be a member of this private group.', 403, 'NOT_A_MEMBER');
        }

        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);
        $comments = SocialComment::query()
            ->with(['author.roles', 'post'])
            ->where('social_post_id', $model->id)
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($comments, SocialCommentResource::class);
    }

    public function storeComment(StoreSocialCommentRequest $request, string $post): JsonResponse
    {
        $user = $request->user();
        $model = SocialPost::query()
            ->with('group')
            ->where('institution_id', $user->institution_id)
            ->when(! $this->isCommunityAdmin($user), fn ($q) => $q->where('status', 'published'))
            ->where('public_id', $post)
            ->firstOrFail();

        if ($model->group !== null && ! $this->canAccessGroup($user, $model->group)) {
            return $this->error('You must be a member of this private group.', 403, 'NOT_A_MEMBER');
        }

        $validated = $request->validated();

        $comment = SocialComment::query()->create([
            'social_post_id' => $model->id,
            'author_id' => $user->id,
            'body' => $validated['body'],
        ]);

        $comment->load(['author.roles', 'post']);

        return $this->created(array_merge(
            (new SocialCommentResource($comment))->resolve($request),
            ['post_id' => $model->public_id]
        ));
    }
}
