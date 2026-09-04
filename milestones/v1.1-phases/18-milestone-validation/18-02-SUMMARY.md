---
phase: 18-milestone-validation
plan: 02
subsystem: ci
tags: [ci, github-actions, scala-cli, gradle, showcase, kettle]

# Dependency graph
requires:
  - phase: 18-01
    provides: assertion-bearing Main.scala consumers for both feature-showcase and arrow-showcase, exercising all 9 in-scope v1.1 constructs
provides:
  - "ci.yml's matrixed build job now installs scala-cli and rebuilds+runs both examples/feature-showcase and examples/arrow-showcase on both Scala matrix legs (3.3.8, 3.8.4)"
  - "Zero per-leg branching logic: both new steps template ${{ matrix.scala3-version }} directly into the scala-cli --scala flag"
affects: [18-03, 18-04]

# Tech tracking
tech-stack:
  added: [VirtusLab/scala-cli-setup@main (GitHub Action)]
  patterns:
    - "Showcase-in-CI: the same 3-step sequence documented in each showcase's run.sh (publish Kettle modules -> publish kotlin-lib to ~/.ivy2/local -> scala-cli run Main.scala) is now templated verbatim in ci.yml's build job, once per showcase, with the Scala version supplied by the matrix rather than the script's own hardcoded default"

key-files:
  created: []
  modified:
    - .github/workflows/ci.yml

key-decisions:
  - "Both showcase-run steps were added in a single edit/commit rather than two, since Task 2's action explicitly appends immediately after Task 1's step in the same file region — no intermediate state was meaningfully distinct or independently verifiable"

requirements-completed: []

# Metrics
duration: ~10min
completed: 2026-09-04
---

# Phase 18 Plan 02: CI Wiring for Both Showcases Summary

**Extended `.github/workflows/ci.yml`'s existing matrixed build job with a `scala-cli` setup step and two
matrixed showcase-run steps (feature-showcase, arrow-showcase), each republishing Kettle's 5 modules plus
its own `kotlin-lib` before running `scala-cli run ... --scala ${{ matrix.scala3-version }}`, with zero new
hardcoded version literals.**

## Performance

- **Duration:** ~10 min
- **Completed:** 2026-09-04
- **Tasks:** 2 completed
- **Files modified:** 1

## Accomplishments
- Added a "Set up scala-cli" step (`VirtusLab/scala-cli-setup@main`) to the build job
- Added "Build and run feature-showcase (this leg)" and "Build and run arrow-showcase (this leg)" steps,
  both positioned strictly between "Build and test" and "Upload test reports"
- Each showcase step republishes `:kettle-model`, `:kettle-mapper`, `:kettle-tasty-emitter`,
  `:kettle-compiler-plugin`, `:kettle-gradle-plugin` to the KettleTestRepo, then publishes that showcase's
  `kotlin-lib` to `~/.ivy2/local`, then runs `scala-cli run examples/<showcase>/scala-consumer/Main.scala
  --scala ${{ matrix.scala3-version }}` — templated against the matrix leg with no per-leg branching
- Confirmed the pre-existing "Assert no Kotlin or Scala 3 version literal is hardcoded outside
  gradle.properties" guard step's invariant still holds: `grep -E "3\.3\.8|3\.8\.4"
  .github/workflows/ci.yml` returns zero matches after the edit (unchanged from the pre-edit baseline)
- Confirmed `.github/workflows/ci.yml` is valid YAML via `python3 -c "import yaml; yaml.safe_load(...)"`

## Task Commits

1. **Task 1 + Task 2: Add scala-cli setup step + matrixed feature-showcase and arrow-showcase run steps** - `fa471ba` (feat)

**Plan metadata:** (this commit) - `docs(18-02): complete ci-wiring plan`

_Note: no TDD tasks in this plan (type="auto", tdd not set); both tasks' file edits landed in a single
commit since Task 2's action inserts its step immediately adjacent to Task 1's, in the same file region, with
no independently-meaningful intermediate state._

## Files Created/Modified
- `.github/workflows/ci.yml` - added "Set up scala-cli" step, "Build and run feature-showcase (this leg)"
  step, and "Build and run arrow-showcase (this leg)" step to the matrixed `build` job, between "Build and
  test" and "Upload test reports"

## Decisions Made
- Combined Task 1 and Task 2's edits into a single commit: the plan itself describes Task 2 as inserting
  its step "immediately after" Task 1's, so splitting them into two separate diff/commit cycles would have
  required an artificial intermediate save-and-reload with no distinct verifiable state. Full acceptance
  criteria for both tasks were verified together after the combined edit (all passed).

## Deviations from Plan

None - plan executed exactly as written. Both `run.sh` scripts (read as `<read_first>` inputs) matched the
plan's assumed 3-step sequence exactly, and the pre-edit baseline `grep -E "3\.3\.8|3\.8\.4"
.github/workflows/ci.yml` returning zero matches was reconfirmed unchanged post-edit.

## Issues Encountered
None. Checked for a running Gradle build before editing (per this plan's Wave 2 sequential-execution
constraint) — only idle Gradle/Kotlin daemon processes were present, no active build, so it was safe to
proceed. `git status --short` was clean both before and after the commit (no stray untracked files).

## User Setup Required
None - no external service configuration required. This plan only edits a GitHub Actions workflow file;
the actual CI run happens on GitHub's runners on the next push, not locally.

## Next Phase Readiness
- `.github/workflows/ci.yml`'s build job is now wired to run both showcases on both Scala matrix legs, with
  zero new version literals. This is real-CI-only proof-of-wiring — the workflow itself has not been
  executed by a GitHub Actions runner in this session (not locally reproducible in full, per this phase's
  own Validation Architecture in 18-RESEARCH.md).
- Plan 03 (per the phase's Wave 3) is expected to run the identical publish+scala-cli command sequence
  locally on both Scala legs, as the closest local proxy for what this workflow will do in real CI.
- No requirement IDs ticked by this plan (by design — 18-04 owns VALID-01, per this plan's frontmatter
  `requirements: []`).

---
*Phase: 18-milestone-validation*
*Completed: 2026-09-04*

## Self-Check: PASSED

`.github/workflows/ci.yml` modification confirmed on disk (grep counts match acceptance criteria); commit
`fa471ba` found in git log.
