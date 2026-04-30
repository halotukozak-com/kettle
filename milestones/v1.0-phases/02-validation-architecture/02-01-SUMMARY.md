---
phase: 02-validation-architecture
plan: 01
subsystem: testing
tags: [scala3-compiler, dotty, scalameta, compile-test, validation, skip-report, SkipReason]

# Dependency graph
requires:
  - phase: 01-type-safety
    provides: SkipReason enum and lastSkippedMethods tracking infrastructure

provides:
  - CompileTestHarness.validate() using dotty Driver API — removes failing defs, records CompileTestFailure
  - SkipReason.CompileTestFailure(detail) — new distinct skip category for compile-time errors
  - GeneratorMain step 5b — compile-test wired after generateFilesFull, before file write
  - compile-failures.txt — written alongside generated files when failures exist
  - GeneratorMain.formatSkipReport() — category-count stderr summary of all skipped methods
  - 7 new unit tests (4 CompileTestHarnessTest + 3 SkipReportTest)

affects: [02-02-PLAN, example, sbt-plugin]

# Tech tracking
tech-stack:
  added:
    - org.scala-lang:scala3-compiler:3.6.4 (plugin compile dependency, bundled in assembly)
  patterns:
    - Programmatic Scala 3 compilation via dotty.tools.dotc.Driver.process()
    - Def removal via scalameta re-parse of failing files
    - ICE-safe compiler invocation with try-catch(Throwable)
    - Category-count skip report via getClass.getSimpleName groupBy

key-files:
  created:
    - plugin/src/main/scala/kotlininterop/CompileTestHarness.scala
    - plugin/src/test/scala/kotlininterop/CompileTestHarnessTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportTest.scala
  modified:
    - build.sbt (added scala3-compiler dependency)
    - plugin/src/main/scala/kotlininterop/SkipReason.scala (added CompileTestFailure case)
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala (step 5b, skip report, formatSkipReport)

key-decisions:
  - "buildEffectiveClasspath merges java.class.path with URLClassLoader URLs to handle sbt test environment where scala3-library is loaded via classloader hierarchy but not always in java.class.path"
  - "Single compilation pass over all files; per-def scalameta re-parse only for files with errors"
  - "formatSkipReport extracted as private[kotlininterop] for direct unit testing without mocking GeneratorMain.main"

patterns-established:
  - "CompileTestHarness: all-at-once compile with per-file def-removal fallback using scalameta"
  - "ICE-safe: catch Throwable around Driver.process(), return original files with warning message"
  - "Skip report: getClass.getSimpleName.stripSuffix($) groups Scala 3 enum cases by category name"
  - "Disable flag: System.getProperty(kettle.compileTest, true) == false short-circuits entire validation"

requirements-completed: [VALID-01, VALID-02, VALID-03]

# Metrics
duration: 6min
completed: 2026-04-09
---

# Phase 02 Plan 01: Compile-Test Safety Net Summary

**Post-generation Scala 3 compile-test using dotty Driver API removes failing defs and prints category-count skip report to stderr**

## Performance

- **Duration:** 6 min
- **Started:** 2026-04-09T18:02:41Z
- **Completed:** 2026-04-09T18:08:41Z
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments
- CompileTestHarness.validate() compiles all generated files via dotty.tools.dotc.Driver, removes defs that fail, records SkipReason.CompileTestFailure
- GeneratorMain wired with step 5b: compile-test runs after generateFilesFull but before file write; compile-failures.txt written on failures
- formatSkipReport() prints one-line category-count summary to stderr (e.g. "Skipped 42 methods: UnboundTypeParam: 15, DeprecatedOverload: 12, CompileTestFailure: 3")
- 60 plugin tests pass (53 original + 4 CompileTestHarnessTest + 3 SkipReportTest), 526 integration tests pass

## Task Commits

Each task was committed atomically:

1. **Task 1: Add scala3-compiler dependency, SkipReason.CompileTestFailure, CompileTestHarness** - `1b3153f` (feat)
2. **Task 2: Wire compile-test into GeneratorMain and add skip report with tests** - `5f78f82` (feat)

## Files Created/Modified
- `build.sbt` - Added scala3-compiler 3.6.4 dependency to plugin project
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` - Added CompileTestFailure(detail: String) case
- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` - New: CompileTestResult + CompileTestHarness.validate()
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` - Step 5b, validatedFiles, compile-failures.txt, formatSkipReport
- `plugin/src/test/scala/kotlininterop/CompileTestHarnessTest.scala` - 4 unit tests for harness behavior
- `plugin/src/test/scala/kotlininterop/SkipReportTest.scala` - 3 unit tests for skip report formatting

## Decisions Made
- **buildEffectiveClasspath()**: sbt test environment loads scala3-library via classloader hierarchy, not `java.class.path`. Added URLClassLoader chain traversal to build complete effective classpath. In forked GeneratorMain production usage, java.class.path contains everything already.
- **formatSkipReport as private[kotlininterop]**: Extracted the inline report logic to a package-private helper so SkipReportTest can call it directly without needing to run GeneratorMain.main.
- **Single scalameta re-parse per failing file**: Only files that get compile errors need re-parsing. Files that compile clean are returned as-is. This minimizes scalameta parse overhead.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Classpath incomplete in sbt test environment**
- **Found during:** Task 1 (GREEN phase: test run)
- **Issue:** Driver.process() reported "Not found: type Int" and "package scala.compiletime does not have a member" because the sbt test JVM loads scala3-library through its classloader hierarchy rather than including it in `java.class.path`. Test 1 (valid code) was failing.
- **Fix:** Added `buildEffectiveClasspath()` helper that merges `java.class.path` entries with URLs from the URLClassLoader chain (via `getURLs`). In production (forked GeneratorMain), both sources give the same result. In tests, classloader URLs add the missing stdlib entries.
- **Files modified:** `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala`
- **Verification:** All 4 CompileTestHarnessTest tests pass including the valid-code test
- **Committed in:** 1b3153f (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - Bug)
**Impact on plan:** Required for test correctness in sbt test environment. Production behavior unchanged — `java.class.path` in forked GeneratorMain is complete.

## Issues Encountered
- Pre-existing non-local return warning in `CodeGenerator.scala:637` (`return None // Can't wrap arity > 5`). This is a pre-existing Scala 3 deprecation warning unrelated to our changes — out of scope per deviation rules.

## Next Phase Readiness
- CompileTestHarness is ready; plan 02-02 can build on it to test problematicReceivers (unsigned arrays) with real compile validation
- formatSkipReport is wired; skip report will automatically include any new SkipReason categories added in phase 02-02
- All 526 integration tests confirm compile-test doesn't break existing generation

---
*Phase: 02-validation-architecture*
*Completed: 2026-04-09*
