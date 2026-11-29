<?php

declare(strict_types=1);

namespace Tests\Feature;

use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Tests\TestCase;

class ReadWriteDatabaseConfigTest extends TestCase
{
    use RefreshDatabase;

    public function test_mysql_single_host_defaults_and_sticky_are_configured(): void
    {
        $mysql = config('database.connections.mysql');

        $this->assertIsArray($mysql);
        $this->assertTrue($mysql['sticky']);
        $this->assertSame([env('DB_HOST', '127.0.0.1')], $mysql['read']['host']);
        $this->assertSame([env('DB_HOST', '127.0.0.1')], $mysql['write']['host']);
        $this->assertSame(env('DB_USERNAME', 'root'), $mysql['read']['username']);
        $this->assertSame(env('DB_USERNAME', 'root'), $mysql['write']['username']);
    }

    public function test_mysql_supports_independent_read_and_write_credentials_and_hosts(): void
    {
        config([
            'database.connections.mysql.read.host' => ['10.0.0.2'],
            'database.connections.mysql.read.username' => 'replica_ro',
            'database.connections.mysql.read.password' => 'ro_secret',
            'database.connections.mysql.write.host' => ['10.0.0.1'],
            'database.connections.mysql.write.username' => 'primary_rw',
            'database.connections.mysql.write.password' => 'rw_secret',
        ]);

        $mysql = config('database.connections.mysql');

        $this->assertSame(['10.0.0.2'], $mysql['read']['host']);
        $this->assertSame('replica_ro', $mysql['read']['username']);
        $this->assertSame(['10.0.0.1'], $mysql['write']['host']);
        $this->assertSame('primary_rw', $mysql['write']['username']);
    }

    public function test_explicit_write_pdo_read_and_transaction_work_on_default_connection(): void
    {
        DB::transaction(function (): void {
            $count = DB::table('migrations')->useWritePdo()->lockForUpdate()->count();
            $this->assertGreaterThanOrEqual(0, $count);
        });
    }
}
