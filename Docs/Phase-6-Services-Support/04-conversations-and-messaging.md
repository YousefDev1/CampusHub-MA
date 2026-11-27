# Task 04: Private Conversations & Real-Time Cursor-Paginated Messaging

**Module:** `App\Modules\Messaging`  
**Tables (6):** `conversations`, `conversation_members`, `messages`, `message_attachments`, `message_receipts`, `message_reactions`  
**Endpoints (12):**  
- `GET /api/v1/conversations`  
- `POST /api/v1/conversations`  
- `GET /api/v1/conversations/{conversationId}`  
- `GET /api/v1/conversations/{conversationId}/messages` *(Keyset Cursor Pagination)*  
- `POST /api/v1/conversations/{conversationId}/messages` *(Supports `Idempotency-Key`)*  
- `PATCH /api/v1/messages/{messageId}`  
- `DELETE /api/v1/messages/{messageId}`  
- `POST /api/v1/messages/{messageId}/reactions`  
- `DELETE /api/v1/messages/{messageId}/reactions/{reactionCode}`  
- `POST /api/v1/conversations/{conversationId}/read`  
- `POST /api/v1/conversations/{conversationId}/members`  
- `DELETE /api/v1/conversations/{conversationId}/members/{userId}`

**Dependencies:** Phase 0 (`IdempotencyService`, `OutboxService`), Phase 1 (`users`), Task 05 (`user_blocks`), Phase 4 (`media_files`)

---

## 1. Purpose

Deliver private, tenant-isolated 1:1 direct messages, group conversations, and department support channels with **O(1) keyset cursor pagination**, idempotent message delivery, WebSocket broadcasting over authenticated private channels (`private-conversation.{conversationPublicId}`), offline push notifications, bounded edit/delete retention windows, and scalable `last_read_message_id` read pointers.

---

## 2. Database Migrations

### 2.1 `conversations`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `type` | `VARCHAR(32)` | NO | — | Enum: `direct`, `group`, `department_support` |
| `direct_pair_hash` | `CHAR(64)` | Yes | `NULL` | `UNIQUE` (`uq_conversations_direct_pair`); SHA-256 of `"{institutionId}:{minUserId}:{maxUserId}"` when `type = direct` — prevents duplicate 1:1 DM races! |
| `title` | `VARCHAR(160)` | Yes | `NULL` | Group or department thread title (`NULL` for `direct`) |
| `department_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Optional target for `department_support`; FK → `departments.id` (`ON DELETE RESTRICT`) |
| `created_by` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `last_message_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Denormalized pointer for fast `/conversations` inbox without N+1! |
| `last_message_at` | `DATETIME` | Yes | `NULL` | UTC |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_conversations_public_id (public_id)`
- `UNIQUE uq_conversations_direct_pair (direct_pair_hash)`
- `INDEX idx_conversations_inst_last_msg (institution_id, last_message_at DESC)`

### 2.2 `conversation_members`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `conversation_id` | `BIGINT UNSIGNED` | NO | — | FK → `conversations.id` (`ON DELETE CASCADE`) |
| `user_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `role` | `VARCHAR(24)` | NO | `'member'` | Enum: `owner`, `admin`, `member` |
| `joined_at` | `DATETIME` | NO | — | UTC |
| `left_at` | `DATETIME` | Yes | `NULL` | `NULL` = active member (`left_at IS NOT NULL` revokes future read/write & WebSocket access) |
| `active_member_flag` | `TINYINT` | Yes | `GENERATED` | `IF(left_at IS NULL, 1, NULL)` `STORED` — ensures 1 active membership per user/conversation |
| `last_read_message_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Primary scalable read-state pointer |
| `muted_until` | `DATETIME` | Yes | `NULL` | Suppresses push notifications until UTC timestamp |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_conv_member_active (conversation_id, user_id, active_member_flag)`
- `INDEX idx_conv_member_user_active (user_id, left_at, conversation_id)`

### 2.3 `messages`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key (keyset cursor column) |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `conversation_id` | `BIGINT UNSIGNED` | NO | — | FK → `conversations.id` (`ON DELETE RESTRICT`) |
| `sender_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `client_message_id` | `VARCHAR(128)` | Yes | `NULL` | Client UUID/ULID for send deduplication |
| `message_type` | `VARCHAR(24)` | NO | `'text'` | Enum: `text`, `media`, `system` |
| `body` | `TEXT` | Yes | `NULL` | Text body (replaced or hidden in API resource when tombstoned) |
| `reply_to_message_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `messages.id` (`ON DELETE SET NULL`) |
| `edited_at` | `DATETIME` | Yes | `NULL` | UTC |
| `deleted_at` | `DATETIME` | Yes | `NULL` | Soft tombstone deletion preserving conversation continuity/moderation evidence |
| `created_at` | `DATETIME` | NO | — | UTC |

**Indexes & Constraints:**
- `UNIQUE uq_messages_public_id (public_id)`
- `UNIQUE uq_messages_client_dedup (conversation_id, sender_id, client_message_id)`
- `INDEX idx_messages_conv_cursor (conversation_id, id DESC)` *(Powers `WHERE conversation_id = ? AND id < ? ORDER BY id DESC LIMIT ?`)*

### 2.4 `message_attachments`, `message_receipts` & `message_reactions`
- **`message_attachments`**: `id`, `message_id` (FK `CASCADE`), `media_id` (FK `RESTRICT`), `sort_order`, `created_at`. `UNIQUE (message_id, media_id)`.
- **`message_receipts`**: `id`, `message_id` (FK `CASCADE`), `user_id` (`CASCADE`), `delivered_at`, `read_at`. `UNIQUE (message_id, user_id)`. *(Populated ONLY for `direct` and groups `<= 25` active members; larger threads rely exclusively on `conversation_members.last_read_message_id` to avoid write amplification!)*
- **`message_reactions`**: `id`, `message_id` (FK `CASCADE`), `user_id` (`CASCADE`), `reaction_code` (`VARCHAR(32)`), `created_at`. `UNIQUE (message_id, user_id, reaction_code)`.

---

## 3. Application Services

### 3.1 `ConversationService`
1. **`createOrGetDirect(User $actor, User $recipient)`**:
   - Verify `$actor->institution_id === $recipient->institution_id` and `$actor->id !== $recipient->id`.
   - **Block Check:** Reject if either `$actor` blocked `$recipient` or `$recipient` blocked `$actor` (`403 USER_BLOCKED`).
   - Compute deterministic `direct_pair_hash` over sorted IDs `[min, max]`.
   - Inside `DB::transaction()`: find existing `Conversation` by `direct_pair_hash` or create atomically (`catch` unique collision and re-fetch so concurrent DM creation never duplicates!). Ensure both active `conversation_members` rows exist.
2. **`createGroup(User $actor, CreateGroupDTO $dto)`**:
   - Validates all member public IDs exist in same institution and none have blocked `$actor`.
   - Creates `Conversation(type = group)`, assigns `$actor` as `owner`, remaining users as `member`.

### 3.2 `MessagingService`
1. **`fetchMessagesCursor(User $actor, Conversation $conversation, ?int $cursorId, int $limit)`**:
   - Authorize active membership (`ConversationPolicy::view`).
   - Execute indexed keyset cursor query:
     ```sql
     SELECT ... FROM messages
     WHERE conversation_id = ? AND id < ?
     ORDER BY id DESC LIMIT ?
     ```
   - Eager load `sender:id,public_id,name,avatar_media_id`, `attachments.mediaFile`, `reactions`, `replyTo.sender`.
   - Return `next_cursor` (smallest `id` in slice encoded safely) and `has_more` (`count > $limit`) — zero `COUNT(*)` or `OFFSET`!
2. **`sendMessage(User $actor, Conversation $conversation, SendMessageDTO $dto)`** (`throttle:messaging` + `Idempotency-Key` / `client_message_id`):
   - Authorize active membership (`left_at IS NULL`).
   - For `direct` conversations: verify **neither participant has blocked the other** right now (`403 USER_BLOCKED`).
   - Validate optional `reply_to_message_id` belongs to the **same** `$conversation->id` (`422 INVALID_REPLY_TARGET`).
   - Validate `media_ids` belong to `$actor` and are not `infected`.
   - Inside `DB::transaction()`:
     - Insert `Message`, `message_attachments`, update `conversations.last_message_id` & `last_message_at`, advance sender's `last_read_message_id`, insert `OutboxEvent` (`message.sent`).
   - **Post-Commit:** Broadcast `MessageSent` onto authorized private channel `private-conversation.{$conversation->public_id}` (excluding sender if `toOthers()`) + queue chunked push notifications for offline/unmuted members.
3. **`editMessage` / `deleteMessage`**:
   - `editMessage`: only sender within configurable `chat.message_edit_window_minutes` (default 15m), updates `body` + `edited_at`.
   - `deleteMessage`: sender or group `owner`/`admin`; sets `deleted_at = now('UTC')`; `MessageResource` serializes deleted tombstone (`body: null, is_deleted: true, attachments: []`) while preserving DB row for moderation evidence.
4. **`markRead(User $actor, Conversation $conversation, string $lastMessagePublicId)`**:
   - Updates `conversation_members.last_read_message_id = GREATEST(COALESCE(last_read_message_id, 0), $targetMsg->id)` so out-of-order requests never move read cursor backwards!

---

## 4. Broadcasting Authorization (`routes/channels.php`)
```php
Broadcast::channel('conversation.{conversationPublicId}', function (User $user, string $conversationPublicId) {
    return ConversationMember::query()
        ->whereHas('conversation', fn ($q) => $q->where('public_id', $conversationPublicId)->where('institution_id', $user->institution_id))
        ->where('user_id', $user->id)
        ->whereNull('left_at')
        ->exists();
});
```

---

## 5. Form Requests, Resources & Policies

- **`CreateConversationRequest`**: `type` (`required|in:direct,group,department_support`), `recipient_id` (`required_if:type,direct|string|size:26`), `title` (`required_if:type,group|string|min:2|max:160`), `member_ids` (`required_if:type,group|array|min:1|max:200`), `department_id` (`required_if:type,department_support|string|size:26`).
- **`SendMessageRequest`**: `client_message_id` (`nullable|string|max:128`), `message_type` (`sometimes|in:text,media`), `body` (`nullable|string|max:5000|required_without:media_ids`), `media_ids` (`sometimes|array|max:10`), `reply_to_message_id` (`nullable|string|size:26`).
- **`MessageResource`**: renders `id` (ULID), `message_type`, `body` (`null` if tombstoned), `is_deleted`, `sender`, `attachments` (signed URL metadata, never `object_key`), `reactions` aggregated counts + `reacted_by_me`, `created_at`, `edited_at`.
- **`ConversationPolicy`**: strictly enforces active membership (`left_at IS NULL`) and same `institution_id`. Non-members and removed members receive `403`/`404`.

---

## 6. Error Codes

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `USER_BLOCKED` | Either user in a DM pair has blocked the other |
| `403` | `NOT_CONVERSATION_MEMBER` | User is not an active member or has left/been removed |
| `422` | `MESSAGE_EDIT_WINDOW_EXPIRED` | Edit attempted past `chat.message_edit_window_minutes` |
| `422` | `INVALID_REPLY_TARGET` | `reply_to_message_id` belongs to a different conversation |
