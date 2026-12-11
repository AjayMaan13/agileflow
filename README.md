# AgileFlow

A Kanban task-management web app: Angular frontend, Spring Boot REST API, PostgreSQL.

## Requirements

- Java 21 or newer
- Node.js 22.12 or newer (Angular 21)
- Docker

## Run locally

Start PostgreSQL:

```bash
docker compose up -d --wait
```

Start the API on http://localhost:8080:

```bash
cd backend && ./mvnw spring-boot:run
```

Start the web app on http://localhost:4200:

```bash
cd frontend && npm ci && npm start
```

Health check: http://localhost:8080/actuator/health

If port 5432 is taken, set `DB_PORT` (for example `export DB_PORT=5434`) in both the
Docker and API terminals.

## Tests

The backend test needs PostgreSQL running.

```bash
cd backend && ./mvnw verify
```

```bash
cd frontend && npm test -- --watch=false
```
