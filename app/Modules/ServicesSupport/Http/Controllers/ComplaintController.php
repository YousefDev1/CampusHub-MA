<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Domain\Models\Complaint;
use App\Modules\ServicesSupport\Http\Requests\StoreComplaintRequest;
use App\Modules\ServicesSupport\Http\Resources\ComplaintResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class ComplaintController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();

        $paginator = Complaint::query()
            ->where('institution_id', $user->institution_id)
            ->where('reporter_id', $user->id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($paginator, ComplaintResource::class);
    }

    public function store(StoreComplaintRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $complaint = Complaint::query()->create([
            'institution_id' => $user->institution_id,
            'reporter_id' => $user->id,
            'category' => $data['category'],
            'subject' => $data['subject'],
            'description' => $data['description'],
            'is_anonymous' => (bool) ($data['is_anonymous'] ?? false),
            'status' => 'open',
        ]);

        return $this->created(new ComplaintResource($complaint));
    }
}
