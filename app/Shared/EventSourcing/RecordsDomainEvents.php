<?php

declare(strict_types=1);

namespace App\Shared\EventSourcing;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Support\Arr;
use Illuminate\Support\Str;

/**
 * Automatically records created, updated, deleted, and restored domain events
 * for any Eloquent model using this trait.
 */
trait RecordsDomainEvents
{
    /** @var array<int, string> */
    protected static array $sensitiveEventFields = [
        'password',
        'remember_token',
        'two_factor_secret',
        'two_factor_recovery_codes',
    ];

    public static function bootRecordsDomainEvents(): void
    {
        static::created(function (Model $model): void {
            self::recordModelEvent($model, 'created', [
                'attributes' => Arr::except($model->getAttributes(), self::$sensitiveEventFields),
            ]);
        });

        static::updated(function (Model $model): void {
            $changes = Arr::except($model->getChanges(), array_merge(self::$sensitiveEventFields, ['updated_at']));
            if ($changes === []) {
                return;
            }

            $original = Arr::only($model->getOriginal(), array_keys($changes));

            self::recordModelEvent($model, 'updated', [
                'old' => $original,
                'new' => $changes,
            ]);
        });

        static::deleted(function (Model $model): void {
            self::recordModelEvent($model, 'deleted', [
                'attributes' => Arr::except($model->getAttributes(), self::$sensitiveEventFields),
            ]);
        });

        if (method_exists(static::class, 'restored')) {
            static::restored(function (Model $model): void {
                self::recordModelEvent($model, 'restored', []);
            });
        }
    }

    /**
     * @param  array<string, mixed>  $payload
     */
    private static function recordModelEvent(Model $model, string $action, array $payload): void
    {
        $streamName = Str::snake(class_basename($model));
        $streamId = (string) ($model->getKey() ?? 'unknown');
        $eventType = "{$streamName}.{$action}";
        $message = sprintf('%s #%s was %s', class_basename($model), $streamId, $action);

        app(EventRecorder::class)->record(
            streamName: $streamName,
            streamId: $streamId,
            eventType: $eventType,
            message: $message,
            payload: $payload,
            institutionId: isset($model->institution_id) ? (int) $model->institution_id : null,
        );
    }
}
