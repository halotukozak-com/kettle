---
phase: 77-ci-gate-matrix-finalization-compatibility-docs
plan: 01
subsystem: infra
tags: [github-actions, gradle, ci, kotlin-version-matrix, maven-central-429]

# Dependency graph
requires:
  - phase: 76-compiler-plugin-multi-version-support
    provides: "testKt19/testKt20/testAllKotlinLines Gradle tasks (built and passing locally, not yet CI-invoked)"
provides:
  - "CI wiring of testKt19/testKt20 into the existing per-Scala-leg build job, in the same gradlew invocation as build"
  - "A designed-in Maven Central 429 mitigation for the new ordinary-resolution-on-cache-miss path: per-ref concurrency group + per-leg stagger keyed on strategy.job-index"
  - "KGATE-02 closed via a real design-time concurrency measurement (peak 1, worst case 2 concurrent jobs per run, vs. a 20-job Free-tier floor)"
affects: [77-03-gate-evidence, 77-04-closing]

# Tech tracking
tech-stack:
  added: [actionlint (brew, local validation only, not added to CI)]
  patterns: ["CI-only task invocation via explicit Gradle task paths on an existing step's run line, never check.dependsOn", "top-level concurrency group keyed on github.workflow + github.ref", "strategy.job-index-based per-leg stagger for cache-cold Maven Central resolution bursts"]

key-files:
  created:
    - .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/evidence/77-01-ci-wiring.txt
    - .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/evidence/77-01-kgate02-concurrency.txt
  modified:
    - .github/workflows/ci.yml

key-decisions:
  - "testKt19/testKt20 added to the SAME gradlew invocation as build (single resolution pass, single --continue scope), not a separate step or new job, per 77-RESEARCH.md's recommendation"
  - "Stagger uses strategy.job-index * 45s (leg 0 never waits) rather than a fixed/longer delay, kept cheap since today's real Scala-leg count is 1 and the stagger is a no-op at N=1"
  - "Concurrency group cancels in-progress runs only for pull_request events; push runs to master/main queue and are never cancelled mid-run"
  - "KGATE-02 applies the Free-tier (20) concurrent-job floor rather than attempting to read the account's real plan tier, since gh api user does not expose it and the billing API 404s without an elevated scope this task did not request"

patterns-established:
  - "Design-time concurrency measurements derive PEAK/WORST-CASE job counts by actually running the ci.yml matrix-generation script and walking the job DAG in Python, not by hand-counting or assuming"

requirements-completed: [KGATE-01, KGATE-02]

# Metrics
duration: 25min
completed: 2026-10-09
---

# Phase 77 Plan 01: CI Wiring for Per-Kotlin-Line Compiler-Plugin Tests Summary

**Wired `testKt19`/`testKt20` into CI's existing per-Scala-leg build invocation with a per-ref concurrency group and per-leg stagger for the new Maven Central resolution path, and closed KGATE-02 with a measured 1-job (worst case 2) peak against the 20-job Free-tier floor.**

## Performance

- **Duration:** ~25 min (including research-file re-reads, validation, and both evidence writes)
- **Started:** 2026-10-09T06:33:49Z
- **Completed:** 2026-10-09T06:37:13Z (task execution window; see commit timestamps)
- **Tasks:** 2
- **Files modified:** 3 (1 modified, 2 created)

## Accomplishments
- `.github/workflows/ci.yml`'s existing per-Scala-leg "Build and test" step now runs `:kettle-compiler-plugin:testKt19` and `:kettle-compiler-plugin:testKt20` in the same `./gradlew build ... --continue -PscalaTestVersion=...` invocation as `build` — zero new YAML matrix axis, zero new job, `kettle-compiler-plugin/build.gradle.kts` byte-unchanged.
- Added a top-level `concurrency: { group: workflow-ref, cancel-in-progress: pull_request-only }` block so overlapping runs of the same ref never resolve the same new coordinates concurrently.
- Added a "Stagger Scala legs" step (`sleep strategy.job-index * 45`) so parallel cache-cold Scala legs don't burst-request the same Maven Central coordinates at once; leg 0 never waits.
- Validated the change entirely locally (actionlint 0 findings, a structural Python/yaml check, the project's own anti-hardcode guard run verbatim, a `--dry-run` proof that both tasks resolve into the real CI command's task graph exactly once each, and a proof that `:kettle-compiler-plugin:check --dry-run` still contains zero `testKt` references) — no push was made.
- Closed KGATE-02 with a real measurement: `PEAK_PER_RUN=1`, `WORST_CASE_PER_RUN=2` (computed by actually executing ci.yml's own matrix-generation script and walking its job DAG), compared against the documented Free-tier floor of 20 concurrent jobs (fetched live from docs.github.com), verdict `SUFFICIENT`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire testKt19/testKt20 into the per-Scala-leg CI job, with stagger + concurrency group** - `ccc2009a` (ci)
2. **Task 2: KGATE-02 design-time concurrency measurement** - `32f18f83` (docs)

**Plan metadata:** this SUMMARY.md and its commit (see final commit below; STATE.md/ROADMAP.md/REQUIREMENTS.md intentionally NOT touched by this plan — 77-04 owns all bookkeeping).

## Files Created/Modified
- `.github/workflows/ci.yml` - top-level `concurrency` block; new "Stagger Scala legs" step between "Set up Gradle" and the version-assertion steps; "Build and test" step's run line extended with the two explicit `testKt19`/`testKt20` task paths
- `.planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/evidence/77-01-ci-wiring.txt` - full local validation trail for the ci.yml change (gradle.properties leg count, diff, actionlint, structural check, guard run, dry-run task-graph proof, check-graph exclusion proof, 429-mechanism distinction)
- `.planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/evidence/77-01-kgate02-concurrency.txt` - account facts, quota-floor table, computed DAG-based peak/worst-case job counts, overlapping-run accounting, Actions-minutes context, and the `KGATE02-*` verdict lines

## Decisions Made
- Combined invocation over a separate CI step for `testKt19`/`testKt20` (fewer JVM/daemon startups, single dependency-resolution pass — directly reduces the new-coordinate 429 risk this task is mitigating), per 77-RESEARCH.md's own recommendation.
- Stagger offset of 45s per `strategy.job-index` (vs. the research doc's illustrative 20s) chosen as a round, still-cheap number; irrelevant in practice today since the real Scala-leg count is 1 (job-index 0 never waits), but keeps the mechanism generically correct the moment the Scala matrix re-diverges to N≥2.
- KGATE-02's verdict applies the Free-tier floor rather than guessing or leaving the account's real plan tier unresolved, since the floor holds regardless of which tier the account is actually on.

## Deviations from Plan

None - plan executed exactly as written. All five validation checks in Task 1 (actionlint, Python structural check, anti-hardcode guard, dry-run task-graph proof, check-graph exclusion + build.gradle.kts-unchanged proof) passed on the first attempt with zero findings requiring a fix. Task 2's measurement produced the exact expected shape (`PEAK_PER_RUN=1`, `WORST_CASE_PER_RUN=2`, verdict `SUFFICIENT`) the plan anticipated from 77-RESEARCH.md.

## Issues Encountered
None. `actionlint` was not pre-installed; installed via `brew install actionlint` (v1.7.12) as the plan's own fallback step anticipated, then ran clean with zero findings on the whole file (not just the touched lines).

## User Setup Required
None - no external service configuration required. No `git push` was performed (per this plan's own explicit instruction; pushing is deferred to plan 77-04's own checkpoint).

## Next Phase Readiness
- The CI design is final and locally validated; the next real-world confirmation (an actual GitHub Actions run observing no untriaged 429) can only happen once this change reaches a pushed branch/PR — that push decision belongs to plan 77-04, not this plan.
- Plan 77-02 (docs-only, no Gradle/YAML files) ran concurrently in the same working tree during this plan's execution; `git show --stat HEAD` was checked after each commit here and both commits contain exactly their own intended files (`.github/workflows/ci.yml` + its evidence file; then only the KGATE-02 evidence file) — no git-index race occurred.
- `.planning/STATE.md`, `.planning/ROADMAP.md`, and `.planning/REQUIREMENTS.md` were deliberately NOT touched by this plan, per its own explicit hazard note; 77-04 (the closing plan) owns all bookkeeping for this phase, including ticking KGATE-01/02.

---
*Phase: 77-ci-gate-matrix-finalization-compatibility-docs*
*Completed: 2026-10-09*

## Self-Check: PASSED

- FOUND: .github/workflows/ci.yml
- FOUND: .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/evidence/77-01-ci-wiring.txt
- FOUND: .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/evidence/77-01-kgate02-concurrency.txt
- FOUND: .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/77-01-SUMMARY.md
- FOUND commit ccc2009a (Task 1)
- FOUND commit 32f18f83 (Task 2)
