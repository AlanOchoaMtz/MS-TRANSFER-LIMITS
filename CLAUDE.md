# MS-TRANSFER-LIMITS

Spring Boot microservice that decides whether a transfer fits an account's limits and records
daily consumption. Each account has, per channel (`MOBILE_APP`, `WEB`, `BRANCH`), a
per-operation limit and a daily limit. A transfer is approved only if it exceeds neither; an
approved amount is added to today's consumption atomically.

Stack: Java 25, Spring Boot 4.2, Maven Wrapper, PostgreSQL 18 + Flyway, OpenTelemetry (OTLP),
Apache Commons Text, springdoc (Swagger UI), JUnit 5 + Mockito, JaCoCo, Spotless.

## Commands
| Task | Command |
|---|---|
| Quality gate (format + tests + 90% coverage) | `scripts/mvn.sh -B -q verify` |
| Format code (Google style) | `scripts/mvn.sh -B -q spotless:apply` |
| Compile / regenerate API from contract | `scripts/mvn.sh -B -q compile` |
| Run everything (UI, app, PostgreSQL, Jaeger, demo data) | `./start.sh --no-browser` or `docker compose up --build -d` |
| Change host ports | `UI_PORT`, `API_PORT`, `JAEGER_PORT` env vars or `.env` (see `.env.example`) |

`scripts/mvn.sh` uses a local JDK 25 if present, otherwise Docker. Prefer it over `./mvnw`.

## Layout (`src/main/java/com/example/transferlimits`)
- `api/TransferLimitsController` - implements the generated `TransferLimitsApi`; delegation only.
- `service/TransferLimitService` - all business rules.
- `persistence/` - `ChannelLimitEntity` (+ `ChannelLimitKey`), `ChannelLimitRepository` with the
  native SQL, `ChannelLimitView` read model.
- `error/ErrorCode` - every error: HTTP status, RFC 9457 title, Commons Text message template.
- `error/ApiExceptionHandler` - renders all errors as `application/problem+json` with `code` and `traceId`.
- Contract: `src/main/resources/static/openapi/ms-transfer-limits.yaml` (generated code goes to `target/`).
- Test UI: `frontend/` (React + Vite, JavaScript, Tailwind, **Axios only - never `fetch`**); all
  HTTP calls live in `frontend/src/api/limitsApi.js`. Not part of the quality gate (no frontend tests).
- Schema: `src/main/resources/db/migration`. Demo data (compose only): `src/main/resources/db/seed`.

## Rules (non-negotiable)
1. **Contract-first.** API changes start in the OpenAPI YAML; never edit generated code. Use the `add-endpoint` skill.
2. **Google Java Style**, enforced by Spotless. A hook formats every `.java` edit.
3. **Money** is `BigDecimal`, scale 2, compared with `compareTo`. "Today" is `LocalDate.now(clock)`.
4. **Concurrency:** daily consumption stays one atomic SQL statement (`ChannelLimitRepository.consume`).
   No read-then-write, no Java locks.
5. **Errors** are RFC 9457 via `ErrorCode`; messages are Commons Text templates. Never leak internals.
6. **Tests:** unit and `@WebMvcTest` only - integration tests are omitted by requirement. Coverage
   >= 90% line and branch; never lower it or add exclusions.
7. **Dependency scanning is disabled by requirement**; do not add or run it.
8. **Flyway:** never edit an applied migration; add `V<n>__*.sql`.
9. Never log amounts, account ids or request bodies; no secrets in code or config.

## Workflow
1. Implement (skills: `add-endpoint`; see it running with `run-local`).
2. Run the `quality-gate` skill until green.
3. Ask the **`code-reviewer`** subagent to review; fix every BLOCKER and MAJOR.
4. Commit. Do not push unless the user asks.

## Guardrails (hooks in `.claude/settings.json`)
- `git push` is blocked unless the quality gate passes (PreToolUse hook), and the versioned
  `.githooks/pre-push` blocks human pushes the same way (enabled on SessionStart via `core.hooksPath`).
- Force-push, `--no-verify` and changing `core.hooksPath` are denied.
