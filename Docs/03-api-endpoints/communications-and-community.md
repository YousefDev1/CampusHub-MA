# Communications & Community Endpoints

All paths are relative to `/api/v1` and require `jwt.auth`.

## Announcements

Management endpoints (`POST`, `PUT`, `DELETE`, `publish`, `pin`) require `role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor,student_affairs_staff`.

| Method | Path | Role Restriction | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/announcements` | — | List announcements |
| `POST` | `/announcements` | Admin / Dept Head / Registrar / Instructor / Student Affairs | Create an announcement |
| `GET` | `/announcements/{announcement}` | — | Show announcement details |
| `PUT` | `/announcements/{announcement}` | Admin / Dept Head / Registrar / Instructor / Student Affairs | Update an announcement |
| `DELETE` | `/announcements/{announcement}` | Admin / Dept Head / Registrar / Instructor / Student Affairs | Delete an announcement |
| `POST` | `/announcements/{announcement}/publish` | Admin / Dept Head / Registrar / Instructor / Student Affairs | Publish a draft announcement |
| `POST` | `/announcements/{announcement}/read` | — | Mark announcement as read |
| `POST` | `/announcements/{announcement}/pin` | Admin / Dept Head / Registrar / Instructor / Student Affairs | Toggle pin status on an announcement |

## Notifications

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/notifications` | List notifications for the authenticated user |
| `GET` | `/notifications/unread-count` | Get unread notification count |
| `POST` | `/notifications/read-all` | Mark all notifications as read |
| `POST` | `/notifications/{notification}/read` | Mark a single notification as read |
| `DELETE` | `/notifications/{notification}` | Delete a notification |
| `GET` | `/notifications/preferences` | Get notification channel preferences |
| `PUT` | `/notifications/preferences` | Update notification channel preferences |

## Events

Event management (`POST`, `PUT`/`PATCH`, `DELETE`, `attendees`) requires `role:super_admin,university_admin,campus_admin,faculty_admin,student_affairs_staff`.

| Method | Path | Role Restriction | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/me/events` | — | List events the authenticated user is registered for |
| `GET` | `/events` | — | List campus events |
| `POST` | `/events` | Admin / Student Affairs | Create an event |
| `GET` | `/events/{event}` | — | Show event details |
| `PUT`/`PATCH` | `/events/{event}` | Admin / Student Affairs | Update an event |
| `DELETE` | `/events/{event}` | Admin / Student Affairs | Delete an event |
| `POST` | `/events/{event}/register` | — | Register for an event |
| `DELETE` | `/events/{event}/register` | — | Cancel event registration |
| `POST` | `/events/{event}/check-in` | — | Check in to an event |
| `POST` | `/events/{event}/feedback` | — | Submit event feedback |
| `GET` | `/events/{event}/attendees` | Admin / Student Affairs | List event attendees |

## Community (Posts, Comments, Groups & Clubs)

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/community/posts` | List community feed posts |
| `POST` | `/community/posts` | Create a community post |
| `GET` | `/community/posts/{post}` | Show a community post |
| `PUT`/`PATCH` | `/community/posts/{post}` | Update a community post (author or admin) |
| `DELETE` | `/community/posts/{post}` | Delete a community post |
| `POST` | `/community/posts/{post}/like` | Toggle like on a post |
| `POST` | `/community/posts/{post}/save` | Toggle save/bookmark on a post |
| `GET` | `/community/saved` | List saved posts for the authenticated user |
| `GET` | `/community/posts/{post}/comments` | List comments on a post |
| `POST` | `/community/posts/{post}/comments` | Add a comment to a post |
| `GET` | `/community/groups` | List community groups |
| `POST` | `/community/groups` | Create a community group (`type=group` or `club`) |
| `PUT`/`PATCH` | `/community/groups/{group}` | Update a community group (owner/admin or staff) |
| `DELETE` | `/community/groups/{group}` | Delete a community group (owner/admin or staff) |
| `POST` | `/community/groups/{group}/join` | Join a group |
| `POST` | `/community/groups/{group}/leave` | Leave a group |
| `GET` | `/community/groups/{group}/posts` | List posts in a group |
| `POST` | `/community/groups/{group}/posts` | Create a post in a group |
| `GET` | `/community/clubs` | List campus clubs (filtered by `type=club`) |
| `POST` | `/community/clubs` | Create a campus club (`type=club`) |
| `PUT`/`PATCH` | `/community/clubs/{club}` | Update a campus club (owner/admin or staff) |
| `DELETE` | `/community/clubs/{club}` | Delete a campus club (owner/admin or staff) |
| `POST` | `/community/clubs/{club}/join` | Join a campus club |
| `POST` | `/community/clubs/{club}/leave` | Leave a campus club |

## Conversations & Messaging

Broadcasting auth is mounted via `Broadcast::routes(['middleware' => ['jwt.auth']])`.

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/conversations` | List conversations for the authenticated user |
| `POST` | `/conversations` | Create a new conversation |
| `GET` | `/conversations/{conversation}` | Show conversation details |
| `POST` | `/conversations/{conversation}/read` | Mark conversation as read |
| `POST` | `/conversations/{conversation}/members` | Add a member to a conversation |
| `DELETE` | `/conversations/{conversation}/members/{user}` | Remove a member from a conversation |
| `GET` | `/conversations/{conversation}/messages` | List messages in a conversation |
| `POST` | `/conversations/{conversation}/messages` | Send a message in a conversation |
| `PATCH` | `/messages/{message}` | Edit a message |
| `DELETE` | `/messages/{message}` | Delete a message |
| `POST` | `/messages/{message}/reactions` | Add a reaction to a message |
| `DELETE` | `/messages/{message}/reactions/{reactionCode}` | Remove a reaction from a message |

## User Blocking & Content Moderation

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/me/blocks` | List users blocked by the authenticated user |
| `POST` | `/users/{user}/block` | Block a user |
| `DELETE` | `/users/{user}/block` | Unblock a user |
| `POST` | `/content-reports` | Report inappropriate content |
| `GET` | `/content-reports` | List content moderation reports (`role:super_admin,university_admin,campus_admin,student_affairs_staff,support_agent`) |
| `PATCH` | `/content-reports/{report}` | Review/update a content report status & moderation action (`role:super_admin,university_admin,campus_admin,student_affairs_staff,support_agent`) |

## Service Requests, Support Tickets & Complaints

> **Note:** `/requests/*` routes are mobile compatibility aliases for `/service-requests/*`.

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/service-catalogue` | List available campus services |
| `POST` | `/service-catalogue` | Create a service catalogue item (`role:super_admin,university_admin,campus_admin,registrar,student_affairs_staff`) |
| `PUT`/`PATCH` | `/service-catalogue/{serviceCatalogue}` | Update a service catalogue item (`role:super_admin,university_admin,campus_admin,registrar,student_affairs_staff`) |
| `DELETE` | `/service-catalogue/{serviceCatalogue}` | Delete a service catalogue item (`role:super_admin,university_admin,campus_admin,registrar,student_affairs_staff`) |
| `GET` | `/service-requests` (or `/requests`) | List service requests |
| `POST` | `/service-requests` (or `/requests`) | Submit a service request |
| `GET` | `/service-requests/{serviceRequest}` (or `/requests/{serviceRequest}`) | Show service request details |
| `PUT`/`PATCH` | `/service-requests/{serviceRequest}` (or `/requests/{serviceRequest}`) | Update a service request |
| `PATCH` | `/service-requests/{serviceRequest}/status` (or `/requests/{serviceRequest}/status`) | Update service request status |
| `POST` | `/service-requests/{serviceRequest}/documents` (or `/requests/{serviceRequest}/documents`) | Upload supporting document for a service request |
| `GET` | `/complaints` | List complaints |
| `POST` | `/complaints` | Submit a complaint |
| `GET` | `/complaints/{complaint}` | Show complaint details |
| `PATCH` | `/complaints/{complaint}/status` | Update complaint status (`role:super_admin,university_admin,student_affairs_staff`) |
| `GET` | `/support-tickets` | List support tickets |
| `POST` | `/support-tickets` | Create a support ticket |
| `GET` | `/support-tickets/{ticket}` | Show support ticket details |
| `PATCH` | `/support-tickets/{ticket}/status` | Update support ticket status (`role:super_admin,university_admin,support_agent`) |
| `POST` | `/support-tickets/{ticket}/reply` | Reply to a support ticket |
| `POST` | `/support-tickets/{ticket}/rate` | Rate support ticket resolution |
