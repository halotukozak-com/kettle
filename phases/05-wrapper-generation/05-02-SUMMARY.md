---
phase: 05-wrapper-generation
plan: "02"
subsystem: wrapper-generation
tags: [opaque-types, inline-classes, two-pass-compilation, compile-test-harness]
dependency_graph:
  requires:
    - phase: 05-01
      provides: WrapperGenerator.generate, WrapperGenerator.renderTypeAliasFallback, WrapperGenerator.fileNameFor, SkipReason.WrapperCompileFailed
  provides:
    - CompileTestHarness.validateWithWrappers (two-pass compilation)
    - GeneratorMain Step 1.7 wrapper generation
    - GeneratorMain Step 5b two-pass compile wiring
  affects: [Phase 6 CodeGenerator, runtime integration tests]
tech-stack:
  added: []
  patterns: [two-pass-compilation, classpath-extension-for-wrapper-types, type-alias-fallback-on-wrapper-failure]
key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/CompileTestHarness.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/test/scala/kotlininterop/CompileTestHarnessTest.scala
key-decisions:
  - "Two-pass validateWithWrappers short-circuits to single-pass validate when either input map is empty — zero overhead when no inline classes"
  - "Fully qualified dotty.tools.dotc.interfaces.* names replaced with imported short names (Diagnostic, SimpleReporter) for consistency with existing validate method"
  - "Wrapper file name matching uses WrapperGenerator.fileNameFor(ic) == wrapperFileName — same naming contract as generation, no duplication"
  - "Re-compilation of substituted wrapper files after fallback substitution uses a silent dummyReporter — failures at this stage indicate a broken fallback generator, not user code"
patterns-established:
  - "Two-pass classpath extension pattern: compile wrappers to tmpWrappersOut, then pass effectiveCp + pathSeparator + tmpWrappersOut to extension compiler args"
  - "Short-circuit delegation: when either input map is empty, delegate to existing validate() rather than running empty compiler passes"
requirements-completed: [REP-01, REP-02]
duration: 4min
completed: "2026-04-10"
---

# Phase 05 Plan 02: Two-Pass Compilation and Pipeline Wiring Summary

**Two-pass compilation in CompileTestHarness.validateWithWrappers (wrapper types on classpath before extension files) and GeneratorMain Step 1.7/5b wiring completing Phase 5 integration.**

## Performance

- **Duration:** 4 min
- **Started:** 2026-04-10T18:43:23Z
- **Completed:** 2026-04-10T18:47:01Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- `CompileTestHarness.validateWithWrappers` compiles wrapper files in pass 1, adds their class output to classpath for pass 2 extension file compilation
- On wrapper compile failure, substitutes type alias fallback via `WrapperGenerator.renderTypeAliasFallback` and records `SkipReason.WrapperCompileFailed`
- `GeneratorMain` generates wrapper files at Step 1.7 and calls `validateWithWrappers` at Step 5b when wrappers exist; single-pass `validate` used when no inline classes detected
- 81/81 tests pass including 3 new `validateWithWrappers` tests

## Task Commits

Each task was committed atomically:

1. **Task 1: CompileTestHarness.validateWithWrappers two-pass compilation** - `73adf14` (feat)
2. **Task 2: GeneratorMain pipeline wiring for wrapper generation and two-pass compile** - `3b603e5` (feat)

**Plan metadata:** (docs commit follows)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` - Added `validateWithWrappers` method (~185 new lines): pass 1 wrapper compilation, fallback substitution, pass 2 extension compilation with wrapper classpath extension
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` - Added Step 1.7 wrapper generation and updated Step 5b to conditionally use two-pass compilation
- `plugin/src/test/scala/kotlininterop/CompileTestHarnessTest.scala` - Added 3 tests: happy-path two-pass, fallback on failure, empty wrappers short-circuit

## Decisions Made

- Short-circuit to single-pass `validate()` when either wrapperFiles or extensionFiles is empty — avoids spawning 4 temp dirs for trivially empty cases
- Re-compilation of substituted wrapper files after fallback uses a silent `dummyReporter` — if fallback content fails to compile, that is a bug in `WrapperGenerator.renderTypeAliasFallback`, not user code, and no further action can be taken
- Wrapper file name matching uses `WrapperGenerator.fileNameFor(ic) == wrapperFileName` — same convention as generation step, no logic duplication
- `compileTestSkips` collection in GeneratorMain unchanged — it already collects all `compileResult.failures.map(_._3)`, which now includes `WrapperCompileFailed` entries automatically

## Deviations from Plan

None - plan executed exactly as written. The test for fallback (`validateWithWrappers falls back to type alias on wrapper compile failure`) required using `"test_Bad_wrapper.scala"` as the wrapper file name (matching `WrapperGenerator.fileNameFor(InlineClassInfo("test/Bad", ...))`), not `"bad_wrapper.scala"` as in the plan template — this is a naming convention consistency fix, not a deviation.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 5 integration complete: wrapper files generated, compiled (two-pass), and written to output alongside extension files
- `SkipReason.WrapperCompileFailed` entries appear in compile-failures.txt via existing skip report mechanism
- Phase 6 (CodeGenerator) can now reference opaque wrapper types safely — extension files compile with wrapper classes on classpath

---
*Phase: 05-wrapper-generation*
*Completed: 2026-04-10*
