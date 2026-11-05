---
phase: 119-front-end-extractor-pickler-decomposition
plan: 01
subsystem: testing
tags: [kotlin, tasty-pickler, regression-pin, golden-bytes, kettle-tasty-emitter]

# Dependency graph
requires: []
provides:
  - "2 GREEN-first pickler-unit-level pins over Scala3TreePickler.moduleClass's standalone and mixed
    nested-object branches, both passing on unmodified production code"
  - "GOLDEN_STANDALONE_NESTED_ASTS / GOLDEN_MIXED_NESTED_ASTS golden byte constants plus their exact
    name-table sizes (24 and 33), frozen before any unification"
affects: [119-02]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "GREEN-first regression pin for a previously-unpinned branch: capture golden bytes via a temporary
      println against unmodified production code, paste the measured bytes/sizes into constants, delete
      the println, confirm the pin still passes on the first run."

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt

key-decisions:
  - "Fixture order for the mixed pin deliberately lists the standalone `memory` entry FIRST in
    nestedObjects (ahead of leftCompanion) to prove the pickler's output order is fixed (paired triple,
    then standalone pair) independent of input list order."

patterns-established: []

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-11-05
---

# Phase 119 Plan 01: Pickler Standalone/Mixed Nested-Object Pins Summary

**Two new GREEN-first pickler-unit tests pin `Scala3TreePickler.moduleClass`'s standalone nested-object
branch and its paired-then-standalone member order, with golden AST bytes and exact name-table sizes
captured from unmodified production code, so Plan 119-02's unification cannot silently change output.**

## Performance

- **Duration:** ~20 min
- **Completed:** 2026-11-05
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments
- Added `standaloneNestedUnit()`, modeling `sealed class BodyMode { data object Memory }` — a
  `nestedObjects` entry with no matching `nestedClasses` sibling.
- Added `mixedNestedUnit()`, modeling an `Either`-like object carrying both a paired nested case class
  (`Left`, with its own companion) and a standalone nested singleton (`Memory`), with `Memory` deliberately
  listed first in `nestedObjects` to probe append order.
- Added test `` `a standalone nested object pickles VALDEF and TYPEDEF into the enclosing module-class
  TEMPLATE` `` — asserts the tag/name order (`VALDEF "Memory"`, `TYPEDEF "Memory$"`) plus exact golden bytes
  and name-table size (24).
- Added test `` `paired nested members precede standalone nested objects in the module-class TEMPLATE` `` —
  asserts the paired `Left` triple (`TYPEDEF`, `VALDEF`, `TYPEDEF "Left$"`) precedes the standalone `Memory`
  pair even though `Memory` is listed first in the fixture's `nestedObjects`, plus exact golden bytes and
  name-table size (33).
- Captured both golden byte arrays (`GOLDEN_STANDALONE_NESTED_ASTS`, `GOLDEN_MIXED_NESTED_ASTS`) from a real
  run against unmodified production code via the house `println`-then-paste-then-delete convention
  (`SOLO_PRE_ENUM_ASTS`'s own precedent), then confirmed both new tests pass on the very first run after
  pasting the measured bytes in — no production code was touched at any point.

## Task Commits

1. **Task 1: Add GREEN-first standalone and mixed nested-object pins with golden bytes** - `13ad9c89` (test)

**Plan metadata:** no separate metadata commit — plan protocol explicitly forbids editing STATE.md,
ROADMAP.md, or REQUIREMENTS.md from this plan; those are deferred to the orchestrator.

## Files Created/Modified
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` — 2 new fixture
  builders, 2 new `@Test` methods, 2 new golden byte constants (111 lines added, 0 removed)

## Decisions Made
- Golden-byte line wrapping follows the exact `SOLO_PRE_ENUM_ASTS` layout convention (space-separated
  lowercase hex, string-concatenated with `+`, wrapped within ~120 columns).
- Placed the two new golden constants immediately after `SOLO_PRE_ENUM_ASTS` in the companion object, per
  the plan's "beside `SOLO_PRE_ENUM_ASTS`" instruction.

## Deviations from Plan

None - plan executed exactly as written. Both pins passed on the first run after the goldens were pasted
in, confirming the standalone and mixed branches' current behavior exactly as research predicted — no
first-run failure to report as a finding.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Verification Evidence

- Targeted run (`./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun`, in a
  detached worktree): `BUILD SUCCESSFUL in 22s`; XML shows both new testcases present with no `<failure>`
  children; suite totals `tests="67" skipped="0" failures="0" errors="0"`.
- Full-module run (`./gradlew :kettle-tasty-emitter:test --rerun`, backgrounded, same worktree):
  `BUILD SUCCESSFUL in 2m 3s`; aggregated JUnit XML totals across all classes: `tests=731, skipped=0,
  failures=0, errors=0` — exactly the pre-plan baseline (729, per 118-03-SUMMARY / this phase's own
  RESEARCH.md) plus the 2 new tests.
- `grep -cF 'println(' Scala3TreePicklerTest.kt` → `0` (no capture scaffolding left behind).
- `grep -cE 'private val GOLDEN_(STANDALONE|MIXED)_NESTED_ASTS: ByteArray = hexToBytes\('
  Scala3TreePicklerTest.kt` → `2`.
- `grep -cF 'nestedObjects = [memory, leftCompanion]' Scala3TreePicklerTest.kt` → `1`.
- `git diff --stat HEAD~1 HEAD -- '*/src/main/*'` → empty; `git show --stat HEAD` lists only
  `Scala3TreePicklerTest.kt`.
- `git worktree list` after cleanup shows no `$SCRATCH/wt` entry for this plan (the sibling `119-03/wt`
  belongs to a different, concurrently-running plan).

## Next Phase Readiness

- Plan 119-02 (unifying the pickler's paired and standalone nested-object blocks) can now proceed: both
  branches are pinned at the unit level with exact golden bytes and name-table sizes, so any ordering or
  byte regression during unification will be caught immediately.
- REFACTOR-04 stays Pending in REQUIREMENTS.md — not ticked by this plan, per the plan's own success
  criteria; only the phase's closing plan (119-06) ticks it.
- STATE.md and ROADMAP.md were deliberately left untouched by this plan, per its own protocol — the
  orchestrator updates them after this plan (and its wave siblings) complete.

---
*Phase: 119-front-end-extractor-pickler-decomposition*
*Completed: 2026-11-05*
