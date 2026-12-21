<?php

declare(strict_types=1);

use Illuminate\Support\Facades\Schedule;

/*
|--------------------------------------------------------------------------
| Campus Hub Scheduled Tasks
|--------------------------------------------------------------------------
*/

Schedule::command('queue:work --queue=default,notifications --stop-when-empty --max-time=25 --max-jobs=25 --memory=128 --tries=3')
    ->everyMinute()
    ->withoutOverlapping(2);

Schedule::command('tokens:prune-blacklist')
    ->hourly()
    ->withoutOverlapping();

Schedule::command('tokens:prune-refresh')
    ->daily()
    ->withoutOverlapping();

Schedule::command('idempotency:prune')
    ->everyTwoHours()
    ->withoutOverlapping();
