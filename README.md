# AgileFlow

A Kanban task-management web app: Angular frontend, Spring Boot REST API, PostgreSQL.

![A board with three columns of task cards](docs/screenshots/board.png)

| | |
| --- | --- |
| ![Sign in](docs/screenshots/login.png) | ![Board list](docs/screenshots/boards.png) |
| ![A task with comments](docs/screenshots/task.png) | |

23 API endpoints, 129 backend and 77 frontend tests, 99% backend line coverage. Every
figure and how it was measured is in [docs/measurements.md](docs/measurements.md).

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

Then open http://localhost:4200 and create an account. The dev server forwards `/api` to
the API ([frontend/proxy.conf.json](frontend/proxy.conf.json)), so no CORS setup is needed.

Health check: http://localhost:8080/actuator/health

If port 5432 is taken, set `DB_PORT` (for example `export DB_PORT=5434`) in both the
Docker and API terminals.

## Using the app

- Drag cards within or between columns, and drag a column by its ⠿ handle.
- Click a card to edit it or comment. Its Column picker moves it without dragging.
- Board owners can rename or delete the board and manage members by email.
- Delete buttons ask for a second click.

The web app keeps the token in the browser's localStorage so a reload stays signed in.

## API

Register or log in to get a token, then send it as `Authorization: Bearer <token>`.
Tokens last 8 hours. Set `JWT_SECRET` (32 or more characters) to keep them valid across
restarts; without it a random key is generated each start.

| Method | Path | Does |
| --- | --- | --- |
| POST | `/api/auth/register` | Create an account and get a token |
| POST | `/api/auth/login` | Get a token |
| GET | `/api/auth/me` | The signed-in user |
| GET | `/api/boards` | Boards you belong to |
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
| GET | `/api/boards/{id}/members` | List members |
| POST | `/api/boards/{id}/members` | Add a registered user by email (owner) |
| DELETE | `/api/boards/{id}/members/{userId}` | Remove a member (owner), or leave |
| GET | `/api/tasks/{id}/comments` | List comments |
| POST | `/api/tasks/{id}/comments` | Add a comment |
| DELETE | `/api/comments/{id}` | Delete a comment (author or owner) |

Positions start at 0. Errors come back as problem details (RFC 9457); a missing or bad
token gets a bare 401. Sign-in and registration are limited to 20 attempts a minute per
client address (429 with a Retry-After header after that).

### Permissions

The user who creates a board owns it. Members can work with its columns, tasks and
comments. Only the owner can rename or delete the board and manage members. Anyone
outside a board gets 404, so board contents and ids are not revealed.

```bash
curl -X POST http://localhost:8080/api/auth/register -H 'Content-Type: application/json' -d '{"email":"you@example.com","name":"You","password":"choose-a-password"}'
```

## Tests

Backend tests need Docker running. They start their own throwaway PostgreSQL.

```bash
cd backend && ./mvnw verify
```

This runs the unit tests (Mockito, no database) and the API tests (real PostgreSQL,
including simultaneous requests and long random sequences of changes), then writes a
coverage report to `backend/target/site/jacoco/index.html`. The build fails if line
coverage drops below 90%.

```bash
cd frontend && npm test -- --watch=false --coverage
```

The frontend report is in `frontend/coverage/agileflow-frontend/index.html`, and the
build fails if coverage drops below the limits in `frontend/angular.json`. CI runs both
suites, shows the coverage in the run summary and keeps the full reports as artifacts.

## Load test

```bash
k6 run -e BASE_URL=http://localhost:8080 scripts/load-test.js
```

[scripts/load-test.js](scripts/load-test.js) registers one account, builds ten boards and
has 20 simulated users read and edit them for a minute. Use a local database, because it
fills it with data. On a container limited to 1 CPU and 512 MB it sustained about 100
requests a second with no failures; see [docs/measurements.md](docs/measurements.md) for
the full results and their limits.

## Deploy

The whole app ships as one Docker image: the Spring Boot API also serves the built
Angular app, so there is a single service and no cross-origin setup. The image is built
by the [Dockerfile](Dockerfile), and [render.yaml](render.yaml) describes the hosting on
[Render](https://render.com): one web service plus one PostgreSQL database.

Try the image locally. This builds it, starts it next to a throwaway PostgreSQL, and
checks health, the web app, the API's locked doors and a real sign-up:

```bash
docker build -t agileflow . && scripts/smoke-test.sh agileflow
```

### Free plan limits

`render.yaml` uses Render's free plans. A free web service sleeps after 15 minutes
without traffic, so the first request afterwards is slow. A free database expires 30 days
after it is created (14 more days of grace, then it is deleted with its data). Change
the `plan:` lines before applying the blueprint if the data matters, and don't quote an
uptime figure for a service that sleeps.

### One-time setup

1. Create a Render account and choose **New → Blueprint**. Connect this repository and
   apply `render.yaml`. Check the plans it shows you.
2. Open the new `agileflow` service on Render, copy its **Deploy Hook** URL (Settings) and
   save it as the GitHub repository secret `RENDER_DEPLOY_HOOK_URL`.
3. Save the service's address, for example `https://agileflow.onrender.com`, as the
   GitHub repository variable `APP_URL`.

After that, every push to `main` runs the tests, builds and smoke-tests the image, tells
Render to deploy that exact commit, and waits until the new version reports healthy at
`/actuator/health`. Until the secret and variable exist, the deploy step is skipped.

### Settings

| Variable | Meaning |
| --- | --- |
| `PORT` | Port to listen on. Hosts set this. Defaults to 8080. |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | Database connection. `DB_URL` replaces all but the last two. |
| `JWT_SECRET` | At least 32 characters. Render generates one. |
| `DB_POOL_SIZE` | Database connections to keep. Defaults to 5. |

`/actuator/health` checks the database too, and `/actuator/health/liveness` does not.
`/actuator/info` shows when the build was made and when the app started; the deploy
step uses the start time to know the new version is up.
