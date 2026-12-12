<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\AcademicOperations\Domain\Models\Submission;
use App\Modules\AcademicOperations\Domain\Models\SubmissionAttachment;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<SubmissionAttachment>
 */
class SubmissionAttachmentFactory extends Factory
{
    protected $model = SubmissionAttachment::class;

    /**
     * @return array<string, mixed>
     */
    public function definition(): array
    {
        return [
            'submission_id' => Submission::factory(),
            'media_file_id' => 1,
        ];
    }
}
