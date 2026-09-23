---
phase: 48-configuration-cache-full-gate-fix-speed-05
plan: 03
subsystem: infra
tags: [gradle, configuration-cache, blanket-gate, worktree, cache-reuse, forced-execution]

# Dependency graph
requires:
  - phase: 48-configuration-cache-full-gate-fix-speed-05
    plan: 01
    provides: "The kettleConsumerTool deletion that removes the store-time resolution problem the gate used to hit"
  - phase: 48-configuration-cache-full-gate-fix-speed-05
    plan: 02
    provides: "org.gradle.configuration-cache=true persisted in gradle.properties — the PERSISTENT opt-in SC3 tests"
  - phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
    provides: "GATE-CC-PROBLEMS-LTS/LATEST: 1, GATE-CC-OPTIN-MODE: flag-only and CC-RUN2-REUSED-CACHE: no — the before-state"
provides:
  - "ROADMAP SC3: OVERALL: PASS on the exact both-legs blanket-gate invocation Phase 45's attempt failed, under a persistent opt-in"
  - "ROADMAP SC4: Reusing configuration cache. on BOTH legs of a real, completed, byte-identical second invocation"
  - "Every measured number plan 48-04 needs to render SC1-SC4 verdicts and make the SPEED-05 bookkeeping call"
affects: [48-04, blanket-gate, SPEED-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Prove configuration-cache reuse by replaying the harness's own per-leg command inside a KEPT worktree with its own GRADLE_USER_HOME — never by re-invoking a harness that recreates the worktree"
    - "Reconstruct a replay's arguments from the harness's own logged args= line rather than recomputing them, so parity is checkable from the transcript"

key-files:
  created:
    - .planning/phases/48-configuration-cache-full-gate-fix-speed-05/evidence/48-03-blanket-gate.txt
    - .planning/phases/48-configuration-cache-full-gate-fix-speed-05/evidence/48-03-cc-reuse.txt
  modified: []

key-decisions:
  - "Did not re-run scripts/blanket-gate.sh for the reuse proof — setup_worktree destroys and recreates each worktree per run, so a second gate invocation would have measured the harness's lifecycle and reported a guaranteed miss"
  - "Kept --rerun-tasks in the replay: it is a start parameter that participates in the configuration-cache key, so dropping it would itself have forced the miss it was meant to disprove"
  - "Read --max-workers out of the gate's own args= line (5) rather than recomputing ncpu/2, so invocation parity is verifiable from the transcript instead of asserted"
  - "Classified the first replay attempt's ConsumerTransformCachingTest failure as the repo's tracked @TempDir teardown race (Phases 23/27/44), discarded that attempt and retried instead of recording it as a finding — its configuration-cache behaviour was already correct"
  - "Cleared 10 orphaned parentless sbt server JVMs and 41 stale junit-* temp dirs before the retry, matching Phase 27's diagnosis of the same flake — no argument was changed"
  - "Made no REQUIREMENTS/ROADMAP/STATE edit: SPEED-05 stays [ ] and all bookkeeping is plan 48-04's"

patterns-established:
  - "Preserve a discarded run's logs under an explicit *-attempt1-discarded.log name so the retry can occupy the canonical name without erasing the discard's evidence"
  - "Run both automated verifications before a plan's teardown step when the teardown removes an artifact one of them reads"

requirements-completed: []

# Metrics
duration: 165min
completed: 2026-09-23
---

# Phase 48 Plan 03: Blanket-Gate PASS and Real Cache Reuse Summary

The exact `scripts/blanket-gate.sh --configuration-cache` invocation that failed on both legs during Phase
45 now reaches `OVERALL: PASS` with the opt-in persisted rather than flagged, and a byte-identical second
invocation inside the kept worktrees reuses the stored entry on both legs.

## What Was Built

Two measured transcripts, nothing else. No production or build-script change — this plan only measures the
fix plans 48-01 and 48-02 landed.

**Task 1 — `evidence/48-03-blanket-gate.txt` (SC3).** The real both-legs gate at `89022e80`, invoked with
`KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --configuration-cache"`, `KETTLE_GATE_KEEP_WORKTREES=1` and
`KETTLE_GATE_ALLOW_DIRTY=1`, against a HEAD whose `gradle.properties` already carries
`org.gradle.configuration-cache=true`. Result: `OVERALL: PASS`, both legs `verdict=PASS`,
`wall-clock-both-legs=00:57:54`. Each leg's own log independently shows `Configuration cache entry stored.`,
`BUILD SUCCESSFUL`, `124 actionable tasks: 124 executed`, and zero discarded entries, zero
`problems … storing the configuration cache` and zero `is incompatible with the configuration cache`. Each
kept worktree's JUnit XML totals 270 classes / 1808 tests / 0 failures / 0 errors.

`KETTLE_GATE_ALLOW_DIRTY=1` was needed and is justified on the record: the checkout carries four
pre-existing untracked archival directories (`.planning/phases/38-…`, `39-…`, `40-…`, `40.1-…`) that the
gate's pre-flight would reject, while `git status --porcelain --untracked-files=no` is empty. Those
directories predate the run by hours and the gate builds its worktrees from `HEAD`, so they cannot reach
what was tested. They were left untouched.

**Task 2 — `evidence/48-03-cc-reuse.txt` (SC4).** The gate's own per-leg command line, replayed
byte-identically inside the two kept worktrees with their own persisted `GRADLE_USER_HOME`s, both legs
concurrent. Both logs open with `Reusing configuration cache.` and close with
`Configuration cache entry reused.`, `BUILD SUCCESSFUL` (51m 29s / 52m 21s), `124 actionable tasks: 124
executed`, exit 0, and zero occurrences of `no cached configuration is available`. Concurrent wall clock
3142 s.

## Key Decisions

**The reuse proof could not be a second gate run.** `setup_worktree` (`scripts/blanket-gate.sh:154-163`)
does `git worktree remove --force` + `rm -rf` + `prune` + `add` on every invocation, and Gradle stores its
entry project-locally under `<projectDir>/.gradle/configuration-cache`. Re-invoking the gate would have
started from an empty directory and printed `Calculating task graph as no cached configuration is
available` — a harness artifact, not a property of the fix. The transcript states this on the record and
cites `48-RESEARCH.md` Pitfall 3, and records the on-disk entry (a Sep 22 19:55 entry id, 500 K per
worktree) that survived between the two runs.

**Parity is verifiable rather than asserted.** `--max-workers=5` was read out of the gate's own `args=`
line, `-PscalaTestVersion` per leg out of `gradle.properties`, and `--rerun-tasks` was kept because plan
45-03 recorded it as a cache-key-affecting start parameter. Nothing was added, removed or reordered, and
the script sets no env beyond `GRADLE_USER_HOME`.

## Deviations from Plan

### Auto-fixed Issues

None. No code change was needed or made.

### Discarded run (recorded, not a finding)

**[Environmental retry] First replay attempt discarded — tracked `@TempDir` teardown race**
- **Found during:** Task 2, first attempt (2026-09-23T11:05:38Z → 12:09:46Z, 3848 s)
- **Issue:** Both legs reported `BUILD FAILED` on the same single test,
  `ConsumerTransformCachingTest > a dependency jar content-hash change re-runs the transform for that jar`.
  The JUnit XML shows zero assertion failures; the sole exception is
  `JUnitException: Failed to close extension context` caused by `IOException: Failed to delete temp
  directory .../junit-…: <root>, caches, caches/9.6.1` — the test's own nested Gradle TestKit daemon still
  holding its isolated `@TempDir` Gradle user home open at cleanup. Diagnosed identically three times
  before in this repo (`23-GATE-EVIDENCE.md:377`, `27-GATE-EVIDENCE.md:272-273`,
  `44-03-blanket-gate-run.txt:215`), each time confirmed green on an isolated re-run.
- **Fix:** Discarded per this plan's own "that is a retry, never a finding" rule. Preserved both logs as
  `.gate-worktrees/logs/{lts,latest}-run2-attempt1-discarded.log`, killed 10 orphaned parentless
  `sbt.color=false` server JVMs and removed 41 stale `junit-*` temp dirs (Phase 27's own mitigation for
  this flake), then re-ran the identical command. Attempt 2 passed both legs.
- **Notable:** attempt 1's configuration-cache behaviour was already exactly what SC4 asks for — it too
  reused the entry on both legs with zero miss/discard/problem messages. Only the unrelated teardown race
  cost it `BUILD SUCCESSFUL`.
- **Files modified:** none
- **Commit:** documented under `## Discarded runs` in `evidence/48-03-cc-reuse.txt` (b11cd391)

### Note for plan 48-04

Task 1's `<automated>` verification reads the kept worktrees (`git worktree list`, JUnit XML). This plan's
Task 2 Step 5 mandates tearing those worktrees down, and they are now removed (~1.9 GB reclaimed). Task 1's
verification was therefore run for real **twice** — once at Task 1, and again after Task 2's commit, both
green — before the teardown. It cannot be re-run now; `.gate-worktrees/logs/*` survive and carry every
number. Task 2's verification reads only those logs and remains re-runnable.

## Metrics

- Tasks: 2/2
- Gate wall clock (both legs, concurrent): 3474 s
- Replay wall clock (both legs, concurrent): 3142 s (plus a discarded 3848 s attempt)
- Tests per leg: 1808, 0 failures, 0 errors
- Commits: 2

## Self-Check: PASSED

Both evidence transcripts exist on disk, both task commits (`afa632a7`, `b11cd391`) are in `git log`, and
both tasks' `<automated>` verifications were run for real and exited 0.
