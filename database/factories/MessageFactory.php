<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\ServicesSupport\Domain\Models\Message;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Message>
 */
class MessageFactory extends Factory
{
    protected $model = Message::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;
        $bodies = [
            'السلام عليكم، هل تم رفع محاضرة اليوم؟',
            'تم تحديث جدول السكاشن على البوابة.',
            'Can someone share the lab sheet for this week?',
            'بالتوفيق في الميدتيرم يا شباب.',
            'Please check the assignment deadline on the course page.',
            'شكراً جزيلاً يا دكتور.',
        ];

        return [
            'institution_id' => 1,
            'message_type' => 'text',
            'body' => $bodies[$n % count($bodies)],
            'created_at' => now()->subMinutes(($n * 7) % 10000),
        ];
    }
}
