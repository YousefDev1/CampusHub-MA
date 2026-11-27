<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventRegistration;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\FinancialHold;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookCopy;
use App\Modules\Library\Domain\Models\BookLoan;
use App\Shared\Infrastructure\Models\OutboxEvent;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Event as EventFacade;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;
use Tests\TestCase;

class ScheduledCommandsTest extends TestCase
{
    use RefreshDatabase;

    private Institution $institution;

    private User $student;

    protected function setUp(): void
    {
        parent::setUp();

        $this->institution = Institution::create([
            'name' => 'Cairo University',
            'code' => 'CU',
            'status' => 'active',
        ]);

        $this->student = User::create([
            'institution_id' => $this->institution->id,
            'name' => 'Ahmed Ali',
            'email' => 'ahmed@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
    }

    public function test_outbox_relay_publishes_pending_events(): void
    {
        EventFacade::fake();

        OutboxEvent::create([
            'event_id' => (string) Str::ulid(),
            'aggregate_type' => 'announcement',
            'aggregate_id' => (string) Str::ulid(),
            'event_type' => 'announcement.published',
            'payload' => ['title' => 'Hello'],
            'available_at' => now()->subMinute(),
        ]);

        $this->artisan('outbox:relay')->assertSuccessful();

        $this->assertNotNull(OutboxEvent::first()->published_at);
    }

    public function test_housekeeping_prune_commands_remove_only_expired_records(): void
    {
        // JWT blacklist
        DB::table('jwt_revoked_tokens')->insert([
            ['jti' => (string) Str::ulid(), 'reason' => 'logout', 'expires_at' => now()->subHour()],
            ['jti' => (string) Str::ulid(), 'reason' => 'logout', 'expires_at' => now()->addHour()],
        ]);

        // Refresh tokens
        DB::table('refresh_tokens')->insert([
            [
                'user_id' => $this->student->id,
                'family_id' => (string) Str::ulid(),
                'jti' => (string) Str::ulid(),
                'token_hash' => hash('sha256', 'expired'),
                'expires_at' => now()->subDay(),
                'revoked_at' => null,
            ],
            [
                'user_id' => $this->student->id,
                'family_id' => (string) Str::ulid(),
                'jti' => (string) Str::ulid(),
                'token_hash' => hash('sha256', 'old-revoked'),
                'expires_at' => now()->addDays(10),
                'revoked_at' => now()->subDays(45),
            ],
            [
                'user_id' => $this->student->id,
                'family_id' => (string) Str::ulid(),
                'jti' => (string) Str::ulid(),
                'token_hash' => hash('sha256', 'active'),
                'expires_at' => now()->addDays(10),
                'revoked_at' => null,
            ],
        ]);

        // Idempotency keys
        DB::table('idempotency_keys')->insert([
            [
                'key_hash' => hash('sha256', 'old-key'),
                'request_fingerprint' => hash('sha256', 'fp1'),
                'response_status' => 200,
                'response_body' => json_encode(['ok' => true]),
                'expires_at' => now()->subMinute(),
            ],
            [
                'key_hash' => hash('sha256', 'fresh-key'),
                'request_fingerprint' => hash('sha256', 'fp2'),
                'response_status' => 200,
                'response_body' => json_encode(['ok' => true]),
                'expires_at' => now()->addHour(),
            ],
        ]);

        // Audit logs
        DB::table('audit_logs')->insert([
            [
                'public_id' => (string) Str::ulid(),
                'institution_id' => $this->institution->id,
                'actor_id' => $this->student->id,
                'action' => 'old.action',
                'subject_type' => 'User',
                'subject_id' => '1',
                'created_at' => now()->subDays(200),
            ],
            [
                'public_id' => (string) Str::ulid(),
                'institution_id' => $this->institution->id,
                'actor_id' => $this->student->id,
                'action' => 'recent.action',
                'subject_type' => 'User',
                'subject_id' => '1',
                'created_at' => now()->subDays(10),
            ],
        ]);

        $this->artisan('tokens:prune-blacklist')->assertSuccessful();
        $this->artisan('tokens:prune-refresh')->assertSuccessful();
        $this->artisan('idempotency:prune')->assertSuccessful();
        $this->artisan('audit:prune')->assertSuccessful();

        $this->assertDatabaseCount('jwt_revoked_tokens', 1);
        $this->assertDatabaseCount('refresh_tokens', 1);
        $this->assertDatabaseCount('idempotency_keys', 1);
        $this->assertDatabaseCount('audit_logs', 1);
    }

    public function test_library_check_overdue_loans_marks_overdue_and_notifies_once(): void
    {
        $book = Book::create([
            'institution_id' => $this->institution->id,
            'title' => 'Clean Code',
            'total_copies' => 2,
            'available_copies' => 0,
        ]);
        $copy1 = BookCopy::create(['book_id' => $book->id, 'barcode' => 'BC-1', 'status' => 'loaned']);
        $copy2 = BookCopy::create(['book_id' => $book->id, 'barcode' => 'BC-2', 'status' => 'loaned']);

        $overdueLoan = BookLoan::create([
            'institution_id' => $this->institution->id,
            'book_copy_id' => $copy1->id,
            'user_id' => $this->student->id,
            'borrowed_at' => now()->subDays(14),
            'due_at' => now()->subDay(),
            'status' => 'active',
        ]);

        $activeLoan = BookLoan::create([
            'institution_id' => $this->institution->id,
            'book_copy_id' => $copy2->id,
            'user_id' => $this->student->id,
            'borrowed_at' => now(),
            'due_at' => now()->addDays(7),
            'status' => 'active',
        ]);

        $this->artisan('library:check-overdue-loans')->assertSuccessful();
        // Run twice to confirm idempotency
        $this->artisan('library:check-overdue-loans')->assertSuccessful();

        $this->assertSame('overdue', $overdueLoan->fresh()->status);
        $this->assertSame('active', $activeLoan->fresh()->status);
        $this->assertSame(1, Notification::where('type', 'library.loan.overdue')->count());
        $this->assertSame(1, OutboxEvent::where('event_type', 'library.loan.overdue')->count());
    }

    public function test_announcements_publish_scheduled_publishes_due_announcements(): void
    {
        $due = Announcement::create([
            'institution_id' => $this->institution->id,
            'author_id' => $this->student->id,
            'title' => 'Due Announcement',
            'body' => 'Body',
            'priority' => 'high',
            'status' => 'scheduled',
            'published_at' => now()->subMinute(),
        ]);

        $future = Announcement::create([
            'institution_id' => $this->institution->id,
            'author_id' => $this->student->id,
            'title' => 'Future Announcement',
            'body' => 'Body',
            'priority' => 'normal',
            'status' => 'scheduled',
            'published_at' => now()->addHour(),
        ]);

        $this->artisan('announcements:publish-scheduled')->assertSuccessful();

        $this->assertSame('published', $due->fresh()->status);
        $this->assertSame('scheduled', $future->fresh()->status);
        $this->assertSame(1, OutboxEvent::where('event_type', 'announcement.published')->count());
    }

    public function test_finance_apply_overdue_holds_creates_single_hold_and_notifies(): void
    {
        $feeType = FeeType::create([
            'institution_id' => $this->institution->id,
            'code' => 'TUITION',
            'name' => 'Tuition Fee',
            'default_amount' => '2000.00',
        ]);

        $overdue = StudentFeeAssessment::create([
            'institution_id' => $this->institution->id,
            'student_id' => $this->student->id,
            'fee_type_id' => $feeType->id,
            'total_amount' => '2000.00',
            'paid_amount' => '0.00',
            'currency' => 'EGP',
            'status' => 'unpaid',
            'due_date' => now()->subDays(3)->toDateString(),
        ]);

        $notDue = StudentFeeAssessment::create([
            'institution_id' => $this->institution->id,
            'student_id' => $this->student->id,
            'fee_type_id' => $feeType->id,
            'total_amount' => '500.00',
            'paid_amount' => '0.00',
            'currency' => 'EGP',
            'status' => 'unpaid',
            'due_date' => now()->addDays(10)->toDateString(),
        ]);

        $this->artisan('finance:apply-overdue-holds')->assertSuccessful();
        $this->artisan('finance:apply-overdue-holds')->assertSuccessful();

        $this->assertSame('overdue', $overdue->fresh()->status);
        $this->assertSame('unpaid', $notDue->fresh()->status);
        $this->assertSame(1, FinancialHold::where('student_id', $this->student->id)->where('is_active', true)->count());
        $this->assertSame(1, Notification::where('type', 'finance.hold.applied')->count());
    }

    public function test_events_send_reminders_notifies_registered_users_once(): void
    {
        $upcoming = Event::create([
            'institution_id' => $this->institution->id,
            'title' => 'AI Symposium',
            'location' => 'Main Hall',
            'capacity' => 100,
            'registered_count' => 1,
            'starts_at' => now()->addHours(6),
            'ends_at' => now()->addHours(8),
            'status' => 'published',
        ]);

        EventRegistration::create([
            'institution_id' => $this->institution->id,
            'event_id' => $upcoming->id,
            'user_id' => $this->student->id,
            'status' => 'registered',
        ]);

        $this->artisan('events:send-reminders')->assertSuccessful();
        $this->artisan('events:send-reminders')->assertSuccessful();

        $this->assertSame(1, Notification::where('type', 'event.reminder')->count());
    }

    public function test_db_backup_writes_compressed_archive_to_disk(): void
    {
        Storage::fake('local');

        $this->artisan('db:backup', ['--disk' => 'local'])->assertSuccessful();

        $files = Storage::disk('local')->files('backups');
        $this->assertCount(1, $files);
        $this->assertStringEndsWith('.sql.gz', $files[0]);
    }
}
