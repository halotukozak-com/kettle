---
phase: 72-regression-fixtures-real-library-sweep
plan: 01
subsystem: testing
tags: [kotlin-multiplatform, expect-actual, kettle-compiler-plugin, scala3, regression-fixture]

requires:
  - phase: 70-ground-truth-spike-real-gradle-kmp-build
    provides: structural proof that all six `actual` declaration kinds are byte-identical to a plain-JVM twin
  - phase: 71-engine-fixes
    provides: closed default-value/typealias defects so this sweep isn't confounded with already-known bugs
provides:
  - "ActualDeclarationKindAcceptanceTest: 7 tests (class, fun, val, object, interface, annotation class, plain-JVM tasty parity), each a real kotlinc(-Xmulti-platform) -> kettle-compiler-plugin -> scalac -Werror -> real JVM execution round trip"
  - "Evidence file with captured KMP-02-* markers and machine-readable summary block"
affects: [72-06-closing]

tech-stack:
  added: []
  patterns:
    - "Reused ExpectActualDefaultAcceptanceTest's harness shape verbatim: KettleEmittedClasspath.fromFiles over common/+jvm/ real files, ScalaOracle.compile/-Werror/invokeObjectMethod"
    - "Plain-JVM parity check via JVM_SOURCE.trimIndent().replace(\"actual \", \"\") compiled alone (no common file, no -Xmulti-platform), comparing sorted .tasty path sets"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualDeclarationKindAcceptanceTest.kt
    - .planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-01-actual-declaration-kinds.txt
  modified: []

key-decisions:
  - "Wrote all 7 @Test methods (Task 1's 5 + Task 2's 2) in a single file-creation pass rather than two sequential edits, since the shared harness (emit/plainControl/run helpers) was most coherently designed once; committed in two atomic commits per the plan's own task split anyway (tests+parity, then evidence) to preserve the per-task commit discipline"
  - "RED-first not applicable (plan's own stated expectation): all 7 tests target already-shipped, unmodified kettle-compiler-plugin behavior and passed GREEN on first real run -- confirmed zero production code change needed, matching Phase 70's structural-equivalence finding"
  - "Companion-object call spelled kettle.kmpkinds.Greeter.standard() (no .Companion), confirmed correct by following CompanionFactoryAcceptanceTest's own precedent for ordinary (non-operator) companion dispatch"

patterns-established:
  - "A single Gradle test-results-binary-file collision (NoSuchFileException on in-progress-results-generic.bin) occurred on the first run, caused by a concurrent Wave-1 agent's own simultaneous :kettle-compiler-plugin:test invocation sharing the same build/ directory; all 7 tests had already reported PASSED before the aggregation step failed. Re-running ~30s later succeeded cleanly -- documented here as a known, recurring parallel-wave hazard distinct from the git-index race the gsd-parallel-wave-git-index-race skill already covers."

requirements-completed: []

duration: 25min
completed: 2026-10-07
---

# Phase 72 Plan 01: Actual Declaration Kind Regression Fixtures Summary

**All six `actual` declaration kinds (class, fun, val, object, interface, annotation class) proven via real kotlinc -Xmulti-platform compile, real kettle-compiler-plugin derivation, real scalac `-Werror` compile, and real JVM execution -- plus a plain-JVM `.tasty`-set parity check -- 7/7 tests green on first run, zero production code touched.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-10-07T23:38:00Z
- **Completed:** 2026-10-07T23:46:00Z
- **Tasks:** 2 completed
- **Files modified:** 2 (both new: test class + evidence file)

## Accomplishments
- Authored `ActualDeclarationKindAcceptanceTest` with one dedicated `@Test` per `actual` declaration kind, each asserting a concrete executed value from a real Scala 3 consumer compiled `-Werror` against Kettle-derived TASTY and run on a real JVM.
- Proved the multiplatform compile's `.tasty` output set is byte-for-byte identical to a plain-JVM control (same source, `actual ` keyword stripped, no common file) -- the falsifiability check the plan's own `must_haves.truths` required.
- Proved the annotation-class kind by parity: `MyAnno.class` present / `MyAnno.tasty` absent in BOTH the multiplatform and plain-control outputs (annotation classes are out of Kettle's derivation scope for ordinary Kotlin too, not an expect/actual-specific gap), then confirmed a real Scala consumer reads the RUNTIME-retained annotation off a Kettle-derived class via reflection on a real JVM.
- Zero gap found: every kind round-tripped cleanly with zero Kettle warnings and zero runtime-backing skips, consistent with Phase 70's own structural-equivalence finding -- this plan adds exactly the real-scalac + real-JVM-execution leg Phase 70 left undone.

## Task Commits

1. **Task 1: class/fun/val/object kinds + plain-JVM parity** - `d1d0c8cf` (test)
2. **Task 2: interface and annotation-class kinds + evidence capture** - `c475f7ec` (test)

_Note: both tasks' test content was authored in one file-creation pass (see key-decisions); Task 2's commit adds only the evidence file since the full test file, including the interface/annotation tests, was already committed in Task 1's commit._

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualDeclarationKindAcceptanceTest.kt` - 7 acceptance tests (class/fun/val/object/interface/annotation-class/tasty-parity), real kctfork + Kettle + scalac + JVM round trip
- `.planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-01-actual-declaration-kinds.txt` - captured JUnit results, KMP-02-* markers, and machine-readable summary block

## Deviations from Plan

### Auto-fixed Issues

None - plan executed exactly as written, zero production code change.

### Noted but not a deviation

A Gradle test-results-binary-file write collision occurred on the first verification run (`NoSuchFileException` on `build/test-results/test/binary/in-progress-results-generic.bin`), caused by a concurrent Wave-1 agent's own simultaneous `:kettle-compiler-plugin:test` invocation in this shared working tree. All 7 of this plan's own tests had already reported `PASSED` in the Gradle console output before the aggregation step failed; a re-run ~30s later succeeded with `BUILD SUCCESSFUL` and byte-identical 7/7 PASSED results. Not a defect in this plan's fixture; logged here per the `gsd-parallel-wave-git-index-race` skill's spirit (a sibling hazard, this one in the shared `build/` output directory rather than the git index).

## Requirements Bookkeeping

This plan's own test evidence fully satisfies ROADMAP.md Phase 72's SC1 (one regression fixture per `actual` declaration kind, each real-scalac + real-JVM proven). Per this project's own `kettle-gsd-plan-bookkeeping` skill, `REQUIREMENTS.md`'s `KMP-02` entry is deliberately left untouched (still Pending) -- only the closing plan (72-06) ticks it, after SC2/SC3/SC4 from the sibling Wave-1/Wave-2 plans are also confirmed.

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualDeclarationKindAcceptanceTest.kt
- FOUND: .planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-01-actual-declaration-kinds.txt
- FOUND commit: d1d0c8cf
- FOUND commit: c475f7ec
