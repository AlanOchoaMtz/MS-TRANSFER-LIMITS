# MS-TRANSFER-LIMITS

## Fast run

Requires **Git** and **Docker Desktop** (running). In PowerShell:

```powershell
git clone https://github.com/AlanOchoaMtz/MS-TRANSFER-LIMITS.git
cd MS-TRANSFER-LIMITS
powershell -ExecutionPolicy Bypass -File .\start.ps1
```

This builds and starts everything, then opens the test UI at http://localhost:3000
(API: http://localhost:8080/swagger-ui.html, traces: http://localhost:16686).

To stop everything:

```powershell
powershell -ExecutionPolicy Bypass -File .\stop.ps1
```

macOS / Linux: `./start.sh` and `./stop.sh`. More options in [Quick start](#quick-start).

---

Microservice that decides whether a transfer can be made within an account's limits and records
the daily consumption. Each account has, **per channel** (`MOBILE_APP`, `WEB`, `BRANCH`), a
**per-operation limit** and a **daily limit**. A transfer is approved only if it exceeds neither;
the approved amount is added to today's consumption atomically, so concurrent validations can
never exceed the daily limit.

Java 25 (LTS) · Spring Boot 4.2 · Maven Wrapper · PostgreSQL 18 + Flyway · OpenTelemetry ·
OpenAPI 3 (contract-first) · RFC 9457 errors · Docker.

## Quick start

### Run on a new computer

**Prerequisites:** Git and Docker (Docker Desktop on Windows/macOS, Docker Engine with Compose v2
on Linux), running, with internet access for the first build. No Java, Maven or Node needed.

```bash
git clone https://github.com/AlanOchoaMtz/MS-TRANSFER-LIMITS.git
cd MS-TRANSFER-LIMITS
```

Then **one command** starts the UI, the API, PostgreSQL (with demo data) and Jaeger:

| OS | Command |
|---|---|
| Windows (PowerShell) | `powershell -ExecutionPolicy Bypass -File .\start.ps1` |
| macOS / Linux / Git Bash | `./start.sh` |
| Any (plain Docker) | `docker compose up --build` |

The scripts check that Docker is running, build and start everything, wait until the API is
healthy, print the URLs and open the UI (`-NoBrowser` / `--no-browser` to skip). The first run
takes a few minutes (downloads images and dependencies); later runs are fast.

**Ports already in use?** Override any host port (defaults below), or copy `.env.example` to `.env`:

```bash
UI_PORT=3100 API_PORT=8180 JAEGER_PORT=16786 ./start.sh           # macOS / Linux
$env:UI_PORT=3100; powershell -ExecutionPolicy Bypass -File .\start.ps1   # Windows
```

**Stop:** `powershell -ExecutionPolicy Bypass -File .\stop.ps1` (Windows), `./stop.sh`
(macOS / Linux / Git Bash) or `docker compose down` (any OS). The next start
recreates the database with fresh demo data.

| Problem | Fix |
|---|---|
| `Docker is installed but not running` | Start Docker Desktop (or the docker service) and retry |
| `port is already allocated` | Use `UI_PORT` / `API_PORT` / `JAEGER_PORT` as above |
| PowerShell says scripts are disabled | Use the `-ExecutionPolicy Bypass` form shown above |
| API not healthy | The script prints the API logs; `docker compose logs app` shows the rest |

### Without the scripts

Only **Docker** is required (Maven and JDK 25 run inside the image build):

```bash
docker compose up --build
```

| What | URL |
|---|---|
| **Test UI** (React) | http://localhost:3000 |
| Swagger UI (pre-filled with demo data) | http://localhost:8080/swagger-ui.html |
| OpenAPI 3 contract | http://localhost:8080/openapi/ms-transfer-limits.yaml |
| Health | http://localhost:8080/actuator/health |
| Traces (Jaeger) | http://localhost:16686 - service `ms-transfer-limits` |

Stop with `docker compose down` (the database is recreated, with demo data, on every `up`).

### Endpoints

| Method | Path | Result |
|---|---|---|
| GET | `/api/v1/accounts/{accountId}/limits` | Limits and today's consumption per channel (404 if none) |
| PUT | `/api/v1/accounts/{accountId}/limits/{channelId}` | Creates or replaces a channel's limits |
| POST | `/api/v1/accounts/{accountId}/transfer-validations` | `{channel, amount}` -> 200 approved (limit consumed) or 422 rejected |
| GET | `/actuator/health` | `UP` / `DOWN` (includes the database) |

The brief spells the path variable `{accoundId}`; the contract uses `accountId` (the URL is identical).

### Demo data

| Account | Scenario |
|---|---|
| `1000000001` | All channels configured, nothing used (happy path) |
| `1000000002` | WEB: 9,500 of 10,000 used -> a 600 transfer is rejected by the daily limit |
| `1000000003` | MOBILE_APP per-operation limit 500 -> an 800 transfer is rejected |
| `1000000004` | BRANCH daily limit fully used; WEB still available |
| `1000000005` | Corporate account with high limits |
| `9999999999` | No limits -> 404 |

Swagger's *Examples* dropdowns contain every scenario. Example:

```bash
curl -X POST localhost:8080/api/v1/accounts/1000000002/transfer-validations \
  -H 'Content-Type: application/json' -d '{"channel":"WEB","amount":600}'
```
```json
{"type":"urn:problem-type:daily-limit-exceeded","title":"Daily limit exceeded","status":422,
 "detail":"Transfer of 600.00 MXN exceeds the WEB daily limit of 10000.00 MXN; remaining today: 500.00 MXN.",
 "code":"DAILY_LIMIT_EXCEEDED","traceId":"15ced8a53e8609a0dcc265a671bdd0a2"}
```

### Test UI

A one-page React app (`frontend/`, JavaScript, Tailwind CSS, **Axios** for every call) to exercise
the service: search an account by ID, see its `AccountLimitsResponse` per channel, edit or add a
channel's limits in a modal (PUT), and validate transfers (POST). API errors are shown with their
RFC 9457 `title`, `detail`, `code` and `traceId`. In Docker, nginx serves it and proxies `/api` to
the service, so the backend needs no CORS. For development with hot reload (Node 22.12+):

```bash
cd frontend && npm install && npm run dev   # http://localhost:3000, /api proxied to :8080
```

## How each requirement is met

| Requirement | Implementation |
|---|---|
| Java + Spring Boot, latest | Java 25 (current LTS), Spring Boot 4.2.0, versions pinned in `pom.xml` |
| Maven | Maven Wrapper (`mvnw`, Maven 3.10.2) |
| Google code style | Spotless + google-java-format; `spotless:check` fails the build; a hook formats every agent edit |
| Per-operation and daily limit per channel | `channel_limit` table, `TransferLimitService` |
| Record daily consumption, reject excess | `daily_usage` table, atomic `ChannelLimitRepository.consume` |
| Concurrency | One SQL statement with a row lock (see below); verified with 20 parallel requests: exactly 10 of 20 approved for a 10,000 limit |
| Apache Commons Text | `ErrorCode` templates rendered with `StringSubstitutor` (values never interpolated) |
| RFC 9457 errors | Every error is `application/problem+json` with `type`, `title`, `status`, `detail`, `code`, `traceId` |
| OpenTelemetry traces | OpenTelemetry starter, OTLP export to Jaeger; `traceId` returned in every error |
| OpenAPI 3 contract | `src/main/resources/static/openapi/ms-transfer-limits.yaml`; server interfaces generated from it |
| Docker images | Multi-stage `Dockerfile` (JRE-only, non-root, healthcheck) + `docker-compose.yml` |
| 90% test coverage | JaCoCo gate on line **and** branch coverage (currently 97.5% / 100%) |
| No integration tests, no dependency scanning | Omitted by requirement (unit and `@WebMvcTest` only; no dependency-check plugin) |
| PostgreSQL (desirable) | PostgreSQL 18, schema by Flyway |
| CLAUDE.md, settings.json, skills, subagent, hooks | See [Agent harness](#agent-harness) |

## Design decisions

**Concurrency without locks in Java.** Consumption is a single statement:

```sql
INSERT INTO daily_usage (account_id, channel, usage_date, consumed)
VALUES (:accountId, :channel, :day, :amount)
ON CONFLICT (account_id, channel, usage_date) DO UPDATE
   SET consumed = daily_usage.consumed + EXCLUDED.consumed
 WHERE daily_usage.consumed + EXCLUDED.consumed <=
       (SELECT daily_limit FROM channel_limit WHERE account_id = :accountId AND channel = :channel)
RETURNING consumed
```

PostgreSQL locks the day's row, so concurrent validations are serialized and the condition is
re-evaluated on the latest value. No row returned means rejected and nothing consumed. It is
correct across any number of service instances (no in-memory locks), and it reads the current
daily limit inside the same statement.

**Validation order.** Per-operation limit first (cheap, no write), then the atomic daily check.
`per_operation_limit <= daily_limit` is also a database constraint.

**Contract-first.** The OpenAPI file is the source of truth: the `openapi-generator` produces the
`TransferLimitsApi` interface and DTOs at build time; the controller only delegates. Swagger UI
renders the same file.

**Errors.** One enum, `ErrorCode`, holds every error's HTTP status, title and Commons Text
template. The service throws Spring's `ErrorResponseException`; `ApiExceptionHandler` adds `code`
and `traceId` to every problem (including framework ones) and never exposes internals.

**Money and time.** `BigDecimal` with 2 decimals (more decimals -> 400), `NUMERIC(14,2)` in the
database. "Today" comes from a `Clock` in the business time zone (`America/Mexico_City`,
configurable via `TRANSFER_LIMITS_TIME_ZONE`).

**Configuration.** A single `application.yml`; environment variables (`DB_URL`, `DB_USER`,
`DB_PASSWORD`, `OTEL_EXPORTER_OTLP_ENDPOINT`, ...) override the defaults. Demo data lives in
`db/seed` and is enabled only by `docker-compose.yml`.

**Out of scope** (would be next for production): authentication/authorization, idempotency keys
for retried validations, releasing consumption when a transfer is later cancelled.

## Build and quality gate

```bash
scripts/mvn.sh -B -q verify   # Google format check + 27 tests + 90% line/branch coverage
```

`scripts/mvn.sh` runs the Maven Wrapper with a local JDK 25 if available, otherwise inside
Docker. With a local JDK you can also use `./mvnw verify` and run the app with
`./mvnw spring-boot:run` (needs PostgreSQL on `localhost:5432`).

Tests (no database needed): `TransferLimitServiceTest` (business rules, boundaries, time zone),
`TransferLimitsControllerTest` (`@WebMvcTest`: status codes and RFC 9457 bodies),
`ErrorCodeTest` (templates, no interpolation of values), `ApiExceptionHandlerTest`,
`TransferLimitsApplicationTest`. Reports: `target/site/jacoco/index.html`.

## Agent harness

Everything Claude Code needs to work on this project safely is versioned in the repository.

| Piece | File | Purpose |
|---|---|---|
| Project memory | `CLAUDE.md` | Commands, layout, non-negotiable rules, workflow |
| Settings | `.claude/settings.json` | Permissions (push always asks; force-push, `--no-verify` and changing the hooks path denied) and hook registration |
| Hook: push gate | `.claude/hooks/block-push-on-failure.sh` | Before any `git push` by the agent: blocks force pushes and runs the quality gate; exit 2 blocks the push |
| Hook: formatting | `.claude/hooks/format-java.sh` | After every `.java` edit, applies Google Java Format |
| Hook: setup | SessionStart in `settings.json` | `git config core.hooksPath .githooks` |
| Git hook | `.githooks/pre-push` | The same gate for human pushes |
| Skill | `.claude/skills/add-endpoint` | Contract-first recipe for API changes |
| Skill | `.claude/skills/quality-gate` | Run the gate and fix format, test or coverage failures |
| Skill | `.claude/skills/run-local` | Start the stack and smoke-test it, including concurrency and traces |
| Subagent | `.claude/agents/code-reviewer.md` | Read-only quality and security reviewer (money, concurrency, RFC 9457, SQL injection, sensitive data in logs, container hardening) with a severity report and verdict |

One command defines "green" for everyone: the Claude hook, the git hook and the `quality-gate`
skill all run `scripts/mvn.sh -B -q verify`.

**Setup after cloning** (the SessionStart hook does the first step automatically for Claude Code users):

```bash
git config core.hooksPath .githooks
```

## Project structure

```
src/main/java/com/example/transferlimits/
  api/TransferLimitsController.java      HTTP adapter (implements generated TransferLimitsApi)
  service/TransferLimitService.java      Business rules
  persistence/                           Entity, key, repository (atomic SQL), read model
  error/ErrorCode.java                   Error catalogue + Commons Text templates
  error/ApiExceptionHandler.java         RFC 9457 rendering, code + traceId
  TransferLimitsApplication.java         Bootstrap + business-day Clock
src/main/resources/
  static/openapi/ms-transfer-limits.yaml OpenAPI 3 contract
  db/migration/V1__init.sql              Schema
  db/seed/R__demo_data.sql               Demo data (docker-compose only)
  application.yml
```
