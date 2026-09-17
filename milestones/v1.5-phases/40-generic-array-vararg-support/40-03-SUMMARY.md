---
phase: 40-generic-array-vararg-support
plan: 03
subsystem: extraction
tags: [kotlin-ir, kotlin-metadata, vararg, kettle-model]

requires:
  - phase: 40-generic-array-vararg-support (plan 40-01)
    provides: "the permanent varargFixture source set + VERDICT-C spike finding (PLAN B re-scope) this
      plan's tests build on for measured IR ground truth"
provides:
  - "KValueParam.varargElementType: KTypeRef? (null for every ordinary parameter) plus a derived isVararg"
  - "MetadataTypeMapper.KmValueParameter.toKotlin() populates varargElementType from the real metadata path"
  - "IrModuleExtractor.IrValueParameter.toKotlin() populates varargElementType from the real IR path"
  - "VarargIrProbeTest: measured IR ground truth for kotlin-compiler:2.4.0's varargElementType across
    string/parametrized/primitive/negative-control shapes"
affects: [40-04, 40-05, 40-06, 40-07]

tech-stack:
  added: []
  patterns:
    - "New KValueParam field appended AFTER hasDefault, defaulted false/null, so every existing 2-component
      (name, type) positional destructuring across KotlinToScala3Mapper stays untouched"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/VarargIrProbeTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataMemberExtractionTest.kt

key-decisions:
  - "IrModuleExtractor's other two KValueParam(...) construction sites (the inner-class outer-instance
    ctor parameter, the extension receiver) are left untouched -- neither is ever built from a parameter
    that can be vararg (a dispatch receiver and an extension receiver can't carry `vararg`), so this stays
    a pure fact-plumbing pass with zero behaviour change"
  - "No KModuleNormalizer.kt tolerance was needed -- the field is genuinely symmetric across both
    extraction paths (confirmed by DifferentialEquivalenceTest staying green with zero changes to that
    file), unlike Phase 38's deliberately metadata-only JVM-ABI fields"
  - "VARARG-01 deliberately NOT ticked in REQUIREMENTS.md -- this plan covers only the extraction plumbing
    (40-RESEARCH.md Pattern 1), not the downstream type-mapping/pickling/forwarder work plans 40-04..40-07
    still owe, matching this project's own multi-plan-requirement discipline"

patterns-established:
  - "A vararg parameter's varargElementType is measured (not assumed) per element-type shape: kotlin.String
    for a concrete reference type, kotlin.Pair for a parametrized type (generic arguments erased, only the
    raw classifier survives), kotlin.Int for a primitive vararg (whose own `type` is the JVM-specialized
    kotlin.IntArray, not kotlin.Array<Int>) -- all three confirmed against the real, pinned
    kotlin-compiler:2.4.0, not assumed from 40-RESEARCH.md's own HIGH-confidence claim"

requirements-completed: []

duration: 45min
completed: 2026-09-16
---

# Phase 40 Plan 03: Vararg Element-Type Extraction Plumbing Summary

**`KValueParam.varargElementType` now carries a Kotlin `vararg` parameter's real element type
(`kotlin.String`/`kotlin.Pair`/`kotlin.Int`, measured against `kotlin-compiler:2.4.0`) from both the IR
and metadata extraction frontends into `kettle-model`, with zero downstream consumption yet.**

## Performance

- **Duration:** ~45 min
- **Started:** 2026-09-16 (context load)
- **Completed:** 2026-09-16T15:46:00+02:00
- **Tasks:** 2
- **Files modified:** 4 (3 production, 1 test), 1 test file created

## Accomplishments
- `KValueParam` gained `varargElementType: KTypeRef?` (null for every ordinary parameter) plus a derived
  `isVararg` boolean, appended after `hasDefault` so `KotlinToScala3Mapper`'s three existing
  `{ (name, type) -> ... }` positional destructurings stay untouched
- Both extraction frontends populate it symmetrically: `MetadataTypeMapper.KmValueParameter.toKotlin()`
  from `KmValueParameter.varargElementType` (the real http4k derivation path), `IrModuleExtractor
  .IrValueParameter.toKotlin()` from `IrValueParameter.varargElementType` (Kettle's own
  compile/self-test path)
- `VarargIrProbeTest` measured real IR facts against the pinned `kotlin-compiler:2.4.0`, not assumed from
  40-RESEARCH.md's own claim: `echo(vararg parts: String)` → element `kotlin.String`, param `type`
  `kotlin.Array`; `echoPairs(vararg pairs: Pair<String,Int>)` → element `kotlin.Pair` (generic arguments
  erased at this layer); `echoInts(vararg ns: Int)` → element `kotlin.Int`, param `type` the
  JVM-specialized `kotlin.IntArray`; both `countArray(parts: Array<String>)` and `plain(name: String)`
  carry a null `varargElementType` (negative controls)
- `MetadataMemberExtractionTest` gained two tests mapping a directly-constructed `KmValueParameter`
  (vararg and non-vararg) through `MetadataTypeMapper.toKotlin()`, confirming the metadata path's own
  symmetric behaviour

## Task Commits

Each task was committed atomically (TDD RED then GREEN):

1. **Task 1: RED — measured IR ground truth + metadata extraction expectations** - `b926564b` (test)
2. **Task 2: GREEN — add KValueParam.varargElementType and populate it from both frontends** - `9e04e3b3` (feat)

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/VarargIrProbeTest.kt` - measures real IR
  `varargElementType` facts (mirrors `ContextParameterIrProbeTest`'s capture-and-freeze template) and
  drives the real `IrModuleExtractor` pipeline through `KettleCompilation.compile`
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataMemberExtractionTest.kt` - two new
  tests for the metadata-path mapping of a vararg vs. non-vararg `KmValueParameter`
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - `KValueParam
  .varargElementType`/`.isVararg`
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` -
  `KmValueParameter.toKotlin()` populates the new field
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` -
  `IrValueParameter.toKotlin()` populates the new field

## Decisions Made
- The field is appended, not inserted, to `KValueParam` — every existing positional destructuring site in
  `KotlinToScala3Mapper` (`{ (name, type) -> ... }`, three call sites) only reads `component1`/`component2`
  and is unaffected
- `IrModuleExtractor`'s other two `KValueParam(...)` construction sites (the inner-class
  outer-instance constructor parameter at ~258, the extension receiver at ~391) were deliberately left
  unchanged — neither is ever built from a parameter that Kotlin permits to be `vararg`
- No `KModuleNormalizer.kt` tolerance entry was added — `DifferentialEquivalenceTest` (the IR-vs-metadata
  structural-equality harness) stayed green with zero changes to that file, confirming the new field really
  is symmetric across both extraction paths, unlike Phase 38's deliberately metadata-only JVM-ABI fields

## Deviations from Plan

None — plan executed exactly as written. All measured IR facts (element types for `echo`/`echoPairs`/
`echoInts`, and both negative controls) matched 40-RESEARCH.md's own HIGH-confidence Pattern 1 claim
exactly; no divergence to document.

## Issues Encountered

Three of my own Gradle test invocations for the plan's `<verify>` step collided with each other (I
accidentally launched overlapping `./gradlew :kettle-model:test :kettle-metadata-frontend:test
:kettle-compiler-plugin:test` runs while waiting on a slow background command), producing infra-level
failures (`java.io.EOFException`, then `java.nio.file.NoSuchFileException` on the shared
`test-results/.../binary` files) at the very end of the `kettle-compiler-plugin:test` task — every
individual test, including all six `VarargIrProbeTest` cases, had already reported PASSED in each
overlapping run before the collision. A clean, solo re-run (`--rerun-tasks`) confirmed `BUILD SUCCESSFUL`
with zero failures across `kettle-model`, `kettle-metadata-frontend`, and `kettle-compiler-plugin`
(cross-checked directly against the JUnit XML reports: `failures="0" errors="0"` everywhere, including
`DifferentialEquivalenceTest` and `MetadataMemberExtractionTest tests="8"`). Not a real test regression —
an artifact of my own concurrent invocations, not the code under test.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `KValueParam.varargElementType`/`.isVararg` is now available in `kettle-model` for plan 40-04 (mapper/
  pickler consumption per PLAN B, the forwarder-side `Seq -> Array[T]` conversion 40-01's spike findings
  recommend) to build on
- `kettle-mapper`/`kettle-tasty-emitter` remain completely untouched (confirmed by an empty
  `git diff --name-only -- kettle-mapper/src/main kettle-tasty-emitter/src/main` and a repo-wide
  `grep -rn "varargElementType" kettle-mapper/src kettle-tasty-emitter/src` returning nothing) — no
  behaviour change anywhere downstream yet
- VARARG-01 stays Pending in REQUIREMENTS.md; this plan is one of several (40-02..40-07) needed before it
  can be ticked

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

All created/modified files confirmed present on disk; both task commits (`b926564b`, `9e04e3b3`) confirmed
present in `git log`.
