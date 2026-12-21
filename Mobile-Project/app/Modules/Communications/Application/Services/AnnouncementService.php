<?php

declare(strict_types=1);

namespace App\Modules\Communications\Application\Services;

use App\Modules\Communications\Application\Jobs\FanOutNotificationBatchJob;
use App\Modules\Communications\Domain\Models\Announcement;
use Illuminate\Support\Facades\DB;

class AnnouncementService
{
    /**
     * Create a new draft announcement.
     *
     * @param  array<string, mixed>  $data
     */
    public function create(int $institutionId, int $authorId, array $data): Announcement
    {
        return DB::transaction(function () use ($institutionId, $authorId, $data): Announcement {
            $announcement = Announcement::query()->create([
                'institution_id' => $institutionId,
                'author_id' => $authorId,
                'course_offering_id' => $data['course_offering_id'] ?? null,
                'scope' => $data['scope'] ?? (isset($data['course_offering_id']) ? 'course' : 'institution'),
                'title' => $data['title'],
                'body' => $data['body'],
                'priority' => $data['priority'] ?? 'normal',
                'status' => 'draft',
            ]);

            if (! empty($data['faculty_id'])) {
                DB::table('announcement_audiences')->insert([
                    'announcement_id' => $announcement->id,
                    'target_type' => 'faculty',
                    'target_id' => (int) $data['faculty_id'],
                    'created_at' => now(),
                    'updated_at' => now(),
                ]);
            } elseif (! empty($data['department_id'])) {
                DB::table('announcement_audiences')->insert([
                    'announcement_id' => $announcement->id,
                    'target_type' => 'department',
                    'target_id' => (int) $data['department_id'],
                    'created_at' => now(),
                    'updated_at' => now(),
                ]);
            }

            return $announcement;
        });
    }

    /**
     * Publish an announcement and dispatch targeted in-app / push notifications.
     */
    public function publish(Announcement $announcement): Announcement
    {
        return DB::transaction(function () use ($announcement): Announcement {
            $announcement->update([
                'status' => 'published',
                'published_at' => now(),
            ]);

            $published = $announcement->fresh(['audiences']);
            $targetUserIds = $this->resolveTargetUserIds($published);

            DB::afterCommit(function () use ($published, $targetUserIds): void {
                FanOutNotificationBatchJob::dispatchSync(
                    institutionId: (int) $published->institution_id,
                    type: 'announcement',
                    title: $published->title,
                    body: mb_strimwidth((string) $published->body, 0, 240, '...'),
                    data: [
                        'announcement_id' => $published->public_id,
                        'priority' => $published->priority,
                        'scope' => $published->scope ?? 'institution',
                        'action' => 'published',
                    ],
                    targetUserIds: $targetUserIds,
                );
            });

            return $published;
        });
    }

    /**
     * Dispatch fresh notifications when a published announcement is edited,
     * and reset read status for recipients so they see the updated notice.
     */
    public function notifyUpdated(Announcement $announcement): void
    {
        if ($announcement->status !== 'published') {
            return;
        }

        $fresh = $announcement->fresh(['audiences']);
        if (! $fresh) {
            return;
        }

        DB::table('announcement_reads')
            ->where('announcement_id', $fresh->id)
            ->when($fresh->author_id, fn ($q) => $q->where('user_id', '!=', $fresh->author_id))
            ->delete();

        $targetUserIds = $this->resolveTargetUserIds($fresh);

        FanOutNotificationBatchJob::dispatchSync(
            institutionId: (int) $fresh->institution_id,
            type: 'announcement',
            title: 'Updated: '.$fresh->title,
            body: mb_strimwidth((string) $fresh->body, 0, 240, '...'),
            data: [
                'announcement_id' => $fresh->public_id,
                'priority' => $fresh->priority,
                'scope' => $fresh->scope ?? 'institution',
                'action' => 'updated',
            ],
            targetUserIds: $targetUserIds,
        );
    }

    /**
     * Resolves specific recipient user IDs for course / faculty / department announcements,
     * or returns null for institution-wide announcements.
     *
     * @return list<int>|null
     */
    private function resolveTargetUserIds(Announcement $announcement): ?array
    {
        if ($announcement->course_offering_id) {
            $studentUserIds = DB::table('enrollments')
                ->join('students', 'students.id', '=', 'enrollments.student_id')
                ->where('enrollments.course_offering_id', $announcement->course_offering_id)
                ->whereIn('enrollments.status', ['enrolled', 'completed'])
                ->whereNull('enrollments.deleted_at')
                ->pluck('students.user_id')
                ->all();

            $instructorUserIds = DB::table('course_sections')
                ->join('course_instructors', 'course_instructors.course_section_id', '=', 'course_sections.id')
                ->join('employees', 'employees.id', '=', 'course_instructors.employee_id')
                ->where('course_sections.course_offering_id', $announcement->course_offering_id)
                ->pluck('employees.user_id')
                ->all();

            return array_values(array_unique(array_map('intval', array_merge(
                $studentUserIds,
                $instructorUserIds,
                $announcement->author_id ? [$announcement->author_id] : [],
            ))));
        }

        $audience = $announcement->audiences->first();
        if ($audience && $audience->target_type === 'faculty' && $audience->target_id) {
            $deptIds = DB::table('departments')
                ->where('faculty_id', (int) $audience->target_id)
                ->pluck('id')
                ->all();
            $studentUserIds = $deptIds !== []
                ? DB::table('students')->whereIn('department_id', $deptIds)->pluck('user_id')->all()
                : [];

            return array_values(array_unique(array_map('intval', array_merge(
                $studentUserIds,
                $announcement->author_id ? [$announcement->author_id] : [],
            ))));
        }

        if ($audience && $audience->target_type === 'department' && $audience->target_id) {
            $studentUserIds = DB::table('students')
                ->where('department_id', (int) $audience->target_id)
                ->pluck('user_id')
                ->all();

            return array_values(array_unique(array_map('intval', array_merge(
                $studentUserIds,
                $announcement->author_id ? [$announcement->author_id] : [],
            ))));
        }

        return null;
    }
}
