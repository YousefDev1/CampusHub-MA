<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Shared\EventSourcing\DomainEvent;
use App\Shared\EventSourcing\EventRecorder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use LogicException;
use Tests\TestCase;

final class EventSourcingTest extends TestCase
{
    use RefreshDatabase;

    public function test_event_recorder_persists_immutable_versioned_events(): void
    {
        $recorder = app(EventRecorder::class);

        $first = $recorder->record(
            streamName: 'enrollment',
            streamId: '101',
            eventType: 'enrollment.created',
            message: 'Student #10 enrolled in Course CS101',
            payload: ['course_id' => 101, 'student_id' => 10],
        );

        $second = $recorder->record(
            streamName: 'enrollment',
            streamId: '101',
            eventType: 'enrollment.approved',
            message: 'Enrollment #101 was approved',
            payload: ['status' => 'approved'],
        );

        $this->assertNotNull($first);
        $this->assertNotNull($second);
        $this->assertSame(1, $first->version);
        $this->assertSame(2, $second->version);
        $this->assertSame('Student #10 enrolled in Course CS101', $first->message);

        $this->expectException(LogicException::class);
        $first->update(['message' => 'tampered']);
    }

    public function test_domain_events_cannot_be_deleted(): void
    {
        $event = app(EventRecorder::class)->record(
            streamName: 'system',
            streamId: 'boot',
            eventType: 'system.started',
            message: 'System started',
        );

        $this->assertNotNull($event);
        $this->expectException(LogicException::class);
        $event->delete();
    }

    public function test_mutating_http_request_is_recorded_with_redacted_secrets(): void
    {
        $this->postJson('/api/v1/auth/login', [
            'email' => 'nobody@example.com',
            'password' => 'SuperSecret123!',
        ]);

        $event = DomainEvent::query()
            ->where('stream_name', 'http_request')
            ->latest('id')
            ->first();

        $this->assertNotNull($event);
        $this->assertSame('[REDACTED]', $event->payload['input']['password'] ?? null);
        $this->assertStringContainsString('POST /api/v1/auth/login', $event->message);
    }
}
