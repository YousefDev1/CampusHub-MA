<?php

declare(strict_types=1);

namespace App\Console\Commands;

use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Library\Domain\Models\BookLoan;
use App\Shared\Outbox\OutboxPublisher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class CheckOverdueBookLoansCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'library:check-overdue-loans';

    /**
     * The console command description.
     */
    protected $description = 'Mark active past-due book loans as overdue and notify students';

    public function __construct(
        private readonly OutboxPublisher $outboxPublisher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $markedCount = 0;

        BookLoan::query()
            ->withoutGlobalScope('institution')
            ->with(['bookCopy.book'])
            ->where('status', 'active')
            ->whereNull('returned_at')
            ->where('due_at', '<', now())
            ->orderBy('id')
            ->chunkById(200, function (Collection $loans) use (&$markedCount): void {
                foreach ($loans as $loan) {
                    $updated = DB::transaction(function () use ($loan): bool {
                        $locked = BookLoan::query()
                            ->withoutGlobalScope('institution')
                            ->whereKey($loan->id)
                            ->where('status', 'active')
                            ->whereNull('returned_at')
                            ->lockForUpdate()
                            ->first();

                        if ($locked === null) {
                            return false;
                        }

                        $locked->update(['status' => 'overdue']);

                        $bookTitle = $loan->bookCopy?->book?->title ?? 'Library Book';

                        Notification::query()->create([
                            'institution_id' => $locked->institution_id,
                            'user_id' => $locked->user_id,
                            'type' => 'library.loan.overdue',
                            'title' => 'Overdue Library Book',
                            'body' => "Your loan for \"{$bookTitle}\" is past its due date. Please return it as soon as possible.",
                            'data_json' => [
                                'loan_public_id' => $locked->public_id,
                                'due_at' => $locked->due_at?->toIso8601String(),
                            ],
                        ]);

                        $this->outboxPublisher->record(
                            aggregateType: 'book_loan',
                            aggregateId: (string) $locked->public_id,
                            eventType: 'library.loan.overdue',
                            payload: [
                                'loan_id' => $locked->id,
                                'public_id' => $locked->public_id,
                                'institution_id' => $locked->institution_id,
                                'user_id' => $locked->user_id,
                                'due_at' => $locked->due_at?->toIso8601String(),
                            ],
                        );

                        return true;
                    });

                    if ($updated) {
                        $markedCount++;
                    }
                }
            });

        $this->info("Marked {$markedCount} library loan(s) as overdue.");

        return self::SUCCESS;
    }
}
