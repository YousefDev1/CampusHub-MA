<?php

declare(strict_types=1);

namespace App\Mail;

use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Mail\Mailable;
use Illuminate\Mail\Mailables\Content;
use Illuminate\Mail\Mailables\Envelope;
use Illuminate\Queue\SerializesModels;

class ExecutiveReportMail extends Mailable implements ShouldQueue
{
    use Queueable;
    use SerializesModels;

    /**
     * @param  array<string, string|int|float>  $metrics
     * @param  array<int, array{title: string, headers: array<int, string>, rows: array<int, array<int, string|int|float>>}>  $sections
     */
    public function __construct(
        public readonly string $reportTitle,
        public readonly string $institutionName,
        public readonly string $scopeLabel,
        public readonly array $metrics = [],
        public readonly array $sections = [],
        public readonly string $severity = 'info',
        public readonly ?string $summaryText = null,
        public readonly ?string $intendedRecipient = null,
    ) {
        $this->onQueue('notifications');
    }

    public function envelope(): Envelope
    {
        $prefix = match ($this->severity) {
            'critical' => '[CRITICAL] ',
            'warning' => '[ALERT] ',
            default => '',
        };

        return new Envelope(
            subject: "{$prefix}[{$this->institutionName}] {$this->reportTitle} — {$this->scopeLabel}",
        );
    }

    public function content(): Content
    {
        return new Content(
            view: 'emails.executive-report',
        );
    }
}
