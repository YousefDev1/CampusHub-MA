<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Domain\Models\Faq;
use App\Modules\ServicesSupport\Http\Requests\MarkFaqHelpfulRequest;
use App\Modules\ServicesSupport\Http\Requests\StoreFaqRequest;
use App\Modules\ServicesSupport\Http\Requests\UpdateFaqRequest;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;

class FaqController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();

        $query = Faq::query()
            ->where('is_published', true);

        if ($user && $user->institution_id) {
            $query->where('institution_id', $user->institution_id);
        }

        if ($request->filled('category')) {
            $query->where('category', $request->query('category'));
        }

        $faqs = $query->orderBy('display_order')->orderBy('id')->get()->map(fn ($faq) => $this->formatFaq($faq));

        return $this->success($faqs);
    }

    public function store(StoreFaqRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $faq = Faq::query()->create([
            'institution_id' => $user->institution_id,
            'category' => $data['category'],
            'question' => $data['question'],
            'answer' => $data['answer'],
            'display_order' => $data['display_order'] ?? 0,
            'is_published' => $data['is_published'] ?? true,
        ]);

        return $this->created($this->formatFaq($faq));
    }

    public function update(UpdateFaqRequest $request, string $faq): JsonResponse
    {
        $user = $request->user();
        $model = Faq::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $faq)->orWhere('id', is_numeric($faq) ? (int) $faq : 0))
            ->firstOrFail();

        $model->fill($request->validated())->save();

        return $this->success($this->formatFaq($model->fresh()));
    }

    public function destroy(Request $request, string $faq): JsonResponse
    {
        $user = $request->user();
        $model = Faq::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $faq)->orWhere('id', is_numeric($faq) ? (int) $faq : 0))
            ->firstOrFail();

        $model->delete();

        return $this->success(['deleted' => true]);
    }

    public function helpful(MarkFaqHelpfulRequest $request, string $faq): JsonResponse
    {
        $user = $request->user();
        $query = Faq::query()->where('is_published', true);

        if ($user && $user->institution_id) {
            $query->where('institution_id', $user->institution_id);
        }

        $model = $query
            ->where(fn ($q) => $q->where('public_id', $faq)->orWhere('id', is_numeric($faq) ? (int) $faq : 0))
            ->firstOrFail();

        $validated = $request->validated();
        $isHelpful = array_key_exists('is_helpful', $validated) ? (bool) $validated['is_helpful'] : true;

        if ($user !== null) {
            $cacheKey = "faq_vote:{$model->id}:{$user->id}";
            $previousVote = Cache::get($cacheKey);

            if ($isHelpful) {
                if ($previousVote !== 'helpful') {
                    $model->increment('helpful_count');
                    if ($previousVote === 'not_helpful' && (int) $model->not_helpful_count > 0) {
                        $model->decrement('not_helpful_count');
                    }
                    Cache::forever($cacheKey, 'helpful');
                }
            } else {
                if ($previousVote === 'helpful') {
                    if ((int) $model->helpful_count > 0) {
                        $model->decrement('helpful_count');
                    }
                    Cache::forget($cacheKey);
                } elseif ($previousVote !== 'not_helpful') {
                    $model->increment('not_helpful_count');
                    Cache::forever($cacheKey, 'not_helpful');
                }
            }
        } elseif ($isHelpful) {
            $model->increment('helpful_count');
        } elseif ((int) $model->helpful_count > 0) {
            $model->decrement('helpful_count');
        }

        $model->refresh();

        return $this->success([
            'id' => $model->public_id,
            'is_helpful' => $isHelpful,
            'helpful_count' => (int) $model->helpful_count,
            'not_helpful_count' => (int) $model->not_helpful_count,
            'message' => 'Feedback recorded.',
        ]);
    }

    /**
     * @return array<string, mixed>
     */
    private function formatFaq(Faq $faq): array
    {
        return [
            'id' => $faq->public_id,
            'category' => $faq->category,
            'question' => $faq->question,
            'answer' => $faq->answer,
            'order' => $faq->display_order,
            'is_published' => (bool) $faq->is_published,
            'helpful_count' => (int) ($faq->helpful_count ?? 0),
            'not_helpful_count' => (int) ($faq->not_helpful_count ?? 0),
        ];
    }
}
