---
name: quality-gate
description: Run and fix the MS-TRANSFER-LIMITS quality gate (Google format, unit tests, 90% line/branch coverage) - the same check that blocks git push. Use before committing, when a push is blocked, or when the build fails.
---

# Quality gate

One command defines "green". The Claude Code push hook and the git `pre-push` hook run exactly it:

```bash
scripts/mvn.sh -B -q verify
```

`scripts/mvn.sh` uses a local JDK 25 if present, otherwise runs Maven inside Docker.

It runs, in order: `spotless:check` (Google Java Format) -> OpenAPI generation -> compile ->
unit tests -> JaCoCo report -> JaCoCo check (LINE and BRANCH >= 0.90).

## When it fails

**Formatting** (`spotless:check` / "violations"): run `scripts/mvn.sh -B -q spotless:apply`.
The PostToolUse hook already does this after every `.java` edit, so a failure here usually
means a syntax error.

**Tests**: read `target/surefire-reports/*.txt` for the failing assertion. Fix the code or the
test - never `@Disabled`, never `-DskipTests`.

**Coverage** ("Rule violated ... covered ratio is X"): find what is missing:

```bash
awk -F, 'NR==1 || $6>0 || $8>0' target/site/jacoco/jacoco.csv
```

Columns 6/7 are branches missed/covered, 8/9 lines missed/covered. For the exact lines, open
`target/site/jacoco/<package>/<Class>.java.html` (red = not covered, yellow = branch missed).
Add a test for the uncovered behaviour.

## Never
- Lower `coverage.minimum` in `pom.xml` or add JaCoCo exclusions (only generated code and the
  bootstrap class are excluded).
- Add integration tests or dependency scanning (both disabled by requirement).
- Bypass the gate: `--no-verify`, `-DskipTests`, `-Djacoco.skip`, `-Dspotless.check.skip`,
  or changing `core.hooksPath`.
