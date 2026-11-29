# Finance, Library & Support Endpoints

All paths are relative to `/api/v1`. Unless marked **Public**, all endpoints require `jwt.auth`.

## Finance & Payments

| Method | Path | Auth / Middleware | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/finance/assessments` | `jwt.auth` | List fee assessments for the authenticated user / tenant |
| `GET` | `/finance/transactions` | `jwt.auth` | List payment transactions |
| `POST` | `/finance/payment-intents` | `jwt.auth`, `idempotency` | Create a payment intent (`Idempotency-Key` supported) |
| `POST` | `/finance/refunds` | `jwt.auth` | Request a refund |
| `POST` | `/webhooks/payments/{provider}` | Public (HMAC-signed) | Receive payment provider webhook callbacks |

## Library

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/library/books` | `jwt.auth` | Search/list library books |
| `GET` | `/library/books/{book}` | `jwt.auth` | Show book details and availability |
| `POST` | `/library/loans` | `jwt.auth` | Borrow a book |
| `POST` | `/library/loans/{id}/return` | `jwt.auth` | Return a borrowed book by loan ID |
| `POST` | `/library/returns` | `jwt.auth` | Return a borrowed book |
| `GET` | `/library/reservations` | `jwt.auth` | List active book reservations |
| `POST` | `/library/reservations` | `jwt.auth` | Reserve a book |
| `DELETE` | `/library/reservations/{reservation}` | `jwt.auth` | Cancel a book reservation |
| `GET` | `/library/history` | `jwt.auth` | Get borrowing and return history |

## FAQs

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/faqs` | `jwt.auth` | List frequently asked questions |
| `POST` | `/faqs/{faq}/helpful` | `jwt.auth` | Mark an FAQ as helpful |
