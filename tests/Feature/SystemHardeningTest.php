<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\EventSourcing\DomainEvent;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use Tests\TestCase;

final class SystemHardeningTest extends TestCase
{
    use RefreshDatabase;

    public function test_user_model_records_created_and_updated_domain_events_without_password(): void
    {
        $institution = Institution::query()->create([
            'name' => 'Test University',
            'code' => 'TU-'.Str::random(4),
            'domain' => 'tu.edu',
            'status' => 'active',
        ]);

        $user = User::query()->create([
            'institution_id' => $institution->id,
            'name' => 'Ahmed Ali',
            'email' => 'ahmed.'.Str::random(5).'@tu.edu',
            'password' => bcrypt('SecretPass123!'),
            'status' => 'active',
        ]);

        $createdEvent = DomainEvent::query()
            ->where('stream_name', 'user')
            ->where('stream_id', (string) $user->id)
            ->where('event_type', 'user.created')
            ->first();

        $this->assertNotNull($createdEvent);
        $this->assertArrayNotHasKey('password', $createdEvent->payload['attributes'] ?? []);

        $user->update(['name' => 'Ahmed Mohamed']);

        $updatedEvent = DomainEvent::query()
            ->where('stream_name', 'user')
            ->where('stream_id', (string) $user->id)
            ->where('event_type', 'user.updated')
            ->first();

        $this->assertNotNull($updatedEvent);
        $this->assertSame('Ahmed Ali', $updatedEvent->payload['old']['name'] ?? null);
        $this->assertSame('Ahmed Mohamed', $updatedEvent->payload['new']['name'] ?? null);
    }

    public function test_prune_system_logs_command_removes_old_records_and_keeps_recent_ones(): void
    {
        DB::table('domain_events')->insert([
            [
                'event_id' => (string) Str::ulid(),
                'stream_name' => 'system',
                'stream_id' => 'old',
                'event_type' => 'system.old',
                'version' => 1,
                'message' => 'Old event',
                'payload' => json_encode([]),
                'occurred_at' => now()->subDays(200),
            ],
            [
                'event_id' => (string) Str::ulid(),
                'stream_name' => 'system',
                'stream_id' => 'recent',
                'event_type' => 'system.recent',
                'version' => 1,
                'message' => 'Recent event',
                'payload' => json_encode([]),
                'occurred_at' => now()->subDays(10),
            ],
        ]);

        $this->artisan('system:prune-logs', ['--days' => 180])
            ->assertExitCode(0);

        $this->assertDatabaseMissing('domain_events', ['event_type' => 'system.old']);
        $this->assertDatabaseHas('domain_events', ['event_type' => 'system.recent']);
    }
}
