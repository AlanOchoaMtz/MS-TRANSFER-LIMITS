#!/usr/bin/env bash
# Stops what start.sh started (UI, API, PostgreSQL, Jaeger) and removes the containers and network.
# The next ./start.sh recreates the database with fresh demo data.
# Usage: ./stop.sh            (works from any folder, whatever ports were used)
set -euo pipefail
cd "$(dirname "$0")"

fail() { echo "ERROR: $*" >&2; exit 1; }

command -v docker >/dev/null 2>&1 || fail "Docker is not installed."
docker info >/dev/null 2>&1 || fail "Docker is not running, so nothing is running either."

if [ -z "$(docker compose ps -q)" ]; then
  echo "MS-TRANSFER-LIMITS is not running."
  exit 0
fi

echo "Stopping MS-TRANSFER-LIMITS..."
docker compose down
echo "Stopped. Start again with ./start.sh"
