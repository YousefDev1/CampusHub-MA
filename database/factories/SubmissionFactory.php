<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Domain\Models\Submission;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<Submission>
 */
class SubmissionFactory extends Factory
{
    protected $model = Submission::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'public_id' => (string) Str::ulid(),
            'institution_id' => 1,
            'assignment_id' => Assignment::factory(),
            'student_id' => 1,
            'score' => null,
            'status' => 'submitted',
            'feedback' => null,
            'graded_by' => null,
            'graded_at' => null,
            'submitted_at' => now(),
        ];
    }

    public function graded(float $score = 90.00): static
    {
        return $this->state(fn (): array => [
            'score' => $score,
            'status' => 'graded',
            'feedback' => 'Well done.',
            'graded_by' => User::factory(),
            'graded_at' => now(),
        ]);
    }

    public function forInstitution(int $institutionId): static
    {
        return $this->state(fn (): array => ['institution_id' => $institutionId]);
    }
}
