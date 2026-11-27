<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Domain\Models\Faq;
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

        if ($request->has('category')) {
            $query->where('category', $request->query('category'));
        }

        $faqs = $query->orderBy('display_order')->orderBy('id')->get()->map(fn ($faq) => [
            'id' => $faq->public_id,
            'category' => $faq->category,
            'question' => $faq->question,
            'answer' => $faq->answer,
            'order' => $faq->display_order,
        ]);

        return $this->success($faqs);
    }
}
