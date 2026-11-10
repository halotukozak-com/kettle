---
phase: 116-classdefmapping-kt-decomposition-companion-dedup
plan: 04
subsystem: mapper
tags: [kotlin, scala3, mapper, decomposition, context-parameters, sealed-hierarchy, companion-object]

# Dependency graph
requires: [116-03]
provides:
  - "Three top-level private helpers extracted from KClassDecl.mapTopLevelClass's CLASS/INTERFACE
    branch: emittableNestedDecls(), sealedChildObjects(emittableNested), buildCompanionObjectDef(pkg,
    emittableNested, nestedSealedChildObjects)"
  - "mapTopLevelClass's CLASS/INTERFACE branch is now an 18-line orchestration (was 152 lines)"
affects: [116-05, 116-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "sealedChildObjects absorbs the previously-unassigned NESTED_CLASS refusal loop (the 'every
      other nested object/enum stays refused' complement to its own nestedSealedChildObjects
      computation), per the plan's Pitfall-3 decision, avoiding a 4th helper name"
    - "buildCompanionObjectDef needs context(mapper: KotlinToScala3Mapper, _: BreakContext), not just
      context(mapper), because its span calls .nn() three times (mapClassDef, mapDataClassCompanion,
      mapObjectDef); it returns a private ClassWithCompanion(classDef, objectDef?) data class so the
      branch keeps the Scala3SourceUnit assembly inline"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt

key-decisions:
  - "The unassigned NESTED_CLASS diagnostic loop (for each nested OBJECT/ENUM_CLASS not in
    nestedSealedChildObjects, refuse it) was placed inside sealedChildObjects, per the plan's explicit
    Pitfall-3 decision: it depends on that helper's own nestedSealedChildObjects result, so it is the
    natural complement rather than a separate 4th helper"
  - "buildCompanionObjectDef's context signature is context(mapper: KotlinToScala3Mapper, _:
    BreakContext), as the plan's CORRECTION-to-research already specified (not context(mapper) alone),
    confirmed necessary because its span calls .nn() three times; this plan's edit matched the plan text
    exactly, no new correction needed"
  - "emittableNestedDecls returns the set difference directly (nestedDecls - refusedInner.toSet())
    instead of binding a local emittableNested first, per the plan's explicit step 2 instruction"

requirements-completed: []  # REFACTOR-03 is not ticked here: per this plan's own protocol, only 116-06
  # updates STATE.md/ROADMAP.md/REQUIREMENTS.md

# Metrics
duration: ~15min
completed: 2026-11-05
---

# Phase 116 Plan 04: ClassDefMapping.kt Decomposition (mapTopLevelClass Companion Helpers) Summary

**Decomposed `KClassDecl.mapTopLevelClass`'s CLASS/INTERFACE branch into `emittableNestedDecls`,
`sealedChildObjects`, and `buildCompanionObjectDef`, shrinking the branch from 152 lines to an 18-line
orchestration.**

## Performance

- **Duration:** ~15 min
- **Tasks:** 2
- **Files modified:** 1 (ClassDefMapping.kt)

## PLAN04_START

`e9188aab` (`docs(116-03): record plan summary`)

## Accomplishments

- **Task 1:** Moved the `nestedDecls`/`refusedInner`/INNER_CLASS refusal loop verbatim into a new
  `emittableNestedDecls(): List<KClassDecl>` (`context(mapper: KotlinToScala3Mapper)`), returning
  `nestedDecls - refusedInner.toSet()` directly rather than binding a local first. Moved the
  `sealedChildSimpleNames`/`nestedSealedChildObjects`/NESTED_CLASS refusal loop verbatim into a new
  `sealedChildObjects(emittableNested: List<KClassDecl>): List<KClassDecl>` (same context), absorbing the
  previously-unassigned "every other nested object/enum stays refused" loop as its own complement. Both
  helpers were placed directly after `mapTopLevelClass`'s closing `}.orEmpty()`, before the
  `mapEnumClass` KDoc. The branch call site collapsed to
  `val emittableNested = emittableNestedDecls()` and
  `val nestedSealedChildObjects = sealedChildObjects(emittableNested)`, keeping the opening 6-line
  comment in the branch.
- **Task 2:** Moved the rest of the branch (`nestedClasses`, `nestedObjects`, `nestedSealedChildMapped`,
  `nestedSimpleNames`, `nestedSealedChildNames`, `childIsEmittable`, `classDef = mapClassDef(...).nn()`,
  the companion `objectDef` assembly, and the `withCompanionHandle` call) verbatim into a new
  `buildCompanionObjectDef(pkg, emittableNested, nestedSealedChildObjects): ClassWithCompanion`
  (`context(mapper: KotlinToScala3Mapper, _: BreakContext)`), returning
  `ClassWithCompanion(classDef, objectDef)`. Added the private
  `ClassWithCompanion(val classDef: Scala3ClassDef, val objectDef: Scala3ObjectDef?)` data class directly
  above it. The branch is now:
  ```kotlin
  KDeclKind.CLASS, KDeclKind.INTERFACE -> {
      // (6-line opening comment, unchanged)
      val emittableNested = emittableNestedDecls()
      val nestedSealedChildObjects = sealedChildObjects(emittableNested)
      val mapped = buildCompanionObjectDef(pkg, emittableNested, nestedSealedChildObjects)
      val unit = Scala3SourceUnit(
          packageName = pkg,
          rootName = simpleName,
          classDef = mapped.classDef,
          objectDef = mapped.objectDef,
      )
      [MappedUnit(unit, kettleMustCreateRootClassFile = false)]
  }
  ```
  No statement was reordered: `mapClassDef(pkg, childIsEmittable)` still runs after every nested
  `mapClassDef(pkg, nested = true)` / `mapObjectDef` call inside `buildCompanionObjectDef`.
- **Branch line count** (from `KDeclKind.CLASS, KDeclKind.INTERFACE -> {` to its closing `}`), measured
  directly against the live file at each stage:
  - **Before (at `PLAN04_START`):** 152 lines (lines 191-342) -- matches the plan objective's own cited
    figure exactly, with no divergence this time (unlike 116-03, whose `mapClassDef` estimate was stale).
  - **After Task 1:** 79 lines (lines 191-269).
  - **After Task 2 (final):** 18 lines (lines 191-208).
- Confirmed the plan's own CORRECTION-to-research held exactly as written: `buildCompanionObjectDef`
  needs `context(mapper: KotlinToScala3Mapper, _: BreakContext)`, not `context(mapper)` alone, because its
  span calls `.nn()` three times (`mapClassDef(...).nn()`, `mapDataClassCompanion(...).nn()`,
  `mapObjectDef(...).nn()` inside the `when` branch for the `companion != null` case). No further
  correction was needed; the plan's own text already had this right.

## Task Commits

1. **Task 1: Extract emittableNestedDecls and sealedChildObjects** - `8fa8d7e7` (refactor)
2. **Task 2: Extract buildCompanionObjectDef and slim the branch to orchestration** - `c72092fd` (refactor)

_No separate plan-metadata commit was made: per this plan's own protocol, STATE.md/ROADMAP.md/
REQUIREMENTS.md are not touched by this plan (only 116-06 does)._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` - replaced the inlined
  nested-declaration filtering, sealed-child-object routing, and companion-object assembly inside
  `mapTopLevelClass`'s CLASS/INTERFACE branch with three call sites, and added the three new top-level
  private helpers (plus the `ClassWithCompanion` data class) directly after `mapTopLevelClass`'s closing
  brace, in call order.

## Decisions Made

- The NESTED_CLASS refusal loop's home is `sealedChildObjects`, exactly per the plan's Pitfall-3
  decision: it reads that helper's own `nestedSealedChildObjects` result, so it belongs there rather than
  as a separate 4th helper name the success criteria do not list.
- `buildCompanionObjectDef`'s context signature includes `BreakContext`, per the plan's pre-written
  correction to the research doc; this was applied exactly as specified, with no further correction
  needed during execution.
- `emittableNestedDecls` returns `nestedDecls - refusedInner.toSet()` directly, with no intermediate
  `emittableNested` binding inside the helper itself (the binding only exists at the branch's own call
  site, where it is reused by both `sealedChildObjects` and `buildCompanionObjectDef`).

## Verification

- `./gradlew :kettle-mapper:compileKotlin --rerun` - `BUILD SUCCESSFUL` after both tasks. Warning
  snapshot (`^w:.*ClassDefMapping.kt` lines) was empty before, during, and after (`comm -13` empty both
  times); no new warnings introduced.
- `./gradlew :kettle-mapper:test --rerun` - `BUILD SUCCESSFUL` after both tasks.
- Summed JUnit XML totals after both tasks: **tests=438, skipped=0, failures=0, errors=0** -- identical
  to 116-03's end state.
- All acceptance-criteria greps for both tasks passed:
  - Task 1: `emittableNestedDecls`/`sealedChildObjects` signatures (count 1 each), both call-site `val`
    lines (count 1 each), `mapper.refusedNestedTypeNames += qualifiedName` (count 1),
    `UnsupportedConstruct.INNER_CLASS` (count 1, moved not duplicated).
  - Task 2: the 3-helper-signature grep printed `3`; `val mapped = buildCompanionObjectDef(...)` (count
    1); `ClassWithCompanion` data class declaration (count 1); the line directly before
    `buildCompanionObjectDef(` is `context(mapper: KotlinToScala3Mapper, _: BreakContext)`;
    `mapClassDef(pkg, childIsEmittable).nn()` (count 1); `nestedCaseCompanion(pkg)` (count 1).
- `git diff --name-only e9188aab..HEAD` == `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt`
  only, confirmed after both commits.

## Deviations from Plan

None - plan executed exactly as written. The branch's "152 lines" figure cited in the plan's own
objective text matched the live measurement at `PLAN04_START` exactly, so no re-estimate correction was
needed (unlike 116-03's `mapClassDef` figure).

## Issues Encountered

None.

## Next Phase Readiness

`emittableNestedDecls`, `sealedChildObjects`, and `buildCompanionObjectDef` exist as private top-level
functions, called from `mapTopLevelClass`'s CLASS/INTERFACE branch in their original order, with that
branch reduced to an 18-line orchestration. `kettle-mapper`'s suite is unchanged at 438/438 green. Plan
116-05 can proceed with the remaining companion-dedup work that builds on this file's now-fully-decomposed
`mapClassDef` and `mapTopLevelClass`.

---
*Phase: 116-classdefmapping-kt-decomposition-companion-dedup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-04-SUMMARY.md
- FOUND: 8fa8d7e7 (Task 1 commit)
- FOUND: c72092fd (Task 2 commit)
