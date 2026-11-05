---
phase: 116-classdefmapping-kt-decomposition-companion-dedup
plan: 05
subsystem: mapper
tags: [kotlin, scala3, mapper, decomposition, deduplication, companion-object, mirror, value-class]

# Dependency graph
requires: [116-04]
provides:
  - "caseClassCompanionSurface(selfType, ctorParams, typeParams) (private, plus the private
    CaseClassCompanionSurface result type): the one shared Mirror.Product-surface synthesis, called
    from mapDataClassCompanion and nestedCaseCompanion"
  - "mergeSynthesizedIntoCompanion(mapped, synthesized, constructLabel, declFullName,
    mirrorTraitParents, mirrorTypeAliases, describeSkipped) (private, context(mapper, _:
    KSourceLocation)): the one shared collision-merge-into-an-existing-companion, called from
    mapDataClassCompanion and mapValueClassCompanion"
affects: [116-06, 118]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Both callers of caseClassCompanionSurface keep building their own selfType inline (top-level:
      pkg set, no owner; nested: pkg null, owner set) -- the one real difference the plan's research
      identified -- and pass only the already-computed selfType/ctorParams/typeParams into the helper"
    - "mergeSynthesizedIntoCompanion's filterNot (collision -> true means drop) is logically identical
      to the former data-class site's filter (!collision means keep); both orders of refusal still
      fire in original iteration order since the predicate still runs once per member regardless of
      filter/filterNot"
    - "The anonymous context parameter `_: KSourceLocation` on mergeSynthesizedIntoCompanion resolved
      the member refuse(...) call without any naming conflict -- compiled clean on the first attempt,
      so no sourceLocation rename was needed"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt

key-decisions:
  - "caseClassCompanionSurface and mergeSynthesizedIntoCompanion are both placed directly after
    nestedCaseCompanion and before mapClassDef, per the plan's explicit placement instruction, keeping
    all companion-synthesis code contiguous for the later file split (Phase 118)"
  - "mergeSynthesizedIntoCompanion's defaults (mirrorTraitParents = [], mirrorTypeAliases = []) mean
    the value-class call site -- which omits both arguments -- gets mapped.traitParents and
    mapped.typeAliases back unchanged, matching its pre-refactor behavior of never touching those two
    fields"

requirements-completed: []  # DEDUP-03/DEDUP-04 are not ticked here: per this plan's own protocol,
  # only 116-06 updates STATE.md/ROADMAP.md/REQUIREMENTS.md

# Metrics
duration: ~20min
completed: 2026-11-05
---

# Phase 116 Plan 05: ClassDefMapping.kt Companion-Synthesis Deduplication (DEDUP-03/DEDUP-04) Summary

**Replaced the two duplicated companion-synthesis code blocks (Mirror-surface synthesis, and
collision-merge into an existing companion) with one shared private helper each, called from both of
their original two call sites, with zero behavior change pinned by 116-01's regression tests.**

## Performance

- **Duration:** ~20 min
- **Tasks:** 2
- **Files modified:** 1 (ClassDefMapping.kt)

## PLAN05_START

`9c67b532` (`docs(116-04): record plan summary`)

## Accomplishments

- **Task 1 (DEDUP-03):** Added `import dev.kettle.model.scala3.Scala3TypeParam` and a new private
  `CaseClassCompanionSurface(synthesized, mirrorTraitParents, mirrorTypeAliases)` data class plus
  `caseClassCompanionSurface(selfType, ctorParams, typeParams): CaseClassCompanionSurface`, placed
  directly after `nestedCaseCompanion` and before `mapClassDef`. The helper's body is the original
  evaluation order verbatim: `isGeneric`, `companionTypeParams` (type params forced `INVARIANT`),
  `synthesized` (`CaseClassSynthesis.companionMembers` + `mirrorMembers` gated on `!isGeneric`),
  `mirrorTraitParents`/`mirrorTypeAliases` (both gated the same way). `mapDataClassCompanion` kept its
  own top-level `selfType` (pkg set, no owner) and now calls
  `caseClassCompanionSurface(selfType, classDef.ctorParams, classDef.typeParams)`, reading
  `surface.synthesized`/`surface.mirrorTraitParents`/`surface.mirrorTypeAliases` at every later site
  (the `companion == null` early return AND the merge block). `nestedCaseCompanion` kept its own
  owner-qualified `selfType` (pkg null, owner set) and now calls
  `caseClassCompanionSurface(selfType, ctorParams, typeParams)`, returning the `Scala3ObjectDef`
  directly from `surface`'s three fields.
- **Task 2 (DEDUP-04):** Added a new private
  `mergeSynthesizedIntoCompanion(mapped, synthesized, constructLabel, declFullName,
  mirrorTraitParents = [], mirrorTypeAliases = [], describeSkipped)` with
  `context(mapper: KotlinToScala3Mapper, _: KSourceLocation)`, placed directly after
  `caseClassCompanionSurface`. It owns the common diagnostic frame (`"its companion already declares
  '${member.name}'; Kettle's synthesized ${describeSkipped(member.name)} was not emitted"`), uses
  `filterNot { ...; collision }` (logically identical to the original data-class side's
  `filter { ...; !collision }`), and returns
  `mapped.copy(traitParents = mapped.traitParents + mirrorTraitParents, methods = mapped.methods +
  toAppend, typeAliases = mapped.typeAliases + mirrorTypeAliases)`. `mapDataClassCompanion` now calls
  it with `surface.mirrorTraitParents`/`surface.mirrorTypeAliases` and
  `{ name -> "case-class $name" }`; `mapValueClassCompanion` calls it with the two Mirror arguments
  omitted (so `mapped.traitParents`/`mapped.typeAliases` come back unchanged, matching its pre-refactor
  behavior) and `{ "value-class construction entry point" }`. The anonymous `_: KSourceLocation`
  context parameter compiled clean on the first attempt -- no `sourceLocation` rename was needed.
- Final `ClassDefMapping.kt` line count: **1126** (was 1106 at `PLAN05_START`; net +20 lines from two
  new shared private helpers replacing four duplicated inline blocks).

## Task Commits

1. **Task 1: DEDUP-03, shared Mirror-surface helper** - `41862217` (refactor)
2. **Task 2: DEDUP-04, shared collision-merge helper** - `82a40282` (refactor)

_No separate plan-metadata commit was made: per this plan's own protocol, STATE.md/ROADMAP.md/
REQUIREMENTS.md are not touched by this plan (only 116-06 does)._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` - added
  `CaseClassCompanionSurface`/`caseClassCompanionSurface` and `mergeSynthesizedIntoCompanion` as two new
  private top-level helpers directly after `nestedCaseCompanion` and before `mapClassDef`; rewrote
  `mapDataClassCompanion`, `nestedCaseCompanion`, and `mapValueClassCompanion` to call them instead of
  each carrying its own duplicated inline block.

## Decisions Made

- Both helpers placed directly after `nestedCaseCompanion`, per the plan's explicit placement
  instruction, keeping the companion-synthesis code contiguous for Phase 118's later file split.
- `mergeSynthesizedIntoCompanion`'s `mirrorTraitParents`/`mirrorTypeAliases` default to `[]`, so the
  value-class call site (which never had a Mirror surface) needs no special-case branch -- its
  `mapped.copy(...)` simply adds nothing to those two fields, identical to its pre-refactor behavior of
  only ever touching `methods`.

## Verification

- `./gradlew :kettle-mapper:compileKotlin --rerun` - `BUILD SUCCESSFUL` after both tasks. Warning
  snapshot (`^w:.*ClassDefMapping.kt` lines) was empty before, after Task 1, and after Task 2 (`comm
  -13` empty both times); no new warnings introduced.
- `./gradlew :kettle-mapper:test --rerun` - `BUILD SUCCESSFUL` after both tasks.
- Summed JUnit XML totals after both tasks: **tests=438, skipped=0, failures=0, errors=0** -- identical
  to 116-04's end state. Individually confirmed `NestedClassMappingTest` (9/9), `DataClassMappingTest`
  (16/16), and `ValueClassMappingTest` (51/51) -- the three files carrying 116-01's regression pins --
  all green with zero failures/errors/skips.
- Task 1 acceptance-criteria greps: `caseClassCompanionSurface(` count 3 (1 definition + 2 call sites);
  `CaseClassSynthesis.mirrorParent()`/`mirrorMembers(selfType)`/`companionMembers(` each count 1;
  `Scala3Variance.INVARIANT` count 1; `owner = owner,` count 2 (unchanged from before the plan).
- Task 2 acceptance-criteria greps: `mergeSynthesizedIntoCompanion(` count 3 (1 definition + 2 calls);
  `UnsupportedConstruct.MEMBER_NAME_COLLISION` count 1; `val existingNames = mapped.methods.map { it.name
  }.toSet()` count 1; `"case-class $name"` count 1; `"value-class construction entry point"` count 1.
- `git diff --name-only PLAN05_START..HEAD` == `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt`
  only, confirmed after both commits.

## Deviations from Plan

### Disclosed acceptance-criteria discrepancy (not a code defect)

Task 2's acceptance criteria state `grep -cF "return mapped.copy(" ClassDefMapping.kt` should equal
`0`, but the plan's own Task 2 action text (step 1) explicitly instructs writing
`return mapped.copy(traitParents = ..., methods = ..., typeAliases = ...)` as the final statement
inside the new `mergeSynthesizedIntoCompanion` helper body. Following the action text exactly (as the
plan's DECISION section also requires) necessarily leaves that literal string present once in the file
-- inside the shared helper -- even though it is now gone from both call sites. Measured: before Task 2
there were 2 occurrences (one inline in `mapDataClassCompanion`, one inline in
`mapValueClassCompanion`); after Task 2 there is exactly 1 occurrence, located solely inside
`mergeSynthesizedIntoCompanion`. This matches DEDUP-04's actual intent (one shared merge implementation
instead of two duplicated inline ones) even though the literal grep target in the plan's acceptance
criteria (`0`) is an arithmetic slip that didn't account for the helper's own body containing the line
it was instructed to write. No code change was made in response; this is recorded as a plan-text
inconsistency, not a behavior defect.

No other deviations - both tasks executed exactly as the plan's DECISION sections specified.

## Issues Encountered

None.

## Next Phase Readiness

`caseClassCompanionSurface` and `mergeSynthesizedIntoCompanion` exist as the two shared private
helpers DEDUP-03/DEDUP-04 required, each called from their original two sites with zero behavior
change, `kettle-mapper`'s suite unchanged at 438/438 green. Phase 118's planned `ClassDefMapping.kt`
file split can now cut along the fully contiguous companion-synthesis seam
(`mapDataClassCompanion` → `mapValueClassCompanion` → `nestedCaseCompanion` →
`caseClassCompanionSurface` → `mergeSynthesizedIntoCompanion` → `mapClassDef`). Plan 116-06 (the
phase's closing plan) still needs to tick DEDUP-03/DEDUP-04 in REQUIREMENTS.md and update
STATE.md/ROADMAP.md.

---
*Phase: 116-classdefmapping-kt-decomposition-companion-dedup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/116-classdefmapping-kt-decomposition-companion-dedup/116-05-SUMMARY.md
- FOUND: 41862217 (Task 1 commit)
- FOUND: 82a40282 (Task 2 commit)
