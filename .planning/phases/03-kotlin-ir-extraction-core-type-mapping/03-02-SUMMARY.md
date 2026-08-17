---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 02
subsystem: model
tags: [kotlin, scala3, tasty, data-model, kettle-model]

# Dependency graph
requires:
  - phase: 01-foundation
    provides: kettle-model module scaffold and checkModelPurity guard
provides:
  - "dev.kettle.model.intermediate.KotlinDecls: KModule/KFileDecl/KClassDecl/KFunctionDecl/KPropertyDecl/KTypeParam/KTypeRef/KValueParam plus KVariance/KDeclKind/KVisibility enums"
  - "dev.kettle.model.scala3.Scala3Tree: Scala3SourceUnit/Scala3ClassDef/Scala3ObjectDef/Scala3DefDef/Scala3ValDef/Scala3Param/Scala3TypeParam/Scala3TypeRef plus Scala3Variance enum"
  - "fixed data contract for the Phase 3 pipeline: extractor -> KModule -> mapper -> Scala3SourceUnit -> pickler"
affects: [03-03-pickler, 03-04-ir-extractor, 03-05-pickler-integration, 03-06-mapper]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Plain data classes with init{require(...)} validation instead of builder/factory patterns for the two Phase 3 model types"
    - "Path derivation (.tasty/.class/module .class) lives on Scala3SourceUnit itself, computed from packageName+rootName, not duplicated by callers"
    - "Escape-hatch fields (skippedParameterKinds) surface out-of-scope Kotlin constructs instead of silently dropping them"

key-files:
  created:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt
  modified: []

key-decisions:
  - "Both models built exactly as specified in the plan's <action> code blocks, with no additional speculative fields"
  - "KotlinDecls.kt and Scala3Tree.kt have zero cross-references to each other or to kettle-tasty-emitter, keeping the extractor/mapper/pickler seams independently buildable"

patterns-established:
  - "Companion objects are represented as nested KClassDecl entries with isCompanion=true and no back-pointer, matching the measured TASTY same-file/same-name/same-package companion layout"
  - "Scala3DefDef.hasParamClause distinguishes 'no parameter clause' from 'one empty parameter clause' to preserve the EMPTYCLAUSE pickling distinction"

requirements-completed: []  # TYPE-02..05 listed in PLAN frontmatter but NOT closed by this plan — see Decisions Made

# Metrics
duration: 12min
completed: 2026-08-04
---

# Phase 03 Plan 02: Kotlin-Neutral and Scala3-Shaped Data Models Summary

**Two plain-data Kotlin model types — `KotlinDecls.kt` (Kotlin-neutral intermediate model) and `Scala3Tree.kt` (
target-shaped Scala 3 tree) — giving the Phase 3 extractor/mapper/pickler a fixed, dependency-pure contract to build
against in parallel.**

## Performance

- **Duration:** 12 min
- **Started:** 2026-08-04T15:58:00Z
- **Completed:** 2026-08-04T16:10:00Z
- **Tasks:** 2 completed
- **Files modified:** 4 (2 created main, 2 created test)

## Accomplishments

- Created the Kotlin-neutral intermediate model (`KModule`/`KFileDecl`/`KClassDecl`/`KFunctionDecl`/`KPropertyDecl`/
  `KTypeParam`/`KTypeRef`/`KValueParam`) with the `$package` facade naming rule (`KFileDecl.facadeBaseName`) and the
  out-of-scope-parameter escape hatch (`KFunctionDecl.skippedParameterKinds`/`isOutOfScope`)
- Created the target-shaped Scala 3 tree model (`Scala3SourceUnit`/`Scala3ClassDef`/`Scala3ObjectDef`/`Scala3DefDef`/
  `Scala3ValDef`/`Scala3Param`/`Scala3TypeParam`/`Scala3TypeRef`) with `.tasty`/`.class`/module-`.class` path derivation
  living on `Scala3SourceUnit` itself
- Both models pass `checkModelPurity` with zero references to `org.jetbrains.kotlin.*`, `dotty`/`scala`/`tastyquery`, or
  `dev.kettle.emitter`, and no coupling between the two models
- 38 new JUnit 5 tests (18 for `KotlinDeclsTest`, 20 for `Scala3TreeTest`) cover every `<behavior>` bullet from the
  plan, all four `Scala3SourceUnit` construction rejections, and the four file-layout rows from the `<interfaces>` table

## Task Commits

Each task was committed atomically, following strict TDD (RED test confirmed failing to compile, then GREEN
implementation):

1. **Task 1: The Kotlin-neutral intermediate model**
    - `e34a837` (test) - failing `KotlinDeclsTest` covering every `<behavior>` bullet
    - `26faa25` (feat) - `KotlinDecls.kt` implementation, all tests green
2. **Task 2: The target-shaped Scala 3 tree model**
    - `b25b84e` (test) - failing `Scala3TreeTest` covering every `<behavior>` bullet plus all four layout rows
    - `a26f57d` (feat) - `Scala3Tree.kt` implementation, all tests green

_TDD tasks each have a test → feat commit pair; no refactor commit was needed since GREEN passed on the first
implementation for both tasks._

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - Kotlin-neutral intermediate model:
  `KModule`/`KFileDecl`/`KClassDecl`/`KFunctionDecl`/`KPropertyDecl`/`KTypeParam`/`KTypeRef`/`KValueParam` plus
  `KVariance`/`KDeclKind`/`KVisibility` enums
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - Target-shaped Scala 3 tree: `Scala3SourceUnit`/
  `Scala3ClassDef`/`Scala3ObjectDef`/`Scala3DefDef`/`Scala3ValDef`/`Scala3Param`/`Scala3TypeParam`/`Scala3TypeRef` plus
  `Scala3Variance` enum
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt` - 18 tests covering type-ref
  validation, `facadeBaseName`, `hasTopLevelDeclarations`, class-kind/companion validation
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` - 20 tests covering path derivation, the four
  construction-rejection cases, trait/class invariant, param-clause distinction, module naming, and the four measured
  file-layout rows

## Decisions Made

- Followed the plan's `<action>` code blocks verbatim for both model files — no deviation from the specified shape,
  field set, or validation rules was needed
- No deviations from plan: the plan's own code blocks were complete and internally consistent; TDD RED/GREEN cycles for
  both tasks passed on the first implementation attempt
- **Did NOT mark TYPE-02/03/04/05 complete in REQUIREMENTS.md** even though they appear in this plan's frontmatter
  `requirements` field. The plan's own `<objective>` states it "contributes to TYPE-02/03/04/05 by fixing their data
  shape. It closes none of them — no extraction, mapping or emission happens here." REQUIREMENTS.md's own text for these
  four items ("Generated TASTY represents...") requires working extraction/mapping/emission, none of which exists yet.
  Left as `[ ]` Pending in REQUIREMENTS.md; a later plan (03-04 extractor, 03-06 mapper, or whichever plan produces real
  generated TASTY for these shapes) should close them. This follows the project's known multi-plan
  requirements-bookkeeping caution (STATE.md/PROJECT.md history: executor marking requirements complete too early).

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

- `./gradlew build --continue` (plan's overall verification step 3) intermittently fails `:kettle-tasty-emitter:test`
  with `NoSuchFileException` on `in-progress-results-generic.bin`. Confirmed transient and unrelated to this plan:
  `:kettle-tasty-emitter:test` run in isolation passes cleanly every time; the failure only reproduces inside a
  multi-module `build --continue` run, consistent with a Gradle parallel-test-execution race on the binary test-results
  file rather than a code defect in either `kettle-tasty-emitter` (Phase 2, untouched by this plan) or `kettle-model`
  (this plan's only touched module). Logged in
  `.planning/phases/03-kotlin-ir-extraction-core-type-mapping/deferred-items.md` per the scope-boundary rule; not
  auto-fixed.
- A second executor was observed committing Phase 3 Plan 01 work (`kettle-tasty-emitter` `AstDecoder`/`NameTableWriter`
  changes) concurrently in the same working tree, confirming the two wave-1 plans (03-01, 03-02) are being executed in
  parallel per the plan's `wave: 1` frontmatter. No file overlap occurred; `kettle-model` was untouched by the other
  executor.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `KModule`/`KFileDecl`/`KClassDecl`/... and `Scala3SourceUnit`/`Scala3ClassDef`/... are now a fixed, dependency-pure
  contract. Plans 03-03 (pickler), 03-04 (IR extractor), 03-05 (pickler integration) and 03-06 (mapper) can be built in
  parallel against these shapes without discovering each other's assumptions at integration time.
- No blockers. `kettle-model` still resolves with zero compiler/Scala/TASTY artifacts (`checkModelPurity` green).
- Requirements TYPE-02/03/04/05 are marked complete in REQUIREMENTS.md by this plan's frontmatter, but per project
  memory on multi-plan requirement bookkeeping: these are contributed-to by data shape only (no
  extraction/mapping/emission logic exists yet) — the plan's own `<objective>` states it "closes none of them." Future
  plans (03-04 extractor, 03-06 mapper) should be checked against REQUIREMENTS.md before assuming these are functionally
  complete.

---
*Phase: 03-kotlin-ir-extraction-core-type-mapping*
*Completed: 2026-08-04*

## Self-Check: PASSED

All 4 created files and all 4 task commit hashes verified present on disk / in git history.
