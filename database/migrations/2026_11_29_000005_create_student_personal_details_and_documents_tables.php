<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('student_personal_details', function (Blueprint $table): void {
            $table->id();
            $table->char('public_id', 26)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('student_id')->unique()->constrained('students')->cascadeOnDelete();

            // Official & Demographic (sensitive fields encrypted at model layer)
            $table->text('national_id')->nullable();
            $table->text('passport_number')->nullable();
            $table->date('date_of_birth')->nullable();
            $table->string('gender', 20)->nullable();
            $table->string('nationality', 80)->nullable();

            // Address & Housing
            $table->string('governorate', 80)->nullable();
            $table->string('city', 80)->nullable();
            $table->string('address', 500)->nullable();
            $table->string('housing_type', 32)->nullable(); // campus_dorm, off_campus, family

            // Emergency Contact
            $table->string('emergency_contact_name', 120)->nullable();
            $table->string('emergency_contact_relation', 60)->nullable();
            $table->text('emergency_contact_phone')->nullable();

            // Medical & Accessibility
            $table->string('blood_type', 10)->nullable();
            $table->text('medical_notes')->nullable();
            $table->string('accessibility_needs', 500)->nullable();

            // Prior Education & Administrative
            $table->string('previous_school', 160)->nullable();
            $table->unsignedSmallInteger('graduation_year')->nullable();
            $table->decimal('high_school_score', 5, 2)->nullable();
            $table->string('scholarship_type', 80)->nullable();
            $table->string('military_status', 40)->nullable();

            $table->timestamps();
            $table->softDeletes();
        });

        Schema::create('student_documents', function (Blueprint $table): void {
            $table->id();
            $table->char('public_id', 26)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('student_id')->constrained('students')->cascadeOnDelete();
            $table->string('document_type', 60); // national_id, military_service, birth_certificate, high_school_certificate, other
            $table->string('title', 160);
            $table->string('disk', 32)->default('local');
            $table->string('file_path', 500);
            $table->string('mime_type', 100);
            $table->unsignedBigInteger('file_size');
            $table->string('status', 24)->default('pending'); // pending, verified, rejected
            $table->string('rejection_reason', 500)->nullable();
            $table->foreignId('verified_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamp('verified_at')->nullable();
            $table->date('expires_at')->nullable();
            $table->timestamps();
            $table->softDeletes();

            $table->index(['student_id', 'document_type'], 'idx_student_docs_student_type');
            $table->index(['institution_id', 'status'], 'idx_student_docs_tenant_status');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('student_documents');
        Schema::dropIfExists('student_personal_details');
    }
};
