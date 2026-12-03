#!/usr/bin/env bash
# One-command start (Linux, macOS, Git Bash): checks Docker, builds and starts the UI, API,
# PostgreSQL and Jaeger, waits until the API is healthy, prints the URLs and opens the UI.
# Usage: ./start.sh [--no-browser]
# Ports: UI_PORT, API_PORT, JAEGER_PORT (env vars or .env). Stop with: docker compose down
set -euo pipefail
cd "$(dirname "$0")"

fail() { echo "ERROR: $*" >&2; exit 1; }

command -v docker >/dev/null 2>&1 \
  || fail "Docker is not installed. Install Docker Desktop or Docker Engine: https://docs.docker.com/get-docker/"
docker info >/dev/null 2>&1 \
  || fail "Docker is installed but not running. Start Docker Desktop (or the docker service) and retry."
docker compose version >/dev/null 2>&1 \
  || fail "Docker Compose v2 ('docker compose') is required. Update Docker."

echo "Building and starting... (the first run downloads images and dependencies: a few minutes)"
docker compose up --build -d

printf 'Waiting for the API to be healthy'
status=""
for _ in $(seq 1 100); do
  status="$(docker inspect --format '{{.State.Health.Status}}' "$(docker compose ps -q app)" 2>/dev/null || true)"
  [ "$status" = "healthy" ] && break
  printf '.'
  sleep 3
done
echo
if [ "$status" != "healthy" ]; then
  docker compose logs --tail 40 app
  fail "The API did not become healthy within 5 minutes (logs above)."
fi

host_port() { docker compose port "$1" "$2" | head -1 | sed 's/.*://'; }
ui="http://localhost:$(host_port frontend 8080)"
api="http://localhost:$(host_port app 8080)"
jaeger="http://localhost:$(host_port jaeger 16686)"

cat <<EOF

MS-TRANSFER-LIMITS is running
  Test UI     $ui
  Swagger UI  $api/swagger-ui.html
  Health      $api/actuator/health
  Traces      $jaeger
Logs: docker compose logs -f     Stop: docker compose down
EOF

[ "${1:-}" = "--no-browser" ] && exit 0
case "$(uname -s)" in
  Darwin) open "$ui" >/dev/null 2>&1 || true ;;
  Linux) command -v xdg-open >/dev/null 2>&1 && xdg-open "$ui" >/dev/null 2>&1 || true ;;
  MINGW* | MSYS* | CYGWIN*) start "" "$ui" >/dev/null 2>&1 || true ;;
esac
