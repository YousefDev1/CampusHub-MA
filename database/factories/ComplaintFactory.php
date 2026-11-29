<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\ServicesSupport\Domain\Models\Complaint;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<Complaint>
 */
class ComplaintFactory extends Factory
{
    protected $model = Complaint::class;

    protected static int $seq = 1;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        $n = static::$seq++;
        $categories = ['facilities', 'academic', 'financial', 'it_support'];
        $statuses = ['open', 'under_review', 'resolved'];

        return [
            'institution_id' => 1,
            'is_anonymous' => $n % 4 === 0,
            'category' => $categories[$n % count($categories)],
            'subject' => "SGU Campus Feedback #{$n}",
            'description' => "Student complaint or facility feedback #{$n} submitted for review.",
            'status' => $statuses[$n % count($statuses)],
        ];
    }
}
