<?php

declare(strict_types=1);

namespace App\Mail;

use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Mail\Mailable;
use Illuminate\Mail\Mailables\Content;
use Illuminate\Mail\Mailables\Envelope;
use Illuminate\Queue\SerializesModels;

class UserNotificationMail extends Mailable implements ShouldQueue
{
    use Queueable;
    use SerializesModels;

    /**
     * @param  array<string, mixed>  $data
     */
    public function __construct(
        public readonly string $recipientName,
        public readonly string $notificationTitle,
        public readonly string $notificationBody,
        public readonly string $notificationType = 'general',
        public readonly array $data = [],
        public readonly string $institutionName = 'Campus Hub',
    ) {}

    public function envelope(): Envelope
    {
        return new Envelope(
            subject: "[{$this->institutionName}] {$this->notificationTitle}",
        );
    }

    public function content(): Content
    {
        return new Content(
            view: 'emails.user-notification',
        );
    }
}
