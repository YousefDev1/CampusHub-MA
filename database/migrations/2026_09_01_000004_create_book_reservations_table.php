<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        if (! Schema::hasTable('book_reservations')) {
            Schema::create('book_reservations', function (Blueprint $table): void {
                $table->id();
                $table->char('public_id', 26)->unique();
                $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
                $table->foreignId('book_id')->constrained('books')->cascadeOnDelete();
                $table->unsignedBigInteger('user_id');
                $table->string('status', 24)->default('reserved');
                $table->timestamp('expires_at')->useCurrent();
                $table->timestamps();

                $table->index(['institution_id', 'user_id']);
            });
        }
    }

    public function down(): void
    {
        Schema::dropIfExists('book_reservations');
    }
};
