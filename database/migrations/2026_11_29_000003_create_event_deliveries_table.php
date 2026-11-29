<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('event_deliveries', function (Blueprint $table) {
            $table->id();
            $table->char('event_id', 26);
            $table->string('consumer', 120);
            $table->string('status', 20)->default('pending');
            $table->unsignedTinyInteger('attempts')->default(0);
            $table->timestamp('available_at')->useCurrent();
            $table->timestamp('processed_at')->nullable();
            $table->text('last_error')->nullable();
            $table->timestamps();

            $table->unique(['event_id', 'consumer'], 'event_deliveries_unique');
            $table->index(['status', 'available_at', 'id'], 'event_deliveries_poll_idx');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('event_deliveries');
    }
};
