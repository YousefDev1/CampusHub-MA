<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<SupportTicket>
 */
class SupportTicketFactory extends Factory
{
    protected $model = SupportTicket::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;
        $categories = ['it_support', 'academic', 'registration', 'lms'];
        $priorities = ['low', 'medium', 'high'];
        $statuses = ['open', 'in_progress', 'resolved', 'closed'];

        return [
            'institution_id' => 1,
            'category' => $categories[$n % count($categories)],
            'subject' => "SGU Support Request #{$n}",
            'description' => "Detailed student support inquiry #{$n} regarding portal access or course registration.",
            'priority' => $priorities[$n % count($priorities)],
            'status' => $statuses[$n % count($statuses)],
        ];
    }
}
