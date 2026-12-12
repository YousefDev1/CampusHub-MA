<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Domain\Models\MessageReceipt;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<MessageReceipt>
 */
class MessageReceiptFactory extends Factory
{
    protected $model = MessageReceipt::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'message_id' => Message::factory(),
            'user_id' => User::factory(),
            'delivered_at' => now(),
            'read_at' => now(),
        ];
    }

    public function unread(): static
    {
        return $this->state(fn (): array => ['read_at' => null]);
    }
}
