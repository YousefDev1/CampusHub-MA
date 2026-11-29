<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('domain_events', function (Blueprint $table) {
            $table->id();
            $table->char('event_id', 26)->unique();
            $table->string('stream_name', 100);
            $table->string('stream_id', 64);
            $table->string('event_type', 120);
            $table->unsignedInteger('version')->default(1);
            $table->unsignedBigInteger('institution_id')->nullable();
            $table->unsignedBigInteger('actor_id')->nullable();
            $table->string('actor_type', 40)->nullable();
            $table->string('request_id', 64)->nullable();
            $table->string('message', 500);
            $table->json('payload');
            $table->json('metadata')->nullable();
            $table->timestamp('occurred_at', 6)->useCurrent();

            $table->index(['stream_name', 'stream_id', 'version'], 'idx_domain_events_stream');
            $table->index(['institution_id', 'occurred_at'], 'idx_domain_events_tenant_time');
            $table->index(['event_type', 'occurred_at'], 'idx_domain_events_type_time');
            $table->index(['actor_id', 'occurred_at'], 'idx_domain_events_actor_time');
            $table->index('request_id', 'idx_domain_events_request_id');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('domain_events');
    }
};
