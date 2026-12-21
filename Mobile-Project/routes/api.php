<?php

use App\Modules\Academic\Http\Controllers\CourseController;
use App\Modules\Academic\Http\Controllers\EnrollmentController;
use App\Modules\Academic\Http\Controllers\OfferingController;
use App\Modules\Academic\Http\Controllers\TimetableController;
use App\Modules\AcademicOperations\Http\Controllers\GradebookController;
use App\Modules\Communications\Http\Controllers\AnnouncementController;
use App\Modules\Communications\Http\Controllers\EventController;
use App\Modules\Communications\Http\Controllers\NotificationController;
use App\Modules\Files\Http\Controllers\MediaController;
use App\Modules\Identity\Http\Controllers\AuthController;
use App\Modules\Identity\Http\Controllers\DeviceController;
use App\Modules\Identity\Http\Controllers\UserController;
use App\Modules\Organization\Http\Controllers\DepartmentController;
use App\Modules\Organization\Http\Controllers\FacultyController;
use App\Modules\Organization\Http\Controllers\ProgramController;
use App\Modules\Organization\Http\Controllers\RoomController;
use App\Modules\Organization\Http\Controllers\TermController;
use App\Modules\Platform\Http\Controllers\DashboardController;
use App\Modules\Platform\Http\Controllers\HealthController;
use App\Modules\Search\Http\Controllers\SearchController;
use Illuminate\Support\Facades\Route;

// Health
Route::get('/health', [HealthController::class, 'liveness']);
Route::get('/health/ready', [HealthController::class, 'readiness']);

// Member 1: Authentication (Public)
Route::middleware('throttle:auth')->group(function (): void {
    Route::post('/auth/register', [AuthController::class, 'register']);
    Route::post('/auth/login', [AuthController::class, 'login']);
    Route::post('/auth/refresh', [AuthController::class, 'refresh']);
});

// Signed media download stream
Route::get('/media/{mediaId}/file', [MediaController::class, 'streamSigned'])
    ->middleware('signed')
    ->name('media.signed-download');

// Public read-only university catalog for student registration
Route::apiResource('faculties', FacultyController::class)->only(['index', 'show']);
Route::apiResource('departments', DepartmentController::class)->only(['index', 'show']);

// Authenticated Routes (RS256 JWT)
Route::middleware(['jwt.auth'])->group(function (): void {
    // Member 1: Profile & Session
    Route::post('/auth/logout', [AuthController::class, 'logout']);
    Route::get('/users/me', [AuthController::class, 'me']);
    Route::match(['put', 'patch'], '/users/me', [AuthController::class, 'updateProfile']);

    // Devices (push notifications for new announcements)
    Route::apiResource('devices', DeviceController::class)->only(['index', 'store', 'destroy']);

    // Search (courses & announcements)
    Route::get('/search', [SearchController::class, 'index']);

    // File upload & download (course materials & avatars)
    Route::middleware('throttle:uploads')->group(function (): void {
        Route::post('/media/upload-init', [MediaController::class, 'initUpload']);
        Route::put('/media/{mediaId}/upload', [MediaController::class, 'uploadContent']);
        Route::post('/media/confirm', [MediaController::class, 'confirm']);
    });
    Route::get('/media/{mediaId}', [MediaController::class, 'show']);
    Route::get('/media/{mediaId}/download', [MediaController::class, 'download']);
    Route::post('/media/{mediaId}/download-url', [MediaController::class, 'download']);
    Route::delete('/media/{mediaId}', [MediaController::class, 'destroy']);

    // Organization reference lookups (read-only)
    Route::apiResource('programs', ProgramController::class)->only(['index', 'show']);
    Route::apiResource('terms', TermController::class)->only(['index', 'show']);
    Route::apiResource('rooms', RoomController::class)->only(['index', 'show']);

    // Member 2: Announcements & Notifications
    Route::get('/announcements', [AnnouncementController::class, 'index']);
    Route::get('/announcements/{announcement}', [AnnouncementController::class, 'show']);
    Route::post('/announcements/{announcement}/read', [AnnouncementController::class, 'markRead']);
    Route::middleware('role:admin,instructor')->group(function (): void {
        Route::post('/announcements', [AnnouncementController::class, 'store']);
        Route::match(['put', 'patch'], '/announcements/{announcement}', [AnnouncementController::class, 'update']);
        Route::delete('/announcements/{announcement}', [AnnouncementController::class, 'destroy']);
        Route::post('/announcements/{announcement}/publish', [AnnouncementController::class, 'publish']);
        Route::post('/announcements/{announcement}/pin', [AnnouncementController::class, 'togglePin']);
    });

    Route::get('/notifications', [NotificationController::class, 'index']);
    Route::get('/notifications/unread-count', [NotificationController::class, 'unreadCount']);
    Route::post('/notifications/read-all', [NotificationController::class, 'markAllRead']);
    Route::post('/notifications/{notification}/read', [NotificationController::class, 'markRead']);
    Route::delete('/notifications/{notification}', [NotificationController::class, 'destroy']);

    // Member 3: Timetable & Events
    Route::get('/timetable', [TimetableController::class, 'index']);
    Route::middleware('role:admin')->group(function (): void {
        Route::post('/timetable', [TimetableController::class, 'store']);
        Route::match(['put', 'patch'], '/timetable/{session}', [TimetableController::class, 'update']);
        Route::delete('/timetable/{session}', [TimetableController::class, 'destroy']);
    });

    Route::get('/me/events', [EventController::class, 'myEvents']);
    Route::get('/events', [EventController::class, 'index']);
    Route::get('/events/{event}', [EventController::class, 'show']);
    Route::post('/events/{event}/rsvp', [EventController::class, 'rsvp']);
    Route::middleware('role:admin,instructor')->group(function (): void {
        Route::post('/events', [EventController::class, 'store']);
        Route::match(['put', 'patch'], '/events/{event}', [EventController::class, 'update']);
        Route::delete('/events/{event}', [EventController::class, 'destroy']);
    });

    // Member 4: Courses & Materials
    Route::apiResource('courses', CourseController::class)->only(['index', 'show']);
    Route::get('/courses/{course}/materials', [CourseController::class, 'materials']);
    Route::get('/courses/{course}/materials/{material}/download', [CourseController::class, 'downloadMaterial']);
    Route::middleware('role:admin,instructor')->group(function (): void {
        Route::post('/courses/{course}/materials', [CourseController::class, 'storeMaterial']);
        Route::delete('/courses/{course}/materials/{material}', [CourseController::class, 'destroyMaterial']);
    });

    Route::apiResource('offerings', OfferingController::class)->only(['index', 'show']);
    Route::get('/offerings/{offering}/roster', [OfferingController::class, 'roster']);

    Route::get('/enrollments', [EnrollmentController::class, 'index']);
    Route::post('/enrollments', [EnrollmentController::class, 'store'])->middleware('idempotency');
    Route::delete('/enrollments/{id}', [EnrollmentController::class, 'destroy']);

    // Member 5: Grades & Admin
    Route::get('/grades', [GradebookController::class, 'index']);
    Route::middleware('role:admin,instructor')->group(function (): void {
        Route::post('/grades', [GradebookController::class, 'recordGrade']);
        Route::put('/grades/{grade}', [GradebookController::class, 'update']);
        Route::post('/grades/{grade}/publish', [GradebookController::class, 'publish']);
        Route::post('/grades/{grade}/unpublish', [GradebookController::class, 'unpublish']);
    });

    Route::get('/me/dashboard', [DashboardController::class, 'me']);
    Route::get('/instructor/dashboard', [DashboardController::class, 'instructor'])
        ->middleware('role:admin,instructor');

    Route::middleware('role:admin')->prefix('admin')->group(function (): void {
        Route::get('/dashboard', [DashboardController::class, 'admin']);
        Route::get('/analytics', [DashboardController::class, 'analytics']);

        Route::get('/users', [UserController::class, 'index']);
        Route::post('/users', [UserController::class, 'store']);
        Route::get('/users/{user}', [UserController::class, 'show']);
        Route::match(['put', 'patch'], '/users/{user}', [UserController::class, 'update']);
        Route::delete('/users/{user}', [UserController::class, 'destroy']);
        Route::post('/users/{user}/roles', [UserController::class, 'assignRole']);

        Route::get('/courses', [CourseController::class, 'index']);
        Route::post('/courses', [CourseController::class, 'store']);
        Route::get('/courses/{course}', [CourseController::class, 'show']);
        Route::match(['put', 'patch'], '/courses/{course}', [CourseController::class, 'update']);
        Route::delete('/courses/{course}', [CourseController::class, 'destroy']);
        Route::post('/courses/{course}/restore', [CourseController::class, 'restore']);

        Route::get('/enrollments', [EnrollmentController::class, 'index']);
        Route::post('/enrollments', [EnrollmentController::class, 'store'])->middleware('idempotency');
        Route::delete('/enrollments/{id}', [EnrollmentController::class, 'destroy']);
    });
});
