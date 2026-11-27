# Task 02: Digital Library Catalog, Circulation & Reservations

**Module:** `App\Modules\Library`  
**Tables (6):** `library_books`, `library_authors`, `library_book_authors`, `library_copies`, `library_loans`, `library_reservations`  
**Endpoints (10):**  
- `GET /api/v1/library/books`  
- `GET /api/v1/library/books/{bookId}`  
- `GET /api/v1/library/books/{bookId}/availability`  
- `POST /api/v1/library/books/{bookId}/reservations`  
- `GET /api/v1/me/library/loans`  
- `GET /api/v1/me/library/reservations`  
- `POST /api/v1/library/loans/{loanId}/renew`  
- `POST /api/v1/library/loans/issue` *(Staff: `library_staff`)*  
- `POST /api/v1/library/loans/{loanId}/return` *(Staff: `library_staff`)*  
- `POST /api/v1/library/books` / `POST /api/v1/library/books/{bookId}/copies` *(Staff)*

**Dependencies:** Phase 1 (`users`, `campuses`, `library_staff` role), Phase 5 (`Notifications`)

---

## 1. Database Migrations

1. **`library_books`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `isbn` (`VARCHAR(20)` nullable), `title`, `description`, `publisher`, `publication_year` (`SMALLINT UNSIGNED`), `language` (`VARCHAR(16)`), `category`, `status` (`active|archived`), timestamps. `FULLTEXT (title, isbn)` + `INDEX (institution_id, status, title)`.
2. **`library_authors`** & **`library_book_authors`**: normalized authors (`id`, `public_id`, `institution_id`, `name`) + pivot `(book_id CASCADE, author_id RESTRICT, sort_order)` with composite PK `(book_id, author_id)`.
3. **`library_copies`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `book_id` (`RESTRICT`), `campus_id` (`RESTRICT`), `barcode` (`VARCHAR(64)`), `shelf_location`, `status` (`available|loaned|reserved_hold|damaged|lost|retired`), timestamps. `UNIQUE (institution_id, barcode)`, `INDEX (book_id, campus_id, status)`.
4. **`library_loans`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `copy_id` (`RESTRICT`), `borrower_id` (`RESTRICT` → `users.id`), `borrowed_at`, `due_at`, `returned_at` (nullable), `renewal_count` (`TINYINT UNSIGNED DEFAULT 0`), `status` (`active|overdue|returned|lost`), `issued_by` (`RESTRICT`), `received_by` (nullable `RESTRICT`), timestamps. `INDEX (borrower_id, status, due_at)`, `INDEX (copy_id, status)`.
5. **`library_reservations`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `book_id` (`RESTRICT`), `campus_id` (nullable `RESTRICT`), `user_id` (`RESTRICT`), `status` (`pending|ready_for_pickup|fulfilled|expired|cancelled`), `requested_at`, `expires_at` (nullable), `active_flag` (`GENERATED` `IF(status IN ('pending','ready_for_pickup'), 1, NULL)`), timestamps. `UNIQUE (book_id, user_id, active_flag)`.

---

## 2. Circulation Services & Concurrency Rules

- **`LibraryLoanService::issue()`**: Locks `LibraryCopy` (`lockForUpdate()`), verifies `status === available` (or matches borrower's `ready_for_pickup` reservation), checks borrower's max active loans quota & overdue holds, creates `LibraryLoan`, sets copy `status = loaned`, writes `AuditLog`.
- **`LibraryLoanService::returnCopy()`**: Locks copy + loan, sets `returned_at = now('UTC')`, `status = returned`, `received_by = $staff->id`. Checks earliest `pending` `library_reservations` row for that book: if found, sets copy `status = reserved_hold`, reservation `status = ready_for_pickup`, `expires_at = now('UTC')->addHours(48)`, and emits `OutboxEvent` (`library.reservation_ready`); else sets copy `status = available`.
- **`LibraryLoanService::renew()`**: Verifies borrower owns loan, `status === active` (not overdue), `renewal_count < max_renewals`, AND **zero pending reservations exist** by other patrons (`409 BOOK_RESERVED_BY_OTHER_PATRON`).
- **Scheduled Job (`ProcessOverdueLoansAndExpiredReservationsJob`)**: Daily transitions past-due loans → `overdue` (queues reminder) and releases expired `ready_for_pickup` holds.
