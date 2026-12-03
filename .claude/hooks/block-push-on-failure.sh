#!/usr/bin/env bash
# PreToolUse(Bash): when the agent is about to run `git push`, run the quality gate first.
# Exit 2 blocks the tool call and sends stderr back to Claude.
input="$(cat)"

# Only react to commands that push (no jq dependency: match on the raw JSON).
if ! printf '%s' "$input" | grep -Eq '"command"[^}]*\bgit\b[^"]*\bpush\b'; then
  exit 0
fi

# Force pushes rewrite shared history: never allowed, wherever the flag appears.
if printf '%s' "$input" \
  | grep -Eq '\bpush\b[^"]*[[:space:]](--force(-with-lease)?\b|-f\b|\+[^[:space:]"])'; then
  echo "BLOCKED: force push (--force, -f or +refspec) is not allowed in this project." >&2
  exit 2
fi

cd "${CLAUDE_PROJECT_DIR:-.}"
if ! log="$(bash scripts/mvn.sh -B -q verify 2>&1)"; then
  {
    echo "BLOCKED: git push refused because the quality gate failed (format, tests or coverage)."
    echo "Fix the problems below (see the quality-gate skill), then try again."
    printf '%s\n' "$log" | grep -E 'ERROR|FAIL|violat|Rule violated|Tests run:.*Fail' | head -40
  } >&2
  exit 2
fi
exit 0
