# Measurements

Every number about AgileFlow that may be quoted, where it came from, and how to get it
again. Measured on 2026-12-11 and 2026-12-12 unless noted. If a number is not here, it has
not been measured and should not be claimed.

## Code and tests

| Number | Value | Source and how to reproduce |
| --- | --- | --- |
| API endpoints | 23 | The table in the README. Count `@GetMapping` and the other mappings in `backend/src/main/java`, minus the page-route forward in `WebAppRoutes`. |
| Backend tests | 129 | `cd backend && ./mvnw verify`, or the backend job of [CI run 48909136642](https://github.com/AjayMaan13/agileflow/actions/runs/48909136642). 78 unit tests, 51 integration tests on a real PostgreSQL. |
| Frontend tests | 77 | `cd frontend && npm test -- --watch=false --coverage`, same CI run. |
| Backend line coverage | 99.0% (495 of 500 lines) | JaCoCo, `backend/target/site/jacoco`. The build fails below 90%. |
| Backend branch coverage | 89.3% (50 of 56) | Same report. Not gated. |
| Frontend line coverage | 93.5% (463 of 495) | Vitest with v8, measured in Phase 4. The frontend has not changed since. |
| Services from unit tests alone | 100% of lines (213 of 213) | Phase 4: `./mvnw clean test jacoco:report -Dtest='!*IntegrationTest'`. |
| CI time | about 1.5 minutes | Backend, frontend and image jobs run in parallel. Slowest job in the run above: 1m 24s. |

Mutation checks done by hand in Phase 4: an off-by-one in position handling was caught by
the random-sequence test, and removing the board lock was caught by three concurrency tests.

## Load test

[scripts/load-test.js](../scripts/load-test.js), run with [k6](https://k6.io). One account,
ten boards, 20 virtual users for 60 seconds. Mix: 60% open a board, 15% list boards,
15% add a task, 10% move a task. Run against the production Docker image next to a fresh
PostgreSQL 17 container.

```bash
k6 run -e BASE_URL=http://localhost:8080 scripts/load-test.js
```

| Container limit | Requests per second | Median | 95th percentile | Failed |
| --- | --- | --- | --- | --- |
| 1 CPU, 512 MB | 101.9 | 188 ms | 407 ms | 0 of 6,303 |
| 0.5 CPU, 512 MB | 46.0 | 299 ms | 1.1 s | 0 of 3,075 |

Memory after the 1 CPU run: 426 MiB of 512 MiB.

Limits of this measurement:

- k6, the app and the database ran on one 8-core Mac, so there is some competition for
  CPU, and the database was not limited. This is **not** a measurement of the Render service.
- Boards keep growing during the run (tasks are added), so the board read gets heavier over
  time and the figures are a little pessimistic.
- 20 users who never pause is far more load than a real board gets.

### The live service

Only the endpoints that need no account were tested, lightly: 200 requests, 5 at a time,
from a home connection, against the free Render plan.

| Path | Requests per second | Median | 95th percentile | Failed |
| --- | --- | --- | --- | --- |
| `/actuator/health` | 20.1 | 203 ms | 469 ms | 0 of 200 |
| `/` (the web app) | 22.9 | 201 ms | 302 ms | 0 of 200 |

Most of that time is the network round trip, not the app.

## Deploy

- The first Render build and start took about 3 minutes from the build log (image built
  by 01:02:04, app reported started at 01:04:04 on 2026-12-12). That was one manual run
  and includes a slow first start on a free instance, so don't quote it as a typical figure.
- The pipeline deploy time (push to healthy) is not measured yet. It appears in the deploy
  job summary on the first push after `RENDER_DEPLOY_HOOK_URL` and `APP_URL` are set. Quote
  the median of a few runs.

## What not to claim

| Claim | Why not |
| --- | --- |
| 99.9% uptime | There is no uptime monitor, and the free plan sleeps after 15 idle minutes. |
| 5,000 daily requests | There is no real traffic. What is measured is a sustained 100 requests per second in a load test, which is a capacity figure, not usage. |
| 40 endpoints | There are 23. |
| Deploys in 3 minutes | See Deploy above. Not measured through the pipeline yet. |
| Anything about Render's performance beyond the table above | The load test ran locally. |
