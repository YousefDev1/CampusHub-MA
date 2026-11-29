<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('student_personal_details', function (Blueprint $table): void {
            $table->string('military_education_status', 32)->nullable()->after('military_status');
            $table->string('military_education_batch', 64)->nullable()->after('military_education_status');
            $table->string('military_education_grade', 32)->nullable()->after('military_education_batch');
            $table->string('military_education_certificate_number', 80)->nullable()->after('military_education_grade');
            $table->date('military_education_completed_at')->nullable()->after('military_education_certificate_number');
        });
    }

    public function down(): void
    {
        Schema::table('student_personal_details', function (Blueprint $table): void {
            $table->dropColumn([
                'military_education_status',
                'military_education_batch',
                'military_education_grade',
                'military_education_certificate_number',
                'military_education_completed_at',
            ]);
        });
    }
};
