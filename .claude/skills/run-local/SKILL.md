---
name: run-local
description: Start MS-TRANSFER-LIMITS locally with Docker (app + PostgreSQL + Jaeger + demo data) and smoke-test it end to end, including traces and concurrency. Use to see a change working in the real service.
---

# Run locally and smoke test

## Start
```bash
./start.sh --no-browser   # checks Docker, builds, waits until healthy, prints URLs
# Windows: powershell -ExecutionPolicy Bypass -File .\start.ps1 -NoBrowser
# Plain:   docker compose up --build -d && docker compose ps   (wait for app "(healthy)")
```
Ports default to UI 3000, API 8080, Jaeger 16686; override with `UI_PORT`, `API_PORT`, `JAEGER_PORT`.
- Test UI `http://localhost:3000` (React; search an account, edit limits, validate transfers)
- API `http://localhost:8080` - Swagger UI `/swagger-ui.html` - contract `/openapi/ms-transfer-limits.yaml`
- Jaeger UI `http://localhost:16686` (service `ms-transfer-limits`)
- Demo data comes from `src/main/resources/db/seed` (enabled only in compose). The table of
  demo accounts is in the contract's `info.description`.
- Reset all data: `docker compose down && docker compose up --build -d`.

## Smoke test
```bash
B=http://localhost:8080/api/v1/accounts; J='Content-Type: application/json'
curl -s localhost:8080/actuator/health                                         # UP
curl -s $B/1000000004/limits                                                    # BRANCH used up
curl -s -X POST -H "$J" -d '{"channel":"WEB","amount":7500}' $B/1000000001/transfer-validations   # 200
curl -s -X POST -H "$J" -d '{"channel":"WEB","amount":600}'  $B/1000000002/transfer-validations   # 422 daily
curl -s -X POST -H "$J" -d '{"channel":"MOBILE_APP","amount":800}' $B/1000000003/transfer-validations  # 422 per-op
curl -s $B/9999999999/limits                                                    # 404
```
Every error must be `application/problem+json` with `code` and `traceId`.

## Concurrency check
20 parallel validations of 1,000 against a 10,000 daily limit: exactly 10 must be approved.
```bash
curl -s -X PUT -H "$J" -d '{"perOperationLimit":1000,"dailyLimit":10000}' $B/CONC1/limits/MOBILE_APP
seq 20 | xargs -P 20 -I{} curl -s -o /dev/null -w '%{http_code}\n' -X POST -H "$J" \
  -d '{"channel":"MOBILE_APP","amount":1000}' $B/CONC1/transfer-validations | sort | uniq -c
curl -s $B/CONC1/limits     # consumedToday 10000.00, remainingToday 0.00
```

## Traces
`curl -s localhost:16686/api/v3/services` must list `ms-transfer-limits`. Search a `traceId`
from an error response in the Jaeger UI.

## Logs and stop
`docker compose logs -f app` - stop with `./stop.sh`, `.\stop.ps1` on Windows (or `docker compose down`).
