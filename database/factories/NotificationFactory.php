<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Communications\Domain\Models\Notification;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Notification>
 */
class NotificationFactory extends Factory
{
    protected $model = Notification::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;
        $types = ['announcement.published', 'grade.posted', 'finance.invoice', 'event.reminder'];

        return [
            'institution_id' => 1,
            'type' => $types[$n % count($types)],
            'title' => "SGU Notification #{$n}",
            'body' => "Automated SGU portal notification #{$n} for your account.",
            'data_json' => ['source' => 'sgu_seeder', 'seq' => $n],
            'read_at' => $n % 3 === 0 ? now()->subHours(($n % 48) + 1) : null,
            'created_at' => now()->subDays($n % 20),
        ];
    }
}
