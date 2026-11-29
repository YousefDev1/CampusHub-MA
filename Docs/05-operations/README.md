# Operations Guide

Operational documentation for deploying, scheduling, maintaining, and verifying `campus-hub-backend`.

## Contents

- [Deployment: Shared Hosting & VPS](deployment-shared-hosting-and-vps.md) — Environment configuration (`.env.example` vs `.env.production.example`), database queue + cron setup on shared hosting, and VPS deployment with Supervisor.
- [Cron & Pruning](cron-and-pruning.md) — Complete reference for all scheduled commands in `routes/console.php`, including `system:prune-logs --days=180`, outbox relay, queue worker, and executive/academic reports.
- [Testing & Larastan](testing-and-larastan.md) — Running PHPUnit feature/architecture/E2E tests, database seeders, and static analysis with Larastan (`phpstan.neon`).
