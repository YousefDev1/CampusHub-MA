<?php

declare(strict_types=1);

namespace Tests\Feature;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\StudentDocument;
use App\Modules\Identity\Domain\Models\User;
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

    public function test_student_can_upsert_and_read_encrypted_personal_details(): void
    {
        [$user, $student] = $this->createStudentUser();

        $response = $this->withoutMiddleware(\App\Shared\Http\Middleware\JwtAuthenticate::class)
            ->actingAs($user)
            ->putJson('/api/v1/me/personal-details', [
                'national_id' => '29901011234567',
                'blood_type' => 'O+',
                'military_status' => 'exempted',
                'military_education_status' => 'passed',
                'military_education_batch' => 'Batch-2026-01',
                'military_education_grade' => 'Excellent',
                'military_education_certificate_number' => 'ME-99881',
                'emergency_contact_name' => 'Hassan Ali',
                'emergency_contact_phone' => '+201000000000',
            ]);

        $response->assertOk()
            ->assertJsonPath('data.national_id', '29901011234567')
            ->assertJsonPath('data.military_status', 'exempted')
            ->assertJsonPath('data.military_education_status', 'passed')
            ->assertJsonPath('data.military_education_certificate_number', 'ME-99881');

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
        $this->withoutMiddleware(\App\Shared\Http\Middleware\JwtAuthenticate::class)
            ->actingAs($studentUser)
            ->getJson("/api/v1/students/{$student->public_id}/documents")
            ->assertForbidden();

        // Authorized staff (super_admin) can upload, list, download, and delete
        $file = UploadedFile::fake()->create('military_service.pdf', 250, 'application/pdf');

        $upload = $this->withoutMiddleware([
            \App\Shared\Http\Middleware\JwtAuthenticate::class,
            \App\Shared\Http\Middleware\RequireRole::class,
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
            \App\Shared\Http\Middleware\JwtAuthenticate::class,
            \App\Shared\Http\Middleware\RequireRole::class,
        ])
            ->actingAs($studentUser)
            ->getJson("/api/v1/students/{$student->public_id}/documents")
            ->assertOk()
            ->assertJsonCount(1, 'data');

        $this->withoutMiddleware([
            \App\Shared\Http\Middleware\JwtAuthenticate::class,
            \App\Shared\Http\Middleware\RequireRole::class,
        ])
            ->actingAs($studentUser)
            ->get("/api/v1/students/{$student->public_id}/documents/{$docId}/download")
            ->assertOk();

        $this->withoutMiddleware([
            \App\Shared\Http\Middleware\JwtAuthenticate::class,
            \App\Shared\Http\Middleware\RequireRole::class,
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

        $detail = \App\Modules\Identity\Domain\Models\StudentPersonalDetail::factory()->create([
            'institution_id' => $student->institution_id,
            'student_id' => $student->id,
        ]);

        $document = \App\Modules\Identity\Domain\Models\StudentDocument::factory()->create([
            'institution_id' => $student->institution_id,
            'student_id' => $student->id,
        ]);

        $this->assertSame($student->id, $detail->student->id);
        $this->assertSame($student->id, $document->student->id);
    }
}
