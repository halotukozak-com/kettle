---
phase: 05-sealed-hierarchies
plan: 02
subsystem: compiler-frontend
tags: [kotlin-ir, sealed-classes, kettle-model, kettle-compiler-plugin, fir2ir]

# Dependency graph
requires:
  - phase: 04-data-classes-enums
    provides: primaryConstructorParams extraction (needed by sealed subtypes, most of which are data classes)
provides:
  - "KSealedSubclass + KClassDecl.isSealed / KClassDecl.sealedSubclasses in kettle-model, validated additive fields"
  - "IrModuleExtractor reads irClass.modality == Modality.SEALED and irClass.sealedSubclasses directly, no hand-built discovery pass"
  - "Real multi-file kotlinc proof that Kotlin's own whole-module sealed-subclass analysis is complete and order-independent"
affects: [05-04-mapper-sealed-mapping, 05-06-sealed-tasty-acceptance]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Read Kotlin's own FirSealedClassInheritorsProcessor output (IrClass.sealedSubclasses) instead of rebuilding a whole-module discovery pass -- Don't Hand-Roll"

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt

key-decisions:
  - "IrClass.sealedSubclasses was found COMPLETE for the multi-file fixture on the FIRST run -- no retries, no unexpected ordering, no extra opt-in beyond the one already documented in the plan (UnsafeDuringIrConstructionAPI on IrClassSymbol.owner, same pattern as isInterfaceType). Zero deviation from 05-RESEARCH.md Pattern 1."
  - "A Kotlin sealed class now extracts with isAbstract = true (irClass.modality == Modality.SEALED added to the existing ABSTRACT/INTERFACE disjunction) -- a sealed class cannot be instantiated, matching its future sealed abstract class Scala 3 counterpart."
  - "SEALED-01/02/03 deliberately left [ ] Pending in REQUIREMENTS.md per this plan's own success_criteria -- this plan produces no TASTY and no Scala 3 shape; only 05-06 may tick those boxes. requirements mark-complete was deliberately NOT run for SEALED-02 despite it appearing in this plan's frontmatter requirements field."

# Metrics
duration: 30min
completed: 2026-08-25
---

# Phase 5 Plan 2: Sealed Hierarchy Model + IR Extraction Summary

**KClassDecl now carries a validated, direct-children-only sealed-hierarchy description populated straight from `IrClass.sealedSubclasses`, proven complete and order-independent by a real multi-file kotlinc compilation on the first run.**

## Performance

- **Duration:** ~30min
- **Completed:** 2026-08-25
- **Tasks:** 2/2 completed
- **Files modified:** 4

## Accomplishments
- `KSealedSubclass` (type, isObject, isTopLevel) and `KClassDecl.isSealed` / `KClassDecl.sealedSubclasses` landed in `kettle-model` as pure additive, validated fields — zero impact on any existing Phase 3/4 construction site, `:kettle-model:checkModelPurity` stays green.
- `IrModuleExtractor` reads `irClass.modality == Modality.SEALED` and `irClass.sealedSubclasses` directly inside `extractClass` — no second analysis pass, trusting Kotlin's own K2 frontend (`FirSealedClassInheritorsProcessor`) whole-module result.
- A real 3-file kotlinc compilation (`Shape.kt` / `Circle.kt` / `Square.kt`, each subclass in its own file) proves subclass discovery is complete regardless of visit order — including a variant with the sealed root passed LAST in the vararg.
- A two-level hierarchy (`Nested` -> `NestedChild` -> `NestedLeaf`, plus `OtherChild` directly under `Nested`) proves direct-children-only scoping: `NestedLeaf` never leaks into `Nested.sealedSubclasses`.
- `isObject` / `isTopLevel` both proven against real IR: an `object` subclass reports `isObject = true`, a subclass nested inside its own sealed parent's body reports `isTopLevel = false`.
- A Kotlin `sealed class` now extracts with `isAbstract = true`, matching `abstract class` and interface handling.

## Task Commits

Each task was committed atomically, following strict TDD (RED confirmed before GREEN):

1. **Task 1: Model sealed hierarchies in KotlinDecls** - `b6f54b3` (feat)
2. **Task 2: Read sealedness and subclasses out of real Kotlin IR, and prove multi-file completeness** - `11e70e4` (test)

_Note: Task 2's commit type is `test` because its own action is dominated by the multi-file proof tests; the extractor production change is included in the same commit per the task's atomic scope._

## Files Created/Modified
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - Added `KSealedSubclass` data class and `KClassDecl.isSealed`/`sealedSubclasses` fields with 3 new invariants (sealed only on CLASS/INTERFACE, no children without sealedness, no duplicate subclasses)
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt` - 8 new tests under `// --- Phase 5 (05-02): sealed hierarchies ---`
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - `extractClass` reads `Modality.SEALED` + `IrClass.sealedSubclasses`; new `IrClassSymbol.toKSealedSubclass()` helper (`@OptIn(UnsafeDuringIrConstructionAPI::class)`); `isAbstract` extended to include `Modality.SEALED`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` - 7 new tests under `// --- Phase 5 (05-02): sealed hierarchies ---`, all driven through real multi-file `KettleCompilation.compile()`

## Decisions Made
- `IrClass.sealedSubclasses` was found complete for the multi-file fixture on the first run — no deviation from 05-RESEARCH.md Pattern 1 needed to be recorded (see key-decisions above for full detail).
- SEALED-01/02/03 deliberately left `[ ]` Pending in REQUIREMENTS.md; `requirements mark-complete` was not invoked for this plan despite SEALED-02 appearing in its frontmatter, per the plan's own explicit `<success_criteria>` instruction that only 05-06 may close these requirements.

## Deviations from Plan

None — plan executed exactly as written. `IrClass.sealedSubclasses` behaved exactly as 05-RESEARCH.md predicted: complete across files, direct-children-only at every nesting level, order-independent, with the single documented `UnsafeDuringIrConstructionAPI` opt-in and no other surprises.

### Environmental note (not a plan deviation)

This plan ran in Wave 1 parallel with 05-01, which also runs tests against the shared `kettle-tasty-emitter` module. Two concurrent `./gradlew` invocations against that module raced on `kettle-tasty-emitter/build/test-results/test/binary/in-progress-results-generic.bin`, causing transient `NoSuchFileException` build failures unrelated to any test content. Resolved by waiting for the concurrent daemon to go idle and clearing the stale `build/test-results` directory before retrying; `:kettle-tasty-emitter:test` then passed FROM-CACHE (confirming this plan touched none of that module's files). No production or test code was changed to work around this — it was purely a build-tool/CI race between two parallel executor sessions.

## Self-Check: PASSED

- FOUND: kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt (KSealedSubclass, isSealed, sealedSubclasses present)
- FOUND: kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt
- FOUND: kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt (toKSealedSubclass present)
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt
- FOUND commit b6f54b3 (git log)
- FOUND commit 11e70e4 (git log)
- `./gradlew :kettle-model:test :kettle-model:checkModelPurity` — BUILD SUCCESSFUL
- `./gradlew :kettle-compiler-plugin:test` (whole module, PluginRegistrarTest unedited) — BUILD SUCCESSFUL
- `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test` — BUILD SUCCESSFUL (both FROM-CACHE/UP-TO-DATE, zero downstream breakage)
- `grep -rn "sealedSubclasses" kettle-mapper/src/main` — no matches (mapper untouched, per plan scope)
- `grep -rn "class .*SealedDiscovery\|fun discoverSealed"` — no matches (no hand-built discovery pass)
