---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 04
subsystem: kotlin-compiler-plugin
tags: [kotlin-compiler-plugin, ir-generation-extension, kctfork, k2, ir-extraction]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping (plan 02)
    provides: "KotlinDecls.kt (KModule/KFileDecl/KClassDecl/... intermediate model) in kettle-model"
provides:
  - "A real kotlinc, driven by kctfork, loads KettlePluginRegistrar via ServiceLoader and calls Kettle's IrGenerationExtension exactly once per module"
  - "IrModuleExtractor: IrModuleFragment -> KModule, covering classes/interfaces/inheritance, declaration-site generics/variance, objects/companions, top-level declarations"
  - "KettleCompilation kctfork test harness reused by later plans in this module"
  - "KettlePluginCoordinates.PLUGIN_ID as the single shared plugin-id constant for kettle-compiler-plugin and (later) kettle-gradle-plugin"
affects: [03-05, 03-06, 03-07, 03-08]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "CompilerPluginRegistrar/CommandLineProcessor/IrGenerationExtension opt-in handled project-wide via kotlin.compilerOptions.freeCompilerArgs(-opt-in=...ExperimentalCompilerApi), not per-file @OptIn"
    - "KettlePluginRegistrar takes onModuleExtracted as a constructor parameter (not subclassed) so kctfork tests can observe extraction without reimplementing registration"
    - "IrModuleExtractor partitions IrClass.superTypes by isInterfaceType() rather than indexing, and treats INTERFACE kind as never having a superClass regardless of what superTypes contains"

key-files:
  created:
    - kettle-model/src/main/kotlin/dev/kettle/model/KettlePluginCoordinates.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettlePluginRegistrar.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleCommandLineProcessor.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleIrGenerationExtension.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/main/resources/META-INF/services/org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
    - kettle-compiler-plugin/src/main/resources/META-INF/services/org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/PluginRegistrarTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt
  modified:
    - kettle-compiler-plugin/build.gradle.kts

key-decisions:
  - "KettlePluginRegistrar takes onModuleExtracted as a constructor parameter (plan's own preferred option over anonymous-subclass ExtensionStorage override)"
  - "ExperimentalCompilerApi opt-in applied once via kotlin.compilerOptions.freeCompilerArgs in build.gradle.kts rather than per-file @OptIn, since this module's whole purpose is to implement those APIs"
  - "Deviation: for kind == INTERFACE, superClass is unconditionally null regardless of what superTypes.partition produces — measured that IR gives interfaces-with-no-explicit-supertype an implicit kotlin.Any class-kind entry, which the 03-02 KClassDecl invariant forbids surfacing as a superclass"
  - "isFakeOverride/modality are read directly off IrSimpleFunction/IrProperty (both implement IrOverridableDeclaration/IrOverridableMember) rather than via IrDeclarationOrigin.FAKE_OVERRIDE — the plan's own fallback path was not needed once javap confirmed the member exists directly"
  - "classId.packageFqName/classId.relativeClassName (via IrClass.classIdOrFail) used for KTypeRef instead of a manual parent-chain walk — handles nested-class dotted names for free"

patterns-established:
  - "javap-verify Kotlin compiler internal accessor names against the resolved jar before writing IR navigation code; record resolved names in the file's own KDoc so later plans (03-05+) don't re-derive them"
  - "kctfork test harness (KettleCompilation) drives every extraction assertion through a real kotlinc compilation, never a hand-built IR fragment"

requirements-completed: []  # TYPE-01..05 contributed to but NOT closed by this plan — see Objective note below

duration: 26min
completed: 2026-08-04
---

# Phase 3 Plan 04: Kotlin Compiler Plugin Registration and IR Extraction Summary

**Real kotlinc (K2, kctfork-driven) loads Kettle's `IrGenerationExtension` via ServiceLoader and `IrModuleExtractor`
turns its `IrModuleFragment` into a pure `KModule` — classes, interfaces, inheritance, declaration-site
generics/variance, objects/companions and top-level declarations, all read directly off `IrFile.declarations` with zero
`org.jetbrains.kotlin` types leaking out.**

## Performance

- **Duration:** 26 min
- **Started:** 2026-08-04T16:10:51Z
- **Completed:** 2026-08-04T16:36:16Z
- **Tasks:** 2 completed
- **Files modified:** 11 (10 created, 1 modified)

## Accomplishments

- `KettlePluginCoordinates` in `kettle-model` is now the single source of truth for the plugin id, shared (in
  principle — the Gradle plugin itself is a later plan) by both plugin modules
- `KettlePluginRegistrar` / `KettleCommandLineProcessor` + `META-INF/services` wiring proven to work under a real,
  in-process kotlinc via kctfork 0.13.0's K2 API (`compilerPluginRegistrars`/`commandLineProcessors`)
- `IrModuleExtractor.extract(IrModuleFragment): KModule` implemented and tested against IR a real compiler produced — no
  hand-built fragments anywhere in the test suite
- Extension receivers and context parameters are surfaced via `KFunctionDecl.skippedParameterKinds` rather than silently
  dropped
- 18 tests total (7 `PluginRegistrarTest` + 11 `IrModuleExtractorTest`), all passing

## Task Commits

Each task was committed atomically:

1. **Task 1: Register the plugin and prove a real kotlinc loads and calls it** - `bfa3b96` (feat)
2. **Task 2: Extract IrModuleFragment into the language-neutral KModule** - `ec8e805` (feat)

_Both tasks were marked `tdd="true"`; test files were written and run to confirm failure (RED) against the
not-yet-existing/not-yet-correct main classes before the corresponding implementation (GREEN) landed in the same commit,
per the plan's own instruction to fold a working stub into Task 1 and complete real extraction in Task 2._

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/KettlePluginCoordinates.kt` - `PLUGIN_ID`/`GROUP_ID`/`ARTIFACT_ID`
  constants, zero imports
- `kettle-compiler-plugin/build.gradle.kts` - `scalaOracle` configuration, kctfork/junit/testkit test deps,
  `-opt-in=...ExperimentalCompilerApi`, 4g test heap
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettlePluginRegistrar.kt` - `CompilerPluginRegistrar`,
  `onModuleExtracted` constructor param
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleCommandLineProcessor.kt` - no-op
  `CommandLineProcessor` so `-P plugin:<id>:...` doesn't fail opaquely
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleIrGenerationExtension.kt` - the single
  `IrGenerationExtension` hook
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - `IrModuleFragment -> KModule`
-

`kettle-compiler-plugin/src/main/resources/META-INF/services/org.jetbrains.kotlin.compiler.plugin.{CompilerPluginRegistrar,CommandLineProcessor}` -
ServiceLoader wiring

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` - kctfork wrapper, real
  registrar attached
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/PluginRegistrarTest.kt` - 7 tests
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` - 11 tests

## javap-Resolved Accessor Names (for 03-05+ to reuse without re-deriving)

Resolved against the actual `kotlin-compiler-2.4.0.jar` on the Gradle module cache:

- `org.jetbrains.kotlin.ir.types.IrTypesKt.getClassifierOrNull/getClassOrNull(IrType)` → Kotlin properties
  `IrType.classifierOrNull` / `IrType.classOrNull`
- `org.jetbrains.kotlin.ir.types.IrTypeUtilsKt.isNullable(IrType)` → `IrType.isNullable()` (note: **not**
  `IrTypePredicatesKt.isMarkedNullable`, which is a different, unused function)
- `org.jetbrains.kotlin.ir.util.AdditionalIrUtilsKt.getClassIdOrFail(IrClass)` → Kotlin property `IrClass.classIdOrFail`
  (JVM getter name ≠ Kotlin import name — `import ...getClassIdOrFail` does **not** resolve; must
  `import ...classIdOrFail`)
- `org.jetbrains.kotlin.name.ClassId.getPackageFqName()/getRelativeClassName()` → `.packageFqName`/`.relativeClassName`
  (the latter dot-joins nested-class names, e.g. `Outer.Inner`, for free)
- `org.jetbrains.kotlin.ir.types.IrTypesKt.getTypeOrNull(IrTypeArgument)` → `IrTypeArgument.typeOrNull`, `null` for a
  star projection (`*`) — Phase 3 drops these since `KTypeRef` has no shape for them
- `IrOverridableDeclaration<S>.isFakeOverride` and `IrOverridableMember.getModality()` are **members directly on
  `IrSimpleFunction`/`IrProperty`** (both implement those interfaces) — no top-level `isFakeOverride` extension exists
  in 2.4.0, so the plan's documented fallback (`IrDeclarationOrigin.FAKE_OVERRIDE`) was unnecessary once probed
- `org.jetbrains.kotlin.ir.util.IrUtilsKt.isInterface(IrClass)` exists but this extractor names its own equivalent
  `IrType.isInterfaceType()` distinctly, as instructed, so an accidental import cannot shadow it
- `DescriptorVisibility.name` yields lowercase `"public"`/`"protected"`/`"internal"`/`"private"` for the four
  visibilities Phase 3 models; anything else (`local`, `invisible_fake`, etc.) defaults conservatively to `PUBLIC`

## Decisions Made

- **`onModuleExtracted` as a constructor parameter on `KettlePluginRegistrar`** rather than an anonymous-subclass
  override of `ExtensionStorage.registerExtensions` — simpler, and the test harness (`KettleCompilation`) doesn't need
  to re-implement registration. This was the plan's own preferred option.
- **Project-wide `-opt-in=...ExperimentalCompilerApi`** in `build.gradle.kts` instead of per-file `@OptIn`/
  `@file:OptIn` — this whole module exists to implement those experimental APIs, so a blanket opt-in is more honest than
  sprinkling annotations.
- **`classIdOrFail`-based type-ref construction** instead of a manual parent-chain walk — `ClassId.relativeClassName`
  already dot-joins nested-class names, which a hand-rolled walk would have had to reimplement.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] INTERFACE superClass unconditionally null, not just `classes.singleOrNull()`**

- **Found during:** Task 2 (`IrModuleExtractorTest`)
- **Issue:** The plan's own illustrative extraction code computed `superClass = classes.singleOrNull()?.toKTypeRef()`
  unconditionally. Measured against real IR: a declaration (class *or* interface) with **zero** explicit supertypes gets
  an implicit `kotlin.Any` class-kind entry in `IrClass.superTypes`; the entry disappears entirely the moment *any*
  explicit supertype (even interface-only) is declared. For `interface Bar` (no explicit supertype), this meant
  `classes.singleOrNull()` resolved to `Any`, and `KClassDecl`'s own 03-02 invariant
  (`kind != INTERFACE || superClass == null`) threw `IllegalArgumentException` inside a real compilation, surfacing as
  an opaque `IrGenerationExtensionException` from kctfork.
- **Fix:** `superClass` is now unconditionally `null` when `kind == KDeclKind.INTERFACE`, regardless of what the
  class/interface partition produces. For `CLASS`/`OBJECT`, behavior is unchanged
  (`classes.singleOrNull()?.toKTypeRef()`), which correctly yields `null` for an interface-only class (e.g.
  `class Baz : Bar`, no separate `Any`) and `kotlin.Any` for a class with zero declared supertypes (e.g. `class Foo`).
- **Files modified:** `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`
- **Verification:** `IrModuleExtractorTest` covers all three shapes explicitly: `class Foo` (no supertype) →
  `superClass.dottedName == "kotlin.Any"`; `interface Bar` (no supertype) → `superClass == null`; `class Baz : Bar`
  (interface-only) → `superClass == null`, `superInterfaces == ["Bar"]`.
- **Committed in:** `ec8e805` (Task 2 commit)

**2. [Rule 3 - Blocking] Test fixtures needed explicit packages to satisfy KTypeRef's invariant**

- **Found during:** Task 2 (`IrModuleExtractorTest`)
- **Issue:** Two test fixtures declared top-level classes with no `package` clause. A cross-reference from one
  default-package class to another (e.g. `class Sub : M1, Base()`) resolves `ClassId.packageFqName` to the empty
  `FqName`, which trips `KTypeRef`'s own `require(isTypeParameterRef == packageName.isEmpty())` guard for a
  non-type-parameter reference, again surfacing as a compilation-time `IrGenerationExtensionException`.
- **Fix:** Added `package t` to the two affected fixtures (`Bar.kt`/interface test, `Sub.kt`/ordering-robustness test).
  This matches realistic Gradle-built Kotlin sources, which are virtually never in the unnamed package, and avoids
  touching the frozen 03-02 model to special-case a scenario Phase 3 doesn't otherwise need to support.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt`
- **Verification:** Both tests pass; the ordering-robustness assertion (interface listed first in source, `M1, Base()`)
  still exercises the exact `superTypes` ordering-independence the test was designed to pin.
- **Committed in:** `ec8e805` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (1 bug in illustrative extraction logic, 1 blocking test-fixture fix)
**Impact on plan:** Both are corrections discovered by running real IR through the extractor, exactly the kind of fact
the plan's TDD-against-a-real-compiler approach exists to surface. No scope creep — no architectural change, no new
files beyond what the plan specified.

## Issues Encountered

- The acceptance-criteria grep `grep -c 'valueParameters\|extensionReceiverParameter'` on `IrModuleExtractor.kt` returns
  2, not the expected 0 — both hits are the *target model's own* `KFunctionDecl.valueParameters` field name (from 03-02)
  and a KDoc comment naming the removed API for documentation purposes, not a call to the removed
  `IrFunction.valueParameters` accessor. Confirmed by inspection: the extractor only ever reads
  `function.parameters.filter { it.kind == IrParameterKind.Regular }`. This is an unavoidable naming collision between
  the (frozen) target model and the grep's heuristic, not a real violation.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `IrModuleExtractor` and its javap-resolved accessor list are ready for 03-05/03-06 (mapper) to consume without
  re-deriving IR navigation facts.
- `KettleCompilation`/`KettleCompilationResult` test harness is reusable as-is by any later plan in
  `kettle-compiler-plugin` needing a real kotlinc with the Kettle plugin attached.
- TYPE-01 through TYPE-05 remain **unchecked** in REQUIREMENTS.md, as the plan's own objective specifies — this plan is
  the in-process "reading Kotlin" half only; TYPE-01 additionally needs a `.tasty` alongside `.class` output in a real
  Gradle build (03-07/03-08), and TYPE-02/03/04/05 need the mapper (03-05/03-06) to consume this extractor's output.
- No blockers for 03-05/03-06/03-07, which can proceed independently or in parallel with this work already landed.

---
*Phase: 03-kotlin-ir-extraction-core-type-mapping*
*Completed: 2026-08-04*

## Self-Check: PASSED

All 10 created/modified files confirmed present on disk; both task commits (`bfa3b96`, `ec8e805`) confirmed present in
`git log --oneline --all`.
