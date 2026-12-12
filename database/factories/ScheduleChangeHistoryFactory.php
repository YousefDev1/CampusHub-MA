<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\ScheduleChangeHistory;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<ScheduleChangeHistory>
 */
class ScheduleChangeHistoryFactory extends Factory
{
    protected $model = ScheduleChangeHistory::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'class_session_id' => ClassSession::factory(),
            'changed_by' => User::factory(),
            'change_summary' => [
                'field' => 'starts_at',
                'old' => '09:00:00',
                'new' => '10:00:00',
            ],
            'created_at' => now(),
        ];
    }
}
