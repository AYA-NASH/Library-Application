# Backend Guide (Spring Boot)

This document outlines the design patterns, security model, and reliability features of the Library Application backend.

**Contents:** [Architecture](#architecture) · [API Overview](#api-overview) · [Business Rules](#business-rules) · [Security](#security-model) · [Real-Time (SSE)](#real-time-activity-sse) · [Reliability](#reliability) · [Errors](#error-handling) · [Database](#database) · [Config](#environment-configuration)

## Architecture

The backend is built to follow a layered architecture:

```
controller → service → repository → MySQL
     ↑           ↓
    DTO  ←  mapper (MapStruct)  ←  entity
```

- `config/`: for system configurations (e.g., Security, JWT, Swagger, ... ).
- `controller/`: Handles HTTP requests and maps them to service methods.
- `service/`: for core business logic (loans, payments, reading, dashboard, SSE, auth).
- `repository/`(DAO) : Spring Data JPA repositories and projections for analytics.
- `specification/` : Dynamic JPA `Specification`s for book search and filtering.
- `entity/`: Entity classes representing database tables.
- `mapper/`: Mapping Layer for Data conversions between Entities and DTOs.
- `dto/`: Ensures a clear separation between database entities and the data sent over the network.
- `exception/`: Error handling layer for Custom Exceptions, and Global Exception Handling.
- `Dockerfile` : To build the backend container image.

## API Overview

| Base path                                  | Access        | Purpose                                                  |
| ------------------------------------------ | ------------- | -------------------------------------------------------- |
| `/api/register`, `/login`, `/google-login` | Public        | Authentication                                           |
| `/api/refresh`, `/logout`, `/csrf`         | Cookie + CSRF | Rotate or revoke the refresh token                       |
| `/api/books/public`                        | Public        | List, get, and search books (title, categories)          |
| `/api/categories/public`                   | Public        | Categories, counts, and summaries                        |
| `/api/reviews/public`                      | Public        | Reviews for a book                                       |
| `/api/reading/public/{id}/preview`         | Public        | Preview link                                             |
| `/api/books/secure`                        | User          | Checkout, renew, return, current loans                   |
| `/api/history/secure`                      | User          | Checkout history                                         |
| `/api/reviews/secure`                      | User          | Post or get your own review                              |
| `/api/reading/secure/{id}/full`            | User          | Full digital access (each visit is logged for analytics) |
| `/api/interactions/secure`                 | User          | Save and load last-read page                             |
| `/api/payment/secure`                      | User          | Balance, Stripe PaymentIntent, payment completion        |
| `/api/messages/secure`                     | User / Admin  | Submit tickets; admins list open tickets and reply       |
| `/api/admin/secure`                        | Admin         | Book and category CRUD, stock, multipart uploads         |
| `/api/admin/secure/dashboard/main`         | Admin         | Metrics, trends, top books, inventory, SSE stream        |

Full interactive docs: **`/swagger-ui.html`** (OpenAPI 3).

## Business Rules

- **Loan period**: 7 days, and each renewal resets it to 7 days from today.
- **Max active loans**: 5 per user.
- **Checkout blocked if** : No copies left, already borrowed, any overdue loan, or unpaid fees.
- **Renewal blocked if** :The loan is already overdue.
- **Late fee**: \$1 per overdue day, added to the balance when the book is returned.
- **Book deletion** : Soft delete (`deleted_at`), so history stays intact.
- **Uploads** : Covers: JPEG/PNG/WebP. PDFs: up to 10 MB (stored in Cloudinary).

## Security Model

- **Stateless JWT:** `JwtFilter` validates `Authorization: Bearer` tokens. Access tokens expire after **15 minutes**.
- **Refresh tokens:**
  - Random 256-bit token in an **HttpOnly cookie**, valid for **7 days**.
  - **Rotated** on every refresh.
  - **Reuse detection:** if an old token is replayed, all of that user's sessions are revoked. A short grace window lets two tabs refresh at the same time without triggering this.
  - Expired tokens are cleaned up daily.
- **CSRF:** cookie-based token, enforced only on `/refresh` and `/logout` (the only endpoints authenticated by cookie).
- **Google login:** the ID token is verified server-side with `GoogleIdTokenVerifier`, which checks it was issued for `GOOGLE_CLIENT_ID`.
- **Roles:** `USER` / `ADMIN`.
- **Errors:** `RestAuthenticationEntryPoint` and `RestAccessDeniedHandler` return 401 and 403 in the standard JSON error format.

## Real-Time Activity (SSE)

1. Services publish an `ActivityOccurredEvent` for circulation, transaction, and catalog events (borrow, return, renew, late fee, payment, ...).
2. Two listeners handle each event: `ActivityLogService` saves it, and `SseService` pushes it to every connected admin.
3. Admins subscribe at `GET /dashboard/main/activity-stream` (`text/event-stream`, 30-minute emitter timeout).
4. `ActiveUserTracker` counts users seen in the last 5 minutes for the "active users" metric.

## Reliability

- **Resilience4j:**

  | Service    | Retry                           | Circuit breaker                  |
  | ---------- | ------------------------------- | -------------------------------- |
  | Stripe     | 3 attempts, exponential backoff | Opens at 50% failures, 30 s wait |
  | Cloudinary | 3 attempts                      | Opens at 50% failures, 10 s wait |

  Fallbacks raise `ExternalServiceException`, so clients get a clear error instead of a hang.

- **Payment idempotency:** Stripe PaymentIntents and payment completion use idempotency keys, so retries never charge twice.

## Error Handling

- Global exception handler ( A global `@ControllerAdvice` )is used to ensure that all failures (including auth errors) return a consistent JSON schema:

```
  {
    timestamp,
    error,
    message,
    status,
    validationErrors
  }

```

## Database

- **MySQL** The schema is managed by **Liquibase** (`resources/db/changelog`), with Hibernate set to `ddl-auto=none`.
- **Demo seeder** (`dev` / `docker-dev` profiles): on first run it loads `seed/demo-catalog.json` and `seed/demo-interactions.json`, which include books, users, reviews, messages, loans, history, payments, and reading progress. Later runs only repair the demo accounts.

## Environment Configuration

The main System features, and properties are all defined in `resources/application.properties` with placeholders, and values based on supported profile, and the `.env` file.

- **MySQL**: Connection details are managed via Docker Compose.
  The backend reads sensitive configuration (DB credentials, API secrets) from environment variables.

### Profiles

| Profile      | Use                              |
| ------------ | -------------------------------- |
| `dev`        | Local run against local MySQL    |
| `docker-dev` | Docker Compose (MySQL container) |
