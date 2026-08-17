---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 06
subsystem: mapper
tags: [kotlin-ir, tasty, type-mapping, kettle-mapper]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping
    provides: "KModule/KClassDecl intermediate model (03-02) and IrModuleExtractor producing it (03-04); Scala3SourceUnit/Scala3ClassDef target model (03-02) and Scala3TreePickler consuming it (03-03/03-05)"
provides:
  - "Scala3TypeMapping: KTypeRef -> Scala3TypeRef translation, 13-row builtin table, representability checks matching Scala3TreePickler's limits"
  - "KotlinToScala3Mapper: KModule -> MappedModule (Scala3SourceUnit list + diagnostics), covering classes/interfaces/inheritance, variance, objects/companions, and the top-level $package facade"
affects: [03-07, 03-08]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Mapper computes all mapped parts before constructing any model type, so 03-02's require() invariants are satisfied by construction rather than caught with try/catch"
    - "Skip rules produce one diagnostic string per unrepresentable declaration instead of silently dropping or mis-mapping it; class-level skips propagate to skip the whole class rather than emit a lying parent"

key-files:
  created:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt
  modified:
    - kettle-mapper/build.gradle.kts

key-decisions:
  - "kettle-mapper/build.gradle.kts promoted kettle-model to an api dependency (java-library plugin) so kettle-compiler-plugin (03-07) sees Scala3SourceUnit transitively"
  - "Nullability (KTypeRef.isNullable) is discarded — T? maps to plain T, an explicit v1 decision per FIDELITY-03, not an oversight"
  - "A companion object is renamed to its owner's simpleName when mapped, matching measured TASTY companionship (same-package + same-base-name + same-file, no link node)"
  - "An interface with no super-interfaces gets a synthetic java.lang.Object trait parent; an interface WITH super-interfaces gets exactly those with no synthetic Object appended"
  - "A class-level type parameter with more than one non-kotlin.Any upper bound skips the WHOLE class (not just the parameter), and an unrepresentable class/interface parent also skips the whole class, so no unit is ever emitted with a dropped or wrong parent"

requirements-completed: []

# Metrics
duration: 22min
completed: 2026-08-05
---

# Phase 3 Plan 06: Kotlin-to-Scala-3 Mapper Summary

**Pure-data KModule -> Scala3SourceUnit mapper (Scala3TypeMapping + KotlinToScala3Mapper) closing the missing link
03-VERIFICATION.md found between IrModuleExtractor's output and Scala3TreePickler's input, with zero Kotlin-compiler or
TASTY dependency.**

## Performance

- **Duration:** 22 min
- **Started:** 2026-08-05T00:11:00+02:00 (approx.)
- **Completed:** 2026-08-05T00:33:26+02:00
- **Tasks:** 2 completed
- **Files modified:** 5 (1 build file, 2 main sources, 2 test sources)

## Accomplishments

- `Scala3TypeMapping` translates every Kotlin builtin (13 rows) to its documented Scala 3 target, maps user types
  identity, maps type-parameter references, and refuses (with diagnostic text) any reference `Scala3TreePickler` cannot
  pickle — applied generics and dotted nested-class names
- `KotlinToScala3Mapper.map(KModule)` produces `Scala3SourceUnit` values for classes with inheritance (class vs.
  interface-as-trait, correct classParent/traitParents), declaration-site variance (exhaustive `KVariance` ->
  `Scala3Variance` mapping), standalone objects, companions renamed to their owner and merged into one unit, and the
  synthetic `<FileBase>$package` facade for top-level declarations
- Every unsupported declaration (own type parameters on a function, out-of-scope parameter kinds, non-identifier names,
  applied generics, nested-class type references, nested non-companion classes, multi-bound type parameters,
  unrepresentable class parents) produces a diagnostic naming it — nothing is silently dropped or mis-mapped
- `kettle-mapper` promoted to an `api`-exposing, `java-library` module while staying as dependency-pure as
  `kettle-model` (no compiler/TASTY imports)

## Task Commits

Each task was committed atomically, following strict TDD (RED test confirmed failing to compile, then GREEN
implementation):

1. **Task 1: The Kotlin-to-Scala-3 type mapping** - `1e8a0b7` (feat)
2. **Task 2: KModule to Scala3SourceUnit, with diagnostics instead of silent drops** - `3e20668` (feat)

**Plan metadata:** (this commit, following SUMMARY/STATE/ROADMAP updates)

## Files Created/Modified

- `kettle-mapper/build.gradle.kts` - `java-library` plugin added, `kettle-model` dependency promoted from
  `implementation` to `api`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `toScala3`/`unrepresentableReason` over
  `KTypeRef`, 13-row builtin table
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `MappedUnit`/`MappedModule` result types
  and `KotlinToScala3Mapper.map(KModule)`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` - 11 tests covering every builtin row,
  identity mapping, type-parameter refs, nullability discard, and both unrepresentable-reference rules
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt` - 25 tests covering
  classes/interfaces/inheritance, variance, type-parameter bounds, objects/companions, the top-level facade, every skip
  rule (each asserting both "no unit" and "diagnostic present"), and property mapping

## Decisions Made

See `key-decisions` in frontmatter. All decisions were specified explicitly by the plan's `<mapping_rules>` section and
implemented as written; no independent design choices were required beyond ordinary Kotlin idiom (e.g., using
`filter { ... }.mapNotNull { ... }` sequencing so non-public declarations are dropped before the skip-rule diagnostics
path is reached, matching "non-public declarations get no diagnostic" exactly).

## Deviations from Plan

None - plan executed exactly as written. All 11 acceptance-criteria greps for Task 1 and all 10 for Task 2 pass;
`./gradlew build --continue` is green across all modules;
`grep -rn 'org.jetbrains.kotlin\|dotty\|tastyquery\|dev.kettle.emitter' kettle-mapper/src/main/` returns nothing.

## Issues Encountered

None. Both tasks followed strict TDD: the test file was written and confirmed to fail to compile (RED, since the
production type did not exist) before the corresponding implementation file was written, after which the same test run
went green with no further changes needed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

`kettle-mapper` now performs the full `KModule -> Scala3SourceUnit` translation `03-07` needs to wire into the compiler
plugin pipeline. Per this plan's own objective, TYPE-02/TYPE-03/TYPE-04/TYPE-05 remain `[ ]` Pending in
REQUIREMENTS.md — nothing is emitted or compiled by this plan; `03-08`'s real-scalac acceptance test is what closes
them. No blockers for `03-07`.

---
*Phase: 03-kotlin-ir-extraction-core-type-mapping*
*Completed: 2026-08-05*

## Self-Check: PASSED

All created files verified present on disk; both task commits (`1e8a0b7`, `3e20668`) verified present in git history.
