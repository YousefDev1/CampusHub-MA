<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Domain\Models\Faq;
use App\Modules\ServicesSupport\Http\Requests\MarkFaqHelpfulRequest;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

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

        $faqs = $query->orderBy('display_order')->orderBy('id')->get()->map(fn ($faq) => [
            'id' => $faq->public_id,
            'category' => $faq->category,
            'question' => $faq->question,
            'answer' => $faq->answer,
            'order' => $faq->display_order,
            'helpful_count' => (int) ($faq->helpful_count ?? 0),
            'not_helpful_count' => (int) ($faq->not_helpful_count ?? 0),
        ]);

        return $this->success($faqs);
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

        if ($isHelpful) {
            $model->increment('helpful_count');
        } else {
            $model->increment('not_helpful_count');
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
}
