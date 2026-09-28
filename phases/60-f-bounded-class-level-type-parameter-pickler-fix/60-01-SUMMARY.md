---
phase: 60-f-bounded-class-level-type-parameter-pickler-fix
plan: 01
subsystem: testing
tags: [tasty, scala3, pickler, ground-truth, dotc, f-bound, crtp]

requires: []
provides:
  - "Re-confirmed RED baseline: Kettle's current class-level f-bound output still fails real scalac with a cyclic-reference [E046] diagnostic, both legs"
  - "Pre-change kettle-tasty-emitter suite baseline (65 classes, 551 tests, 0 failures/errors/skipped) for plan 02's golden-byte-movement audit"
  - "Native CRTP Builder[T <: Builder[T]] class-level and ctor-copy TYPEPARAM shapes, frozen from real scalac, both legs"
  - "Every TYPEREFsymbol/TYPEREFdirect address in both Sorter and Builder's measured shapes resolved to its definition node (AstAddress.definitionAt)"
  - "Four WRITER-SHAPE decision lines for plan 02's writer"
affects: [60-02, 60-03, 60-04]

tech-stack:
  added: []
  patterns:
    - "AstAddress.definitionAt: resolves a TASTY address (a TYPEREFsymbol/TYPEREFdirect node's nameRef) to its definition node's tag+name, reusing the pickler's own ASTs-section-relative addressing base"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstAddress.kt
    - .planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-01-emitter-baseline-scala-3.9.0.txt
    - .planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-01-red-baseline.txt
    - .planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-01-native-fbound-ground-truth.txt
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt

key-decisions:
  - "Kept the pre-existing NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS/NATIVE_CLASS_FBOUND_INNER_T_IS_TYPEREFDIRECT constant names unchanged (only KDoc corrected) since A1ClassLevelFBoundShapeAcceptanceTest's own KDoc prose-references them and no rename was required by acceptance criteria"
  - "Added a generic refTargets(c, node, tags) helper alongside the plan-mandated symbolRefTargets, to cover the ctor-copy's mixed TYPEREFdirect/TYPEREFsymbol target collection without a second bespoke function"

requirements-completed: []  # BOUNDS-02 is NOT complete after this plan alone -- this is a ground-truth-only spike (plan 1 of 4); bookkeeping is done by the closing plan (60-04), not here.

duration: 35min
completed: 2026-09-28
---

# Phase 60 Plan 01: Ground Truth Re-measurement Summary

**Re-confirmed the Sorter RED pin and froze real scalac's native CRTP `Builder[T <: Builder[T]]` TASTY shape (bound self-reference in the HEAD position, not just the argument) on both Scala legs, with every TYPEREFsymbol/TYPEREFdirect address resolved to its definition node — zero `src/main` changes.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-09-28T18:32:00Z (approx.)
- **Completed:** 2026-09-28T19:07:18Z
- **Tasks:** 2
- **Files modified:** 5 (1 created support file, 1 modified test file, 3 evidence files)

## Accomplishments
- Re-ran `A1ClassLevelFBoundShapeAcceptanceTest` + `FBoundGroundTruthTest` on both legs (3.9.0, 3.3.8): the `Cyclic reference while unpickling definition` diagnostic is still bit-for-bit identical to the triage doc's A9 text, no `scala.MatchError: 162` present — RED-STILL-CURRENT: yes.
- Recorded a pre-change `kettle-tasty-emitter:test` baseline: 65 test classes, 551 tests, 0 failures/errors/skipped, for plan 02's before/after golden-byte-movement audit.
- Measured real scalac's native `class Builder[T <: Builder[T]]` (CRTP: the bound's own HEAD, not just its argument, self-references the owning class) — a genuinely new shape versus the already-measured `Sorter[T <: Comparable[T]]` argument-position case. Both legs agree byte-for-byte.
- Discovered and froze the actual structural difference: the CRTP bound HEAD is a `TYPEREFsymbol` prefixed ONLY by `TERMREFpkg` (no `THIS` chain) — a genuinely different prefix shape than Sorter's THIS-chained argument self-reference.
- Also re-measured the primary constructor's own ctor-copy `TYPEPARAM T` for both Sorter and Builder: a completely different, already-address-based (`TYPEREFdirect`) production (`TYPEBOUNDStpt`/`IDENTtpt`), byte-structurally identical between Sorter and Builder — confirms the E046 crash is isolated to the class-level (TEMPLATE) copy alone, not the ctor copy.
- Built `AstAddress.definitionAt`, a small test-only helper resolving a TASTY address to its definition node's tag+name, and used it to resolve every measured self-reference's real target (not just its tag) — e.g. Builder's CRTP head resolves to `TYPEDEF Builder`, its argument to `TYPEPARAM T`.
- Executed both native shapes end-to-end: `SorterProbe.run == 5` and `BuilderProbe.run == 5`, both legs.
- Corrected `FBoundGroundTruthTest`'s stale "classLevelTypeParam needs no self-aware change" KDoc, which contradicted the empirical RED pin.

## Task Commits

1. **Task 1: Re-measure the RED baseline and record the pre-change emitter-suite baseline** - `79a36fe6` (docs)
2. **Task 2: Measure native CRTP ground truth, resolve every TYPEREFsymbol address, correct the stale KDoc** - `184ea71a` (test)

No separate plan-metadata commit — per this plan's own scope instructions, `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` are not touched by this plan; bookkeeping happens in the closing plan (60-04).

## Files Created/Modified
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstAddress.kt` - resolves a TYPEREFsymbol/TYPEREFdirect address to its definition node
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt` - extended with the Builder CRTP measurement, ctor-copy measurement, symbol-ref-target assertions; `internal companion object`; corrected KDoc
- `.planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-01-emitter-baseline-scala-3.9.0.txt` - pre-change suite baseline
- `.planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-01-red-baseline.txt` - fresh RED diagnostic capture, both legs
- `.planning/phases/60-f-bounded-class-level-type-parameter-pickler-fix/evidence/60-01-native-fbound-ground-truth.txt` - rendered native trees, address targets, WRITER-SHAPE decision lines

## Decisions Made
- Kept `NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS`/`NATIVE_CLASS_FBOUND_INNER_T_IS_TYPEREFDIRECT` constant names unchanged (only their KDoc), since no acceptance criterion required a rename and `A1ClassLevelFBoundShapeAcceptanceTest`'s own KDoc prose still references the first by name.
- Added a small shared `refTargets(c, node, tags)` helper (beyond the plan's named `symbolRefTargets`) so the ctor-copy's mixed TYPEREFdirect(63)/TYPEREFsymbol(116) target collection didn't need a third bespoke function.

## Deviations from Plan

None - plan executed exactly as written. The plan's own guessed-then-freeze workflow (step 2f: "add as `emptyList()`, run, read the actual values, paste them in, rerun until green") was followed literally; the constants committed are the real measured values, not estimates.

## New findings

None. `AstAddress.definitionAt` resolved every measured `TYPEREFsymbol`/`TYPEREFdirect` address to a genuine `TYPEPARAM` or `TYPEDEF` definition node on the first attempt, on both legs, for all four measured shapes (Sorter class-level, Sorter ctor-copy, Builder class-level, Builder ctor-copy) — no base-offset correction was needed, and no leg-to-leg tag or target divergence was observed.

## Issues Encountered

None. `git status --porcelain kettle-tasty-emitter/src/main kettle-mapper/src/main` was clean at plan start and stayed clean through both commits (`git diff --stat <plan-start>..<plan-end> -- '*/src/main'` is empty). Phase 58's closing-gate commits (`132a4018`, `56c24986`) landed directly on `master` between this plan's two tasks — confirmed to touch only `.planning/` docs, not `src/main`, so they did not affect this plan's own premise or files.

## Next Phase Readiness

Ground truth is committed and frozen before any writer code, per SC2. Plan 02 can now implement the `TYPEREFsymbol`+prefix writer against the four `WRITER-SHAPE` lines in `evidence/60-01-native-fbound-ground-truth.txt`, quoted here verbatim:

```
WRITER-SHAPE self-reference: TYPEREFsymbol(116) -> <target> , prefix THIS(90) -> TYPEREFsymbol(116) -> <target> -> TERMREFpkg(64)
WRITER-SHAPE CRTP-HEAD-TAG: 116, target = the owning class's own TYPEDEF, prefix TERMREFpkg(64) only (no THIS)
WRITER-SHAPE CTOR-COPY: [133, 164, 61, 162, 111, 61, 111, 63] ; self-reference form: TYPEREFdirect ; Kettle today writes TYPEREFdirect via selfAwareConstructorLevelTypeParam
WRITER-SHAPE SCOPE: only a class-level TYPEPARAM whose own bound references itself (or, if CRTP-HEAD-TAG=116, the owner class) changes; every other class-type-parameter reference stays by-name
```

No blockers. The pre-change emitter-suite baseline (65 classes / 551 tests / 0 failures / 0 errors / 0 skipped) is ready for plan 02's post-fix golden-byte-movement diff.

---
*Phase: 60-f-bounded-class-level-type-parameter-pickler-fix*
*Completed: 2026-09-28*

## Self-Check: PASSED

All key files confirmed on disk (`AstAddress.kt`, `FBoundGroundTruthTest.kt`, all three evidence files, this
SUMMARY.md). Both task commits (`79a36fe6`, `184ea71a`) confirmed present in `git log`.
