#!/usr/bin/env bash
# PostToolUse(Edit|Write): after the agent changes a .java file, apply Google Java Format so the
# code always follows the Google style (the build's spotless:check would reject it otherwise).
input="$(cat)"

if ! printf '%s' "$input" | grep -Eq '"file_path"[[:space:]]*:[[:space:]]*"[^"]*\.java"'; then
  exit 0
fi

cd "${CLAUDE_PROJECT_DIR:-.}"
if ! log="$(bash scripts/mvn.sh -B -q spotless:apply 2>&1)"; then
  echo "google-java-format failed (probably a syntax error):" >&2
  printf '%s\n' "$log" | grep -E 'ERROR' | head -20 >&2
  exit 2
fi
exit 0
