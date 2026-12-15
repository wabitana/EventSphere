# EventSphere – System & Software Architecture

## 1. Architectural Style & Repository Layout

EventSphere uses a **Modular Monolith** backend in Java 21 / Spring Boot 4.2.0 paired with a **React + TypeScript + Vite** single-page application in `frontend/`, backed by **Neon Serverless PostgreSQL** with Flyway schema migrations.

### Repository Structure

```text
eventsphere/
├── pom.xml                                 # Maven build (Java 21, Spring Boot 4.2.0)
├── mvnw / mvnw.cmd                         # Maven Wrapper (3.10.2)
├── .env.example                            # Environment variable template (Phase 2)
├── docs/
│   └── architecture.md                     # This architecture blueprint
├── src/
│   ├── main/
│   │   ├── java/com/eventsphere/eventsphere/
│   │   │   ├── EventsphereApplication.java
│   │   │   ├── common/                     # Shared infrastructure (API envelope, exceptions, auditing, time, pagination)
│   │   │   ├── config/                     # Global configs (Security, OpenAPI, CORS, WebSocket, Async, Scheduling)
│   │   │   ├── auth/                       # Registration, login, JWT, refresh rotation, verification, password reset
│   │   │   ├── user/                       # Profiles, roles, organizer approval, admin user management
│   │   │   ├── category/                   # Event categories
│   │   │   ├── venue/                      # Event venues & timezone/location metadata
│   │   │   ├── event/                      # Event lifecycle, discovery, search, filtering, moderation
│   │   │   ├── ticket/                     # Ticket types, pricing, inventory & concurrency locks
│   │   │   ├── booking/                    # Reservations, expiration, confirmation, cancellation, idempotency
│   │   │   ├── payment/                    # Provider-independent SPI, Chapa/Telebirr/Sandbox adapters, webhooks
│   │   │   ├── qr/                         # Cryptographic ticket codes & ZXing QR rendering
│   │   │   ├── checkin/                    # Staff assignments, atomic QR validation, check-in audit logs
│   │   │   ├── notification/               # Async email delivery & in-app notifications
│   │   │   ├── review/                     # Attendee event reviews & ratings
│   │   │   └── analytics/                  # Organizer & Super Admin SQL-backed analytics
│   │   └── resources/
│   │       ├── application.yml             # Base config (profiles: dev, test, prod)
│   │       └── db/migration/               # Versioned Flyway SQL migrations (V1__*.sql)
│   └── test/                               # Unit, WebMvc, DataJpa, Security, Concurrency & Integration tests
└── frontend/                               # React + TypeScript + Vite + Tailwind CSS SPA (Phase 10)
```

---

## 2. Backend Module Design & Dependency Boundaries

Each feature module follows strict internal layering:

```text
<module>/
├── controller/     # HTTP/WebSocket endpoints, auth annotations, request validation; delegates to service
├── service/        # Transactional business logic, ownership checks, orchestration
├── repository/     # Spring Data JPA interfaces & custom queries (no business rules)
├── entity/         # JPA entities (never returned directly from controllers)
├── dto/            # Request & response Java records
├── mapper/         # Explicit mapping between entities and DTOs
└── validation/     # Custom Jakarta Bean Validation constraints/validators (where needed)
```

### Module Dependency Rules

1. **No Controller-to-Repository calls**: Controllers depend only on Services and Mappers/DTOs.
2. **No Entity leakage**: Public REST responses always return immutable DTOs (`record` classes).
3. **Acyclic Module Graph**:
   - `common` and `config` have zero dependencies on business modules (except `config` wiring `auth` security filters/UserDetails).
   - `user` owns account identity & roles; `auth` depends on `user` and `notification`.
   - `event` depends on `user`, `category`, and `venue`.
   - `ticket` depends on `event`.
   - `booking` depends on `user`, `event`, and `ticket`.
   - `payment` depends on `booking` (or domain interfaces/events to avoid tight coupling).
   - `qr` depends on `ticket` / `booking` issuance contracts; generates cryptographic tokens & QR images.
   - `checkin` depends on `event`, `user`, `booking`/`ticket` (issued digital tickets), and `qr`.
   - `notification` listens to domain events (`ApplicationEventPublisher` / `@TransactionalEventListener(phase = AFTER_COMMIT)`) or exposes narrow service interfaces so modules stay decoupled.
   - `review` depends on `event`, `user`, and `booking` (to verify attended/confirmed bookings).
   - `analytics` queries read-only projections/repositories across `event`, `booking`, `payment`, `checkin`, `user`, and `category`.

---

## 3. Neon PostgreSQL Database Architecture

EventSphere targets **Neon Serverless PostgreSQL**.

### Connection & Migration Strategy

- **Two URL pattern for Neon**:
  - **Runtime (`SPRING_DATASOURCE_URL`)**: Neon pooled connection string (`-pooler` endpoint) with `sslmode=require`, `ApplicationName=eventsphere`.
  - **Flyway Migrations (`SPRING_FLYWAY_URL`)**: Neon direct (unpooled) connection string with `sslmode=require`, avoiding PgBouncer transaction-pooling limitations on PostgreSQL advisory locks used by Flyway.
- **HikariCP Tuning for Neon Serverless**:
  - `maximum-pool-size`: conservative (e.g., `10` in prod, `5` in dev) to respect serverless connection limits.
  - `minimum-idle`: `1` or `2` so Neon compute can scale to zero when idle in dev.
  - `max-lifetime`: `300000` (5 min) / `keepalive-time`: `60000` (1 min) / `connection-timeout`: `20000` to cleanly handle Neon compute wake-up and idle recycling.
- **Schema Governance**:
  - `spring.jpa.hibernate.ddl-auto=validate` in `dev` and `prod` (Flyway owns all DDL).
  - Test profile uses isolated PostgreSQL (Testcontainers or dedicated test schema/DB; never H2 silently masking Postgres locking/SQL differences in integration tests).

### Core Data Conventions

- **Primary Keys**: `UUID` (application/DB generated) or `BIGSERIAL` — standardized on `UUID` (`uuid` in PostgreSQL) for public/external IDs to prevent enumeration.
- **Timestamps**: All persisted timestamps use `TIMESTAMPTZ` stored in **UTC** (`Instant` in Java). Venues/Events store an explicit IANA `timezone` string (e.g., `Africa/Addis_Ababa`, `UTC`) for local display and scheduling calculations.
- **Money**: `NUMERIC(19, 4)` (`BigDecimal` in Java) paired with ISO-4217 `currency` (`VARCHAR(3)`, e.g., `ETB`, `USD`).
- **Concurrency & Audit**: `created_at`, `updated_at`, and optimistic `@Version` (`BIGINT`) where concurrent updates occur, plus `SELECT ... FOR UPDATE` pessimistic row locks for inventory and check-in critical sections.

### Core Entity Groups (Implemented in Phase 3)

| Module | Tables | Key Constraints & Indexes |
| --- | --- | --- |
| `user` / `auth` | `users`, `refresh_tokens`, `verification_tokens`, `password_reset_tokens`, `organizer_profiles` | Unique `users.email`; hashed tokens only; `refresh_tokens(family_id, token_hash, revoked_at)` |
| `category` / `venue` | `categories`, `venues` | Unique `categories.slug`; venue `timezone`, capacity |
| `event` | `events` | Unique `events.slug`; FK `organizer_id`, `category_id`, `venue_id`; status check constraint; indexes on `(status, start_at)` |
| `ticket` | `ticket_types` | FK `event_id`; `available_quantity >= 0`, `available_quantity <= total_quantity`, `price >= 0` |
| `booking` | `bookings`, `booking_items`, `idempotency_keys` | Unique `booking_reference`; unique `(user_id, idempotency_key)` or `(scope, idempotency_key)`; `expires_at` index |
| `payment` | `payments`, `payment_transactions`, `payment_webhook_events` | Unique `payment_reference`, `provider_reference`; unique `(provider, provider_event_id)` for replay protection |
| `qr` / `checkin` | `issued_tickets`, `event_staff_assignments`, `checkin_logs` | Unique `ticket_code_hash` / `ticket_token`; unique `(event_id, staff_user_id)`; atomic `status` transition |
| `review` / `notification` | `reviews`, `notifications` | Unique `(event_id, user_id)` on `reviews`; `notifications(user_id, is_read, created_at)` |

---

## 4. Security & RBAC Design

### Roles

1. `SUPER_ADMIN`: Full platform administration, organizer approval, event moderation, category management, transaction oversight, platform settings.
2. `ORGANIZER`: Create/update/delete own draft events, submit events for approval, publish approved events, manage ticket types, assign `EVENT_STAFF`, view own sales/attendance analytics.
3. `ATTENDEE`: Discover events, create bookings, pay for bookings, view/download own tickets, submit reviews for attended events, manage own notifications/profile.
4. `EVENT_STAFF`: Access only explicitly assigned events (`event_staff_assignments`), scan/verify QR tickets, view check-in history for assigned events.

### Security Controls

- **Passwords**: `BCryptPasswordEncoder` (strength >= 12); plaintext passwords never logged or persisted.
- **Tokens**:
  - Short-lived stateless **JWT Access Token** (HMAC-SHA256 / RSA-256, signed via externalized secret/key).
  - Opaque **Refresh Token** stored as SHA-256 hash in PostgreSQL with **token family rotation**; reuse of a rotated/revoked token invalidates the entire token family.
  - Email verification & password reset tokens stored hashed with single-use expiry.
- **Authorization**: Deny-by-default Spring Security filter chain + `@PreAuthorize` + service-layer **resource ownership / staff-assignment verification** (`event.organizerId == currentUserId`, `booking.userId == currentUserId`, `staffAssignmentExists(eventId, currentUserId)`).
- **Rate Limiting & Hardening**: Login/auth endpoint rate limiting (IP + account identifier), strict CORS allowlist, security headers (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Strict-Transport-Security`), centralized `@RestControllerAdvice` sanitizing internal errors.

---

## 5. Critical Transactional Flows

### 5.1 Ticket Reservation & Concurrency Control (Anti-Overselling)

1. Client sends `POST /api/v1/bookings` with `Idempotency-Key` header.
2. Service checks `idempotency_keys` for `(userId, endpoint, key)`:
   - Matching completed request -> returns stored response without mutating inventory.
   - In-flight duplicate -> returns `409 Conflict`.
3. Within `@Transactional`:
   - Lock `ticket_types` rows in deterministic ID order using `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) to prevent deadlocks and race conditions.
   - Validate event is `PUBLISHED`, sale window is active, `quantity <= maxPerOrder`, and `available_quantity >= requestedQuantity`.
   - Decrement `available_quantity` atomically.
   - If total == `0` (explicitly `FREE` ticket types only), booking transitions directly to `CONFIRMED` and issues digital tickets immediately.
   - Otherwise, create `PENDING` booking with `expires_at = now + reservationTtl` (e.g., 15 minutes).
4. Background scheduler periodically transitions expired `PENDING` bookings to `EXPIRED` and atomically restores `available_quantity`.

### 5.2 Provider-Independent Payment Flow

- `PaymentProvider` SPI interface:
  - `initializePayment(PaymentInitRequest)` -> checkout URL & provider reference
  - `verifyPayment(String providerReference)` -> authoritative server-side verification result
  - `verifyWebhookSignature(HttpHeaders, String rawBody)` -> boolean
  - `parseWebhookEvent(String rawBody)` -> normalized event DTO
  - `refund(PaymentRefundRequest)` -> refund result
- Adapters:
  - `SandboxPaymentProvider` (isolated dev/test adapter with explicit profile/flag guard)
  - `ChapaPaymentProvider` (Ethiopian ETB/USD Chapa API adapter)
  - `TelebirrPaymentProvider` (Ethiopian Telebirr API adapter)
- **Trust Boundary**: Frontend redirects never confirm a booking. Confirmation occurs only after webhook signature verification + deduplication in `payment_webhook_events` + server-to-server `verifyPayment(...)` check matching expected amount and currency.

### 5.3 Cryptographic QR Generation & Atomic Check-In

- Upon booking confirmation, `qr` + `ticket` issues one `issued_tickets` record per unit:
  - `ticket_code`: cryptographically random 128-bit+ token (`SecureRandom`, Base64URL) or HMAC-SHA256 signed payload; stored hashed (`ticket_code_hash`) with unique index + masked/unique serial.
  - ZXing generates PNG QR bytes on demand or for email attachment.
- Check-in (`POST /api/v1/checkin/verify`):
  - Verifies caller has `EVENT_STAFF` (assigned to the ticket's event) or `ORGANIZER` (owner of the event).
  - Performs atomic conditional update / pessimistic row lock on `issued_tickets`:
    - If `status != 'VALID'`, rejects with specific reason (`ALREADY_USED`, `CANCELLED`, `REFUNDED`, `WRONG_EVENT`).
    - Atomically sets `status = 'USED'`, `checked_in_at = UTC_NOW`, `checked_in_by = staffUserId`, and inserts an immutable `checkin_logs` entry.
  - Publishes real-time attendance update over WebSocket (`/topic/events/{eventId}/attendance`).

---

## 6. API & Frontend Standards

### REST API Conventions

- Base path: `/api/v1`
- Standard response wrapper (`ApiResponse<T>`): `{ success, message, data, timestamp, traceId }`
- Paginated wrapper (`PagedResponse<T>`): `{ content, page, size, totalElements, totalPages, last }`
- Error responses: RFC 7807 `ProblemDetail` or unified `ApiErrorResponse` with field-level validation errors.
- OpenAPI 3 documentation via `springdoc-openapi` (`/swagger-ui.html`, `/v3/api-docs`).

### Frontend Architecture (`frontend/`)

- **Stack**: React, TypeScript, Vite, Tailwind CSS, React Router, TanStack Query, Axios, React Hook Form, Zod, Lucide React.
- **Auth & Token Handling**: Axios request interceptor attaches access token; response interceptor handles `401` single-flight refresh rotation; route guards (`RequireAuth`, `RequireRole`) mirror backend RBAC strictly for UX (backend remains authoritative).
- **Portals**: Public discovery pages + dedicated portals for Attendee, Organizer, Event Staff (with camera/manual QR scanner), and Super Admin — all wired to live backend endpoints with loading, empty, and error states.

---

## 7. Security Hardening & Production Deployment

- **Startup Guards**: `ProductionConfigValidator` (`@Profile("prod")`) fails fast on boot if `JWT_SECRET` is missing, malformed Base64, under 32 decoded bytes, or if `app.payment.sandbox.enabled` is enabled.
- **HTTP Security Headers**: `SecurityConfig` sets `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, HSTS (`max-age=31536000; includeSubDomains`), Content Security Policy (`default-src 'self'; frame-ancestors 'none'; object-src 'none'; base-uri 'self'`), Permissions-Policy (`geolocation=(), microphone=(), camera=(self)`), and `Referrer-Policy: strict-origin-when-cross-origin`.
- **Containerization**: Multi-stage backend `Dockerfile` (non-root Temurin 21 JRE), multi-stage `frontend/Dockerfile` (Node 22 build + Nginx 1.27 Alpine reverse proxy in `frontend/nginx.conf`), and `compose.yaml` configured for external Neon Serverless PostgreSQL (`SPRING_DATASOURCE_URL` pooled + `SPRING_FLYWAY_URL` direct).
