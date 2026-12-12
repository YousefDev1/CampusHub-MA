<?php

declare(strict_types=1);

use Illuminate\Foundation\Inspiring;
use Illuminate\Support\Facades\Artisan;
use Illuminate\Support\Facades\Schedule;

Artisan::command('inspire', function () {
    $this->comment(Inspiring::quote());
})->purpose('Display an inspiring quote');

/*
|--------------------------------------------------------------------------
| Campus Hub Scheduled Tasks
|--------------------------------------------------------------------------
|
| Single server cron entry:
| * * * * * cd /path/to/campus-hub-backend && php artisan schedule:run >> /dev/null 2>&1
|
*/

// 1. Infrastructure & Reliability
Schedule::command('outbox:relay')
    ->everyMinute()
    ->withoutOverlapping();

Schedule::command('queue:work --queue=default,notifications,outbox --stop-when-empty --max-time=25 --max-jobs=25 --memory=128 --tries=3')
    ->everyMinute()
    ->withoutOverlapping(2);

// 2. Security & Housekeeping
Schedule::command('tokens:prune-blacklist')
    ->hourly()
    ->withoutOverlapping();

Schedule::command('tokens:prune-refresh')
    ->daily()
    ->withoutOverlapping();

Schedule::command('idempotency:prune')
    ->everyTwoHours()
    ->withoutOverlapping();

Schedule::command('system:prune-logs --days=180')
    ->weeklyOn(0, '03:00')
    ->withoutOverlapping();

// 3. Library Operations
Schedule::command('library:check-overdue-loans')
    ->dailyAt('08:00')
    ->withoutOverlapping();

// 4. Finance & Communications
Schedule::command('announcements:publish-scheduled')
    ->everyMinute()
    ->withoutOverlapping();

Schedule::command('finance:apply-overdue-holds')
    ->dailyAt('00:01')
    ->withoutOverlapping();

Schedule::command('events:send-reminders')
    ->hourly()
    ->withoutOverlapping();

// 5. Backups & Audit Retention
Schedule::command('db:backup')
    ->dailyAt('03:00')
    ->withoutOverlapping();

Schedule::command('audit:prune')
    ->weekly()
    ->withoutOverlapping();

// 6. University President & Executive Leadership Reports
Schedule::command('exec:president-morning-brief')
    ->dailyAt('07:30')
    ->withoutOverlapping();

Schedule::command('exec:weekly-university-kpi')
    ->weeklyOn(0, '08:00')
    ->withoutOverlapping();

Schedule::command('exec:monthly-financial-summary')
    ->monthlyOn(1, '08:00')
    ->withoutOverlapping();

Schedule::command('exec:security-compliance-digest')
    ->dailyAt('23:30')
    ->withoutOverlapping();

Schedule::command('exec:sla-breach-escalation')
    ->everyFourHours()
    ->withoutOverlapping();

// 7. Faculty Deans Reports (Scoped per Faculty)
Schedule::command('dean:weekly-attendance-risk')
    ->weeklyOn(4, '14:00')
    ->withoutOverlapping();

Schedule::command('dean:grade-amendments-audit')
    ->weeklyOn(6, '09:00')
    ->withoutOverlapping();

Schedule::command('dean:course-drop-waitlist-report')
    ->dailyAt('18:00')
    ->withoutOverlapping();

Schedule::command('dean:faculty-workload-attendance')
    ->weeklyOn(0, '09:00')
    ->withoutOverlapping();

Schedule::command('dean:complaints-sentiment-summary')
    ->weeklyOn(3, '10:00')
    ->withoutOverlapping();

// 8. Department Heads & Academic Advisors Reports (Scoped per Department)
Schedule::command('dept:academic-standing-alert')
    ->weeklyOn(1, '08:30')
    ->withoutOverlapping();

Schedule::command('dept:exam-readiness-check')
    ->dailyAt('07:00')
    ->withoutOverlapping();

Schedule::command('dept:pending-excuses-reminder')
    ->dailyAt('09:00')
    ->withoutOverlapping();

// 9. Operational, Library, Community & IT Reports
Schedule::command('ops:library-inventory-health')
    ->monthlyOn(1, '09:00')
    ->withoutOverlapping();

Schedule::command('ops:community-moderation-digest')
    ->dailyAt('20:00')
    ->withoutOverlapping();

Schedule::command('ops:system-capacity-report')
    ->weeklyOn(5, '03:00')
    ->withoutOverlapping();
