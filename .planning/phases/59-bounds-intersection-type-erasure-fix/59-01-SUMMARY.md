---
phase: 59-bounds-intersection-type-erasure-fix
plan: 01
subsystem: kettle-metadata-frontend
tags: [kotlin-metadata, type-erasure, intersection-types, differential-testing]

requires: []
provides:
  - "KTypeRef.isInterface populated on the metadata (consumer) front end, mirroring the IR front end"
  - "The two front ends agree on which upper bound is class-vs-interface, so KotlinToScala3Mapper's
    class-first stable sort applies identically on both paths"
affects: [59-02, 59-03, 59-04, 59-05]

tech-stack:
  added: []
  patterns:
    - "A built-in classifier that never resolves (kotlin/Comparable, kotlin/collections/List,
      kotlin/FunctionN...) has its interface-vs-class kind looked up by name in a dedicated
      KOTLIN_BUILTIN_INTERFACES set, the same pattern KOTLIN_BUILTIN_CLASSIFIERS already established"

key-files:
  created: []
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt

key-decisions:
  - "isInterface is computed once in classifierRef from the resolved ResolvedClassifier (KotlinAuthored
    reads KmClass.kind, JavaOrMetadataless reads ACC_INTERFACE minus ACC_ANNOTATION so a Java annotation
    matches IR's ANNOTATION_CLASS kind) or, for an unresolved built-in, looked up by name in a new
    KOTLIN_BUILTIN_INTERFACES set"
  - "MetadataClassExtractionTest's EnglishGreeter expectation was stale (built a KTypeRef with the
    now-wrong default isInterface=false) and was updated in a separate commit, since it wasn't part of
    the plan's declared file list"

patterns-established: []

requirements-completed: [BOUNDS-01]

duration: 17min
completed: 2026-09-28
---

# Phase 59 Plan 01: Metadata front end populates KTypeRef.isInterface Summary

**Fixed the IR-vs-metadata differential regression from commit `8ff33b52` by making `MetadataTypeMapper.classifierRef` set `KTypeRef.isInterface` the same way `IrModuleExtractor` does, so the consumer-path class-bound-first sort actually has real data to sort on.**

## Performance

- **Duration:** 17 min (commit-to-commit; task itself spanned longer wall-clock due to shared-build-directory contention with other agents' concurrent Gradle runs in the same working tree)
- **Started:** 2026-09-28T17:42:30+02:00
- **Completed:** 2026-09-28T17:59:45+02:00
- **Tasks:** 2 (RED, GREEN)
- **Files modified:** 3 (1 main, 2 test)

## Accomplishments
- `MetadataTypeMapper.classifierRef` now computes and sets `isInterface` on every `KTypeRef` it produces
- Added a `KOTLIN_BUILTIN_INTERFACES` set naming which never-resolved Kotlin built-ins are interfaces
- The 4 pre-existing differential-test failures (`DifferentialEquivalenceTest` x2, `NestedClassifierDifferentialTest` x2) introduced by `8ff33b52` are fixed — the IR oracle and metadata path are structurally equal again
- Every `kettle-metadata-frontend`, `kettle-mapper`, `kettle-consumer` test, and every `*Differential*` test in `kettle-compiler-plugin` is green

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — isInterface unit tests plus captured differential failures** - `97cb4f66` (test)
2. **Task 2: GREEN — populate isInterface in classifierRef** - `442bd7fc` (fix)
3. **Deviation: update MetadataClassExtractionTest's stale EnglishGreeter expectation** - `ab1cdcd3` (test)

_Note: the deviation commit is separate from Task 2's commit so `git diff HEAD~1 HEAD` for the Task 2 commit
still shows only `MetadataTypeMapper.kt`, per the plan's own acceptance criterion._

## Files Created/Modified
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` - `classifierRef` now
  sets `isInterface`; new `KOTLIN_BUILTIN_INTERFACES` set
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt` - new
  `isInterface` coverage (interfaces/classes/annotations/built-ins) and a type-parameter upper-bounds test
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt` - updated the
  `EnglishGreeter` superInterfaces expectation to carry `isInterface = true`

## Decisions Made
- `isInterface` for a resolved classifier comes straight off `ResolvedClassifier.isInterface`, except for
  `JavaOrMetadataless` where an ASM `ACC_ANNOTATION` bit is additionally excluded, matching IR's own
  `ClassKind.ANNOTATION_CLASS != ClassKind.INTERFACE` distinction (a Java annotation carries `ACC_INTERFACE`
  but must not read as `isInterface = true`)
- For an unresolved built-in (no physical `.class` file), `isInterface` is looked up by name in
  `KOTLIN_BUILTIN_INTERFACES` or by the existing `KOTLIN_FUNCTION_TYPE_CLASSIFIER` regex for
  `kotlin/FunctionN`

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Updated MetadataClassExtractionTest's stale EnglishGreeter expectation**
- **Found during:** Task 2, step 3 (`./gradlew :kettle-metadata-frontend:test`)
- **Issue:** A pre-existing test built its expected `KTypeRef(packageName = "kettle.core", simpleName =
  "Greeter")` relying on the (now-wrong) default `isInterface = false`. Once `classifierRef` started
  setting the real value, the actual `superInterfaces` entry carried `isInterface = true` and the
  `data class` equality check failed.
- **Fix:** Added `isInterface = true` to the expected `KTypeRef` in that one assertion.
- **Files modified:** `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt`
- **Verification:** `./gradlew :kettle-metadata-frontend:test` green (was 1 failure, now 0)
- **Committed in:** `ab1cdcd3` (separate commit, not folded into Task 2's fix commit, to keep that commit's
  diff scoped to `MetadataTypeMapper.kt` per the plan's own acceptance criterion)

---

**Total deviations:** 1 auto-fixed (1 bug — a stale test expectation, not a scope change)
**Impact on plan:** Necessary for `kettle-metadata-frontend:test` to stay green after the real fix; no
scope creep — `ClasspathIndex.kt`, `KotlinToScala3Mapper.kt`, and `IrModuleExtractor.kt` were not touched.

## New findings

None. Every `*Differential*` test in `kettle-compiler-plugin` passed after the fix on the first attempt —
no additional `isInterface` divergence (built-in or JDK-classified-differently-from-IR) was found beyond the
4 originally recorded in RED evidence.

## Issues Encountered
- Gradle's `test` task intermittently failed AFTER printing every test as `PASSED`, with either a
  `java.io.EOFException` or a `NoSuchFileException` on
  `kettle-compiler-plugin/build/test-results/test/binary/in-progress-results-generic.bin`, while writing the
  binary/XML test-result artifacts. This reproduced even on a completely clean baseline run (before any code
  change), and independently while other agents in this same working tree were running their own concurrent
  `:kettle-compiler-plugin:test` invocations against the same shared `build/` output directory. Running with
  `--no-configuration-cache` reliably avoided it and produced a real `BUILD SUCCESSFUL` with `failures="0"`
  XML for both target test classes. Not a regression from this plan's change — pre-existing environment/
  build-directory-contention quirk, unrelated to `MetadataTypeMapper.kt`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
`BOUNDS-01` is functionally fixed and verified: the metadata front end now agrees with the IR front end on
`isInterface` for every classifier shape (Kotlin/Java interface, class, abstract class, annotation class,
Kotlin built-in). Plans 59-02/59-03/59-04 (running in parallel, wave 1) build acceptance/differential tests
against this same class-first bound sort; this plan's fix is a prerequisite for those to observe correct
consumer-path behavior. No blockers. 59-05 (closing plan) still owns all REQUIREMENTS/ROADMAP/STATE
bookkeeping for this phase, per this plan's own scope restriction.

---
*Phase: 59-bounds-intersection-type-erasure-fix*
*Completed: 2026-09-28*

## Self-Check: PASSED

- FOUND: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
- FOUND: kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt
- FOUND: .planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-01-red.txt
- FOUND commit: 97cb4f66 (test(59-01): failing isInterface tests)
- FOUND commit: 442bd7fc (fix(metadata): populate KTypeRef.isInterface)
- FOUND commit: ab1cdcd3 (test(59-01): update EnglishGreeter's superInterfaces expectation)
