<?php

declare(strict_types=1);

namespace App\Console\Commands;

use Illuminate\Console\Command;
use Illuminate\Support\Facades\Storage;
use Symfony\Component\Process\Process;
use Throwable;

class BackupDatabaseCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'db:backup
        {--disk= : Target filesystem disk (defaults to s3 if configured, otherwise local)}
        {--keep-days=14 : Retention period in days for old backups}';

    /**
     * The console command description.
     */
    protected $description = 'Create a compressed database backup and upload it to object storage';

    public function handle(): int
    {
        $connectionName = config('database.default');
        $connection = config("database.connections.{$connectionName}");

        if (! is_array($connection)) {
            $this->error("Database connection [{$connectionName}] is not configured.");

            return self::FAILURE;
        }

        $diskName = $this->resolveDisk();
        $timestamp = now()->format('Y-m-d_His');
        $filename = "backups/campus-hub-{$connectionName}-{$timestamp}.sql.gz";

        try {
            $rawDump = match ($connection['driver'] ?? '') {
                'mysql', 'mariadb' => $this->dumpMysql($connection),
                'sqlite' => $this->dumpSqlite($connection),
                default => throw new \RuntimeException("Unsupported backup driver: {$connection['driver']}"),
            };

            $tempGzPath = tempnam(sys_get_temp_dir(), 'campus-hub-backup-');
            if ($tempGzPath === false) {
                throw new \RuntimeException('Failed to create temporary backup file.');
            }

            try {
                $gz = gzopen($tempGzPath, 'wb9');
                if ($gz === false) {
                    throw new \RuntimeException('Failed to open temporary gzip stream.');
                }

                try {
                    gzwrite($gz, $rawDump);
                } finally {
                    gzclose($gz);
                    unset($rawDump);
                }

                $readStream = fopen($tempGzPath, 'rb');
                if ($readStream === false) {
                    throw new \RuntimeException('Failed to open compressed backup stream for upload.');
                }

                try {
                    Storage::disk($diskName)->writeStream($filename, $readStream);
                } finally {
                    fclose($readStream);
                }
            } finally {
                @unlink($tempGzPath);
            }

            $keepDays = max(1, (int) $this->option('keep-days'));
            $pruned = $this->pruneOldBackups($diskName, $keepDays);

            $this->info("Backup stored on [{$diskName}]: {$filename} (pruned {$pruned} old backup(s)).");

            return self::SUCCESS;
        } catch (Throwable $e) {
            $this->error("Database backup failed: {$e->getMessage()}");

            return self::FAILURE;
        }
    }

    private function resolveDisk(): string
    {
        $explicit = $this->option('disk');

        if (is_string($explicit) && $explicit !== '') {
            return $explicit;
        }

        $s3Configured = filled(config('filesystems.disks.s3.bucket'))
            && filled(config('filesystems.disks.s3.key'))
            && filled(config('filesystems.disks.s3.secret'));

        return $s3Configured ? 's3' : 'local';
    }

    private function dumpMysql(array $connection): string
    {
        $command = [
            'mysqldump',
            '--single-transaction',
            '--quick',
            '--routines',
            '--host='.(string) ($connection['host'] ?? '127.0.0.1'),
            '--port='.(string) ($connection['port'] ?? 3306),
            '--user='.(string) ($connection['username'] ?? ''),
            (string) ($connection['database'] ?? ''),
        ];

        $env = [];
        if (filled($connection['password'] ?? null)) {
            $env['MYSQL_PWD'] = (string) $connection['password'];
        }

        $process = new Process($command, env: $env, timeout: 300);
        $process->run();

        if (! $process->isSuccessful()) {
            throw new \RuntimeException(trim($process->getErrorOutput()) ?: 'mysqldump exited with an error.');
        }

        return $process->getOutput();
    }

    private function dumpSqlite(array $connection): string
    {
        $database = (string) ($connection['database'] ?? '');

        if ($database === ':memory:' || ! is_file($database)) {
            return "-- SQLite backup skipped for non-file database ({$database})\n";
        }

        $contents = file_get_contents($database);

        if ($contents === false) {
            throw new \RuntimeException("Unable to read SQLite database at {$database}.");
        }

        return $contents;
    }

    private function pruneOldBackups(string $diskName, int $keepDays): int
    {
        $cutoff = now()->subDays($keepDays)->timestamp;
        $disk = Storage::disk($diskName);
        $pruned = 0;

        foreach ($disk->files('backups') as $file) {
            if ($disk->lastModified($file) < $cutoff) {
                $disk->delete($file);
                $pruned++;
            }
        }

        return $pruned;
    }
}
