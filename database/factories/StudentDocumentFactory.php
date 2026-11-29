<?php

declare(strict_types=1);

namespace Database\Factories;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\StudentDocument;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * @extends Factory<StudentDocument>
 */
class StudentDocumentFactory extends Factory
{
    protected $model = StudentDocument::class;

    public function definition(): array
    {
        $type = $this->faker->randomElement([
            'national_id',
            'military_service',
            'military_education',
            'birth_certificate',
            'high_school_certificate',
        ]);

        return [
            'institution_id' => Institution::query()->value('id') ?? 1,
            'student_id' => Student::query()->value('id') ?? 1,
            'document_type' => $type,
            'title' => ucwords(str_replace('_', ' ', $type)).' Document',
            'disk' => 'local',
            'file_path' => 'student-documents/1/1/'.$this->faker->uuid().'.pdf',
            'mime_type' => 'application/pdf',
            'file_size' => $this->faker->numberBetween(20480, 524288),
            'status' => $this->faker->randomElement(['pending', 'verified']),
        ];
    }
}
