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

## API

| Method | Path | Does |
| --- | --- | --- |
| GET | `/api/boards` | List boards |
| POST | `/api/boards` | Create a board with To Do, In Progress and Done columns |
| GET | `/api/boards/{id}` | Board with its columns and tasks |
| PUT | `/api/boards/{id}` | Rename or describe a board |
| DELETE | `/api/boards/{id}` | Delete a board and everything on it |
| POST | `/api/boards/{id}/columns` | Add a column |
| PUT | `/api/columns/{id}` | Rename a column |
| PUT | `/api/columns/{id}/position` | Reorder a column |
| DELETE | `/api/columns/{id}` | Delete a column and its tasks |
| POST | `/api/columns/{id}/tasks` | Add a task |
| GET | `/api/tasks/{id}` | Get a task |
| PUT | `/api/tasks/{id}` | Edit a task |
| PUT | `/api/tasks/{id}/position` | Move a task within or between columns |
| DELETE | `/api/tasks/{id}` | Delete a task |

Positions start at 0. Errors come back as problem details (RFC 9457).
There is no authentication yet, so don't expose the API publicly.

```bash
curl -X POST http://localhost:8080/api/boards -H 'Content-Type: application/json' -d '{"name":"Roadmap"}'
```

## Tests

Backend tests need Docker running. They start their own throwaway PostgreSQL.

```bash
cd backend && ./mvnw verify
```

```bash
cd frontend && npm test -- --watch=false
```
