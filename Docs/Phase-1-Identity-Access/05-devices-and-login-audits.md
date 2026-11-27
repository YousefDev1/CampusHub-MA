# Task 05 — User Devices, Login Audits & Audit Log Queries

**Module:** `App\Modules\Identity` & `App\Modules\Reporting`  
**Tables:** `user_devices`, `login_audits`, `audit_logs` (from Phase 0)  
**Endpoints (4):**  
- `GET /api/v1/me/devices`  
- `POST /api/v1/me/devices`  
- `DELETE /api/v1/me/devices/{deviceId}`  
- `GET /api/v1/audit-logs`

**Dependencies:** Task 02 (`users`), Task 03 (`auth`), Phase 0 Task 04 (`audit_logs`)

---

## 1. Purpose

Manage registered Android/iOS push-notification devices per user, persist an immutable authentication security ledger (`login_audits`), and expose an institution-scoped, PII-redacted `GET /audit-logs` endpoint for university administrators and auditors.

---

## 2. Database Migrations

### 2.1 `2026_01_01_100013_create_user_devices_table.php`
| Column | Type | Nullable | Default | Constraints / Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_user_devices_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions(id)` `ON DELETE RESTRICT` |
| `user_id` | `BIGINT UNSIGNED` | No | — | FK → `users(id)` `ON DELETE CASCADE` |
| `device_id` | `VARCHAR(128)` | No | — | App-scoped device installation identifier |
| `platform` | `VARCHAR(16)` | No | — | Enum: `android`, `ios`, `web` |
| `device_name` | `VARCHAR(120)` | Yes | `NULL` | e.g., `"Samsung Galaxy S24"` |
| `push_token` | `VARCHAR(512)` | Yes | `NULL` | FCM / APNs token (excluded from logs & list summaries) |
| `app_version` | `VARCHAR(32)` | Yes | `NULL` | e.g., `"1.4.2"` |
| `os_version` | `VARCHAR(32)` | Yes | `NULL` | e.g., `"Android 15"` |
| `last_seen_at` | `DATETIME` | No | — | UTC |
| `enabled` | `BOOLEAN` | No | `true` | Disabled automatically when FCM reports `UNREGISTERED` |
| `created_at`, `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Constraints:**
- `UNIQUE uk_user_devices_user_device (user_id, device_id)`
- `INDEX idx_user_devices_user_enabled (user_id, enabled)`
- `INDEX idx_user_devices_push_token (push_token(191))` (for fast token reassignment/deactivation when FCM reports stale token)

### 2.2 `2026_01_01_100015_create_login_audits_table.php`
Append-only security event stream. **Never stores plaintext passwords, refresh tokens, or bearer JWTs.**

| Column | Type | Nullable | Default | Constraints / Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `institution_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `institutions(id)` `ON DELETE RESTRICT` |
| `user_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users(id)` `ON DELETE SET NULL` (nullable when unknown email attempted) |
| `event_type` | `VARCHAR(48)` | No | — | Enum: `login_success`, `login_failed`, `logout`, `logout_all`, `token_refresh`, `token_reuse_detected`, `password_reset`, `password_changed`, `account_locked` |
| `ip_address` | `VARCHAR(45)` | Yes | `NULL` | IPv4/IPv6 |
| `user_agent` | `VARCHAR(512)` | Yes | `NULL` | Truncated User-Agent |
| `device_id` | `VARCHAR(128)` | Yes | `NULL` | Client device ID |
| `request_id` | `CHAR(26)` | Yes | `NULL` | Correlation ID |
| `occurred_at` | `DATETIME` | No | — | UTC |
| `metadata_json` | `JSON` | Yes | `NULL` | Non-secret metadata (`{"reason": "bad_password"}`, `{"family_id": "..."}`) |

**Indexes:**
- `INDEX idx_login_audits_user_time (user_id, occurred_at)`
- `INDEX idx_login_audits_inst_event_time (institution_id, event_type, occurred_at)`
- `INDEX idx_login_audits_ip_time (ip_address, occurred_at)`

---

## 3. Enums & Models

- **`DevicePlatform: string`**: `Android = 'android'`, `Ios = 'ios'`, `Web = 'web'`
- **`LoginAuditEventType: string`**: `LoginSuccess`, `LoginFailed`, `Logout`, `LogoutAll`, `TokenRefresh`, `TokenReuseDetected`, `PasswordReset`, `PasswordChanged`, `AccountLocked`
- **`UserDevice`**: Traits `HasFactory`, `HasPublicId`, `ScopedToInstitution`. `$hidden = ['id', 'push_token']` (never echo raw FCM tokens unnecessarily in general listings). Scopes: `scopeActive()` (`where('enabled', true)`), `scopeForInstitution()`.
- **`LoginAudit`**: `const UPDATED_AT = null;`. Immutable guard preventing `update()`/`delete()`.

---

## 4. Application Services

### 4.1 `DeviceService`
1. **`listForUser(User $user): LengthAwarePaginator`**: returns `$user->devices()->orderByDesc('last_seen_at')->paginate(20)`.
2. **`registerOrUpdate(User $user, RegisterDeviceDTO $dto): UserDevice`**:
   - Inside `DB::transaction()`:
     - If `$dto->pushToken` is non-null, disable or clear matching `push_token` on any **other** `UserDevice` rows in the same institution (handles shared/reinstalled devices cleanly so previous owner's notifications don't leak to a new user on the same device!).
     - Upsert `(user_id, device_id)` updating `platform`, `push_token`, `device_name`, `app_version`, `os_version`, `enabled = true`, `last_seen_at = now('UTC')`.
3. **`unregister(User $user, UserDevice $device): void`**: deletes or revokes device (`UserDevicePolicy@delete`) and clears `push_token`.

### 4.2 `AuditLogQueryService`
1. Evaluates allowlisted filters (`action`, `subject_type`, `subject_id`, `actor_id` resolved from ULID, `from`, `to`).
2. Applies `ScopedToInstitution` automatically (only `super_admin` with explicit `institution_id` filter may query across institutions).
3. Eager loads `actor:id,public_id,name` and paginates (`per_page` bounded `1..100`, default `25`).

---

## 5. Form Request Validation Rules

- **`RegisterDeviceRequest`**:
  - `device_id`: `required|string|min:4|max:128`
  - `platform`: `required|in:android,ios,web`
  - `push_token`: `nullable|string|max:512`
  - `device_name`: `nullable|string|max:120`
  - `app_version`: `nullable|string|max:32`
  - `os_version`: `nullable|string|max:32`
- **`ListAuditLogsRequest`**:
  - `action`: `sometimes|string|max:120`
  - `subject_type`: `sometimes|string|max:80`
  - `subject_id`: `sometimes|string|size:26`
  - `actor_id`: `sometimes|string|size:26`
  - `from`: `sometimes|date`
  - `to`: `sometimes|date|after_or_equal:from`
  - `per_page`: `sometimes|integer|min:1|max:100`

---

## 6. API Resource Response Shapes

### `UserDeviceResource`
```json
{
  "id": "01J9XDEV000000000000000001",
  "device_id": "android-pixel8-991a",
  "platform": "android",
  "device_name": "Pixel 8",
  "app_version": "1.4.2",
  "has_push_token": true,
  "enabled": true,
  "last_seen_at": "2026-11-27T01:40:00Z",
  "created_at": "2026-10-01T10:00:00Z"
}
```

### `AuditLogResource` (`GET /audit-logs`)
Returns `id` (`public_id`), `action`, `actor` (`{id, name}`), `actor_role`, `subject_type`, `subject_id`, redacted `before`, redacted `after`, `reason`, `request_id`, `ip_address`, `created_at` (ISO 8601 UTC).

---

## 7. Policy Authorization Rules

- **`UserDevicePolicy`**: Owner-only (`$actor->id === $device->user_id && $actor->institution_id === $device->institution_id`).
- **`AuditLogPolicy`**: `viewAny` → `$actor->hasPermission('reporting.audit_logs.view')`. Strictly institution-scoped (`ScopedToInstitution`).

---

## 8. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `FORBIDDEN` | Non-admin querying `/audit-logs` or user deleting another user's device |
| `404` | `RESOURCE_NOT_FOUND` | Device ULID belongs to another user/institution |

### Edge Cases
1. **Shared Physical Device Push Leakage:** Re-registering an FCM `push_token` under User B automatically clears that `push_token` from User A's prior `UserDevice` row inside a transaction.
2. **Unknown User Login Failures:** `login_audits.user_id` stays `NULL` while recording `ip_address` and `request_id`, never storing the guessed password or email secret in logs if redaction applies.
