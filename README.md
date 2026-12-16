# EventSphere – Event Discovery & Ticketing Platform

EventSphere is a production-oriented full-stack event discovery, management, booking, payment, and QR ticketing platform built with **Java 21**, **Spring Boot 4.2.0**, **Neon Serverless PostgreSQL**, **Flyway**, and **React + TypeScript + Vite**.

## Architecture Overview

See [docs/architecture.md](docs/architecture.md) for the full modular monolith architecture, Neon PostgreSQL strategy, security/RBAC design, concurrency controls, payment SPI, and QR check-in flows.

### Tech Stack

- **Backend**: Java 21, Spring Boot 4.2.0, Spring Web, Spring Data JPA (Hibernate), Spring Security (JWT + Refresh Token Rotation), Spring Validation, Spring Mail, Spring Actuator, WebSocket, OpenAPI/Swagger, ZXing, JUnit 5, Mockito.
- **Database**: Neon Serverless PostgreSQL + Flyway migrations.
- **Frontend**: React, TypeScript, Vite, Tailwind CSS, React Router, TanStack Query, Axios, React Hook Form, Zod, Lucide React.

## Existing Project Baseline (Phase 1 Inspection)

- Maven project (`com.eventsphere:eventsphere`, Java 21, Spring Boot `4.2.0`) with Maven Wrapper (`mvnw` / `mvnw.cmd`).
- Pre-configured starters: `webmvc`, `data-jpa`, `flyway` (+ `flyway-database-postgresql`), `security`, `validation`, `mail`, `actuator`, `postgresql`, `lombok`, and Spring Boot 4.2.0 test starters.
- Entry point: `src/main/java/com/eventsphere/eventsphere/EventsphereApplication.java`.

## Neon PostgreSQL & Local Setup (Phase 2)

1. Copy `.env.example` to `.env` (`.env` is gitignored and must never be committed).
2. Set your **Neon Serverless PostgreSQL** connection values:
   - `SPRING_DATASOURCE_URL`: Neon **pooled** (`-pooler`) JDBC URL with `?sslmode=require`
   - `SPRING_FLYWAY_URL`: Neon **direct** (non-pooler) JDBC URL with `?sslmode=require` (recommended for Flyway advisory locks)
   - `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` (and `SPRING_FLYWAY_USER` / `SPRING_FLYWAY_PASSWORD` if separate)
3. Profiles:
   - `dev` (default): enables Swagger UI (`/swagger-ui.html`) and detailed `/actuator/health`.
   - `prod`: disables Swagger UI by default, restricts health details, enforces `ddl-auto=validate`.
   - `test`: isolated test profile in `src/test/resources/application-test.yml` using Testcontainers PostgreSQL (`postgres:16-alpine`) when Docker is available.
4. Health & OpenAPI endpoints:
   - `GET /api/v1/health` — verifies API and live PostgreSQL connectivity (`SELECT 1`).
   - `GET /actuator/health` — Spring Boot Actuator health check.
   - `GET /swagger-ui.html` — OpenAPI 3 UI (in `dev`).

## 12-Phase Delivery Roadmap

1. **Phase 1 – Project Inspection & Architecture** *(Completed)*: Repository audit, modular monolith boundaries, Neon DB strategy, security/concurrency/payment design, project documentation.
2. **Phase 2 – Spring Boot Setup & Neon PostgreSQL Connection** *(Completed)*: Profiles (`dev`, `test`, `prod`), HikariCP/Neon TLS config, `.env.example`, OpenAPI, common API response/exception framework, `V1__baseline_extensions.sql`, `/api/v1/health`.
3. **Phase 3 – Database Design & Flyway Migrations** *(Completed)*: Full 20-table normalized PostgreSQL schema (`V2__create_core_schema.sql`, `V3__seed_platform_defaults.sql`), matching JPA entities & Spring Data JPA repositories across all domain modules, UTC `TIMESTAMPTZ`, `NUMERIC(19, 4)` + ISO-4217 currency codes, and pessimistic locking queries.
4. **Phase 4 – Authentication & RBAC** *(Completed)*: Registration (ATTENDEE/ORGANIZER), email verification, BCrypt(12), JJWT 0.13 access tokens, refresh token family rotation & reuse detection, password reset, login lockout & sliding-window rate limiting, user profile endpoints, and Super Admin user/organizer approval RBAC.
5. **Phase 5 – Event & Venue Management** *(Completed)*: Public & Admin categories, IANA-timezone-validated venues with ownership checks, event lifecycle (`DRAFT` -> `PENDING_APPROVAL` -> admin approval -> `PUBLISHED` / `REJECTED` / `CANCELLED`), and dynamic JPA Specification discovery (search, category, date, city/country, price range, featured, pagination).
6. **Phase 6 – Ticket Types & Inventory** *(Completed)*: `REGULAR`, `VIP`, `EARLY_BIRD`, `STUDENT`, `FREE` ticket tiers, sale-window & capacity-budget validation, sold-quantity protection on updates, and deterministic `PESSIMISTIC_WRITE` inventory reservation/release engine.
7. **Phase 7 – Booking & Reservation Management** *(Completed)*: Idempotent booking creation (`Idempotency-Key`), unique `ES-` booking references, server-side gross/fee/net calculation, instant confirmation for `FREE` tiers, TTL reservation expiration scheduler restoring inventory, ownership-enforced cancellation, and booking confirmation hook.
8. **Phase 8 – Payment Integration** *(Completed)*: Provider-independent `PaymentProvider` SPI (`SandboxPaymentProvider`, `ChapaPaymentProvider`, `TelebirrPaymentProvider`), idempotent initialization, HMAC/RSA webhook signature verification + replay protection (`payment_webhook_events`), server-side amount/currency verification, partial/full refunds, and admin reconciliation.
9. **Phase 9 – QR Ticket Generation & Verification** *(Completed)*: Cryptographically unpredictable HMAC-signed QR payloads, ZXing PNG rendering, automatic ticket issuance/invalidation on booking confirmation/refund/cancellation, organizer staff provisioning & assignment, atomic `FOR UPDATE` check-in validation with immutable audit logs, and STOMP WebSocket live attendance broadcasts.
10. **Phase 10 – Frontend & User Portals** *(Completed)*: React 19, TypeScript, Vite 6, Tailwind CSS v4, React Router, TanStack Query, Axios (single-flight refresh token rotation), React Hook Form + Zod, Lucide React — public discovery pages, auth flows, and Attendee, Organizer, Event Staff (camera/manual QR scanner), and Super Admin portals.
11. **Phase 11 – Notifications & Analytics** *(Completed)*: Async email delivery (`NotificationEmailSender`), transactional booking/ticket/cancellation/refund notifications, scheduled 24-hour event reminders, verified attendee reviews, SQL-backed Organizer and Super Admin analytics (separating gross, fees, refunds, and net revenue), and Admin system settings endpoints.
12. **Phase 12 – Testing, Security Hardening & Deployment** *(Completed)*: Concurrent inventory & QR check-in safety tests, fail-fast `prod` startup config validator (`ProductionConfigValidator`), hardened HTTP security headers (HSTS, CSP, Permissions-Policy), Docker multi-stage builds (`Dockerfile`, `frontend/Dockerfile`), Nginx reverse proxy (`frontend/nginx.conf`), and `compose.yaml` orchestration for Neon PostgreSQL.

## Production Deployment (Docker + Neon PostgreSQL)

1. Copy `.env.example` to `.env` and populate production values:
   - `SPRING_PROFILES_ACTIVE=prod`
   - `SPRING_DATASOURCE_URL` (Neon `-pooler` URL with `?sslmode=require`)
   - `SPRING_FLYWAY_URL` (Neon direct non-pooler URL with `?sslmode=require`)
   - `JWT_SECRET` (Base64-encoded key >= 32 decoded bytes, e.g. `openssl rand -base64 32`)
   - Real SMTP and Chapa/Telebirr credentials (sandbox payments are rejected when `prod` profile is active)
2. Build and start both services:
   ```bash
   docker compose up --build -d
   ```
   - Frontend is served via Nginx on `http://localhost` (proxying `/api/` and `/ws/` to the backend container).
   - Backend healthcheck runs at `GET /actuator/health`.

## Enterprise, Social, Real-Time & International Extensions (`V5`–`V9`)

- **QR Attendance & Live Polls**: Organizer camera/manual QR gate scanner (`jsqr` + WebSocket live stats), CSV attendance exports, live audience polls, event sponsors, downloadable resources (ticket-holder gated), and attendee networking directory.
- **Social Engagement & Real-Time Direct Chat**: Likes, nested Comments & Replies, multi-channel Share, Saved Bookmarks, and WebSocket STOMP (`/ws`) + REST direct messaging between Organizers, Attendees, Event Staff, and Super Admins.
- **Internationalization & Multi-Currency**: 6 UI languages (`en`, `am`, `fr`, `es`, `ar` with RTL layout, `de`), indicative currency conversion (`ETB`, `USD`, `EUR`, `GBP`, `KES`, `AED`, `CAD`), light/dark mode, and Hybrid/Virtual gated streams.
- **Account Security & Governance**: Email OTP & TOTP Authenticator 2FA, 30+ persisted account settings, password eye toggles, contact support inbox, Admin/Organizer batch & individual email broadcasts, full Admin User CRUD, organizer multi-rail payouts (`TELEBIRR`, `CBE_BANK`, `CHAPA_BANK`, `SWIFT_IBAN`, `WISE`, `STRIPE_EXPRESS`, `PAYPAL`), and immutable system audit logs.

## CI/CD (GitHub Actions + GHCR)

Configured in [ci-cd.yml](.github/workflows/ci-cd.yml) and [dependabot.yml](.github/dependabot.yml):

- **`backend-ci`**: Runs `./mvnw -B verify` on JDK 21 (92 tests including Flyway `V1`–`V9` schema parity & Testcontainers PostgreSQL).
- **`frontend-ci`**: Runs `npm ci`, `npm run typecheck`, `npm test`, and `npm run build` on Node 22.
- **`docker-build-and-smoke`**: Validates `compose.yaml` and builds multi-stage backend & frontend Docker images.
- **`publish-ghcr-cd`**: Automatically publishes `eventsphere-backend` and `eventsphere-frontend` images to GitHub Container Registry (`ghcr.io`) on pushes to `main` (and supports optional webhook deployment via `ENABLE_AUTO_DEPLOY=true` + `DEPLOY_WEBHOOK_URL`).


