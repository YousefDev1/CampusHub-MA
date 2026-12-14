<?php

declare(strict_types=1);

namespace App\Modules\Platform\Http\Controllers;

use App\Modules\Platform\Domain\Models\SecurityIncident;
use App\Modules\Platform\Http\Requests\StoreAuditLogRequest;
use App\Modules\Platform\Http\Resources\AuditLogResource;
use App\Modules\Platform\Http\Resources\SecurityIncidentResource;
use App\Shared\Http\Controllers\BaseApiController;
use App\Shared\Infrastructure\Models\AuditLog;
use App\Shared\Infrastructure\Models\OutboxEvent;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

/**
 * Platform observability, metrics, audit logs, outbox replay, and security incidents.
 */
class ObservabilityController extends BaseApiController
{
    public function metrics(Request $request): Response
    {
        $user = $request->user();
        $isSuperAdmin = (bool) $user?->hasRole('super_admin');
        $scopeWhere = (! $isSuperAdmin && $user?->institution_id !== null)
            ? ['institution_id' => $user->institution_id]
            : [];

        $usersTotal = $this->safeCount('users', $scopeWhere);
        $outboxPending = $isSuperAdmin ? $this->safeOutboxCount(pending: true) : 0;
        $outboxFailed = $isSuperAdmin ? $this->safeOutboxCount(pending: false) : 0;
        $incidentsTotal = $this->safeCount('security_incidents', $scopeWhere);

        $lines = [
            '# HELP campus_hub_users_total Total registered users',
            '# TYPE campus_hub_users_total gauge',
            "campus_hub_users_total {$usersTotal}",
            '# HELP campus_hub_outbox_pending_total Pending outbox events',
            '# TYPE campus_hub_outbox_pending_total gauge',
            "campus_hub_outbox_pending_total {$outboxPending}",
            '# HELP campus_hub_outbox_failed_total Failed dead-letter outbox events',
            '# TYPE campus_hub_outbox_failed_total gauge',
            "campus_hub_outbox_failed_total {$outboxFailed}",
            '# HELP campus_hub_security_incidents_total Total recorded security incidents',
            '# TYPE campus_hub_security_incidents_total counter',
            "campus_hub_security_incidents_total {$incidentsTotal}",
        ];

        return response(implode("\n", $lines)."\n", 200, [
            'Content-Type' => 'text/plain; version=0.0.4; charset=utf-8',
        ]);
    }

    public function auditLogs(Request $request): JsonResponse
    {
        $user = $request->user();
        if (! $user?->hasRole('super_admin') && $user?->institution_id === null) {
            return $this->error('Institution context required.', 403, 'FORBIDDEN');
        }

        $perPage = max(1, min((int) $request->query('per_page', 25), 100));
        $paginator = AuditLog::query()
            ->with('actor')
            ->when($user?->institution_id !== null, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($paginator, AuditLogResource::class);
    }

    public function deadLetterOutbox(Request $request): JsonResponse
    {
        if (! $request->user()?->hasRole('super_admin')) {
            return $this->error('Only super administrators can access dead-letter outbox events.', 403, 'PERMISSION_DENIED');
        }

        $perPage = max(1, min((int) $request->query('per_page', 25), 100));
        $paginator = OutboxEvent::query()
            ->whereNotNull('failed_at')
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($paginator, JsonResource::class);
    }

    public function replayOutbox(Request $request, string $eventId): JsonResponse
    {
        if (! $request->user()?->hasRole('super_admin')) {
            return $this->error('Only super administrators can replay outbox events.', 403, 'PERMISSION_DENIED');
        }

        $event = OutboxEvent::query()
            ->where(fn ($q) => $q->where('event_id', $eventId)->orWhere('id', is_numeric($eventId) ? (int) $eventId : 0))
            ->firstOrFail();

        $event->update([
            'failed_at' => null,
            'published_at' => null,
            'attempts' => 0,
            'last_error' => null,
        ]);

        return $this->success($event->fresh());
    }

    public function securityIncidents(Request $request): JsonResponse
    {
        $user = $request->user();
        if (! $user?->hasRole('super_admin') && $user?->institution_id === null) {
            return $this->error('Institution context required.', 403, 'FORBIDDEN');
        }

        $perPage = max(1, min((int) $request->query('per_page', 25), 100));
        $paginator = SecurityIncident::query()
            ->when($user?->institution_id !== null, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($paginator, SecurityIncidentResource::class);
    }

    public function storeAuditLog(StoreAuditLogRequest $request): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();

        $log = AuditLog::query()->create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $user?->institution_id,
            'actor_id' => $user?->id,
            'action' => $validated['action'],
            'subject_type' => $validated['subject_type'] ?? 'client_event',
            'subject_id' => $validated['subject_id'] ?? ($user?->public_id ?? 'system'),
            'metadata_json' => $validated['metadata'] ?? [],
            'ip_address' => $request->ip(),
            'created_at' => now(),
        ]);

        return $this->created([
            'id' => $log->public_id,
            'action' => $log->action,
            'created_at' => $log->created_at?->toIso8601String(),
        ]);
    }

    public function analytics(Request $request): JsonResponse
    {
        $user = $request->user();
        $isSuperAdmin = (bool) $user?->hasRole('super_admin');
        $institutionId = $user?->institution_id;

        if ($isSuperAdmin && $request->filled('institution_id')) {
            $param = (string) $request->query('institution_id');
            $resolved = DB::table('institutions')
                ->where('public_id', $param)
                ->orWhere('code', $param)
                ->when(ctype_digit($param), fn ($q) => $q->orWhere('id', (int) $param))
                ->value('id');

            if ($resolved === null) {
                return $this->error('Institution not found.', 404, 'NOT_FOUND');
            }

            $institutionId = (int) $resolved;
        }

        if (! $isSuperAdmin && $institutionId === null) {
            return $this->error('Institution context required.', 403, 'FORBIDDEN');
        }

        $scope = $institutionId !== null ? ['institution_id' => $institutionId] : [];

        $stats = [
            'total_users' => $this->safeCount('users', $scope),
            'total_courses' => $this->safeCount('courses', $scope),
            'total_enrollments' => $this->safeCount('enrollments', $scope),
            'announcements_published' => $this->safeCount('announcements', array_merge($scope, ['status' => 'published'])),
            'open_support_tickets' => $this->safeCount('support_tickets', array_merge($scope, ['status' => 'open'])),
            'events_total' => $this->safeCount('events', $scope),
            'system_timestamp' => now()->toIso8601String(),
        ];

        return $this->success($stats);
    }

    /**
     * @param  array<string, mixed>  $where
     */
    private function safeCount(string $table, array $where = []): int
    {
        try {
            $query = DB::table($table);
            foreach ($where as $column => $value) {
                $query->where($column, $value);
            }

            return (int) $query->count();
        } catch (\Throwable) {
            return 0;
        }
    }

    private function safeOutboxCount(bool $pending): int
    {
        try {
            $q = DB::table('outbox_events');
            if ($pending) {
                $q->whereNull('published_at')->whereNull('failed_at');
            } else {
                $q->whereNotNull('failed_at');
            }

            return (int) $q->count();
        } catch (\Throwable) {
            return 0;
        }
    }
}
