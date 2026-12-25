# Enterprise Service Platform

A portfolio-grade enterprise application demonstrating full-stack engineering practices: Spring Boot REST APIs, Clean Architecture-inspired separation, PostgreSQL persistence, event-driven integration, Angular UI (planned), automated tests and CI/CD.

> **Status:** Backend foundation — in active development. This is a fictional portfolio project and is not affiliated with or derived from any employer's proprietary systems.

## Technology
- Java 21, Spring Boot 3.4
- Spring Web, Spring Data JPA, Bean Validation
- PostgreSQL
- Maven
- Docker Compose
- GitHub Actions
- Planned: Angular, Apache Kafka, Testcontainers

## Current capabilities
- Health endpoint
- Create and list customers
- Create and list service requests
- Validate request payloads
- Persist data in PostgreSQL
- Consistent API error responses

## Architecture

The backend is organised by business capability. Controllers handle HTTP concerns, services contain use-case logic, repositories isolate persistence, and domain entities represent core business concepts.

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

Requirements: Java 21, Maven 3.9+, Docker.

1. Start PostgreSQL:
   ```bash
   docker compose up -d postgres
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
| GET | `/api/health` | Health check |
| POST | `/api/customers` | Create a customer |
| GET | `/api/customers` | List customers |
| POST | `/api/service-requests` | Create a service request |
| GET | `/api/service-requests` | List service requests |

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

## Roadmap
- [x] Spring Boot project foundation and PostgreSQL integration
- [x] Customer and service-request REST API foundations
- [ ] Unit and integration tests (JUnit, Mockito, Testcontainers)
- [ ] Request lifecycle rules and audit history
- [ ] Kafka event publishing and asynchronous notifications
- [ ] Angular dashboard and management screens
- [ ] Authentication and role-based access control
- [ ] Dockerised full-stack deployment and CI pipeline
- [ ] OpenAPI documentation and architecture diagrams

## Engineering principles
- Keep HTTP, business logic and persistence concerns separated.
- Validate input at API boundaries.
- Avoid exposing persistence entities as public API contracts.
- Add tests alongside each business capability.
- Keep secrets out of source control.

## License
MIT
