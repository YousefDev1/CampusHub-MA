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

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'institution_id' => 1,
            'type' => 'group',
            'title' => fake()->randomElement([
                'SGU Study Group',
                'Graduation Project Team',
                'Lab Section Discussion',
                'Academic Advising Channel',
                'Exam Prep Squad',
            ]) . ' #' . fake()->numberBetween(1, 999),
            'last_message_at' => now()->subMinutes(fake()->numberBetween(1, 5000)),
        ];
    }
}
