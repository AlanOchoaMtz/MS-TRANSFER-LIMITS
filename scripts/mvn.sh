#!/usr/bin/env bash
# Runs the Maven Wrapper with the given arguments, e.g. `scripts/mvn.sh -B -q verify`.
# Uses a local JDK 25+ when available; otherwise runs inside Docker (maven:3-eclipse-temurin-25),
# so the only prerequisite is Docker. Shared by the Claude Code hooks and the git pre-push hook.
set -euo pipefail
cd "$(dirname "$0")/.."

java_major() {
  java -XshowSettings:properties -version 2>&1 \
    | sed -n 's/^ *java\.specification\.version = \([0-9]*\).*/\1/p'
}

if command -v java >/dev/null 2>&1 && [ "$(java_major)" -ge 25 ] 2>/dev/null; then
  exec sh mvnw "$@"
fi

# `pwd -W` gives a Windows path under Git Bash; plain `pwd` elsewhere.
root="$(pwd -W 2>/dev/null || pwd)"
MSYS_NO_PATHCONV=1 exec docker run --rm \
  -v "$root:/workspace" -v ms-transfer-limits-m2:/root/.m2 -w /workspace \
  maven:3-eclipse-temurin-25 sh mvnw "$@"
