<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Controllers;

use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Community\Http\Requests\StorePostRequest;
use App\Modules\Community\Http\Resources\SocialPostResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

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

        $post = SocialPost::query()->create([
            'institution_id' => $user->institution_id,
            'author_id' => $user->id,
            'social_group_id' => $data['group_id'] ?? null,
            'body' => $data['content'],
            'status' => 'published',
        ]);

        return $this->created(new SocialPostResource($post));
    }
}
