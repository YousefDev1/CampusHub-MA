<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('events', function (Blueprint $table): void {
            $table->id();
            $table->char('public_id', 26)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->string('title');
            $table->text('description')->nullable();
            $table->string('location', 255)->nullable();
            $table->unsignedInteger('capacity')->default(0);
            $table->unsignedInteger('registered_count')->default(0);
            $table->timestamp('starts_at');
            $table->timestamp('ends_at')->useCurrent();
            $table->string('status', 24)->default('published');
            $table->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('events');
    }
};
