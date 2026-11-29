<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\ServicesSupport\Domain\Models\Conversation;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Conversation>
 */
class ConversationFactory extends Factory
{
    protected $model = Conversation::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;
        $titles = [
            'SGU Study Group',
            'Graduation Project Team',
            'Lab Section Discussion',
            'Academic Advising Channel',
            'Exam Prep Squad',
        ];

        return [
            'institution_id' => 1,
            'type' => 'group',
            'title' => $titles[$n % count($titles)]." #{$n}",
            'last_message_at' => now()->subMinutes(($n * 17) % 5000),
        ];
    }
}
