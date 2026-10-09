---
phase: 77-ci-gate-matrix-finalization-compatibility-docs
plan: 03
subsystem: infra
tags: [github-actions, gradle, ci, kotlin-version-matrix, compatibility-docs, maven-central-429]

# Dependency graph
requires:
  - phase: 77-ci-gate-matrix-finalization-compatibility-docs
    provides: "77-01's CI wiring of testKt19/testKt20 + stagger/concurrency group; 77-02's docs/COMPATIBILITY.md and corrected version-configuration.md/README.md"
provides:
  - "A CI drift guard that fails if docs/COMPATIBILITY.md stops mentioning any of the five gradle.properties version values, or uses the forbidden 'currently maintained' framing -- proven red on two planted failures, not just green"
  - "The first-ever real local run of the combined `./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue -PscalaTestVersion=<leg>` invocation for every leg the matrix job generates (one leg, 3.9.0, at this HEAD)"
  - "77-GATE-EVIDENCE.md, the local half of the Phase 77 gate: SC1/SC2/SC3 evidence, failure classification, 429/OOM observations, with the real-GitHub-Actions run explicitly left to 77-04"
affects: ["77-04-closing"]

# Tech tracking
tech-stack:
  added: []
  patterns: ["CI drift guard sourced entirely from gradle.properties (no version literal in the guard step itself), proven red via a scratch-copy planted failure then restored byte-identical", "zsh TIMEFMT %J job-name truncation in `time <long command>` output is cosmetic -- verify the real argv took effect via the task graph, not the echoed time-summary line"]

key-files:
  created:
    - .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/77-GATE-EVIDENCE.md
    - .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/evidence/77-03-local-ci-equivalent.txt
  modified:
    - .github/workflows/ci.yml

key-decisions:
  - "Drift guard step inserted immediately after the existing anti-hardcode guard, reading every version value from gradle.properties itself (zero version literal in the new step), matching this repo's established VERSCFG-03 convention"
  - "The combined gate invocation was run for the ONE real leg the matrix generates today (3.9.0, since kettleScalaLtsVersion == kettleScalaLatestVersion) rather than a synthetic second leg, per the plan's own instruction to run exactly what CI's matrix-generation script produces"
  - "testKt19/testKt20 showing UP-TO-DATE (not freshly executed) inside the combined invocation was accepted as valid evidence, not re-forced with --rerun-tasks, because the source-diff-emptiness proof (section 6 of the evidence file) confirms zero kettle-compiler-plugin/** changes since the last real run that produced those cached results"

requirements-completed: [KGATE-01, KDOC-01]

# Metrics
duration: ~1h20min (dominated by the ~1h5m combined gate build; Task 1 itself was completed and committed by a prior attempt at 08:41 the same day)
completed: 2026-10-09
---

# Phase 77 Plan 03: CI Drift Guard and Local Gate Evidence Summary

**Added a CI step that fails the build if `docs/COMPATIBILITY.md` drifts from `gradle.properties`'s five version keys or re-introduces the forbidden "currently maintained" framing (proven red on two planted failures), then ran the exact combined `build + testKt19 + testKt20` CI command locally for the one real Scala leg and recorded zero untraced failures.**

## Performance

- **Duration:** Task 1 ~10 min (prior attempt, 08:41 CEST); Task 2 ~1h20min (this execution, ~14:40-15:55 CEST), dominated by the ~1h5m combined gate build itself
- **Started:** 2026-10-09T06:41:00Z (Task 1, prior attempt) / 2026-10-09T12:40:00Z (Task 2, this execution)
- **Completed:** 2026-10-09T13:55:01Z
- **Tasks:** 2
- **Files modified:** 3 (1 modified by Task 1, 2 created by Task 2)

## Accomplishments
- `.github/workflows/ci.yml` now carries an "Assert the compatibility table lists every tested version" step, inserted right after the existing anti-hardcode guard, that reads all five Kotlin/Scala version keys from `gradle.properties` and fails if `docs/COMPATIBILITY.md` doesn't mention every one of their values, or if it uses the forbidden "currently maintained" phrase about the older Kotlin lines. No version literal appears in the step itself.
- Proved the guard both green (on the committed docs) and red on two independently planted failures (a missing-version substitution and the forbidden phrase), each time restoring `docs/COMPATIBILITY.md` byte-identical to its committed state (`git diff --quiet` exit 0) -- this was committed by a prior attempt (`cdda0c32`) and re-proven fresh in this plan's own evidence file.
- Ran, for the first time ever as ONE Gradle invocation, the exact command every CI Scala-leg job now runs (`./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue -PscalaTestVersion=3.9.0`) for the single real leg the matrix-generation script produces at this HEAD (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`). Wall time: `BUILD FAILED in 1h 5m 24s` (3 known pre-existing task failures under `--continue`; `testKt19`/`testKt20` both green at Phase 76's exact counts, 514/514 and 528/528, inside this combined invocation).
- Classified all 3 failing tasks and 5 failing test classes against Phase 76's own known pre-existing set, byte-identical error text/class names in every case -- `UNTRACED-NEW-FAILURES: 0`, backed by an empty `git diff --stat` of every non-CI/non-docs/non-planning path since Phase 77's base commit (proving Phase 77 touched zero source/build scripts).
- Ran both showcase steps (`feature-showcase`, `arrow-showcase`) for the leg with `--scala 3.9.0`; both PASSED with full expected output. No HTTP 429 or OOM/daemon-crash line anywhere in the combined-invocation log or either showcase log.
- Wrote `77-GATE-EVIDENCE.md` (the local half of the Phase 77 gate) covering SC1 (real matrix shape: 1 leg x 3 Kotlin-line suite runs, not the ROADMAP's literal "6-leg" wording; per-leg results table; mitigation-to-mechanism mapping; the pre-existing nested-subprocess hazard named as separate/unaddressed), SC2 (KGATE-02 concurrency verdict copied from 77-01), SC3 (compatibility-table path, forbidden-phrase grep, version-presence check, drift-guard proof), the local-run failure classification, 429 observations, and an explicit "Not claimed" section (real CI run, the nested-subprocess 429 fix, per-line artifact publishing, and a whole-workflow GREEN are all deferred). Verdict: `PHASE77-LOCAL-GATE: PASS (disclosed pre-existing failures)`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the compatibility-table drift guard to CI and prove it fails when it should** - `cdda0c32` (ci) -- completed and committed by a prior attempt at this plan, before an API rate limit interrupted it mid-Task-2; confirmed via `git log`/`git show --stat` that it touched only `.github/workflows/ci.yml`, and not redone by this execution.
2. **Task 2: Run the CI-equivalent command locally for every leg and write 77-GATE-EVIDENCE.md** - `cf706a1a` (docs)

**Plan metadata:** this SUMMARY.md and its commit (see final commit below; STATE.md/ROADMAP.md/REQUIREMENTS.md intentionally NOT touched by this plan -- 77-04 owns all bookkeeping, per this plan's own explicit hazard note).

## Files Created/Modified
- `.github/workflows/ci.yml` - new "Assert the compatibility table lists every tested version" step (Task 1, already committed by the prior attempt)
- `.planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/evidence/77-03-local-ci-equivalent.txt` - full transcript of this plan's local gate run: matrix-leg generation, per-leg version-resolution assertions, the combined invocation's wall time/FAILED tasks/JUnit census/report-path check/OOM-429 greps, both showcase results, the source-diff-emptiness proof, and the Task-1 drift-guard outputs re-proven fresh
- `.planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/77-GATE-EVIDENCE.md` - the Phase 77 gate evidence's local half: SC1/SC2/SC3 sections, Local CI-equivalent run, 429 observations, Not claimed, and the `PHASE77-LOCAL-GATE:` verdict line

## Decisions Made
- Accepted `testKt19`/`testKt20` showing `UP-TO-DATE` (rather than freshly re-executed) inside the combined invocation as valid, non-stale evidence, since Phase 77's own source-diff-emptiness proof (`git diff --stat <phase-77-base>..HEAD` restricted to non-CI/docs/planning paths is empty) confirms nothing under `kettle-compiler-plugin/**` changed since the cached results were last produced for real.
- Diagnosed the zsh `time` reserved word's truncated job-name echo (`./gradlew build :kettle-compiler-plugin:testKt19  --continue` -- missing `testKt20`/`-PscalaTestVersion=3.9.0` in the DISPLAY line only) as a cosmetic `%J` truncation artifact of zsh's default `TIMEFMT`, not a real argument-passing bug -- confirmed by the actual task graph showing both `testKt19` and `testKt20` executed/evaluated, and recorded this distinction explicitly in the evidence file so a future reader doesn't misread it as a dropped flag.
- Ran the one real leg (`3.9.0`) the matrix-generation script actually produces today, rather than inventing a second synthetic leg, since `kettleScalaLtsVersion` == `kettleScalaLatestVersion` at this HEAD -- the same pre-existing coincidence every prior Phase 75-77 plan already noted.

## Deviations from Plan

None - plan executed exactly as written for Task 2. Task 1 was already complete and committed by a prior attempt (confirmed via `git log --grep` and `git show --stat cdda0c32` showing only `.github/workflows/ci.yml`); this execution re-proved its three outcomes (green run, both planted failures, byte-identical restore) fresh for this plan's own evidence file rather than redoing the task, per the explicit instruction not to repeat already-completed work.

## Issues Encountered
- The background combined-invocation build ran for just over an hour (`1h 5m 24s`), consistent with the plan's own expectation (Phase 76's bare `build --continue` alone took ~48 min; this combined invocation adds two in-process kotlinc suites). No OOM, daemon crash, or 429 occurred during that run.
- `zsh`'s `time` reserved word echoed a truncated command-display line that appeared at first glance to be missing `testKt20`/`-PscalaTestVersion=3.9.0` -- resolved by confirming via the real Gradle task-execution log (not the time-summary line) that both tasks ran against the correct leg; documented explicitly in the evidence file to prevent future misreading.

## User Setup Required
None - no external service configuration required. No `git push` was performed (pushing and the real GitHub Actions run are explicitly deferred to plan 77-04).

## Next Phase Readiness
- The CI drift guard is live in `.github/workflows/ci.yml`, proven both green and red, with `docs/COMPATIBILITY.md` left byte-identical to its committed state.
- The exact combined CI command has now been run locally for every leg the matrix produces (one leg today), with `testKt19`/`testKt20` proven green at Phase 76's exact counts inside that combined invocation, and every failure traced to the known pre-existing set -- `UNTRACED-NEW-FAILURES: 0`.
- `77-GATE-EVIDENCE.md` (local half) is ready for plan 77-04 to extend with a real GitHub Actions run and the final `PHASE77-GATE:` verdict line (this plan deliberately wrote only `PHASE77-LOCAL-GATE:`, never `PHASE77-GATE:`).
- `.planning/STATE.md`, `.planning/ROADMAP.md`, and `.planning/REQUIREMENTS.md` were deliberately NOT touched by this plan, per its own explicit hazard note (this project's `gsd-tools.cjs` `state`/`roadmap update-plan-progress`/`phase complete` subcommands are confirmed to corrupt/truncate this project's STATE.md) -- 77-04 (the closing plan) owns all bookkeeping for this phase, including ticking KGATE-01/KDOC-01 and deciding whether/when to push for a real CI run.

---
*Phase: 77-ci-gate-matrix-finalization-compatibility-docs*
*Completed: 2026-10-09*

## Self-Check: PASSED

- FOUND: .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/77-GATE-EVIDENCE.md
- FOUND: .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/evidence/77-03-local-ci-equivalent.txt
- FOUND: .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/77-03-SUMMARY.md
- FOUND: .github/workflows/ci.yml
- FOUND commit cdda0c32 (Task 1, prior attempt)
- FOUND commit cf706a1a (Task 2)
