# Cron & Pruning

All scheduled tasks are defined in `routes/console.php` and executed via a single server cron entry:

```cron
* * * * * cd /path/to/campus-hub-backend && php artisan schedule:run >> /dev/null 2>&1
```

Every scheduled command uses `->withoutOverlapping()` to prevent concurrent execution.

---

## Scheduled Commands Reference

### 1. Infrastructure & Reliability

| Command | Schedule | Notes |
| --- | --- | --- |
| `outbox:relay` | Every minute | Relays pending outbox events |
| `queue:work --queue=default,notifications,outbox --stop-when-empty --max-time=50 --tries=3` | Every minute (`withoutOverlapping(2)`) | Drains database queues for shared hosting |

### 2. Security & Housekeeping

| Command | Schedule | Notes |
| --- | --- | --- |
| `tokens:prune-blacklist` | Hourly | Removes expired blacklisted JWTs |
| `tokens:prune-refresh` | Daily | Removes expired refresh tokens |
| `idempotency:prune` | Every 2 hours | Cleans up expired idempotency keys |
| `system:prune-logs --days=180` | Weekly (Sunday at `03:00`) | Prunes system logs older than 180 days |

### 3. Library Operations

| Command | Schedule | Notes |
| --- | --- | --- |
| `library:check-overdue-loans` | Daily at `08:00` | Flags overdue library loans and triggers notices |

### 4. Finance & Communications

| Command | Schedule | Notes |
| --- | --- | --- |
| `announcements:publish-scheduled` | Every minute | Publishes scheduled announcements |
| `finance:apply-overdue-holds` | Daily at `00:01` | Applies financial holds on overdue accounts |
| `events:send-reminders` | Hourly | Sends upcoming event reminders |

### 5. Backups & Audit Retention

| Command | Schedule | Notes |
| --- | --- | --- |
| `db:backup` | Daily at `03:00` | Runs database backup |
| `audit:prune` | Weekly | Prunes old audit log records |

### 6. University President & Executive Leadership Reports

| Command | Schedule |
| --- | --- |
| `exec:president-morning-brief` | Daily at `07:30` |
| `exec:weekly-university-kpi` | Weekly (Sunday at `08:00`) |
| `exec:monthly-financial-summary` | Monthly (1st at `08:00`) |
| `exec:security-compliance-digest` | Daily at `23:30` |
| `exec:sla-breach-escalation` | Every 4 hours |

### 7. Faculty Deans Reports (Scoped per Faculty)

| Command | Schedule |
| --- | --- |
| `dean:weekly-attendance-risk` | Weekly (Thursday at `14:00`) |
| `dean:grade-amendments-audit` | Weekly (Saturday at `09:00`) |
| `dean:course-drop-waitlist-report` | Daily at `18:00` |
| `dean:faculty-workload-attendance` | Weekly (Sunday at `09:00`) |
| `dean:complaints-sentiment-summary` | Weekly (Wednesday at `10:00`) |

### 8. Department Heads & Academic Advisors Reports (Scoped per Department)

| Command | Schedule |
| --- | --- |
| `dept:academic-standing-alert` | Weekly (Monday at `08:30`) |
| `dept:exam-readiness-check` | Daily at `07:00` |
| `dept:pending-excuses-reminder` | Daily at `09:00` |

### 9. Operational, Library, Community & IT Reports

| Command | Schedule |
| --- | --- |
| `ops:library-inventory-health` | Monthly (1st at `09:00`) |
| `ops:community-moderation-digest` | Daily at `20:00` |
| `ops:system-capacity-report` | Weekly (Friday at `03:00`) |
