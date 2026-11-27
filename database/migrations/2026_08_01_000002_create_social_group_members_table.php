<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('social_group_members', function (Blueprint $table): void {
            $table->id();
            $table->foreignId('social_group_id')->constrained('social_groups')->cascadeOnDelete();
            $table->unsignedBigInteger('user_id');
            $table->string('role', 24)->default('member');
            $table->timestamp('created_at')->useCurrent();

            $table->unique(['social_group_id', 'user_id']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('social_group_members');
    }
};
