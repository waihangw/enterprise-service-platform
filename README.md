# Enterprise Service Platform

[![Backend CI](https://github.com/waihangw/enterprise-service-platform/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/waihangw/enterprise-service-platform/actions/workflows/backend-ci.yml)

A portfolio-grade enterprise application demonstrating full-stack engineering practices: Spring Boot REST APIs, Clean Architecture-inspired separation, PostgreSQL persistence, event-driven integration, Angular UI (planned), automated tests and CI/CD.

> **Status:** Backend foundation — in active development. This is a fictional portfolio project and is not affiliated with or derived from any employer's proprietary systems.

## Technology
- Java 21, Spring Boot 3.4
- Spring Web, Spring Data JPA, Bean Validation
- Spring Security, OAuth2 Resource Server, JWT (HMAC-SHA256), BCrypt password hashing
- PostgreSQL
- Apache Kafka (Spring Kafka, transactional outbox)
- Maven
- Docker Compose
- GitHub Actions
- Planned: Angular dashboard

## Current capabilities
- Health endpoint
- Create and list customers
- Create and list service requests
- Enforce service-request lifecycle transitions (`OPEN` → `IN_PROGRESS` → `RESOLVED` → `CLOSED`, with a supported reopen path)
- Persist status-change audit history
- Protect updates with optimistic locking
- Persist versioned service-request integration events in a transactional outbox
- Publish versioned outbox envelopes to Kafka with retry tracking and duplicate-safe event IDs
- Consume Kafka events and record processed event IDs atomically, making duplicate delivery safe
- Retry failed Kafka deliveries with bounded backoff and route exhausted messages to a dedicated dead-letter topic (`.DLT`)
- Validate request payloads and return consistent API errors
- Manage PostgreSQL schema with Flyway migrations
- Register accounts with BCrypt-hashed passwords and issue short-lived JWT access tokens
- Enforce stateless, role-based API access (`USER`, `SUPPORT`, `ADMIN`); public registration can only create `USER` accounts

## Architecture

The backend follows a pragmatic layered architecture, organised by business capability:

- **API layer:** REST controllers own HTTP routing, request validation and response mapping.
- **Application layer:** service classes coordinate use cases and transaction boundaries.
- **Persistence layer:** Spring Data repositories isolate database access.
- **Domain/persistence model:** entities represent customer and service-request state; lifecycle rules reject invalid transitions.
- **Audit trail:** each request creation and status transition is recorded in the same transaction.
- **Event delivery:** service-request events are written to a PostgreSQL outbox in the same transaction as the business change. A scheduled publisher claims rows using `FOR UPDATE SKIP LOCKED`, publishes them to Kafka, and records broker acknowledgement.
- **Concurrency:** service requests use JPA optimistic locking to avoid silent lost updates. Outbox workers use row-level locking to avoid concurrent publishers claiming the same pending event.
- **Schema management:** Flyway owns database schema changes; Hibernate validates mappings rather than mutating schemas.
- **Security:** stateless JWT bearer authentication, BCrypt password hashing, explicit endpoint role policies and externally configurable signing secret. Public self-registration cannot assign elevated roles.

The outbox publisher provides **at-least-once delivery**: if Kafka accepts a message but the database transaction fails before recording `published_at`, the message may be sent again. The UUID event ID is included in the versioned envelope and used as the Kafka message key. The consumer validates the key against the envelope and uses PostgreSQL `INSERT ... ON CONFLICT DO NOTHING` with a primary-key constraint to ensure each event ID is recorded once, including concurrent duplicate deliveries. Consumer failures are retried twice by default with a one-second fixed delay; after retries are exhausted, the original message and diagnostic headers are published to the source topic's `.DLT` companion topic. Retry count, delay and DLT suffix are configurable through environment variables. Failed sends remain pending and have their attempt count and last error recorded.
- **Shared layer:** cross-cutting API concerns such as health checks and exception handling.

Controllers do not call repositories directly. Read-only use cases use read-only transactions. Service-request listing uses an explicit entity graph so the customer relationship is fetched for response mapping without globally changing the entity association to eager loading.

### Test strategy

- JUnit 5 and Mockito unit tests cover application-service rules, status transitions and controller delegation/mapping.
- Authentication integration tests verify registration, password hashing, token issuance, unauthorized access and role enforcement.
- PostgreSQL integration tests run against a dedicated PostgreSQL service in CI (and the local Docker Compose database during development), exercising real migrations, persistence, REST endpoints, validation, status transitions, audit history and transactional outbox persistence.
- Outbox publisher unit tests verify broker acknowledgement handling and retry recording.
- Kafka consumer integration tests use Testcontainers to run a real Kafka broker, verify event consumption, prove duplicate delivery is persisted only once, and verify malformed events reach the dead-letter topic after retry handling.
- JaCoCo generates an HTML/XML coverage report during Maven `verify`.
- Latest verified CI run: **47 tests passed, 0 failures, 0 errors, 0 skipped** ([GitHub Actions run #108](https://github.com/waihangw/enterprise-service-platform/actions/runs/51774491551)). This run starts a real Kafka broker through Testcontainers and verifies malformed-message dead-letter routing.
- Latest JaCoCo coverage across the backend: **93.00% line** (332/357), **95.42% instruction** (1,647/1,726), **96.15% branch** (50/52), and **92.41% method** (134/145). The report is available as the `backend-jacoco-report` artifact in run #108.
- GitHub Actions runs `mvn clean verify` against a PostgreSQL 16 service and uploads the JaCoCo report as a workflow artifact.

Run tests and generate coverage locally:

```bash
cd backend
mvn clean verify
```

Open `backend/target/site/jacoco/index.html` to inspect line and branch coverage. Coverage is a measurement, not proof of correctness; important business rules and failure paths should have explicit tests.

```text
enterprise-service-platform/
├── backend/
│   ├── src/main/java/com/waihang/esp/
│   │   ├── customer/
│   │   ├── servicerequest/
│   │   └── shared/
│   └── src/main/resources/
├── frontend/                 # Angular application (planned)
├── infra/
├── .github/workflows/
└── docker-compose.yml
```

## Run locally

Requirements: Java 21, Maven 3.9+, Docker (to start the local PostgreSQL database for integration tests).

1. Start PostgreSQL:
   ```bash
   docker compose up -d postgres kafka
   ```
2. Start the API:
   ```bash
   cd backend
   mvn spring-boot:run
   ```
3. Check health: `GET http://localhost:8080/api/health`

The default local database configuration is intended for development only. Do not use the sample credentials in production.

## API overview

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/health` | Public health check |
| POST | `/api/auth/register` | Register a standard user account |
| POST | `/api/auth/token` | Authenticate and issue a JWT (30-minute expiry) |
| POST | `/api/customers` | Create a customer |
| GET | `/api/customers` | List customers |
| POST | `/api/service-requests` | Create a service request |
| GET | `/api/service-requests` | List service requests |
| PATCH | `/api/service-requests/{id}/status` | Change request status |
| GET | `/api/service-requests/{id}/history` | Retrieve status audit history |

### Example: create a customer
```json
{
  "name": "Alex Tan",
  "email": "alex.tan@example.com"
}
```

### Example: create a service request
```json
{
  "customerId": 1,
  "title": "Unable to access account",
  "description": "The customer cannot sign in."
}
```

### Example: move a request through its lifecycle
`PATCH /api/service-requests/1/status`

```json
{
  "status": "IN_PROGRESS",
  "note": "Assigned to the support team."
}
```

Allowed transitions:
- `OPEN → IN_PROGRESS`
- `IN_PROGRESS → RESOLVED`
- `RESOLVED → IN_PROGRESS` (reopen)
- `RESOLVED → CLOSED`

Invalid transitions return `409 Conflict`. Every creation and successful status change is recorded in the audit history.

## Authentication and authorisation

- Register: `POST /api/auth/register` with `fullName`, `email`, and a password of at least 12 characters.
- Login: `POST /api/auth/token` with `email` and `password`; use the returned access token as `Authorization: Bearer <token>`.
- Public registration always assigns `USER`. Elevated `SUPPORT` and `ADMIN` roles must be provisioned by a trusted operator; clients cannot request them during registration.
- `USER` can create service requests. `SUPPORT` and `ADMIN` can manage customers and service requests.
- Set a unique, randomly generated Base64 JWT signing key of at least 256 bits using `JWT_SECRET`. The checked-in fallback is for local development only and must never be used in production.

## Roadmap
- [x] Spring Boot project foundation and PostgreSQL integration
- [x] Customer and service-request REST API foundations
- [x] Unit tests with JUnit 5 and Mockito
- [x] PostgreSQL integration tests using a dedicated PostgreSQL CI service
- [x] Request lifecycle rules and transactional audit history
- [x] Flyway schema migrations and optimistic locking
- [x] Kafka event publishing with a transactional outbox and retry tracking
- [x] Kafka consumer with database-backed idempotency and Testcontainers integration tests\n- [ ] Asynchronous notifications
- [ ] Angular dashboard and management screens
- [x] JWT authentication and role-based access control
- [x] Backend CI pipeline with PostgreSQL integration tests
- [ ] Dockerised full-stack deployment
- [ ] OpenAPI documentation and architecture diagrams

## Engineering principles
- Keep HTTP, business logic and persistence concerns separated.
- Validate input at API boundaries.
- Avoid exposing persistence entities as public API contracts.
- Add tests alongside each business capability.
- Keep secrets out of source control.

## License
MIT
