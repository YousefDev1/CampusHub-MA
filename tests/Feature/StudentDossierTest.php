<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\StudentDocument;
use App\Modules\Identity\Domain\Models\StudentPersonalDetail;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\Http\Middleware\JwtAuthenticate;
use App\Shared\Http\Middleware\RequireRole;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;
use Tests\TestCase;

final class StudentDossierTest extends TestCase
{
    use RefreshDatabase;

    private function createStudentUser(): array
    {
        $institution = Institution::query()->create([
            'name' => 'Cairo Tech',
            'code' => 'CT-'.Str::random(4),
            'domain' => 'ct.edu',
            'status' => 'active',
        ]);

        $user = User::query()->create([
            'institution_id' => $institution->id,
            'name' => 'Omar Hassan',
            'email' => 'omar.'.Str::random(5).'@ct.edu',
            'password' => bcrypt('Secret123!'),
            'status' => 'active',
        ]);

        $student = Student::query()->create([
            'institution_id' => $institution->id,
            'user_id' => $user->id,
            'student_number' => 'STU-'.Str::random(6),
            'status' => 'active',
        ]);

        return [$user, $student];
    }

    public function test_student_cannot_access_personal_details_and_staff_can_manage_encrypted_details(): void
    {
        [$studentUser, $student] = $this->createStudentUser();

        $payload = [
            'national_id' => '29901011234567',
            'blood_type' => 'O+',
            'military_status' => 'exempted',
            'military_education_status' => 'passed',
            'military_education_batch' => 'Batch-2026-01',
            'military_education_grade' => 'Excellent',
            'military_education_certificate_number' => 'ME-99881',
            'emergency_contact_name' => 'Hassan Ali',
            'emergency_contact_phone' => '+201000000000',
        ];

        // Student must have zero access to personal details (read or write)
        $this->withoutMiddleware(JwtAuthenticate::class)
            ->actingAs($studentUser)
            ->getJson("/api/v1/students/{$student->public_id}/personal-details")
            ->assertForbidden();

        $this->withoutMiddleware(JwtAuthenticate::class)
            ->actingAs($studentUser)
            ->putJson("/api/v1/students/{$student->public_id}/personal-details", $payload)
            ->assertForbidden();

        // Student Affairs staff can upsert and read encrypted personal details
        $response = $this->withoutMiddleware([
            JwtAuthenticate::class,
            RequireRole::class,
        ])
            ->actingAs($studentUser)
            ->putJson("/api/v1/students/{$student->public_id}/personal-details", $payload);

        $response->assertOk()
            ->assertJsonPath('data.national_id', '29901011234567')
            ->assertJsonPath('data.military_status', 'exempted')
            ->assertJsonPath('data.military_education_status', 'passed')
            ->assertJsonPath('data.military_education_certificate_number', 'ME-99881');

        $this->withoutMiddleware([
            JwtAuthenticate::class,
            RequireRole::class,
        ])
            ->actingAs($studentUser)
            ->getJson("/api/v1/students/{$student->public_id}/personal-details")
            ->assertOk()
            ->assertJsonPath('data.national_id', '29901011234567');

        $raw = DB::table('student_personal_details')
            ->where('student_id', $student->id)
            ->value('national_id');

        $this->assertNotSame('29901011234567', $raw);
    }

    public function test_student_cannot_access_documents_and_staff_can_manage_archive(): void
    {
        $disk = (string) config('filesystems.default', 'local');
        Storage::fake($disk);
        [$studentUser, $student] = $this->createStudentUser();

        // Student has no access to documents
        $this->withoutMiddleware(JwtAuthenticate::class)
            ->actingAs($studentUser)
            ->getJson("/api/v1/students/{$student->public_id}/documents")
            ->assertForbidden();

        // Authorized staff (super_admin) can upload, list, download, and delete
        $file = UploadedFile::fake()->create('military_service.pdf', 250, 'application/pdf');

        $upload = $this->withoutMiddleware([
            JwtAuthenticate::class,
            RequireRole::class,
        ])
            ->actingAs($studentUser)
            ->post("/api/v1/students/{$student->public_id}/documents", [
                'document_type' => 'military_service',
                'title' => 'Military Exemption Certificate',
                'file' => $file,
            ]);

        $upload->assertCreated()
            ->assertJsonPath('data.document_type', 'military_service')
            ->assertJsonPath('data.status', 'verified');

        $docId = $upload->json('data.public_id');
        $doc = StudentDocument::query()->where('public_id', $docId)->firstOrFail();
        Storage::disk($doc->disk)->assertExists($doc->file_path);

        $this->withoutMiddleware([
            JwtAuthenticate::class,
            RequireRole::class,
        ])
            ->actingAs($studentUser)
            ->getJson("/api/v1/students/{$student->public_id}/documents")
            ->assertOk()
            ->assertJsonCount(1, 'data');

        $this->withoutMiddleware([
            JwtAuthenticate::class,
            RequireRole::class,
        ])
            ->actingAs($studentUser)
            ->get("/api/v1/students/{$student->public_id}/documents/{$docId}/download")
            ->assertOk();

        $this->withoutMiddleware([
            JwtAuthenticate::class,
            RequireRole::class,
        ])
            ->actingAs($studentUser)
            ->deleteJson("/api/v1/students/{$student->public_id}/documents/{$docId}")
            ->assertOk();

        Storage::disk($doc->disk)->assertMissing($doc->file_path);
        $this->assertSoftDeleted('student_documents', ['id' => $doc->id]);
    }

    public function test_factories_and_relationships_work_with_constraints(): void
    {
        [, $student] = $this->createStudentUser();

        $detail = StudentPersonalDetail::factory()->create([
            'institution_id' => $student->institution_id,
            'student_id' => $student->id,
        ]);

        $document = StudentDocument::factory()->create([
            'institution_id' => $student->institution_id,
            'student_id' => $student->id,
        ]);

        $this->assertSame($student->id, $detail->student->id);
        $this->assertSame($student->id, $document->student->id);
    }
}
