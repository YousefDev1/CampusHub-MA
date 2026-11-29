# Realtime (Pusher) & Push Notifications (FCM)

## 1. Pusher WebSocket Channel Auth

Realtime messaging and conversation events use Laravel Broadcasting with Pusher-compatible private/presence channels.

- **Auth Endpoint:** `GET|POST /api/v1/broadcasting/auth` (protected by `jwt.auth` via `Broadcast::routes(['middleware' => ['jwt.auth']])`).
- **Headers:**
  ```http
  Authorization: Bearer <RS256-JWT-Access-Token>
  Accept: application/json
  ```
- **Behavior:** Returns `200 OK` with the Pusher auth token when the authenticated user is an active member (`left_at IS NULL`) of the target conversation/channel; otherwise returns `403`.
- **Mobile Client Setup:** Configure your Pusher client's `authorizer` / `authEndpoint` to point to `<BASE_URL>/broadcasting/auth` and inject the current `Authorization: Bearer <access_token>` header.

## 2. FCM Device Registration (`/api/v1/devices`)

Register the mobile device's Firebase Cloud Messaging (FCM) token so the backend can deliver push notifications.

- **List registered devices:** `GET /api/v1/devices` (`jwt.auth`)
- **Register / update device:** `POST /api/v1/devices` (`jwt.auth`)
  - Include `push_token` (the FCM registration token string) along with device metadata.
  - Call this after login and whenever the FCM token refreshes (`onNewToken` / `onTokenRefresh`).
- **Unregister device:** `DELETE /api/v1/devices/{device}` (`jwt.auth`)
  - Call on logout (or when disabling push notifications) so the user stops receiving pushes on that device.

## 3. Notification Handling (`/api/v1/notifications`)

All notification endpoints require `jwt.auth`:

- `GET /api/v1/notifications` — List user notifications (paginated).
- `GET /api/v1/notifications/unread-count` — Fetch badge count.
- `POST /api/v1/notifications/read-all` — Mark all notifications as read.
- `POST /api/v1/notifications/{notification}/read` — Mark a single notification as read.
- `DELETE /api/v1/notifications/{notification}` — Delete a notification.
- `GET /api/v1/notifications/preferences` — Fetch notification preferences.
- `PUT /api/v1/notifications/preferences` — Update notification preferences.
