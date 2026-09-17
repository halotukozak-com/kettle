---
phase: 40-generic-array-vararg-support
plan: 08
subsystem: testing
tags: [scala3, targetName, tasty, vararg, spike, dotc, testkit]

# Dependency graph
requires:
  - phase: 40-generic-array-vararg-support (plans 40-01..40-07)
    provides: the measured VARARG-01 residual gap (routes-overload Seq-descriptor collision) and the
      ScalaOracle/VarargEvidence/ClassFileFacts/DerivedTastyLoadSweep test infrastructure this spike reuses
provides:
  - "VERDICT: @targetName WORKS across separate compilation, measured on both Scala 3 matrix legs (3.9.0, 3.3.8)"
  - "the exact real JVM names dotc emits for @targetName-annotated same-erasure vararg overloads, read from a real classfile"
  - "proof that a separate-compilation consumer (TASTY-only visibility) resolves both overloads by argument type and reaches both distinct real names"
  - "real JVM execution returning 12, a value only correct per-overload dispatch can produce"
  - "the verbatim real dotc TASTY byte shape of @targetName on a DEFDEF, with every ADDRESS back-reference site named, for plan 40-09's pickler to mirror"
affects: [40-09-PLAN.md, 40-10-PLAN.md, 40-11-PLAN.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "record-before-assert evidence discipline (VarargEvidence.record called before any JUnit assertion, so a red run never destroys its own evidence)"
    - "reusing DerivedTastyLoadSweep's single reflective TastyPrinter invocation mechanism via a newly lifted internal helper, rather than writing a second reflection copy"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TargetNameSpikeTest.kt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-08-targetname-spike-scala-3.9.0.txt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-08-targetname-spike-scala-3.3.8.txt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-08-targetname-tasty-shape-scala-3.9.0.txt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-08-targetname-tasty-shape-scala-3.3.8.txt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt

key-decisions:
  - "@targetName is a real, measured go signal for plans 40-09/40-10 -- all four arms passed on both matrix legs, so option (a) (@targetName-based JVM-name disambiguation) proceeds as planned; option (b) (plain Array[T] fallback) is not needed"
  - "DerivedTastyLoadSweep.readTasty was lifted from a private reader field to an internal function, reused by TargetNameSpikeTest rather than writing a second isolated-classloader TastyPrinter reflection"
  - "VARARG-01 is deliberately NOT ticked by this plan -- it is a measurement spike gating plans 40-09/40-10, not the requirement's own closing plan (that is 40-11's job per ROADMAP.md's own gap-closure wave sequencing)"

patterns-established:
  - "A spike plan that must prove a mechanism survives separate compilation drives TWO independent ScalaOracle.compile invocations (stage1/stage2) with the second one's extraClasspath pointing only at the first's out-dir, never its sources -- the same shape future @targetName-adjacent measurements should reuse"

requirements-completed: []  # VARARG-01 deliberately not ticked here -- see key-decisions

# Metrics
duration: 45min
completed: 2026-09-16
---

# Phase 40 Plan 08: @targetName Spike Summary

**VERDICT: @targetName WORKS across separate compilation** -- real dotc accepts two same-source-named vararg overloads erasing to an identical `Seq` descriptor when annotated with distinct `@targetName` values, emits those literal strings as the real JVM method names, a separately-compiled consumer resolves both overloads by argument type and calls both real names, and real JVM execution returns 12 (the value only correct per-overload dispatch produces) -- measured on both Scala 3 matrix legs (3.9.0, 3.3.8). The real TASTY byte shape of `@targetName` on a `DEFDEF` is also captured verbatim for plan 40-09's pickler to mirror.

## Performance

- **Duration:** ~45 min
- **Tasks:** 2 completed
- **Files modified:** 2 created test files + 1 modified test-infra file + 4 evidence files

## Accomplishments
- Four-arm measurement (negative control, real JVM names, separate-compilation consumer, real JVM execution) against real scalac and a real JVM, on both Scala 3 matrix legs, with a single unambiguous `VERDICT:` line per leg
- Verbatim capture of the real TASTY encoding of `@targetName("...")` on a `DEFDEF` via the real `dotty.tools.dotc.core.tasty.TastyPrinter`, with a `REFERENCE SHAPE FOR PLAN 40-09` block naming every ADDRESS back-reference site (`SHAREDtype`, `TYPEREFsymbol`, `TERMREFdirect`) plan 40-09's pickler must instead re-write by name
- Zero `src/main` changes anywhere in the repository (confirmed via `git status --porcelain -- '*/src/main/*'`)

## Task Commits

Each task was committed atomically:

1. **Task 1: Measure @targetName end to end** - `4bfafb12` (test)
2. **Task 2: Capture the reference TASTY byte shape of @targetName on a DEFDEF** - `fe181d27` (test)

**Plan metadata:** (this commit) `docs(40-08): complete @targetName spike summary`

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TargetNameSpikeTest.kt` - the four-arm measurement (Task 1) plus the TASTY-shape capture (Task 2), 262 lines
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt` - lifted `readTasty(file: Path): String` from a private field to an internal function so `TargetNameSpikeTest` reuses the same reflective `TastyPrinter` invocation mechanism rather than writing a second copy
- `.planning/phases/40-generic-array-vararg-support/evidence/40-08-targetname-spike-scala-{3.9.0,3.3.8}.txt` - the full four-arm report plus `VERDICT:` line, per matrix leg
- `.planning/phases/40-generic-array-vararg-support/evidence/40-08-targetname-tasty-shape-scala-{3.9.0,3.3.8}.txt` - the verbatim `TastyPrinter` dump plus the `REFERENCE SHAPE FOR PLAN 40-09` block, per matrix leg

## Decisions Made
- Split the single test class into two atomic task commits by temporarily committing a Task-1-only version of the file (Task 2's method and the `DerivedTastyLoadSweep` change stashed), then restoring and committing Task 2 separately -- keeps the per-task commit history meaningful even though both tasks share the same file and a `compileStage1` helper.
- Widened Arm 0's failure-message assertion to check for either `"erasure"` or `"double definition"` (case-insensitive) rather than an exact string match, since real dotc's own wording for an erasure collision is not itself part of this project's API contract and could shift across patch versions; the measured message (quoted verbatim in evidence) does read "have the same type (xs: Seq): Int after erasure."
- Did not run `requirements mark-complete VARARG-01` -- this plan is a gap-closure spike (wave 1 of 4) that gates plans 40-09/40-10, not the requirement's own closing plan. ROADMAP.md's own gap-closure sequencing names plan 40-11 as the one that ticks VARARG-01, and only if the real http4k `routes(vararg ...)` execution actually passes at that point.

## Deviations from Plan

None - plan executed exactly as written. Both Gradle invocations (default leg, LTS leg) exited 0; both evidence files per test contain exactly one `VERDICT: `/reference-shape section; the frozen `src/main` boundary stayed empty throughout.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- **GO for plan 40-09**: the measured VERDICT is unambiguously positive on both matrix legs -- `@targetName`-based JVM-name disambiguation of same-erasure repeated-parameter vararg overloads is a real, working mechanism across separate compilation, not just within a single compilation unit.
- Plan 40-09's own pickler work can mirror the exact TASTY shape captured in `evidence/40-08-targetname-tasty-shape-scala-*.txt` (`ANNOTATION -> TYPEREF(targetName) -> APPLY -> SELECTin(<init>) -> STRINGconst`, with `SHAREDtype`/`TERMREFdirect`/`TYPEREFsymbol` address back-references that must instead be re-written by name per `Scala3TreePickler`'s own invariant 1) rather than a guessed one.
- No blockers.

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

All 7 claimed files found on disk (test file, modified test-infra file, 4 evidence files, this summary); both claimed commit hashes (`4bfafb12`, `fe181d27`) found in `git log`.
