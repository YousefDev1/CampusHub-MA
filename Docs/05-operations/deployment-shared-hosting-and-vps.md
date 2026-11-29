# Deployment: Shared Hosting & VPS

This guide covers environment configuration and deployment strategies for `campus-hub-backend` on both **Shared Hosting** (cPanel/Plesk without long-running daemon access) and **VPS / Dedicated Servers**.

---

## 1. Environment Configuration

Two environment templates are provided in the repository root:

- `.env.example` — Local development defaults (`APP_ENV=local`, `APP_DEBUG=true`, `DB_CONNECTION=sqlite`, `LOG_STACK=single`, `BROADCAST_CONNECTION=log`, `FILESYSTEM_DISK=local`, `MAIL_MAILER=log`, `FIREBASE_ENABLED=false`).
- `.env.production.example` — Production baseline:
  - `APP_ENV=production`
  - `APP_DEBUG=false`
  - `LOG_CHANNEL=stack`, `LOG_STACK=daily`, `LOG_LEVEL=warning`
  - `DB_CONNECTION=mysql` (port `3306`, `campus_hub`)
  - `SESSION_DRIVER=database`, `SESSION_ENCRYPT=true`
  - `BROADCAST_CONNECTION=pusher`
  - `FILESYSTEM_DISK=s3`
  - `QUEUE_CONNECTION=database`
  - `CACHE_STORE=database`

Copy `.env.production.example` to `.env` on the target server, generate an application key (`php artisan key:generate`), and populate secrets (`DB_PASSWORD`, Pusher credentials, S3 credentials, Firebase credentials, and mail settings).

---

## 2. Shared Hosting Setup (Database Queue + Cron)

Shared hosting environments typically do not allow persistent background processes (such as `supervisor` or `systemd` services). `campus-hub-backend` is pre-configured to work out of the box on shared hosting using `QUEUE_CONNECTION=database` and `CACHE_STORE=database`.

### Single Cron Entry

Configure a single cron job (e.g., via cPanel Cron Jobs) to run Laravel's scheduler every minute:

```cron
* * * * * cd /path/to/campus-hub-backend && php artisan schedule:run >> /dev/null 2>&1
```

### How Queues Run Without Supervisor

In `routes/console.php`, the scheduler runs `queue:work` every minute with bounded execution:

```php
Schedule::command('queue:work --queue=default,notifications,outbox --stop-when-empty --max-time=50 --tries=3')
    ->everyMinute()
    ->withoutOverlapping(2);
```

- `--stop-when-empty` exits cleanly once the `jobs` table is drained.
- `--max-time=50` ensures the worker terminates before the next minute's cron tick.
- `->withoutOverlapping(2)` prevents concurrent `queue:work` processes if a job takes longer than 50 seconds.
- `outbox:relay` also runs every minute (`->withoutOverlapping()`) to dispatch pending outbox events into the queue.

---

## 3. VPS / Dedicated Server Setup

On a VPS where you have root/SSH access, you can run a persistent `queue:work` daemon via **Supervisor** (or `systemd`) for lower latency, while keeping `schedule:run` in cron for all other scheduled tasks.

### Supervisor Configuration (Optional for VPS)

Create `/etc/supervisor/conf.d/campus-hub-worker.conf`:

```ini
[program:campus-hub-worker]
process_name=%(program_name)s_%(process_num)02d
command=php /path/to/campus-hub-backend/artisan queue:work database --queue=default,notifications,outbox --sleep=3 --tries=3 --max-time=3600
autostart=true
autorestart=true
stopasgroup=true
killasgroup=true
user=www-data
numprocs=2
redirect_stderr=true
stdout_logfile=/path/to/campus-hub-backend/storage/logs/worker.log
stopwaitsecs=3600
```

Reload Supervisor after adding the config:

```bash
sudo supervisorctl reread
sudo supervisorctl update
sudo supervisorctl start campus-hub-worker:*
```

### Standard Laravel Optimization Commands

Run these during each deployment:

```bash
composer install --no-dev --optimize-autoloader
php artisan migrate --force
php artisan config:cache
php artisan route:cache
php artisan view:cache
```

---

## 4. CI/CD Pipeline (`.github/workflows/ci-cd.yml`)

The repository includes a GitHub Actions workflow in `.github/workflows/ci-cd.yml`:

- **`ci` (`Test & Architecture Gate`)** — Runs on `push` and `pull_request` to `main`, `master`, and `backend` using PHP `8.4`, installs Composer dependencies, copies `.env.example` to `.env`, generates an app key, and executes `php artisan test`.
- **`deploy` (`Deploy to Production`)** — Runs after `ci` on `push` to `main` or `master` (gated to actor `kha640`). It syncs backend files via `rsync` (excluding `tests/`, `Docs/`, `.env*`, `node_modules/`, `mobile/`, etc.) and runs `composer install --no-dev`, `php artisan migrate --force`, `config:cache`, `route:cache`, `view:cache`, and `queue:restart` over SSH.
