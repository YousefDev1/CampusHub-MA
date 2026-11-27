# Task 01: Campus Community — Social Feed, Groups, Comments & Moderation

**Module:** `App\Modules\Community`  
**Tables (6):** `social_posts`, `social_post_media`, `social_comments`, `social_reactions`, `social_groups`, `social_group_members`  
**Endpoints (16):**  
- `GET /api/v1/community/feed` *(Cursor Paginated)*  
- `POST /api/v1/community/posts`  
- `GET /api/v1/community/posts/{postId}`  
- `PATCH /api/v1/community/posts/{postId}`  
- `DELETE /api/v1/community/posts/{postId}`  
- `GET /api/v1/community/posts/{postId}/comments`  
- `POST /api/v1/community/posts/{postId}/comments`  
- `POST /api/v1/community/posts/{postId}/reactions`  
- `DELETE /api/v1/community/posts/{postId}/reactions`  
- `GET /api/v1/community/groups`  
- `POST /api/v1/community/groups`  
- `GET /api/v1/community/groups/{groupId}`  
- `POST /api/v1/community/groups/{groupId}/join`  
- `POST /api/v1/community/groups/{groupId}/leave`  
- `GET /api/v1/community/groups/{groupId}/feed` *(Cursor Paginated)*  
- `POST /api/v1/community/groups/{groupId}/moderators`

**Dependencies:** Phase 1 (`users`, `roles`), Phase 4 (`media_files`), Phase 6 (`user_blocks`, `content_reports`)

---

## 1. Core Business Rules (§6.10)

1. **Strict Separation from Official Announcements:** Community social posts are user-generated campus conversations and MUST NEVER appear inside `/announcements` or impersonate official university notices.
2. **Privacy Isolation:** Community API resources expose **only** minimal public author identity (`id` ULID, `name`, `avatar_url`, optional public badge/department name if `privacy_settings_json` permits) — **never** private student numbers, personal phone numbers, emails, GPA, or addresses!
3. **Institution Policy Gating:** `platform_settings` key `community.students_can_create_public_posts` & `community.students_can_create_groups` control whether students may publish institution-wide or only inside joined groups.
4. **Blocking & Moderation Integration:** Posts/comments authored by blocked users (`user_blocks` bidirectional) are filtered out of the viewer's feed; reporting reuses Phase 6 `POST /content-reports` capturing immutable `target_snapshot_json`.

---

## 2. Database Migrations

### 2.1 `social_groups`
- `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `campus_id` (nullable `RESTRICT`), `name`, `slug`, `description`, `category` (`club|academic|sports|arts|department`), `privacy` (`public|private|approval_required`), `created_by` (`RESTRICT`), `members_count` (`INT UNSIGNED DEFAULT 0`), `status` (`active|archived|suspended`), timestamps.
- `UNIQUE (institution_id, slug)`, `INDEX idx_groups_inst_status (institution_id, status, members_count DESC)`.

### 2.2 `social_group_members`
- `id`, `institution_id` (`RESTRICT`), `social_group_id` (FK `CASCADE`), `user_id` (`RESTRICT`), `role` (`owner|moderator|member`), `status` (`pending|active|banned|left`), `active_flag` (`GENERATED` `IF(status IN ('pending','active'), 1, NULL)`), `joined_at`, timestamps.
- `UNIQUE (social_group_id, user_id, active_flag)`.

### 2.3 `social_posts` & `social_post_media`
- **`social_posts`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `author_id` (`RESTRICT`), `scope_type` (`institution|campus|faculty|group`), `scope_id` (nullable `BIGINT UNSIGNED`), `social_group_id` (nullable FK → `social_groups.id` `RESTRICT`), `body` (`TEXT`), `comments_count`, `reactions_count`, `status` (`published|hidden_by_moderator|deleted`), timestamps, `deleted_at`.
- `INDEX idx_posts_feed_cursor (institution_id, status, id DESC)`, `INDEX idx_posts_group_cursor (social_group_id, status, id DESC)`.
- **`social_post_media`**: `id`, `social_post_id` (FK `CASCADE`), `media_id` (`RESTRICT`), `sort_order`, `created_at`.

### 2.4 `social_comments` & `social_reactions`
- **`social_comments`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `social_post_id` (FK `CASCADE`), `author_id` (`RESTRICT`), `parent_comment_id` (nullable self-FK `SET NULL`), `body` (`TEXT`), `status` (`published|hidden_by_moderator|deleted`), timestamps, `deleted_at`. `INDEX (social_post_id, status, id)`.
- **`social_reactions`**: `id`, `institution_id` (`RESTRICT`), `social_post_id` (FK `CASCADE`), `user_id` (`CASCADE`), `reaction_type` (`like|celebrate|insightful|support`), `created_at`. `UNIQUE (social_post_id, user_id, reaction_type)`.

---

## 3. Services, Requests, Resources & Policies

- **`CommunityFeedService`**: Serves cursor-paginated feed (`id < $cursor ORDER BY id DESC LIMIT ?`), filtering out hidden/deleted posts, private groups the viewer has not joined, and blocked users (`NOT EXISTS user_blocks`), eager loading `author`, `media`, `group` (zero N+1).
- **`SocialGroupService`**: Transactional `join` (`public` -> `active` + increment `members_count`; `approval_required` -> `pending`), `leave` (blocks sole `owner` from leaving without transferring ownership), `assignModerator` (owner/admin only).
- **Form Requests**: `StoreSocialPostRequest`, `UpdateSocialPostRequest`, `StoreSocialCommentRequest`, `StoreSocialGroupRequest`, `ReactToPostRequest`.
- **Resources**: `SocialPostResource`, `SocialCommentResource`, `SocialGroupResource` (strictly public-safe author fields; private media uses short-lived signed URLs).
- **Policies**: `SocialPostPolicy` (only active group members post/view inside `private` groups; only author can edit/delete own post; moderators hide via `content_reports`), `SocialGroupPolicy`.
