# Phase 168 Plan 02: CONTRIBUTING.md Summary

CONTRIBUTING.md added at the repo root from commands that were actually run, plus a short "Running tests locally" section in docs/contributing/ci.md as the command source.

## Commits (branch docs/repo-files, worktree kettle-wt-168, not pushed)

- cb6fcfd07 docs: add CONTRIBUTING.md (CONTRIBUTING.md, docs/contributing/ci.md)

## Commands run (all with --no-daemon, in the worktree)

| Command | Exit |
|---------|------|
| ./gradlew assemble | 0 |
| ./gradlew :kettle-util:test | 0 |
| ./gradlew ktlintCheck | 0 |
| ./gradlew scalafmtCheck | 0 |
| ./gradlew detektMain detektTest detektTestFixtures detektRedPathCheck | 1 first run (BUILD FAILED after 5s, cause not captured), then 0 on two reruns |

ktlintFormat and scalafmtFormat were not run (they rewrite sources); both are named in ci.md and are the counterparts of the check tasks that passed. The page does not list the detekt command (ci.md owns it).

## Checker

- contributing-vs-ci: PASS (exit 0)
- text-hygiene: PASS (exit 0). The checker takes no file argument; the plan's `text-hygiene . CONTRIBUTING.md` form prints usage and exits 2, so it was run as `text-hygiene .`.

## Deviations

- The first detekt run failed once and passed on rerun; likely a transient first-run issue. Not reproduced; flagged as an open observation.
- The clone command was left out of the fenced blocks because it was not run; clone is described in prose.

## Self-Check: PASSED
