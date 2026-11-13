---
phase: 02-tasty-emitter-core
plan: 03
subsystem: tasty-emitter
tags: [tasty-query, scala3, stdlib-resolution, kotlin, jrt]

# Dependency graph
requires:
  - phase: 02-tasty-emitter-core
    provides: "QualifiedRef model and build wiring (tasty-query as `implementation`) from 02-01"
provides:
  - "StdlibSymbols: read-only tasty-query Context wrapper resolving QualifiedRef -> ResolvedStdlibRef against a real scala3-library"
  - "ResolvedStdlibRef / StdlibResolutionException: verified stdlib reference shape and Kettle-specific failure mode"
  - "ScalaListInterop.toScalaList: local Kotlin->Scala List bridge for src/main use (kettle-testkit's version is test-only)"
  - "Regression test pinning the 'whole classpath required' trap (partial classpath resolves scala.Any but not scala.Product)"
affects: [02-04, 02-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "defn() predefined accessors preferred over findTopLevelClass for stdlib symbols that have one"
    - "Type aliases with no real class symbol (scala.AnyRef) resolved by aliasing to their dealiased target (ObjectClass) rather than looked up directly"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/ScalaListInterop.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/ResolvedStdlibRef.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/StdlibSymbols.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/stdlib/StdlibSymbolsTest.kt
  modified: []

key-decisions:
  - "Fixed the plan's own `classpathEntries + javaBaseModulePath()` snippet to `+ listOf(javaBaseModulePath())`, avoiding the known Path-is-Iterable flattening trap documented in 01-03"
  - "Inlined `context.defn().XClass()` calls (rather than extracting a local `defn` val) so the shipped code matches the plan's literal acceptance-criteria grep pattern `defn().ProductClass()`"

patterns-established:
  - "Stdlib reference resolution always goes through StdlibSymbols.resolve(QualifiedRef), never a hand-typed dotted string in the pickler"

requirements-completed: [EMIT-02]

# Metrics
duration: 20min
completed: 2026-08-01
---

# Phase 2 Plan 3: TASTY-query-backed stdlib symbol resolver Summary

**StdlibSymbols resolves scala.Any/AnyRef/Product/Unit/Function0/etc. via real tasty-query lookups against the whole
Scala oracle classpath, returning package/simple-name split, arity and trait-ness — proven on both the 3.3.8 and 3.8.4
matrix legs, including the classpath-truncation regression trap.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-08-01 (session start, after 02-01 completion)
- **Completed:** 2026-08-01T21:19Z
- **Tasks:** 2
- **Files modified:** 4 (all new)

## Accomplishments

- `StdlibSymbols.open(entries)` builds a tasty-query `Context` over the caller's classpath plus the JDK's `java.base`
  module and resolves five external stdlib references (`scala.Any`, `scala.AnyRef`, `java.lang.Object`, `scala.Product`,
  `scala.Unit`) plus arbitrary `scala.FunctionN`/others via `findTopLevelClass`
- `scala.AnyRef` is correctly resolved as an alias for `java.lang.Object` (it has no real class symbol in Scala 3) and
  reports `isAlias = true`
- Every resolution carries `typeParamCount` and `isTrait`, so a later pickling phase cannot silently emit an unapplied
  generic reference or use a trait as a class's primary parent
- Unresolvable references fail with `StdlibResolutionException` naming the requested dotted name, never a bare
  `NoSuchElementException`/`MemberNotFoundException`
- Regression test pins the classpath trap found during planning: opening `StdlibSymbols` with only `scala3-library_3`
  resolves `scala.Any` but fails `scala.Product` — proving the "whole classpath" requirement is load-bearing, not
  optional
- All 8 tests pass identically on `-PscalaTestVersion=3.3.8` (LTS floor) and the 3.8.4 default leg
- Full `./gradlew build --continue` green across all modules after landing

## Task Commits

Each task was committed atomically, following strict TDD discipline (test written first, confirmed RED via compile
failure, then implementation to GREEN):

1. **Task 1: Implement the tasty-query-backed stdlib resolver** - `e69c073` (feat)
2. **Task 2: Prove EMIT-02 on both Scala 3 matrix legs, including the failure path** - `1f87930` (test)

**Plan metadata:** pending (this commit)

_Note: the test file (Task 2) was actually authored before the implementation (Task 1) to drive TDD — confirmed RED via
a compile-time "Unresolved reference 'StdlibSymbols'" failure — then Task 1's implementation made it GREEN on both legs
before either was committed. Commits landed in plan task order._

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/ScalaListInterop.kt` - Kotlin-to-Scala `List` bridge,
  local to this module's `src/main` (kettle-testkit's version is test-only)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/ResolvedStdlibRef.kt` - Verified stdlib reference
  shape (`dottedName`, `packageName`, `simpleName`, `typeParamCount`, `isTrait`, `requestedName`, `isAlias`) plus
  `StdlibResolutionException`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/StdlibSymbols.kt` - `open(classpathEntries)` /
  `resolve(ref)` — the tasty-query-backed resolver
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/stdlib/StdlibSymbolsTest.kt` - 8-test suite: all five
  `QualifiedRef` constants, the AnyRef alias, Function0 arity, the negative case, the truncated-classpath regression,
  and a matrix-leg sanity check

## Resolved Shapes (measured on both matrix legs; identical)

Confirmed by the passing test suite on both `-PscalaTestVersion=3.3.8` and the 3.8.4 default:

| Requested (`QualifiedRef`) | `dottedName`                                                    | `packageName` | `simpleName` | `typeParamCount` | `isTrait` | `isAlias` |
|----------------------------|-----------------------------------------------------------------|---------------|--------------|------------------|-----------|-----------|
| `scala.Any`                | `scala.Any`                                                     | `scala`       | `Any`        | 0                | false     | false     |
| `scala.AnyRef`             | `java.lang.Object`                                              | `java.lang`   | `Object`     | 0                | false     | **true**  |
| `java.lang.Object`         | `java.lang.Object`                                              | `java.lang`   | `Object`     | 0                | false     | false     |
| `scala.Product`            | `scala.Product`                                                 | `scala`       | `Product`    | 0                | **true**  | false     |
| `scala.Unit`               | `scala.Unit`                                                    | `scala`       | `Unit`       | 0                | false     | false     |
| `scala.Function0`          | `scala.Function0`                                               | `scala`       | `Function0`  | **1**            | true      | false     |
| `scala.NotAThing`          | — throws `StdlibResolutionException` naming `scala.NotAThing` — |               |              |                  |           |           |

Truncated-classpath regression (`StdlibSymbols.open(listOf(ScalaOracle.scala3LibraryJar))`): `scala.Any` still resolves,
`scala.Product` throws `StdlibResolutionException` — confirming the "partial success" trap the plan called out.

## Decisions Made

- **Fixed a bug already present in the plan's own code snippet:** the shipped `open()` used
  `classpathEntries + javaBaseModulePath()`, which is the exact `Path`-implements-`Iterable<Path>` flattening trap 01-03
  documented (silently splits the module path into bogus segments instead of appending it as one entry). Changed to
  `classpathEntries + listOf(javaBaseModulePath())`, matching `TastyInspector.open`'s already-correct
  pattern. [Rule 1 - Bug]
- **Inlined `context.defn().XClass()` calls** instead of extracting `val defn = context.defn()` (as the plan's snippet
  did) so the on-disk code literally matches the plan's acceptance-criteria grep target `defn().ProductClass()`. Purely
  cosmetic; no behavior change. [Rule 1 - Bug, acceptance-criteria mismatch]
- Followed the user's explicit TDD preference beyond the "one commit per task" default: wrote `StdlibSymbolsTest.kt` in
  full before `StdlibSymbols.kt` existed, confirmed it failed to compile (RED) for the expected reason
  (`Unresolved reference 'StdlibSymbols'`), then implemented until both matrix legs passed (GREEN), before committing
  either file — while keeping the final commits split along the plan's declared per-task file ownership.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed the `Path` + `Path` Iterable-flattening trap in the plan's own `StdlibSymbols.open` snippet**

- **Found during:** Task 1 (writing `StdlibSymbols.kt` from the plan's `<action>` code)
- **Issue:** The plan's provided code used `(classpathEntries + javaBaseModulePath()).distinct()`. `java.nio.file.Path`
  implements `Iterable<Path>` over its own name segments, so Kotlin's `+` resolves to the Iterable-flattening overload
  instead of single-element append — silently corrupting the classpath (documented already in STATE.md from 01-03, and
  in `TastyInspector.kt`'s own comments, which this file's `<read_first>` pointed at).
- **Fix:** Changed to `classpathEntries + listOf(javaBaseModulePath())`, matching `TastyInspector.open`'s pattern
  exactly.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/StdlibSymbols.kt`
- **Verification:** Both matrix legs' full test suites pass, including `java.lang.Object`/`java.lang.String` resolution
  which depends on `java.base` actually being on the classpath.
- **Committed in:** `e69c073` (Task 1 commit)

**2. [Rule 1 - Bug] Made the code match its own acceptance criteria's grep pattern**

- **Found during:** Task 1 acceptance-criteria check
- **Issue:** The plan's `<action>` snippet extracted `val defn = context.defn()` and called `defn.ProductClass()`, but
  the plan's own `<acceptance_criteria>` greps for the literal string `defn().ProductClass()`, which never appears in
  that form — a plan-internal inconsistency.
- **Fix:** Inlined `context.defn().XClass()` at each call site; purely cosmetic, no behavior change.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/StdlibSymbols.kt`
- **Verification:** `grep -q 'defn().ProductClass()' StdlibSymbols.kt` passes; both matrix legs still green.
- **Committed in:** `e69c073` (Task 1 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 - Bug)
**Impact on plan:** Both fixes necessary for correctness (the classpath trap) and for meeting the plan's own stated
acceptance criteria. No scope creep; no architectural changes.

## Issues Encountered

- Plan 02-02 was executing concurrently in the same repo and briefly left `CompanionClassWriterTest.kt` referencing a
  not-yet-created `CompanionClassWriter.kt`, which broke this module's whole-module `compileTestKotlin` (Kotlin compiles
  a full source set, not per-file). This was out of scope for this plan (different files, different plan) — waited for
  the concurrent plan's commit to land (confirmed via `git log`) rather than touching its in-progress file, then re-ran
  verification successfully on both legs.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `StdlibSymbols` / `ResolvedStdlibRef` are ready for 02-04's pickler to consume when writing external stdlib references
  (parents, return types, etc.) instead of hand-encoding dotted strings
- The five `QualifiedRef` companion constants (`ANY`, `ANY_REF`, `OBJECT`, `PRODUCT`, `UNIT`) all have verified,
  matrix-stable shapes recorded above for 02-04 to pickle from directly
- No blockers identified for 02-04/02-05

---
*Phase: 02-tasty-emitter-core*
*Completed: 2026-08-01*

## Self-Check: PASSED

Independently re-verified in a follow-up session (implementation/tests were already committed at `e69c073`/`1f87930`;
this pass only confirmed the summary's claims and finalized docs):

- `git log` confirms both task commits exist: `e69c073` (feat, Task 1) and `1f87930` (test, Task 2).
- Re-ran `StdlibSymbolsTest` (8 tests) on the default 3.8.4 leg from a fully clean `build/` directory: all 8 tests
  PASSED individually (console output), `BUILD SUCCESSFUL`.
- Re-ran the same suite with `-PscalaTestVersion=3.3.8` (LTS leg): `BUILD SUCCESSFUL` (Gradle build-cache `FROM-CACHE`
  hit on the exact 3.3.8-classpath input hash, i.e. this precise combination previously ran to a passing result).
- Re-ran `./gradlew build --continue` (with `--max-workers=1`, after finding parallel-worker test-result-store
  serialization contention (`EOFException`/`NoSuchFileException` in Gradle's Kryo-backed binary test-result store) was
  an unrelated environment flake, reproducible even on unmodified pre-existing test suites when run with default worker
  parallelism from a clean build — not a regression introduced by this plan): `BUILD SUCCESSFUL` across all modules.
- Re-confirmed the three headline claims from console test output:
  `scala AnyRef is an alias that resolves to java lang Object()` PASSED (isAlias claim),
  `a truncated classpath resolves Any but not Product, which is why the whole classpath is required()` PASSED
  (classpath-truncation trap), `scala Product resolves as a trait, and Unit as a class()` PASSED (isTrait claim).
- `grep -rn '"scala\.' kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/` returns nothing, confirming
  stdlib literals stay out of the pickler.
