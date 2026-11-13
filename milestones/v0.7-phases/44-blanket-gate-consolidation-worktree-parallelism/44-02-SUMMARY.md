---
phase: 44-blanket-gate-consolidation-worktree-parallelism
plan: 02
subsystem: testing
tags: [bash, gradle, git-worktree, orchestration, blanket-gate]

# Dependency graph
requires:
  - phase: 44-01
    provides: "SC1 root-`check` coverage-equivalence proof (0 tasks missing vs. the 8-command-per-leg
      ritual) and the `.gate-worktrees/` gitignore entry this script's worktrees depend on"
provides:
  - "scripts/blanket-gate.sh: a committed, executable, hand-run-only orchestrator that runs the whole
    blanket gate as one `./gradlew check --rerun-tasks` per Scala leg, both legs concurrently, each in
    its own ephemeral git worktree with its own GRADLE_USER_HOME"
  - "Real smoke proof of both the all-green concurrent path and the fail-one/cancel-the-other path"
affects: [44-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Ephemeral git worktrees (`git worktree add --detach`) as the isolation mechanism for concurrent
      Gradle legs, retiring the repo's own recurring evidence-dir regeneration hazard (Phase 37-03)
      structurally rather than by manual `git checkout --` revert"
    - "Per-leg GRADLE_USER_HOME so `./gradlew --stop` can cancel exactly one leg's daemons without
      touching the other's"
    - "bash 3.2-compatible poll loop (`kill -0` + sleep) in place of `wait -n`, since macOS ships an old
      bash under `/bin/bash`"

key-files:
  created:
    - scripts/blanket-gate.sh
    - .planning/phases/44-blanket-gate-consolidation-worktree-parallelism/evidence/44-02-smoke-green.txt
    - .planning/phases/44-blanket-gate-consolidation-worktree-parallelism/evidence/44-02-smoke-failure-cancel.txt
  modified: []

key-decisions:
  - "Re-ran Run A for real from scratch rather than trusting the interrupted prior agent's leftover
    .gate-worktrees/logs/summary.txt (a real but untranscribed PASS artifact) — the raw stdout transcript
    needed for the evidence file's own `## Script summary block`/`## Post-conditions` sections did not
    survive the interruption, so a fresh, fully-captured run was the only way to produce real evidence
    rather than reconstructing it from a bare summary file"
  - "Both smoke runs used the already-warm GRADLE_USER_HOMEs left by the interrupted prior session
    (~536 MB each), so neither run paid the 5-15 min cold-cache cost the plan anticipated as a
    first-invocation possibility"

requirements-completed: []  # SPEED-01/SPEED-02 deliberately NOT ticked -- plan 44-03 (CLOSING) owns this
                             # phase's bookkeeping, per this plan's own <output> instruction

# Metrics
duration: 4min
completed: 2026-09-17
---

# Phase 44 Plan 02: Blanket Gate Orchestrator Summary

**`scripts/blanket-gate.sh` — a hand-run, worktree-parallel orchestrator replacing 16 copy-pasted
`./gradlew` commands with one `check --rerun-tasks` per Scala leg, concurrently, with early cancellation
on first failure — proven green and proven to cancel correctly by two real smoke runs.**

## Performance

- **Duration:** 4 min (this resumed session; Task 1 — the script itself — was already complete and
  committed by a prior, interrupted session)
- **Started:** 2026-09-17T15:43:00Z (this session)
- **Completed:** 2026-09-17T15:46:52Z
- **Tasks:** 2/2 (Task 1 verified as already complete; Task 2 executed fresh)
- **Files modified:** 2 new (both evidence files; `scripts/blanket-gate.sh` was already committed)

## Accomplishments

- Verified `scripts/blanket-gate.sh` (16394 bytes, executable, `bash -n` clean) was already correctly
  committed across `864dfb92` (initial) and `548a1243` (a `${VAR+set}` fix for honoring explicitly-empty
  `KETTLE_GATE_GRADLE_ARGS` overrides) by the interrupted prior session — read it back in full before
  running it, per this task's own `<read_first>` instruction
- Ran the script for real (Run A): `:kettle-model:test` on both legs, `KETTLE_GATE_GRADLE_ARGS=""` —
  `OVERALL: PASS`, `EXIT: 0`, both worktrees removed, overlapping per-leg timestamps proving true
  concurrency, main checkout left untouched (`git status --porcelain` empty)
- Ran the script for real (Run B): an unknown task on `lts`, `:kettle-compiler-plugin:test` on `latest` —
  `lts` FAILed in 5s and kept its worktree; `latest` was CANCELLED in 17s (vs. its own 8m 31s/9m 29s
  historical baseline), had its worktree removed, and its daemon was confirmed already stopped via a
  targeted `GRADLE_USER_HOME`-scoped `./gradlew --stop`; `OVERALL: FAIL`, `EXIT: 1`
- Wrote both evidence files with the exact required headings (`## Invocation`, `## Script summary
  block`, `## Exit code`, `## Concurrency proof`, `## Post-conditions`, `## Verdict: PASS`), each naming
  which locked 44-CONTEXT.md decision the run's observations falsify
- Cleaned up the deliberately-preserved `lts` worktree after capturing its post-conditions, restoring a
  fully clean `git worktree list`/`git status --porcelain` state

## Task Commits

Task 1 was already committed by the interrupted prior session (verified, not redone):

1. **Task 1: Write scripts/blanket-gate.sh** - `864dfb92` (feat) + `548a1243` (fix)

This session's own commit:

2. **Task 2: Smoke-test both the green path and the fail-one/cancel-the-other path** - `21a2edcd` (feat)

**Plan metadata:** (this commit) `docs(44-02): complete plan`

## Files Created/Modified

- `scripts/blanket-gate.sh` - the worktree-parallel blanket-gate orchestrator (pre-existing, verified only)
- `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/evidence/44-02-smoke-green.txt` -
  real transcript of the all-green concurrent path
- `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/evidence/44-02-smoke-failure-cancel.txt` -
  real transcript of the fail-one/cancel-the-other path

## Decisions Made

- Re-ran Run A for real rather than reusing the interrupted prior session's leftover
  `.gate-worktrees/logs/summary.txt` — that file was a genuine `OVERALL: PASS` artifact from an earlier
  real invocation, but no raw stdout transcript for it survived the interruption (checked
  `${TMPDIR:-/tmp}`, found nothing), and the evidence file's own required sections need a real captured
  transcript, not a reconstruction from a bare summary file alone
- Both runs reused the already-warm `.gate-worktrees/gradle-home-{lts,latest}` directories left by the
  interrupted prior session rather than purging them — this matches the script's own designed behavior
  (persisted caches are load-bearing, not incidental) and the resume-context's own note that this state
  was expected, not something to clean up

## Deviations from Plan

None — plan executed exactly as written. Task 1's prior completion was verified against disk (file size,
permissions, `bash -n`) and git history (both commit hashes exist and their subjects match) before being
treated as done, per the resume-context's own instruction to verify rather than trust.

## Issues Encountered

- zsh vs. bash `PIPESTATUS` mismatch: the environment's interactive shell is `/bin/zsh`, where
  `${PIPESTATUS[0]}` (bash-only) is empty; switched to zsh's own `$pipestatus` array (`$pipestatus[1]`
  equivalent, 1-indexed, space-separated) to capture each smoke run's real exit code. Not a script bug —
  `scripts/blanket-gate.sh` itself declares `#!/usr/bin/env bash` and is unaffected; this only concerned
  how *this executor* captured the invoking shell's own pipe exit status while running it.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

`scripts/blanket-gate.sh` is proven on both its critical paths and ready for plan 44-03 to run the real
~1-hour `check` gate once (not three times) as the milestone's actual measurement. SPEED-01/SPEED-02
remain deliberately un-ticked in `REQUIREMENTS.md`, and `ROADMAP.md`'s Phase 44 checkboxes/Progress row
remain deliberately untouched — both bookkeeping calls belong to plan 44-03 (CLOSING), per this plan's own
`<output>` instruction.

## Self-Check: PASSED

- `scripts/blanket-gate.sh` — FOUND (16394 bytes, executable, `bash -n` clean)
- `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/evidence/44-02-smoke-green.txt` — FOUND
- `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/evidence/44-02-smoke-failure-cancel.txt` — FOUND
- `864dfb92` — FOUND in `git log --oneline --all`
- `548a1243` — FOUND in `git log --oneline --all`
- `21a2edcd` — FOUND in `git log --oneline --all`

---
*Phase: 44-blanket-gate-consolidation-worktree-parallelism*
*Completed: 2026-09-17*
