# Enterprise Service Platform

![Dashboard showing service requests in Open, In progress, Resolved and Closed columns](docs/dashboard.png)

[![Backend CI](https://github.com/waihangw/enterprise-service-platform/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/waihangw/enterprise-service-platform/actions/workflows/backend-ci.yml)

A portfolio-grade enterprise application demonstrating full-stack engineering practices: Spring Boot REST APIs, Clean Architecture-inspired separation, PostgreSQL persistence, event-driven integration, an Angular dashboard, automated tests and CI/CD.

> **Status:** In active development. This is a fictional portfolio project and is not affiliated with or derived from any employer's proprietary systems.

## Technology
- Java 21, Spring Boot 3.4
- Spring Web, Spring Data JPA, Bean Validation
- Spring Security, OAuth2 Resource Server, JWT (HMAC-SHA256), BCrypt password hashing
- PostgreSQL
- Apache Kafka (Spring Kafka, transactional outbox)
- Maven
- Docker Compose
- GitHub Actions
- Angular 22 dashboard (TypeScript, Vitest)

## Current capabilities
- Angular dashboard: a status board with drag and drop, search, customer and request forms, and a detail panel with history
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
- **Shared layer:** cross-cutting API concerns such as health checks and exception handling.
- **Persistence layer:** Spring Data repositories isolate database access.
- **Domain/persistence model:** entities represent customer and service-request state; lifecycle rules reject invalid transitions.
- **Audit trail:** each request creation and status transition is recorded in the same transaction.
- **Event delivery:** service-request events are written to a PostgreSQL outbox in the same transaction as the business change. A scheduled publisher claims rows using `FOR UPDATE SKIP LOCKED`, publishes them to Kafka, and records broker acknowledgement.
- **Concurrency:** service requests use JPA optimistic locking to avoid silent lost updates. Outbox workers use row-level locking to avoid concurrent publishers claiming the same pending event.
- **Schema management:** Flyway owns database schema changes; Hibernate validates mappings rather than mutating schemas.
- **Security:** stateless JWT bearer authentication, BCrypt password hashing, explicit endpoint role policies and externally configurable signing secret. Public self-registration cannot assign elevated roles.

The outbox publisher provides **at-least-once delivery**: if Kafka accepts a message but the database transaction fails before recording `published_at`, the message may be sent again. The UUID event ID is included in the versioned envelope, and the service-request ID is the Kafka message key so events for one request share a partition. Only the oldest unpublished event of a request is eligible for publishing. The consumer validates the key against the envelope and uses PostgreSQL `INSERT ... ON CONFLICT DO NOTHING` with a primary-key constraint to ensure each event ID is recorded once, including concurrent duplicate deliveries. Invalid messages go straight to the dead-letter topic. Other consumer failures are retried twice by default with a one-second fixed delay; after retries are exhausted, the original message and diagnostic headers are published to the source topic's `.DLT` companion topic. Retry count, delay and DLT suffix are configurable through environment variables. Failed sends are retried with exponential backoff (up to 20 attempts by default), with the attempt count and last error recorded. An event that exhausts its attempts stays in the table and holds back later events for that request until an operator resets it.

Controllers do not call repositories directly. Read-only use cases use read-only transactions. Service-request listing uses an explicit entity graph so the customer relationship is fetched for response mapping without globally changing the entity association to eager loading.

### Test strategy

- JUnit 5 and Mockito unit tests cover application-service rules, status transitions and controller delegation/mapping.
- Authentication integration tests verify registration, password hashing, token issuance, unauthorized access and role enforcement.
- PostgreSQL integration tests run against a dedicated PostgreSQL service in CI (and the local Docker Compose database during development), exercising real migrations, persistence, REST endpoints, validation, status transitions, audit history and transactional outbox persistence.
- Outbox publisher unit tests verify broker acknowledgement handling and retry recording.
- Kafka consumer integration tests use Testcontainers to run a real Kafka broker, verify event consumption, prove duplicate delivery is persisted only once, and verify malformed events reach the dead-letter topic after retry handling.
- JaCoCo generates an HTML/XML coverage report during Maven `verify`.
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
├── frontend/                 # Angular dashboard
├── .github/workflows/
└── docker-compose.yml
```

## Quick start (Docker)

Requires Docker with Compose v2.

1. Copy `.env.example` to `.env` and set `DEMO_SUPPORT_PASSWORD` (12 to 72 characters).
2. Run `docker compose up --build`.
3. Open `http://localhost:4200` and sign in as `support@example.com` with that password.

Demo mode is for your own machine: ports are bound to `127.0.0.1` only. `docker compose down -v` removes the containers and data.

## Run for development

Requirements: Java 21, Maven 3.9+, Docker (for PostgreSQL, Kafka and the integration tests).

1. Start PostgreSQL and Kafka:
   ```bash
   docker compose up -d postgres kafka
   ```
2. Start the API:
   ```bash
   export JWT_SECRET="$(openssl rand -base64 32)"
   cd backend
   mvn spring-boot:run
   ```
3. Check health: `GET http://localhost:8080/api/health`

The default local database configuration is intended for development only. Do not use the sample credentials in production.

## Run the dashboard

Requires Node.js 22.22 or later. Start the API first, then:

```bash
cd frontend
npm ci
npm start
```

Open `http://localhost:4200`. The development server forwards `/api` to port 8080.

New accounts are `USER`, which cannot see service requests. To create a local support account, register it, then promote it:

```bash
curl -X POST http://localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"fullName":"Demo Support","email":"support@example.com","password":"choose-a-long-password"}'
docker compose exec postgres psql -U esp_user -d enterprise_service \
  -c "UPDATE app_users SET role='SUPPORT' WHERE email='support@example.com'"
```

## End-to-end test

The [End-to-end workflow](.github/workflows/e2e.yml) builds and starts every container, takes a request from open to closed in a real browser, and checks that each event was published and consumed.

To run it locally, start from empty volumes with demo mode on and `DEMO_SUPPORT_PASSWORD` set to the password in `frontend/e2e/service-request.spec.ts`, then run `npm ci && npm run e2e` in `frontend/`. It needs Google Chrome.

## Kubernetes

Manifests are in `k8s/`. To try them on a local [kind](https://kind.sigs.k8s.io/) cluster (Bash):

```bash
kind create cluster
docker build -t esp-api:local backend
docker build -t esp-web:local frontend
kind load docker-image esp-api:local esp-web:local

kubectl create namespace esp
kubectl -n esp create secret generic esp-secrets \
  --from-literal=db-password="$(openssl rand -hex 16)" \
  --from-literal=jwt-secret="$(openssl rand -base64 32)" \
  --from-literal=demo-password="choose-a-long-password"
kubectl apply -k k8s/overlays/demo
kubectl -n esp rollout status deployment/api --timeout=5m
kubectl -n esp port-forward service/web 4200:80
```

Open `http://localhost:4200` and sign in as `support@example.com`. `kind delete cluster` removes everything.

This is a demo setup: one Kafka broker without persistent storage, one PostgreSQL instance and no ingress or TLS.

## Jenkins pipeline

The `Jenkinsfile` tests both applications and builds their images. From `main`, with the `REGISTRY` parameter set, it also pushes the images and deploys them, rolling back if the rollout fails. Its header lists the tools and credentials it needs. CI validates its syntax; it does not execute the pipeline.

## Monitoring

```bash
docker compose --profile monitoring up --build
```

Grafana at `http://localhost:3000` opens on a dashboard showing request rate, errors, response time, Java heap and the outbox backlog. It is read-only and needs no login. Prometheus is at `http://localhost:9090`. Both are reachable only from your machine.

The API serves metrics on port 8081 (`MANAGEMENT_PORT`), separate from the public API. Set up monitoring for demo use only: there are no alerts or long-term storage, and it is not part of the Kubernetes manifests. Stop it with `docker compose --profile monitoring down`.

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
- `SUPPORT` and `ADMIN` can manage customers and service requests. `USER` accounts have no access to these until accounts are linked to customer records.
- Set a unique, randomly generated Base64 JWT signing key of at least 256 bits using `JWT_SECRET`. There is no default, so the application will not start without it.

## Roadmap
- [x] Spring Boot project foundation and PostgreSQL integration
- [x] Customer and service-request REST API foundations
- [x] Unit tests with JUnit 5 and Mockito
- [x] PostgreSQL integration tests using a dedicated PostgreSQL CI service
- [x] Request lifecycle rules and transactional audit history
- [x] Flyway schema migrations and optimistic locking
- [x] Kafka event publishing with a transactional outbox and retry tracking
- [x] Kafka consumer with database-backed idempotency and Testcontainers integration tests
- [ ] Asynchronous notifications
- [x] Angular dashboard and management screens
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
