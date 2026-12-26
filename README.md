# Vehicle Service Centre Platform

[![Backend CI](https://github.com/waihangw/enterprise-service-platform/actions/workflows/backend-ci.yml/badge.svg?branch=main)](https://github.com/waihangw/enterprise-service-platform/actions/workflows/backend-ci.yml)
[![Frontend CI](https://github.com/waihangw/enterprise-service-platform/actions/workflows/frontend-ci.yml/badge.svg?branch=main)](https://github.com/waihangw/enterprise-service-platform/actions/workflows/frontend-ci.yml)
[![End-to-end](https://github.com/waihangw/enterprise-service-platform/actions/workflows/e2e.yml/badge.svg?branch=main)](https://github.com/waihangw/enterprise-service-platform/actions/workflows/e2e.yml)
[![Deployment](https://github.com/waihangw/enterprise-service-platform/actions/workflows/deployment.yml/badge.svg?branch=main)](https://github.com/waihangw/enterprise-service-platform/actions/workflows/deployment.yml)

A full-stack workshop application that tracks cars from booking to collection, built with Spring Boot, Angular, PostgreSQL and Apache Kafka.

> This is a personal portfolio project with fictional data. It is not affiliated with or derived from any employer's systems.

![Job card board with Booked, In workshop, Ready for collection and Collected columns](docs/dashboard.png)

## Features

- **Job card board:** drag and drop, search by plate, fault or owner, and urgent jobs listed first
- **Customers and vehicles:** each job card records the vehicle, mileage and priority
- **Controlled lifecycle:** only valid status changes are accepted, and each one is recorded in the job history
- **Reliable events:** a transactional outbox publishes to Kafka, with retries, duplicate-safe consumption and a dead-letter topic
- **Security:** JWT authentication, BCrypt password hashing and role-based access
- **Operations:** Docker Compose, Kubernetes manifests, a Jenkins pipeline and Grafana monitoring

## Screenshots

| Job card and history | Sign in |
|---|---|
| ![Detail panel with a note field and status history](docs/request-detail.png) | ![Sign-in page showing the job card lifecycle](docs/sign-in.png) |

**Grafana monitoring**

![Grafana dashboard with API traffic, response time, heap and outbox backlog](docs/grafana.png)

## Quick start

Requires Docker with Compose v2.

1. Copy `.env.example` to `.env` and set `DEMO_SUPPORT_PASSWORD` (12 to 72 characters).
2. Run `docker compose up --build`.
3. Open `http://localhost:4200` and sign in as `support@example.com` with that password.

Demo mode is for your own machine: ports are bound to `127.0.0.1` only. `docker compose down -v` removes the containers **and their data**.

## Technology

| Area | Tools |
|---|---|
| Backend | Java 21, Spring Boot 3.4, Spring Security, Spring Data JPA, Flyway |
| Frontend | Angular 22, TypeScript |
| Data and messaging | PostgreSQL 16, Apache Kafka |
| Testing | JUnit 5, Mockito, Testcontainers, Vitest, Playwright, JaCoCo |
| Delivery and monitoring | Docker Compose, Kubernetes, Jenkins, GitHub Actions, Prometheus, Grafana |

## Architecture

```mermaid
flowchart LR
    browser[Angular dashboard] -->|REST with JWT| api[Spring Boot API]
    api -->|business change and event<br/>in one transaction| db[(PostgreSQL)]
    db -->|outbox publisher| kafka[[Kafka]]
    kafka --> consumer[Event consumer]
    consumer -->|record processed event once| db
    consumer -.->|after failed retries| dlt[[Dead-letter topic]]
    prometheus[Prometheus] -->|scrapes metrics| api
    grafana[Grafana] --> prometheus
```

The publisher, consumer and API run in the same Spring Boot application, organised by business capability: controllers handle HTTP, services own use cases and transactions, and repositories handle data access.

### Design decisions

- **Transactional outbox:** an event is saved with the change that caused it, so a Kafka outage cannot lose it.
- **At-least-once delivery:** an event may be sent twice. The consumer records each event ID under a primary key, so a repeat has no effect.
- **Ordering:** the service-request ID is the Kafka key, and only a request's oldest unpublished event is eligible to be sent.
- **Retries:** publishing backs off exponentially, up to 20 attempts by default. An exhausted event holds back later events for that request until an operator resets it.
- **Failed consumption:** invalid messages go straight to the `.DLT` topic. Other failures are retried twice first.
- **Concurrency:** optimistic locking prevents lost updates, and `FOR UPDATE SKIP LOCKED` stops two publishers claiming the same event.

## Testing

| Level | What it checks |
|---|---|
| Unit | Business rules, controllers, outbox publisher and consumer |
| Integration | Authentication, roles and persistence on PostgreSQL; event handling on a real Kafka broker |
| Frontend | Sign-in, permissions and status rules |
| End-to-end | A job card from booking to collection in a browser, with every event published and consumed |
| Deployment | Browser tests on a temporary Kubernetes cluster, and Jenkinsfile syntax |

```bash
cd backend && mvn clean verify       # needs PostgreSQL and Docker running
cd frontend && npm ci && npm test
```

The backend coverage report is written to `backend/target/site/jacoco/index.html`.

For a local end-to-end run, start the Compose stack from empty volumes with `DEMO_SUPPORT_PASSWORD` set to the value in `frontend/e2e/service-request.spec.ts`, then run `npm run e2e` in `frontend/`. It needs Google Chrome.

## Run for development

Requirements: Java 21, Maven 3.9+, Node.js 22.22+ and Docker.

```bash
docker compose up -d postgres kafka

export JWT_SECRET="$(openssl rand -base64 32)"
export DEMO_MODE=true DEMO_SUPPORT_PASSWORD="choose-a-long-password"
cd backend && mvn spring-boot:run
```

In a second terminal:

```bash
cd frontend
npm ci
npm start
```

The dashboard is at `http://localhost:4200` and forwards `/api` to the API on port 8080. The default database credentials are for local development only.

## Monitoring

```bash
docker compose --profile monitoring up --build
```

Grafana is at `http://localhost:3000` (read-only, no login) and Prometheus at `http://localhost:9090`, both reachable only from your machine. The API serves metrics on port 8081, apart from the public API. There are no alerts or long-term storage.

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

The `Jenkinsfile` tests both applications and builds their images. From `main`, with the `REGISTRY` parameter set, it also pushes the images and deploys them, rolling back if the rollout fails. Its header lists the tools and credentials it needs. CI validates its syntax but does not execute the pipeline.

## Project structure

```text
enterprise-service-platform/
├── backend/        # Spring Boot API: customer, vehicle, servicerequest (job cards), outbox, consumer, security
├── frontend/       # Angular dashboard and Playwright tests
├── k8s/            # Kubernetes manifests
├── monitoring/     # Prometheus and Grafana configuration
├── jenkins/        # Image used to validate the Jenkinsfile
├── Jenkinsfile
└── docker-compose.yml
```

## API overview

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/health` | Public health check |
| POST | `/api/auth/register` | Register a standard user account |
| POST | `/api/auth/token` | Authenticate and issue a JWT (30-minute expiry) |
| POST | `/api/customers` | Create a customer |
| GET | `/api/customers` | List customers |
| POST | `/api/vehicles` | Register a vehicle |
| GET | `/api/vehicles` | List vehicles |
| POST | `/api/service-requests` | Create a job card |
| GET | `/api/service-requests` | List job cards |
| PATCH | `/api/service-requests/{id}/status` | Change job card status |
| GET | `/api/service-requests/{id}/history` | Retrieve status audit history |

### Example: create a customer
```json
{
  "name": "Alex Tan",
  "email": "alex.tan@example.com"
}
```

### Example: register a vehicle
```json
{
  "customerId": 1,
  "plateNumber": "DEMO 101",
  "make": "Perodua",
  "model": "Myvi",
  "year": 2021
}
```

### Example: create a job card
The API calls a job card a service request.

```json
{
  "vehicleId": 1,
  "title": "Brake noise when stopping",
  "description": "Squeal from the front wheels.",
  "mileage": 38500,
  "priority": "URGENT"
}
```

### Example: move a job card through its lifecycle
`PATCH /api/service-requests/1/status`

```json
{
  "status": "IN_WORKSHOP",
  "note": "Assigned to a technician."
}
```

Allowed transitions:
- `BOOKED → IN_WORKSHOP`
- `IN_WORKSHOP → READY`
- `READY → IN_WORKSHOP` (rework)
- `READY → COLLECTED`

Invalid transitions return `409 Conflict`. Every creation and successful status change is recorded in the audit history.

## Authentication and authorisation

- Register: `POST /api/auth/register` with `fullName`, `email`, and a password of at least 12 characters.
- Login: `POST /api/auth/token` with `email` and `password`; use the returned access token as `Authorization: Bearer <token>`.
- Public registration always assigns `USER`. Elevated `SUPPORT` and `ADMIN` roles must be provisioned by a trusted operator; clients cannot request them during registration.
- `SUPPORT` and `ADMIN` can manage customers, vehicles and job cards. `USER` accounts have no access to these until accounts are linked to customer records.
- Set a unique, randomly generated Base64 JWT signing key of at least 256 bits using `JWT_SECRET`. There is no default, so the application will not start without it.

## Roadmap

- [ ] Promised completion time, with overdue jobs highlighted
- [ ] Service history per vehicle
- [ ] Quote approval before work starts
- [ ] Bulk vehicle import from CSV
- [ ] Notify the customer when the car is ready
- [ ] Pagination and login rate limiting
- [ ] Link user accounts to customer records
- [ ] OpenAPI documentation
- [ ] Python API regression and performance tests

## License

[MIT](LICENSE)
