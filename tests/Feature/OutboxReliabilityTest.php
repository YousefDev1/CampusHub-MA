<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Shared\Infrastructure\Models\EventDelivery;
use App\Shared\Infrastructure\Models\OutboxEvent;
use App\Shared\Outbox\EventDeliveryDispatcher;
use App\Shared\Outbox\IdempotentEventConsumer;
use App\Shared\Outbox\OutboxPublisher;
use App\Shared\Outbox\PublishOutboxEventsJob;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Event;
use RuntimeException;
use Tests\TestCase;

final class OutboxReliabilityTest extends TestCase
{
    use RefreshDatabase;

    public function test_successful_events_remain_published_when_subsequent_event_fails(): void
    {
        $publisher = app(OutboxPublisher::class);
        $first = $publisher->record('order', '1', 'test.outbox.ok', ['id' => 1]);
        $second = $publisher->record('order', '2', 'test.outbox.fail', ['id' => 2]);

        Event::listen('test.outbox.ok', static fn () => null);
        Event::listen('test.outbox.fail', static function (): void {
            throw new RuntimeException('Simulated listener failure');
        });

        (new PublishOutboxEventsJob(batchSize: 10, maxAttempts: 3))->handle();

        $first->refresh();
        $second->refresh();

        $this->assertNotNull($first->published_at);
        $this->assertNull($second->published_at);
        $this->assertSame(1, $second->attempts);
        $this->assertNull($second->failed_at);
        $this->assertTrue($second->available_at->isFuture());
    }

    public function test_retry_exhaustion_marks_event_as_failed(): void
    {
        $event = app(OutboxPublisher::class)->record('order', '3', 'test.outbox.exhaust', ['id' => 3]);
        $event->update(['attempts' => 2]);

        Event::listen('test.outbox.exhaust', static function (): void {
            throw new RuntimeException('Permanent failure');
        });

        (new PublishOutboxEventsJob(batchSize: 10, maxAttempts: 3))->handle();

        $event->refresh();
        $this->assertSame(3, $event->attempts);
        $this->assertNotNull($event->failed_at);
        $this->assertSame('Permanent failure', $event->last_error);
    }

    public function test_outbox_record_rolls_back_with_outer_transaction(): void
    {
        try {
            DB::transaction(function (): void {
                app(OutboxPublisher::class)->record('order', '4', 'test.outbox.rollback', ['id' => 4]);
                throw new RuntimeException('Rollback outer transaction');
            });
        } catch (RuntimeException) {
            // expected
        }

        $this->assertDatabaseMissing('outbox_events', [
            'aggregate_type' => 'order',
            'aggregate_id' => '4',
        ]);
    }

    public function test_idempotent_consumer_prevents_duplicate_side_effects(): void
    {
        $consumer = app(IdempotentEventConsumer::class);
        $executions = 0;

        $firstRun = $consumer->runOnce('01JTESTEVENTID000000000001', 'email.welcome', function () use (&$executions): void {
            $executions++;
        });

        $secondRun = $consumer->runOnce('01JTESTEVENTID000000000001', 'email.welcome', function () use (&$executions): void {
            $executions++;
        });

        $this->assertTrue($firstRun);
        $this->assertFalse($secondRun);
        $this->assertSame(1, $executions);
    }

    public function test_concurrent_relay_does_not_republish_already_published_events(): void
    {
        app(OutboxPublisher::class)->record('order', '5', 'test.outbox.concurrent', ['id' => 5]);

        $count = 0;
        Event::listen('test.outbox.concurrent', static function () use (&$count): void {
            $count++;
        });

        (new PublishOutboxEventsJob(batchSize: 10, maxAttempts: 3))->handle();
        (new PublishOutboxEventsJob(batchSize: 10, maxAttempts: 3))->handle();

        $this->assertSame(1, $count);
    }

    public function test_large_event_backlog_is_drained_across_batches(): void
    {
        $publisher = app(OutboxPublisher::class);
        for ($i = 1; $i <= 150; $i++) {
            $publisher->record('order', (string) $i, 'test.outbox.backlog', ['id' => $i]);
        }

        $processed = 0;
        Event::listen('test.outbox.backlog', static function () use (&$processed): void {
            $processed++;
        });

        (new PublishOutboxEventsJob(batchSize: 100, maxAttempts: 3))->handle();
        $this->assertSame(100, $processed);

        (new PublishOutboxEventsJob(batchSize: 100, maxAttempts: 3))->handle();
        $this->assertSame(150, $processed);
        $this->assertSame(0, OutboxEvent::query()->whereNull('published_at')->count());
    }

    public function test_atomic_handoff_isolates_consumer_failures_and_prevents_duplicates(): void
    {
        $event = app(OutboxPublisher::class)->record('order', '99', 'test.atomic.handoff', ['id' => 99]);
        $dispatcher = app(EventDeliveryDispatcher::class);

        $dispatcher->handoff($event, ['email.receipt', 'push.receipt']);
        $dispatcher->handoff($event, ['email.receipt', 'push.receipt']);

        $event->refresh();
        $this->assertNotNull($event->published_at);
        $this->assertSame(2, EventDelivery::query()->where('event_id', $event->event_id)->count());

        $emailDelivery = EventDelivery::query()
            ->where('event_id', $event->event_id)
            ->where('consumer', 'email.receipt')
            ->firstOrFail();

        $pushDelivery = EventDelivery::query()
            ->where('event_id', $event->event_id)
            ->where('consumer', 'push.receipt')
            ->firstOrFail();

        $dispatcher->processDelivery($emailDelivery->id, static function (): void {
            throw new RuntimeException('SMTP timeout');
        }, maxAttempts: 3);

        $dispatcher->processDelivery($pushDelivery->id, static fn () => null, maxAttempts: 3);

        $emailDelivery->refresh();
        $pushDelivery->refresh();

        $this->assertSame('pending', $emailDelivery->status);
        $this->assertSame(1, $emailDelivery->attempts);
        $this->assertTrue($emailDelivery->available_at->isFuture());

        $this->assertSame('processed', $pushDelivery->status);
        $this->assertNotNull($pushDelivery->processed_at);
    }

    public function test_crash_recovery_allows_next_worker_to_process_pending_delivery(): void
    {
        $event = app(OutboxPublisher::class)->record('order', '100', 'test.crash.recovery', ['id' => 100]);
        $dispatcher = app(EventDeliveryDispatcher::class);
        $dispatcher->handoff($event, ['webhook.notify']);

        $delivery = EventDelivery::query()
            ->where('event_id', $event->event_id)
            ->where('consumer', 'webhook.notify')
            ->firstOrFail();

        // Simulate worker crash before completion (exception rolls back transaction, status stays pending)
        $dispatcher->processDelivery($delivery->id, static function (): void {
            throw new RuntimeException('Worker process crashed mid-execution');
        }, maxAttempts: 3);

        $delivery->refresh();
        $this->assertSame('pending', $delivery->status);

        // Fast-forward backoff so next worker picks it up immediately
        $delivery->update(['available_at' => now()->subSecond()]);

        $recovered = false;
        $dispatcher->processDelivery($delivery->id, static function () use (&$recovered): void {
            $recovered = true;
        }, maxAttempts: 3);

        $delivery->refresh();
        $this->assertTrue($recovered);
        $this->assertSame('processed', $delivery->status);
        $this->assertNotNull($delivery->processed_at);
    }

    public function test_concurrent_workers_do_not_execute_same_delivery_twice(): void
    {
        $event = app(OutboxPublisher::class)->record('order', '101', 'test.concurrent.delivery', ['id' => 101]);
        $dispatcher = app(EventDeliveryDispatcher::class);
        $dispatcher->handoff($event, ['billing.sync']);

        $delivery = EventDelivery::query()
            ->where('event_id', $event->event_id)
            ->where('consumer', 'billing.sync')
            ->firstOrFail();

        $executions = 0;

        $dispatcher->processDelivery($delivery->id, static function () use (&$executions): void {
            $executions++;
        });

        // Second worker attempts to process the same delivery
        $dispatcher->processDelivery($delivery->id, static function () use (&$executions): void {
            $executions++;
        });

        $this->assertSame(1, $executions);
    }

    public function test_outbox_health_command_reports_healthy_and_unhealthy_states(): void
    {
        $this->artisan('outbox:health', ['--max-pending' => 10, '--max-failed' => 0])
            ->assertExitCode(0);

        $event = app(OutboxPublisher::class)->record('order', '200', 'test.health.fail', ['id' => 200]);
        $event->update(['failed_at' => now(), 'attempts' => 5]);

        $this->artisan('outbox:health', ['--max-pending' => 10, '--max-failed' => 0])
            ->assertExitCode(1);
    }

    public function test_fcm_push_service_deduplicates_notification_by_operation_key(): void
    {
        $institution = \App\Modules\Identity\Domain\Models\Institution::query()->create([
            'name' => 'Test University',
            'code' => 'TESTU',
            'status' => 'active',
        ]);

        $user = \App\Modules\Identity\Domain\Models\User::query()->create([
            'institution_id' => $institution->id,
            'name' => 'Test Student',
            'email' => 'student-idemp@example.com',
            'password' => 'Secret123!',
            'status' => 'active',
        ]);

        $service = app(\App\Modules\Communications\Application\Services\FcmPushService::class);
        $opKey = hash('sha256', 'event:123|user:'.$user->id.'|grade.published');

        $first = $service->notifyUser($institution->id, $user->id, 'grade.published', 'Grade', 'Body', [], true, $opKey);
        $second = $service->notifyUser($institution->id, $user->id, 'grade.published', 'Grade', 'Body', [], true, $opKey);

        $this->assertNotNull($first);
        $this->assertNotNull($second);
        $this->assertSame($first->id, $second->id);
        $this->assertSame(1, \App\Modules\Communications\Domain\Models\Notification::query()->where('operation_key', $opKey)->count());
    }
}
