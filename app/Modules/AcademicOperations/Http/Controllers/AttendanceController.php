<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\AcademicOperations\Http\Requests\RecordAttendanceRequest;
use App\Modules\AcademicOperations\Http\Resources\AttendanceRecordResource;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Str;

class AttendanceController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $query = AttendanceRecord::query()
            ->when($request->filled('class_session_id'), fn ($q) => $q->where('class_session_id', $request->integer('class_session_id')))
            ->when($request->filled('student_id'), fn ($q) => $q->where('student_id', $request->integer('student_id')))
            ->latest('id');

        return $this->paginated(
            $query->paginate($request->integer('per_page', 15)),
            AttendanceRecordResource::class,
        );
    }

    public function record(RecordAttendanceRequest $request): JsonResponse
    {
        $data = $request->validated();

        $record = AttendanceRecord::query()->updateOrCreate(
            [
                'class_session_id' => $data['class_session_id'],
                'student_id' => $data['student_id'],
            ],
            [
                'public_id' => (string) Str::ulid(),
                'status' => $data['status'],
                'remarks' => $data['remarks'] ?? null,
                'recorded_by' => $request->user()?->id,
                'recorded_at' => now(),
            ],
        );

        return $this->created(new AttendanceRecordResource($record));
    }
}
