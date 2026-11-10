---
phase: 116-classdefmapping-kt-decomposition-companion-dedup
plan: 01
subsystem: testing
tags: [kotlin, scala3, mapper, mirror, companion, regression-fixtures]

# Dependency graph
requires: []
provides:
  - Five GREEN-first regression pins proving the exact shape differences between
    mapDataClassCompanion/mapValueClassCompanion/nestedCaseCompanion call sites
  - A plan-start baseline (MAPPER_BASELINE) and a 9-line coverage map for all mapClassDef/mapTopLevelClass
    helper groups the phase's later decomposition plans will extract
affects: [116-02, 116-03, 116-04, 116-05, 116-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Regression fixtures for shipped behavior are GREEN-first: written to pass on unmodified
      production code, asserted through KModule.mapped() end to end, never unit-testing private helpers"

key-files:
  created: []
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedClassMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/DataClassMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt

key-decisions:
  - "All 9 decomposition helper groups already have at least one existing-suite hit (confirmed by grep);
    no zero-coverage group was found, so no extra pin was needed beyond the 5 the plan specified"
  - "All 5 new pins passed GREEN on the very first run against unmodified production code -- no test
    needed correction against measured behavior"

requirements-completed: []  # DEDUP-03/DEDUP-04 are not ticked here: this plan only pins tripwires for
  # the extraction work in later plans (116-02..06) in this multi-plan phase; per this plan's own
  # protocol, only 116-06 updates STATE.md/ROADMAP.md/REQUIREMENTS.md

# Metrics
duration: ~15min
completed: 2026-11-05
---

# Phase 116 Plan 01: Companion-Dedup Tripwire Pins Summary

**Five GREEN-first regression tests pin the exact Mirror-surface and collision-diagnostic shape
differences between the data-class, value-class, and nested-case companion call sites in
ClassDefMapping.kt, so a later shared helper cannot silently homogenize them.**

## Performance

- **Duration:** ~15 min
- **Tasks:** 2
- **Files modified:** 3 (NestedClassMappingTest.kt, DataClassMappingTest.kt, ValueClassMappingTest.kt)

## Baseline and Coverage Map

**PLAN01_START:** `0a62df7adfbea759222329ebebabb696135e6197`

**MAPPER_BASELINE** (`./gradlew :kettle-mapper:test --rerun`, summed over all `TEST-*.xml` `<testsuite>` attributes): 35 test files, **tests=433, failures=0, errors=0, skipped=0**.

**Coverage map** (all 9 `mapClassDef`/`mapTopLevelClass` helper groups already exercised by existing suites; zero groups had no hits, so no extra pin was required):

1. `validateValueClassShape` -> `ValueClassMappingTest.kt` -- "a value class declaring its own type parameter is refused at the class level" (+ the `kotlin.Result` class-level-relaxation tests)
2. `mapParentsAndInterfaces` -> `SealedMappingTest.kt` / `ValueClassMappingTest.kt` / `KotlinToScala3MapperTest.kt` / `InternalNestedInterfaceAcceptanceTest.kt` -- e.g. "an interface-implementing value class derives -- compareTo and plus both ship marked for a member bridge"
3. `mapCtorParams` -> `DataClassMappingTest.kt` / `NestedClassMappingTest.kt` / `ValueClassMappingTest.kt` (and others) -- e.g. "data class maps to a Scala3ClassDef with isCase and Product Serializable traitParents"
4. `synthesizeCtorDefaultOverloads` -> `ConstructorDefaultMappingTest.kt` -- its whole 9-test suite
5. `diagnoseSecondaryConstructors` -> `ConstructorDefaultMappingTest.kt` -- secondary-constructor-with-defaults refusal tests
6. `computeSealedAnnotations` -> `SealedMappingTest.kt` -- `isSealed`/`annotations` asserts across its suite
7. `emittableNestedDecls` -> `InnerClassMappingTest.kt` -- `UnsupportedConstruct.INNER_CLASS` refusal assertions
8. `sealedChildObjects` -> `NestedObjectSealedChildTest.kt` (whole suite); `NestedClassMappingTest.kt` "a nested ENUM class is still refused with a registry diagnostic"
9. `buildCompanionObjectDef` -> `NestedClassMappingTest.kt` "a sealed class with no Kotlin companion still gets one synthesized to host its nested subclasses"; `CompanionHandleMappingTest.kt` (whole suite)

## Accomplishments

- Pinned the owner-qualified Mirror surface on a non-generic nested data class companion (`Either.Left`):
  `traitParents == [MIRROR_PRODUCT]`, `typeAliases == [MirroredMonoType -> Scala3TypeRef(null, "Left", owner = Either)]`, `fromProduct` present.
- Pinned that a data class with an existing Kotlin companion still gains the Mirror.Product parent, the
  `MirroredMonoType` alias, and `fromProduct`, merged alongside the user's own members.
- Pinned the exact data-class companion `apply`-collision diagnostic: `declarationKind == "data class"`,
  `declarationName == Point`, and the exact case-class wording.
- Pinned that a public-constructor value class merging into an existing companion appends `apply` with
  no Mirror.Product parent and no type alias (value classes never synthesize a Mirror surface).
- Pinned the exact value-class companion `apply`-collision diagnostic: `declarationKind == "value class"`,
  `declarationName == UserId`, and the exact construction-entry-point wording.

## Task Commits

1. **Task 1: Baseline, coverage map, and DEDUP-03-side pins** - `54ea8ffb` (test)
2. **Task 2: DEDUP-04-side pins (collision wording + value-class Mirror-surface absence)** - `03e7af6d` (test)

_No separate plan-metadata commit was made: per this plan's own protocol, STATE.md/ROADMAP.md/REQUIREMENTS.md
are not touched by this plan (only 116-06 does)._

## Files Created/Modified

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedClassMappingTest.kt` - added the owner-qualified
  nested Mirror-surface pin
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DataClassMappingTest.kt` - added the Mirror-merge-into-existing-companion
  pin and the exact data-class collision-wording pin
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` - added the value-class
  companion-merge-with-no-Mirror-surface pin and the exact value-class collision-wording pin

## Decisions Made

- All 9 decomposition helper groups were confirmed (by grep, recorded above) to already have test
  coverage in the existing suites, so Task 1's "add one pin for any zero-hit group" clause was not
  triggered -- no file beyond the 5 planned pins was touched.
- All 5 new pins passed GREEN on their very first run against completely unmodified production code,
  confirming the research document's measured expectations; no test needed correction.

## Deviations from Plan

None affecting behavior or scope. One cosmetic adjustment: the plan's literal value-class
collision-wording string, if written on a single `assertEquals` line, would exceed the project's
120-character `max_line_length` convention (`.editorconfig`), so it was split into a two-part string
concatenation at a word boundary that keeps the exact substring the acceptance grep checks for
(`"construction entry point was not emitted"`) intact on one line. No assertion text changed.

## Issues Encountered

None.

## Next Phase Readiness

All 5 tripwires are green against the current, unmodified `ClassDefMapping.kt`. `kettle-mapper`'s suite
is at 438 tests (433 baseline + 5 new), 0 failures/errors/skipped. Later plans (116-02 through 116-06)
extracting shared companion helpers now have a real tripwire: a helper written against one call site
that silently changes the other's Mirror surface or collision wording will turn one of these 5 tests red.

---
*Phase: 116-classdefmapping-kt-decomposition-companion-dedup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-01-SUMMARY.md
- FOUND: 54ea8ffb (Task 1 commit)
- FOUND: 03e7af6d (Task 2 commit)
