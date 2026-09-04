---
phase: 18-milestone-validation
plan: 03
subsystem: testing
tags: [gradle, scala-3-matrix, regression-guard, showcase, tasty]

requires:
  - phase: 18-milestone-validation (18-01)
    provides: 22 v1.1-construct assertions in both showcases' Main.scala
  - phase: 18-milestone-validation (18-02)
    provides: both showcases wired into CI's matrixed build job
provides:
  - the milestone's single both-legs (3.3.8 + 3.8.4) gate evidence, discharging the
    fast-leg-provisional ticks from Phases 14-17
affects: [18-04 (closing plan, owns VALID-01 and dropping "Validated (fast leg)" qualifiers)]

tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/18-milestone-validation/18-03-GATE-EVIDENCE.md
  modified: []

key-decisions:
  - "No 3.3.8-only regression found anywhere -- Task 1's contingency (narrow fix / requirement downgrade / escalation) was never triggered"

patterns-established: []

requirements-completed: []

duration: ~45min active execution (across two sessions; one mid-task network interruption, resumed cleanly with zero rework)
completed: 2026-09-04
---

# Phase 18 Plan 03: Both-Legs Gate (Milestone Validation) Summary

**Full `./gradlew build --continue` gate, complete mandatory regression guard, and both showcases all ran clean
on BOTH Scala matrix legs (3.3.8 then 3.8.4, strictly sequential) — zero 3.3.8-only regressions found across
DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02.**

## Performance

- **Duration:** ~45 min active execution time (spread across two sessions due to one mid-task network
  interruption; the interrupted Gradle build had already completed successfully on disk before the
  interruption was noticed, so nothing needed to be re-run)
- **Tasks:** 3/3 completed
- **Files modified:** 1 created (`18-03-GATE-EVIDENCE.md`)

## Accomplishments

- **3.3.8 leg (the genuinely new information):** full gate `BUILD SUCCESSFUL in 8m 24s` across all 6 modules
  (1194 tests, 0 failures); the complete mandatory regression guard re-run per-module with `--rerun` (128 test
  classes, 880 tests, 0 failures across `kettle-tasty-emitter`/`kettle-testkit`/`kettle-compiler-plugin`),
  confirmed byte-unmoved on disk; both `feature-showcase` and `arrow-showcase` rebuilt clean via `run.sh` —
  this was the **first time ever** that 18-01's 22 v1.1-construct assertions ran on the 3.3.8 leg, and every
  one passed with zero `AssertionError`.
- **3.8.4 leg (re-confirmation):** full gate `BUILD SUCCESSFUL` (cache-served, on-disk XML is the real
  result); the same 3-module regression guard re-run `--rerun`, identical class/test counts (128 classes, 880
  tests, 0 failures) to the 3.3.8 leg; both showcases rebuilt via publish steps + `scala-cli --scala 3.8.4`
  override; Arrow `@JvmInline value class` baseline confirmed unmoved at `106`.
- **No genuine 3.3.8-only regression was found anywhere.** The plan's own documented contingency (fix
  narrowly / downgrade the requirement to "Validated (3.8.4 only)" / escalate for a large fix) was never
  triggered — every construct that shipped fast-leg-only in Phases 14-17 round-tripped identically on 3.3.8.
- **Zero production code changed.** This plan's only file touch is the evidence document.

## Task Commits

Each task was committed atomically:

1. **Task 1: 3.3.8 leg — full gate, regression guard, both showcases** — verification only, no commit (per
   plan's `<files>` spec: "none ... unless a genuine 3.3.8-only regression requires a narrow production fix" —
   none was found).
2. **Task 2: 3.8.4 leg — full gate, regression guard, both showcases** — verification only, no commit (same
   reasoning).
3. **Task 3: Write `18-03-GATE-EVIDENCE.md`** — `d03e6db` (docs)

**Plan metadata:** commit `d03e6db` also serves as the plan-completion commit (single commit for the whole
plan, since Tasks 1 and 2 produced no file changes to commit).

## Files Created/Modified

- `.planning/phases/18-milestone-validation/18-03-GATE-EVIDENCE.md` - verbatim both-legs gate, regression-guard,
  and showcase-rebuild evidence for Plan 04 to cite when reconciling REQUIREMENTS.md/FEATURE-PARITY.md.

## Decisions Made

- No architectural or narrow-fix decisions were needed — both legs were green on the first attempt for every
  step (full gate, regression guard, both showcases). The "no regression found" outcome is itself the
  significant finding this plan exists to establish: it retroactively validates that Phases 14-17's
  fast-leg-only execution policy carried acceptable risk for this milestone.

## Deviations from Plan

**None in substance — plan executed exactly as written, with one tooling-environment hiccup, not a build
failure:**

**1. [Operational, not a Rule 1-4 deviation] Tool-call timeout killed the client mid-run during the first
`:kettle-compiler-plugin:test --rerun -PscalaTestVersion=3.3.8` invocation (Task 1, step 2).**
- **Found during:** Task 1, regression-guard step for `kettle-compiler-plugin` (429 tests, no cache — takes
  ~9 minutes, longer than the harness's default 5-minute bash timeout).
- **Issue:** The bash tool call timed out and killed the client process (`exit code 143`) before the command
  printed its final `BUILD SUCCESSFUL` line.
- **Fix:** Verified via `./gradlew --status` that both Gradle daemons had already returned to `IDLE` cleanly
  (no `BUSY` state, no corruption) and `git status` was empty — the concurrent-Gradle-build hazard was never
  triggered. Simply re-ran the identical command as a longer-lived background job; it completed green in
  `9m 7s` with 0 failures.
- **Files modified:** none (test-only re-execution).
- **Verification:** `git status --porcelain -- kettle-compiler-plugin/src/test` empty both before and after;
  test-results XML shows 429 tests, 0 failures.

**2. [Session-continuity] A mid-task network/API error (`ENOTFOUND`) killed the executing session immediately
after Task 1's main full-gate `./gradlew build --continue -PscalaTestVersion=3.3.8` background job was
launched.**
- **Found during:** waiting on the Task 1 background build.
- **Outcome:** No rework was needed. The background Gradle build had already completed successfully
  (`BUILD SUCCESSFUL in 8m 24s`, exit code 0) and written its full log to disk before the interruption; the
  resumed session confirmed this via the log file and both `./gradlew --status` (daemons idle) and `git log`
  (no stray commits), then continued directly with the regression-guard step rather than re-running the
  already-green full gate.

## Auth Gates Encountered

None.

## Self-Check: PASSED

- `FOUND: .planning/phases/18-milestone-validation/18-03-GATE-EVIDENCE.md`
- `git log --oneline --all | grep d03e6db` → `d03e6db docs(18-03): both-legs gate evidence (3.3.8 + 3.8.4) — zero regressions found` (FOUND)
- `git status --porcelain -- '*/src/*'` empty (zero production/test code changed by this plan)
- Gate-evidence acceptance-criteria greps: `BUILD SUCCESSFUL` count = 13 (>= 2 required), `3.3.8` count = 24
  (>= 1), `3.8.4` count = 18 (>= 1), `106` count = 3 (>= 1) — all pass.

## Next Steps

- **18-04 (closing plan)** owns VALID-01: it should cite this plan's `18-03-GATE-EVIDENCE.md` to drop every
  "Validated (fast leg)" qualifier for DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 in `REQUIREMENTS.md`,
  update `FEATURE-PARITY.md`'s footer, and tick VALID-01 itself.
