<?php

declare(strict_types=1);

namespace App\Shared\Reporting;

use App\Mail\ExecutiveReportMail;
use App\Modules\Communications\Domain\Models\Notification;
use Illuminate\Support\Facades\Mail;

class ExecutiveReportDispatcher
{
    public function __construct(
        private readonly ExecutiveRecipientResolver $resolver,
    ) {}

    /**
     * Resolve recipients for a role/scope, queue HTML email reports, and create in-app notifications.
     *
     * @param  array<int, string>  $roleSlugs
     * @param  array<string, string|int|float>  $metrics
     * @param  array<int, array{title: string, headers: array<int, string>, rows: array<int, array<int, string|int|float>>}>  $sections
     */
    public function dispatch(
        int $institutionId,
        string $institutionName,
        string $reportKey,
        string $reportTitle,
        string $scopeLabel,
        array $roleSlugs,
        array $metrics,
        array $sections = [],
        string $severity = 'info',
        ?string $scopeType = null,
        ?int $scopeId = null,
        ?string $summaryText = null,
        int $dedupeMinutes = 720,
    ): int {
        $recipients = $this->resolver->resolve($institutionId, $roleSlugs, $scopeType, $scopeId);

        if ($recipients->isEmpty()) {
            return 0;
        }

        $notificationType = "exec.report.{$reportKey}";
        $scopeKey = ($scopeType ?? 'institution').':'.($scopeId ?? $institutionId);
        $dedupeCutoff = now()->subMinutes(max(1, $dedupeMinutes));
        $dispatched = 0;

        foreach ($recipients as $recipient) {
            $alreadySent = Notification::query()
                ->withoutGlobalScope('institution')
                ->where('institution_id', $institutionId)
                ->where('user_id', $recipient->id)
                ->where('type', $notificationType)
                ->where('data_json->scope_key', $scopeKey)
                ->where('created_at', '>=', $dedupeCutoff)
                ->exists();

            if ($alreadySent) {
                continue;
            }

            $targetEmail = $recipient->routableNotificationEmail();

            if ($targetEmail !== null) {
                $intendedRecipient = strcasecmp($targetEmail, (string) $recipient->email) !== 0
                    ? trim("{$recipient->name} <{$recipient->email}>")
                    : null;

                Mail::to($targetEmail)->queue(new ExecutiveReportMail(
                    reportTitle: $reportTitle,
                    institutionName: $institutionName,
                    scopeLabel: $scopeLabel,
                    metrics: $metrics,
                    sections: $sections,
                    severity: $severity,
                    summaryText: $summaryText,
                    intendedRecipient: $intendedRecipient,
                ));
            }

            Notification::query()->create([
                'institution_id' => $institutionId,
                'user_id' => $recipient->id,
                'type' => $notificationType,
                'title' => "{$reportTitle} ({$scopeLabel})",
                'body' => $summaryText ?? $this->buildSummaryFromMetrics($metrics),
                'data_json' => [
                    'report_key' => $reportKey,
                    'scope_key' => $scopeKey,
                    'severity' => $severity,
                    'metrics' => $metrics,
                ],
            ]);

            $dispatched++;
        }

        return $dispatched;
    }

    /**
     * @param  array<string, string|int|float>  $metrics
     */
    private function buildSummaryFromMetrics(array $metrics): string
    {
        if ($metrics === []) {
            return 'Executive report is ready.';
        }

        $parts = [];
        foreach (array_slice($metrics, 0, 4, true) as $label => $value) {
            $parts[] = "{$label}: {$value}";
        }

        return implode(' | ', $parts);
    }
}
