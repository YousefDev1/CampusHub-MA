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

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'institution_id' => 1,
            'is_anonymous' => fake()->boolean(25),
            'category' => fake()->randomElement(['facilities', 'academic', 'financial', 'it_support']),
            'subject' => fake()->sentence(5),
            'description' => fake()->paragraph(2),
            'status' => fake()->randomElement(['open', 'under_review', 'resolved']),
        ];
    }
}
