<?php

declare(strict_types=1);

namespace App\Console\Commands;

use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventRegistration;
use App\Modules\Communications\Domain\Models\Notification;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;

class SendEventRemindersCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'events:send-reminders {--hours=24 : Lookahead window in hours}';

    /**
     * The console command description.
     */
    protected $description = 'Send reminder notifications to users registered for upcoming events';

    public function handle(): int
    {
        $hours = max(1, (int) $this->option('hours'));
        $windowStart = now();
        $windowEnd = now()->addHours($hours);
        $sentCount = 0;

        Event::query()
            ->withoutGlobalScope('institution')
            ->where('status', 'published')
            ->whereBetween('starts_at', [$windowStart, $windowEnd])
            ->orderBy('id')
            ->chunkById(100, function (Collection $events) use (&$sentCount): void {
                foreach ($events as $event) {
                    EventRegistration::query()
                        ->withoutGlobalScope('institution')
                        ->where('event_id', $event->id)
                        ->where('status', 'registered')
                        ->orderBy('id')
                        ->chunkById(200, function (Collection $registrations) use ($event, &$sentCount): void {
                            foreach ($registrations as $registration) {
                                $alreadySent = Notification::query()
                                    ->withoutGlobalScope('institution')
                                    ->where('user_id', $registration->user_id)
                                    ->where('type', 'event.reminder')
                                    ->where('data_json->event_id', $event->id)
                                    ->exists();

                                if ($alreadySent) {
                                    continue;
                                }

                                Notification::query()->create([
                                    'institution_id' => $event->institution_id,
                                    'user_id' => $registration->user_id,
                                    'type' => 'event.reminder',
                                    'title' => "Upcoming Event: {$event->title}",
                                    'body' => "Reminder: \"{$event->title}\" starts at {$event->starts_at?->format('Y-m-d H:i')}.",
                                    'data_json' => [
                                        'event_id' => $event->id,
                                        'event_public_id' => $event->public_id,
                                        'starts_at' => $event->starts_at?->toIso8601String(),
                                        'location' => $event->location,
                                    ],
                                ]);

                                $sentCount++;
                            }
                        });
                }
            });

        $this->info("Sent {$sentCount} event reminder notification(s).");

        return self::SUCCESS;
    }
}
