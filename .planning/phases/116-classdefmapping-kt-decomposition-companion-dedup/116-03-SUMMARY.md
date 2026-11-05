---
phase: 116-classdefmapping-kt-decomposition-companion-dedup
plan: 03
subsystem: mapper
tags: [kotlin, scala3, mapper, decomposition, context-parameters, sealed-hierarchy]

# Dependency graph
requires: [116-02]
provides:
  - "Three more top-level private helpers extracted from KClassDecl.mapClassDef: synthesizeCtorDefaultOverloads(mappedCtorParams, nested), diagnoseSecondaryConstructors(), computeSealedAnnotations(isTrait, childIsEmittable)"
  - "All 6 REFACTOR-02 helper groups now exist; mapClassDef is a 112-line orchestrator"
affects: [116-04, 116-05, 116-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "synthesizeCtorDefaultOverloads owns both the empty-list short-circuit and the
      resolveDefaultOverloadCollisions call, so the call site is a single `methods +=
      synthesizeCtorDefaultOverloads(...)` with no extra isNotEmpty() guard at the call site"
    - "computeSealedAnnotations returns a private SealedAnnotations(emitSealed, annotations) data class
      so both historical reads of emitSealed (isSealed and the childAnnotations gate) are satisfied from
      one helper result, and childAnnotations() is computed inside the helper rather than inline in the
      final Scala3ClassDef(...) constructor call"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt

key-decisions:
  - "synthesizeCtorDefaultOverloads's parameter is named mappedCtorParams (not nested, which would
    silently resolve to the KClassDecl.nested: List<KClassDecl> property inside the extension function),
    per the plan's explicit hazard note; the moved body needed no renaming because the plan pre-named the
    parameter to match"
  - "childAnnotations(sealedSubclasses)'s call site moved from the last Scala3ClassDef constructor
    argument to inside computeSealedAnnotations, ahead of the kind `when` -- confirmed safe by reading
    SealedHierarchySynthesis.childAnnotations first: it takes no mapper/context parameter and only maps
    its own subclasses argument, and every expression evaluated between the old and new call positions
    (kind's `when`, the other constructor arguments) is pure"
  - "Kept synthesizeCtorDefaultOverloads's one-line signature (129 columns, over the project's 120-column
    .editorconfig convention) instead of wrapping it, because the plan's own acceptance criteria greps
    for the literal unwrapped string with grep -cF; see Deviations"

requirements-completed: []  # REFACTOR-02 is not ticked here: this plan only extracts groups 4-6
  # of the 9 total in this multi-plan phase; per this plan's own protocol, only 116-06 updates
  # STATE.md/ROADMAP.md/REQUIREMENTS.md

# Metrics
duration: ~20min
completed: 2026-11-05
---

# Phase 116 Plan 03: ClassDefMapping.kt Decomposition (Groups 4-6) Summary

**Extracted `synthesizeCtorDefaultOverloads`, `diagnoseSecondaryConstructors`, and
`computeSealedAnnotations` as top-level private helpers out of `KClassDecl.mapClassDef`, completing all
6 REFACTOR-02 helper groups and shrinking `mapClassDef` itself to a 112-line orchestrator.**

## Performance

- **Duration:** ~20 min
- **Tasks:** 2
- **Files modified:** 1 (ClassDefMapping.kt)

## PLAN03_START

`a7ddc7db15ca4fd960b27dbd8d967f259b196060` (`docs(116-02): record plan summary`)

## Accomplishments

- **Task 1:** Moved the 15-line "A defaulted PRIMARY-constructor parameter..." comment and the whole
  `ctorOverloads` block (group 4) verbatim into a new
  `synthesizeCtorDefaultOverloads(mappedCtorParams: List<Scala3Param>, nested: Boolean): List<Scala3DefDef>`,
  which owns the `resolveDefaultOverloadCollisions(fullName)` call and the empty-list guard itself
  (`return if (ctorOverloads.isEmpty()) [] else ctorOverloads.resolveDefaultOverloadCollisions(fullName)`).
  The call site collapsed to `methods += synthesizeCtorDefaultOverloads(ctorParams.mapped, nested)`,
  with no separate `isNotEmpty()` check at the call site (`methods += []` is a no-op). Moved the 7-line
  "A Kotlin secondary constructor..." comment and the `for ((params, location) in secondaryConstructors)`
  loop (group 5) verbatim into a new `diagnoseSecondaryConstructors()`, called right after the
  `methods += ...` line. Both helpers were placed directly after `mapCtorParams()`'s closing brace, in
  call order.
- **Task 2:** Added the `dev.kettle.model.scala3.Scala3Annotation` import in alphabetical position. Moved
  the 4-line "The child list comes from Kotlin's own whole-module frontend analysis..." comment, the
  `sealedReason`/`mapper.refuse(...)`/`emitSealed` computation (group 6) verbatim into a new
  `computeSealedAnnotations(isTrait: Boolean, childIsEmittable: (KSealedSubclass) -> Boolean):
  SealedAnnotations`, where `SealedAnnotations` is a new private
  `data class SealedAnnotations(val emitSealed: Boolean, val annotations: List<Scala3Annotation>)`. The
  `SealedHierarchySynthesis.childAnnotations(sealedSubclasses)` call moved from the final
  `Scala3ClassDef(...)` constructor argument into the helper, computed right after `emitSealed`. The call
  site became `val sealedAnnotations = computeSealedAnnotations(isTrait, childIsEmittable)` (placed after
  `caseAccessors`, before the `kind` comment), and the final constructor now reads
  `isSealed = sealedAnnotations.emitSealed` and `annotations = sealedAnnotations.annotations`.
- `mapClassDef` now reads, in order, exactly as the plan specified: `validateValueClassShape()`,
  `typeParams`, `isTrait`, `parents = mapParentsAndInterfaces(isTrait)`, `ctorParams = mapCtorParams()`,
  the `selfType` comment/val, `methods`, `values`, `methods += synthesizeCtorDefaultOverloads(...)`,
  `diagnoseSecondaryConstructors()`, the data-class comment/`finalTraitParents`/case-class
  synthesis/`caseAccessors`, `sealedAnnotations = computeSealedAnnotations(...)`, the `kind` comment/val,
  and the final `return Scala3ClassDef(...)`.
- `mapClassDef`'s own line count: **212 lines before this plan (measured at `PLAN03_START`), 112 lines
  after** (both counted from `internal fun KClassDecl.mapClassDef(` to its closing `}`). The plan's
  objective text estimated "Before is 253 lines" for this same span; the measured pre-plan figure at
  `PLAN03_START` was 212, not 253, most likely because that estimate predates 116-02's own extraction.
  The 212 -> 112 delta (100 lines moved out) is the figure actually measured against this plan's own
  starting commit.
- Confirmed `SealedHierarchySynthesis.childAnnotations(subclasses: List<KSealedSubclass>):
  List<Scala3Annotation>` takes no `mapper`/context parameter and reads only its own `subclasses`
  argument, before moving its call site earlier in the function body (read directly from
  `SealedHierarchySynthesis.kt` before the edit, per the plan's required read).

## Task Commits

1. **Task 1: Extract synthesizeCtorDefaultOverloads and diagnoseSecondaryConstructors** - `bd9f1451` (refactor)
2. **Task 2: Extract computeSealedAnnotations and review the final mapClassDef orchestration** - `e19126c2` (refactor)

_No separate plan-metadata commit was made: per this plan's own protocol, STATE.md/ROADMAP.md/
REQUIREMENTS.md are not touched by this plan (only 116-06 does)._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` - added one import
  (`dev.kettle.model.scala3.Scala3Annotation`), replaced the inlined constructor-overload synthesis,
  secondary-constructor diagnostic loop, and sealed-annotation computation inside `mapClassDef` with
  three call sites, and added the three new top-level private helpers (plus the `SealedAnnotations`
  data class) directly after `mapCtorParams()`'s closing brace, in call order.

## Decisions Made

- `synthesizeCtorDefaultOverloads`'s parameter is named `mappedCtorParams`, exactly as the plan's
  `<interfaces>` block specified, to avoid the hazard the plan called out: inside a `KClassDecl`
  extension a bare `nested` parameter name would not collide (that hazard is about the OTHER parameter),
  but a bare `mappedCtorParams`-shaped name was deliberately NOT reused for the `nested: Boolean`
  parameter, keeping `nested` as the real boolean while the renamed constructor-params parameter avoids
  any ambiguity with `KClassDecl.nested: List<KClassDecl>`.
- `computeSealedAnnotations` returns `SealedAnnotations(emitSealed, annotations)` per the plan's
  pre-decided option (b), threading both historical reads of `emitSealed` through one result object
  rather than recomputing or re-exposing a bare boolean.
- `childAnnotations(sealedSubclasses)`'s call site moved earlier (from the last constructor argument to
  inside the helper, before the `kind` `when`), confirmed safe because `childAnnotations` takes no
  `mapper`/context parameter and everything evaluated between the old and new positions is pure, per the
  plan's explicit Pitfall 1 call-out.

## Verification

- `./gradlew :kettle-mapper:compileKotlin --rerun` - `BUILD SUCCESSFUL` after both tasks, zero new `w:`
  lines for `ClassDefMapping.kt` (`comm -13` between the before/after warning snapshots was empty; the
  before snapshot itself was already empty).
- `./gradlew :kettle-mapper:test --rerun` - `BUILD SUCCESSFUL` after both tasks and again as a final
  confirmation.
- Summed JUnit XML totals after both tasks: 35 test files, **tests=438, failures=0, errors=0,
  skipped=0** -- identical to 116-02's end state. Tripwire classes confirmed individually from their own
  XML: `ConstructorDefaultMappingTest` (9/9), `DefaultArgumentMappingTest` (24/24), `SealedMappingTest`
  (15/15), `NestedClassMappingTest` (9/9), `NestedObjectSealedChildTest` (8/8) -- all green.
- `git diff --name-only a7ddc7db..HEAD` == `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt`
  only, confirmed after both commits.
- All acceptance-criteria greps for both tasks passed, including the Task 2 verify command's helper-count
  grep, which printed `6` for the six named `private fun KClassDecl.*(` declarations
  (`validateValueClassShape`, `mapParentsAndInterfaces`, `mapCtorParams`, `synthesizeCtorDefaultOverloads`,
  `diagnoseSecondaryConstructors`, `computeSealedAnnotations`).

## Deviations from Plan

One line-length deviation, disclosed because it affects the project's usual 120-column convention
(`.editorconfig`, unenforced by any Gradle lint task in this repo): `synthesizeCtorDefaultOverloads`'s
one-line signature is 129 columns --

```
private fun KClassDecl.synthesizeCtorDefaultOverloads(mappedCtorParams: List<Scala3Param>, nested: Boolean): List<Scala3DefDef> {
```

The plan's own Task 1 acceptance criteria grep for this exact string with `grep -cF` (expecting count
`1`), which only matches the unwrapped, single-line form. Wrapping the parameter list across lines (as
the project's column-length convention would otherwise call for) would make that specific acceptance
check fail. Since no Gradle task in this repo enforces the 120-column limit (confirmed: no ktlint or
detekt plugin wired into any `*.gradle.kts`), the single-line form was kept to satisfy the plan's literal,
mechanical acceptance criteria. No other line in the file exceeds 120 columns.

No other deviations. The plan's stated "Before is 253 lines" estimate for `mapClassDef` did not match the
212 lines actually measured at this plan's own `PLAN03_START` commit; see Accomplishments for the
measured figures used instead.

## Issues Encountered

None.

## Next Phase Readiness

All 6 REFACTOR-02 helpers (`validateValueClassShape`, `mapParentsAndInterfaces`, `mapCtorParams`,
`synthesizeCtorDefaultOverloads`, `diagnoseSecondaryConstructors`, `computeSealedAnnotations`) now exist
as private top-level functions, called from `mapClassDef` in their original order, with `mapClassDef`
itself reduced from its original size to a 112-line orchestrator. `kettle-mapper`'s suite is unchanged at
438/438 green. Plans 116-04 and 116-05 can proceed with the remaining `mapTopLevelClass` helper groups
(`emittableNestedDecls`, `sealedChildObjects`, `buildCompanionObjectDef`) and the companion-dedup work
that builds on this file's now-fully-decomposed `mapClassDef`.

---
*Phase: 116-classdefmapping-kt-decomposition-companion-dedup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-03-SUMMARY.md
- FOUND: bd9f1451 (Task 1 commit)
- FOUND: e19126c2 (Task 2 commit)
