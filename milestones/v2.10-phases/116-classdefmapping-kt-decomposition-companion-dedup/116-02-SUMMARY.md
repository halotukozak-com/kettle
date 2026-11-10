---
phase: 116-classdefmapping-kt-decomposition-companion-dedup
plan: 02
subsystem: mapper
tags: [kotlin, scala3, mapper, decomposition, context-parameters]

# Dependency graph
requires: [116-01]
provides:
  - "Three top-level private helpers extracted from KClassDecl.mapClassDef: validateValueClassShape(),
    mapParentsAndInterfaces(isTrait): ClassParents, mapCtorParams(): CtorParams"
  - "Proof that the mapper + BreakContext + KSourceLocation context-parameter shape (the precedent
    already used in FunctionMapping.kt) compiles and runs cleanly in ClassDefMapping.kt"
affects: [116-03, 116-04, 116-05, 116-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A multi-field helper return value (ClassParents, CtorParams) uses a private data class with
      named fields, read at call sites by name (parents.classParent, ctorParams.mapped) rather than
      destructured -- keeps call sites self-describing, matching the sibling FunctionMapping.kt
      decomposition's own convention"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt

key-decisions:
  - "isTrait stayed a local of mapClassDef exactly as the plan's objective pre-decided; passed into
    mapParentsAndInterfaces(isTrait) rather than returned from it"
  - "The anonymous context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation) form
    (no 'sourceLocation' fallback name) compiled without issue on the first attempt for all three
    helpers -- the plan's contingency naming was not needed"

requirements-completed: []  # REFACTOR-02 is not ticked here: this plan only extracts groups 1-3 of 9
  # in this multi-plan phase; per this plan's own protocol, only 116-06 updates
  # STATE.md/ROADMAP.md/REQUIREMENTS.md

# Metrics
duration: ~25min
completed: 2026-11-05
---

# Phase 116 Plan 02: ClassDefMapping.kt Decomposition (Groups 1-3) Summary

**Extracted `validateValueClassShape`, `mapParentsAndInterfaces`, and `mapCtorParams` as top-level
private helpers out of `KClassDecl.mapClassDef`, proving the `mapper + BreakContext + KSourceLocation`
context-parameter shape compiles cleanly in `ClassDefMapping.kt` before the rest of the file's
decomposition is built on it.**

## Performance

- **Duration:** ~25 min
- **Tasks:** 2
- **Files modified:** 1 (ClassDefMapping.kt)

## PLAN02_START

`a967cc9798b943ba5e0b59eb0c223f71acb65bdc` (`docs(116-01): record plan summary, baseline, and coverage map`)

## Accomplishments

- **Task 1:** Moved the value-class type-parameter refusal (group 1) verbatim into a new
  `validateValueClassShape()`, called as the first statement inside `mapClassDef`'s `context(location) { }`
  block. Moved the superclass/super-interface mapping and trait-parent assembly (group 2) verbatim into
  a new `mapParentsAndInterfaces(isTrait: Boolean): ClassParents` (a private data class holding
  `classParent`/`traitParents`), called right after the `isTrait` local. The two downstream reads
  (`finalTraitParents`'s `+ parents.traitParents` and the final `Scala3ClassDef(classParent =
  parents.classParent, ...)`) were rewritten to read off the returned `ClassParents`.
- **Task 2:** Moved the primary-constructor-parameter mapping (group 3, the `anyCtorParamErased`
  var and `mappedCtorParams` val) verbatim into a new `mapCtorParams(): CtorParams` (a private data class
  holding `mapped`/`anyErased`), called via `val ctorParams = mapCtorParams()` at the original position.
  Every remaining read in `mapClassDef` (the ctor-overload template/subList/filterIndexed loops,
  `CaseClassSynthesis.classMembers`, `caseAccessors`, the `Scala3ClassDef` constructor's `ctorParams`
  and `valueClassErasedCtor` arguments) was rewritten to `ctorParams.mapped`/`ctorParams.anyErased`,
  including the comment above `valueClassErasedCtor` now naming `mapCtorParams`/`ctorParams.anyErased`
  instead of the removed locals.
- All three helpers were placed directly after `mapClassDef`'s closing brace, before
  `sealedChildMappingFailureReason`'s KDoc, in call order (`validateValueClassShape`,
  `ClassParents`/`mapParentsAndInterfaces`, `CtorParams`/`mapCtorParams`), exactly as the plan's
  `<interfaces>` block specified.
- `mapClassDef` itself now reads, in order: `validateValueClassShape()`, `val typeParams = ...`,
  `val isTrait = kind == KDeclKind.INTERFACE`, `val parents = mapParentsAndInterfaces(isTrait)`,
  `val ctorParams = mapCtorParams()`.

## Task Commits

1. **Task 1: Extract validateValueClassShape and mapParentsAndInterfaces** - `7885adba` (refactor)
2. **Task 2: Extract mapCtorParams** - `50fa2230` (refactor)

_No separate plan-metadata commit was made: per this plan's own protocol, STATE.md/ROADMAP.md/
REQUIREMENTS.md are not touched by this plan (only 116-06 does)._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` - added one import
  (`dev.kettle.model.intermediate.KSourceLocation`), reordered one existing import to stay alphabetical
  (`dev.kettle.util.BreakContext`), replaced ~90 lines of inlined logic inside `mapClassDef` with three
  call sites, and added the three new top-level private helpers (plus their two data classes) totaling
  ~60 lines, directly after `mapClassDef`'s own closing brace.

## Decisions Made

- `isTrait` stayed a plain local of `mapClassDef`, per the plan's own pre-decided DECISION, read in its
  5 downstream places (the property-bridge flag, `finalTraitParents`, the sealed diagnostic label,
  `kind`, `isAbstract`) and passed as a parameter into `mapParentsAndInterfaces(isTrait)` rather than
  being returned from it.
- `mapCtorParams()`'s output is a named `CtorParams(mapped, anyErased)` data class, read by name at
  every call site (`ctorParams.mapped`, `ctorParams.anyErased`) rather than destructured, matching the
  plan's explicit instruction and the sibling `FunctionMapping.kt` decomposition's own convention.
- The anonymous `_: BreakContext, _: KSourceLocation` context-parameter form (no named
  `sourceLocation` fallback) compiled without any conflict for all three helpers on the first attempt;
  the plan's contingency naming instruction was not needed and is recorded here only because the plan
  asked for the outcome to be noted either way.

## Verification

- `./gradlew :kettle-mapper:compileKotlin` - `BUILD SUCCESSFUL` after both tasks, zero new `w:` lines
  for `ClassDefMapping.kt` (`comm -13` between before/after warning snapshots was empty).
- `./gradlew :kettle-mapper:test --rerun` - `BUILD SUCCESSFUL` after both tasks.
- Summed JUnit XML totals after both tasks: 35 test files, **tests=438, failures=0, errors=0,
  skipped=0** -- identical to plan 01's end state (433 baseline + 5 tripwire pins).
- `git diff --name-only a967cc97..HEAD` == `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt`
  only, confirmed after both commits.
- All acceptance-criteria greps for both tasks passed: the three new declarations each occur exactly
  once; `mappedInterfaces` occurrences outside `mapParentsAndInterfaces` fall only inside the untouched
  `mapEnumClass`/`mapObjectDef`; `anyCtorParamErased`/`mappedCtorParams` occurrences outside
  `mapCtorParams` fall only inside the untouched `mapEnumClass`.

## Deviations from Plan

One cosmetic adjustment beyond the plan's literal text: the plan's single-line form of
`finalTraitParents = if (isData) listOf(...) + parents.traitParents else parents.traitParents` would
exceed the project's 120-column `.editorconfig` limit once the `parents.` qualifier was added, so it
was wrapped onto an `if { } else { }` block instead. The expression and its value are unchanged. The
`mapCtorParams` KDoc line was also shortened by three words (`...unless this class is itself one.`
instead of `...unless this class is itself a value class.`) to stay within the same 120-column limit.
No other deviations.

## Issues Encountered

None.

## Next Phase Readiness

`validateValueClassShape`, `mapParentsAndInterfaces`, and `mapCtorParams` are private top-level helpers,
called from `mapClassDef` in their original order, with `kettle-mapper`'s suite unchanged at 438/438
green. The context-parameter shape these three helpers carry (`mapper + BreakContext + KSourceLocation`)
is now proven in this file, ready for the remaining six `mapClassDef`/`mapTopLevelClass` helper groups
(`synthesizeCtorDefaultOverloads`, `diagnoseSecondaryConstructors`, `computeSealedAnnotations`,
`emittableNestedDecls`, `sealedChildObjects`, `buildCompanionObjectDef`) that plans 116-03 through
116-05 will extract next, and for the companion-dedup work those plans build on top of it.

---
*Phase: 116-classdefmapping-kt-decomposition-companion-dedup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-02-SUMMARY.md
- FOUND: 7885adba (Task 1 commit)
- FOUND: 50fa2230 (Task 2 commit)
