<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Application\Services;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\ContentReport;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Shared\Outbox\OutboxPublisher;
use Symfony\Component\HttpKernel\Exception\HttpException;

class ContentModerationService
{
    public function __construct(
        private readonly OutboxPublisher $outboxPublisher,
    ) {}

    /**
     * @param  array<string, mixed>  $data
     */
    public function submitReport(User $reporter, array $data): ContentReport
    {
        $targetType = $data['target_type'];
        $targetId = (string) $data['target_id'];
        $snapshot = null;

        if ($targetType === 'message') {
            $message = Message::query()
                ->where(function ($q) use ($targetId): void {
                    $q->where('public_id', $targetId);
                    if (ctype_digit($targetId)) {
                        $q->orWhere('id', (int) $targetId);
                    }
                })
                ->with(['sender', 'conversation', 'attachments.mediaFile'])
                ->first();

            if (! $message) {
                throw new HttpException(404, 'Message not found.');
            }

            // Verify reporter is an active member of that conversation
            $isMember = ConversationMember::query()
                ->where('conversation_id', $message->conversation_id)
                ->where('user_id', $reporter->id)
                ->whereNull('left_at')
                ->exists();

            if (! $isMember) {
                throw new HttpException(403, 'You do not have access to report this message.');
            }

            $snapshot = [
                'message_public_id' => $message->public_id,
                'conversation_public_id' => $message->conversation?->public_id,
                'sender_public_id' => $message->sender?->public_id,
                'sender_name' => $message->sender?->name,
                'body' => $message->body,
                'message_type' => $message->message_type,
                'created_at' => $message->created_at?->toIso8601String(),
                'attachments' => $message->attachments->map(fn ($att) => [
                    'media_id' => $att->mediaFile?->public_id,
                    'original_name' => $att->mediaFile?->original_name,
                    'mime_type' => $att->mediaFile?->mime_type,
                ])->values()->all(),
                'captured_at' => now()->toIso8601String(),
            ];
        }

        $existingPending = ContentReport::query()
            ->where('reporter_user_id', $reporter->id)
            ->where('target_type', $targetType)
            ->where('target_id', $targetId)
            ->where('status', 'pending')
            ->exists();

        if ($existingPending) {
            throw new HttpException(409, 'REPORT_ALREADY_SUBMITTED');
        }

        $report = ContentReport::query()->create([
            'institution_id' => $reporter->institution_id,
            'reporter_user_id' => $reporter->id,
            'target_type' => $targetType,
            'target_id' => $targetId,
            'reason' => $data['reason'],
            'details' => $data['details'] ?? null,
            'target_snapshot_json' => $snapshot,
            'status' => 'pending',
        ]);

        $this->outboxPublisher->record(
            aggregateType: 'content_report',
            aggregateId: (string) $report->public_id,
            eventType: 'moderation.report_submitted',
            payload: [
                'report_id' => $report->id,
                'public_id' => $report->public_id,
                'target_type' => $targetType,
                'target_id' => $targetId,
                'reporter_id' => $reporter->id,
            ],
        );

        return $report;
    }
}
