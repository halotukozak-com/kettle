---
phase: 125-scala3typeref-sealed-hierarchy-remodel
plan: 04
subsystem: planning
tags: [gate, invariant-closure, two-worktree]

# Dependency graph
requires:
  - phase: 125-01
    provides: "PHASE_BASE/GATE_BASE SHAs and the pre-change census"
  - phase: 125-02
    provides: "Scala3TypeRef as a sealed class"
  - phase: 125-03
    provides: "Zero packageName!! sites in the pickler"
provides:
  - "Proof of zero behavior change across kettle-model/kettle-mapper/kettle-tasty-emitter"
  - "INVARIANT-01 Complete in REQUIREMENTS.md"
  - "Phase 125 fully closed in ROADMAP.md and STATE.md"
affects: [126]

key-files:
  created:
    - .planning/phases/125-scala3typeref-sealed-hierarchy-remodel/deferred-items.md
  modified:
    - .planning/phases/125-scala3typeref-sealed-hierarchy-remodel/125-GATE-EVIDENCE.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Criterion 5 ('classfile/asm untouched') cannot be read as a literal raw PHASE_BASE..PHASE_HEAD git-range diff anymore, because the milestone-wide exclusion on that zone was lifted mid-phase by explicit user authorization and other, unrelated emitter work landed in the same commit range. Corrected the criterion to check 'do this phase's OWN commits touch classfile/asm' (0 hits across all 9 Phase-125 commits) instead of failing the gate on the raw range (27 files, all attributed to 3 foreign commits)."
  - "8 commits landed in the PHASE_BASE..PHASE_HEAD range that are foreign to this plan's own scope (not a different GSD session, but unrelated authorized work from the same session) -- each individually verified via git show --stat and excluded from the scope guard and criterion-5 verdict by name, never silently."
  - "One of the foreign commits (31744998) was a real regression fix (an inverted isPublic guard in ModuleFacadeRuntimeBacking.kt) discovered and fixed earlier this session while independently verifying Plan 02's downstream-compile claim -- unrelated to INVARIANT-01, already independently reverified green before this gate ran."

requirements-completed: [INVARIANT-01]

# Metrics
duration: ~50min (Task 1 forked; Task 2 done directly)
completed: 2026-11-05
---

# Phase 125 Plan 04: Closing Gate Summary

## What happened

**Task 1** (forked, commit `640d65f2`, 1 file — `125-GATE-EVIDENCE.md`): two detached worktrees at
`GATE_BASE` (`86918e86`) and `PHASE_HEAD` (`c8ef67f1`) ran the full test suite for `kettle-model`,
`kettle-mapper`, `kettle-tasty-emitter`, with per-testcase diffing from the JUnit XML. Result: zero
behavior change. `kettle-mapper` (445/445) and `kettle-tasty-emitter` (740/740) are byte-identical
per-testcase; `kettle-model` differs only by the 6 disclosed pure-addition `Scala3TreeTest` methods from
Plan 02 (163 -> 169, all `PASS`). One environmental retry on `head-model` (daemon contention under memory
pressure from 5 parallel Gradle invocations across 2 worktrees, logged per
`transient-build-failure-triage`, not a regression — the retry succeeded in 7s with zero code changes).
5 downstream compile-only modules all `BUILD SUCCESSFUL`. Warning counts: model 48/48, mapper 6/6,
tasty-emitter 71->70 (head <= base everywhere). C1/C2/C3 criterion greps against `PHASE_HEAD` content all
PASS (sealed class with exactly 4 subtypes, no `init{}`, 0 `packageName!!`).

**Criterion 5's real finding:** the raw `git diff --name-only PHASE_BASE PHASE_HEAD` under
`classfile/asm` returns 27 files, not empty — but `git log` on those two paths attributes every one of
them to exactly 3 SHAs (`9f3fe0e7`, `1cb31f2c`, `31744998`), all independently confirmed foreign to this
phase's own scope (none touches `Scala3TypeRef` or any Plan 01-03 pin test). All 9 of Phase 125's own
commits (`322f53fd`, `86918e86`, `337334b7`, `f6272a00`, `e1d5b967`, `e68928e4`, `2fd7150d`, `c8ef67f1`,
plus the legitimate-fallout `4ccf2e73`) were checked individually against both paths: zero hits each.
The criterion holds in its intended sense (this phase's own work never needed the ASM emitter internals)
but not as a literal raw-range diff, since the milestone-wide `classfile/asm` exclusion was explicitly
lifted by the user mid-phase, authorizing unrelated emitter work to land in the same SHA range.

**Task 2** (done directly, not forked, 4 files): wrote `deferred-items.md` (items a-e: the flat-factory's
remaining callers and why each stays; `INVARIANT-06`/`KTypeRef`'s now-available validated pattern; the
`namesOwnerClass` asymmetry as an observation; a stale KDoc for Phase 128's comment sweep; Phase 124's
`dottedName` item resolved). `REQUIREMENTS.md`: `INVARIANT-01` ticked `[x]` Complete with corrected line
citations (`Scala3Tree.kt:41-70`, pickler `:1294,1299,1308,1386,1631` at `PHASE_BASE` — both the original
research's numbers and 125-RESEARCH's own restated numbers had drifted stale); traceability row set to
`Complete`. `ROADMAP.md`: Phase 125 ticked complete, Progress row `4/4 | Complete | 2026-11-05`, all 4
plan lines ticked, criteria 2/3/4/5 each carry a dated correction note. Also fixed, found while editing
the checklist: the top-of-file phase-overview checklist still listed a single old "Phase 129: Milestone
Closure" line — an earlier session's Phase 129/130 split (inserting `DECOMP-01` as the new Phase 129 and
renumbering the old Milestone-Closure phase to 130) had updated only the detail sections below, not this
checklist. Corrected to list both.

## Independent verification performed before trusting the fork's handback

- `git show --stat 640d65f2` — exactly 1 file, matches claim.
- `git show 640d65f2:...pickle/Scala3TreePickler.kt | grep -c packageName!!` not re-run here (Plan 03
  already confirmed it; Plan 04 doesn't touch that file).
- Re-ran the Criterion-5 attribution independently: `git log --oneline 5c724015..HEAD -- classfile asm`
  returned exactly the same 3 SHAs the fork claimed, and `git show --stat` on each of the 9 real
  Phase-125 SHAs against those two paths returned 0 lines each.
- `git worktree list` showed only the main tree (clean teardown); `git status --short` showed only the 2
  untracked IDE-scratch dirs.

## Deviations from the plan

None material. Task 1 was run by a forked sub-session rather than a fresh `gsd-executor` dispatch, since
the orchestrating session already held the full foreign-commit classification needed to brief it
correctly; Task 2 was done directly by the orchestrating session rather than forked, since it is pure
bookkeeping with no mechanical test-running to offload.
