<?php

declare(strict_types=1);

namespace Tests\Feature\MobileParity;

use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookCopy;
use App\Modules\Library\Domain\Models\BookLoan;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

final class CommsAndLibraryParityTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private Institution $institution;
    private User $user;
    private string $token;

    protected function setUp(): void
    {
        parent::setUp();
        $this->institution = Institution::create([
            'name' => 'State University',
            'code' => 'SGU',
            'slug' => 'sgu',
            'is_active' => true,
        ]);

        $this->user = User::create([
            'institution_id' => $this->institution->id,
            'name' => 'Comms Tester',
            'email' => 'comms@example.com',
            'password' => Hash::make('secret123'),
            'status' => 'active',
        ]);

        $jwtService = app(JwtTokenService::class);
        $pair = $jwtService->issueTokenPair($this->user, null, '127.0.0.1', 'UnitTester');
        $this->token = $pair['access_token'];
    }

    public function test_can_read_and_pin_announcements(): void
    {
        $this->grantRole($this->user, 'student_affairs_staff');
        $announcement = Announcement::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'author_id' => $this->user->id,
            'title' => 'Important Semester Start',
            'body' => 'Welcome all students to the new semester.',
            'priority' => 'high',
            'status' => 'published',
            'published_at' => now(),
        ]);

        $readRes = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->postJson("/api/v1/announcements/{$announcement->public_id}/read");
        $readRes->assertStatus(200);

        $pinRes = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->postJson("/api/v1/announcements/{$announcement->public_id}/pin");
        $pinRes->assertStatus(200)
            ->assertJsonPath('data.is_pinned', true);
    }

    public function test_can_checkin_and_feedback_event(): void
    {
        $event = Event::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'title' => 'AI Hackathon 2026',
            'starts_at' => now()->addDays(5),
            'ends_at' => now()->addDays(6),
            'capacity' => 200,
            'registered_count' => 0,
        ]);

        $feedbackRes = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->postJson("/api/v1/events/{$event->public_id}/feedback", [
                'rating' => 5,
                'comment' => 'Brilliant hackathon schedule!',
            ]);
        $feedbackRes->assertStatus(200)
            ->assertJsonPath('data.rating', 5);
    }

    public function test_can_mark_all_notifications_read(): void
    {
        Notification::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'user_id' => $this->user->id,
            'type' => 'academic',
            'title' => 'Grade Posted',
            'body' => 'Your grade for CS201 is published.',
            'read_at' => null,
        ]);

        $res = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->postJson('/api/v1/notifications/read-all');

        $res->assertStatus(200)
            ->assertJsonPath('data.updated_count', 1);

        $this->assertDatabaseMissing('notifications', [
            'user_id' => $this->user->id,
            'read_at' => null,
        ]);
    }

    public function test_can_reserve_and_return_library_books(): void
    {
        $book = Book::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'isbn' => '9780131103627',
            'title' => 'The C Programming Language',
        ]);

        $copy = BookCopy::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'book_id' => $book->id,
            'barcode' => 'C-PROG-001',
            'status' => 'borrowed',
        ]);

        $loan = BookLoan::create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $this->institution->id,
            'book_copy_id' => $copy->id,
            'user_id' => $this->user->id,
            'borrowed_at' => now()->subDays(5),
            'due_at' => now()->addDays(9),
            'status' => 'borrowed',
        ]);

        $returnRes = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->postJson("/api/v1/library/loans/{$loan->public_id}/return");
        $returnRes->assertStatus(200);

        $this->assertSame('available', $copy->fresh()->status);
        $this->assertSame('returned', $loan->fresh()->status);

        $reserveRes = $this->withHeader('Authorization', 'Bearer '.$this->token)
            ->postJson('/api/v1/library/reservations', [
                'book_id' => $book->public_id,
            ]);
        $reserveRes->assertStatus(201)
            ->assertJsonPath('data.status', 'reserved');
    }
}
