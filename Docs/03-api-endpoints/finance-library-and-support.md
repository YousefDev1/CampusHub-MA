# Finance, Library & Support Endpoints

All paths are relative to `/api/v1`. Unless marked **Public**, all endpoints require `jwt.auth`.

## Finance & Payments

| Method | Path | Auth / Middleware | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/finance/assessments` | `jwt.auth` | List fee assessments for the authenticated user / tenant |
| `POST` | `/finance/assessments` | `jwt.auth`, `role:super_admin,university_admin,finance_officer` | Create a new student fee assessment |
| `GET` | `/finance/transactions` | `jwt.auth` | List payment transactions |
| `POST` | `/finance/payment-intents` | `jwt.auth`, `idempotency` | Create a payment intent (`Idempotency-Key` supported) |
| `POST` | `/finance/refunds` | `jwt.auth` | Request a refund |
| `PATCH` | `/finance/refunds/{refund}/status` | `jwt.auth`, `role:super_admin,university_admin,finance_officer` | Approve, reject, or complete a refund request |
| `POST` | `/webhooks/payments/{provider}` | Public (HMAC-signed) | Receive payment provider webhook callbacks |

## Library

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/library/books` | `jwt.auth` | Search/list library books |
| `GET` | `/library/books/{book}` | `jwt.auth` | Show book details and availability |
| `POST` | `/library/books` | `jwt.auth`, `role:super_admin,university_admin,campus_admin,librarian` | Create a library book and initial copies |
| `PUT`/`PATCH` | `/library/books/{book}` | `jwt.auth`, `role:super_admin,university_admin,campus_admin,librarian` | Update a library book |
| `DELETE` | `/library/books/{book}` | `jwt.auth`, `role:super_admin,university_admin,campus_admin,librarian` | Delete a library book (blocked if active loans exist) |
| `POST` | `/library/loans` | `jwt.auth` | Borrow a book |
| `POST` | `/library/loans/{id}/return` | `jwt.auth` | Return a borrowed book by loan ID |
| `POST` | `/library/returns` | `jwt.auth` | Return a borrowed book |
| `GET` | `/library/reservations` | `jwt.auth` | List active book reservations |
| `POST` | `/library/reservations` | `jwt.auth` | Reserve a book |
| `DELETE` | `/library/reservations/{reservation}` | `jwt.auth` | Cancel a book reservation |
| `GET` | `/library/history` | `jwt.auth` | Get borrowing and return history |

## FAQs

FAQ management (`POST`, `PUT`, `DELETE`) requires `role:super_admin,university_admin,campus_admin,student_affairs_staff,support_agent`.

| Method | Path | Auth / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/faqs` | `jwt.auth` | List frequently asked questions |
| `POST` | `/faqs` | `jwt.auth`, Admin / Student Affairs / Support Agent | Create an FAQ |
| `PUT` | `/faqs/{faq}` | `jwt.auth`, Admin / Student Affairs / Support Agent | Update an FAQ |
| `DELETE` | `/faqs/{faq}` | `jwt.auth`, Admin / Student Affairs / Support Agent | Delete an FAQ |
| `POST` | `/faqs/{faq}/helpful` | `jwt.auth` | Mark an FAQ as helpful |
