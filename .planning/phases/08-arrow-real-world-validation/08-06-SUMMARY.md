---
phase: 08-arrow-real-world-validation
plan: 06
subsystem: mapper-and-tasty-emitter
tags: [generics, applied-types, method-type-parameters, tasty-pickler, address-patching, arrow, case-class-synthesis]

# Dependency graph
requires:
  - phase: 08-arrow-real-world-validation
    provides: "08-03's real-scalac ground truth (ArrowShapeGroundTruthTest) for signature-position applied generics and method-level DEFDEF type parameters"
  - phase: 08-arrow-real-world-validation
    provides: "08-01's vendored, pinned Arrow source fixture (ArrowSourceFixture) and the KettleCompilation/KettleEmittedClasspath real-pipeline harness"
  - phase: 08-arrow-real-world-validation
    provides: "08-05's ModuleFacadeRuntimeBacking/RuntimeBackingSpec, whose facadeForwarders() typeParams filter this plan removes"
provides:
  - "Scala3TypeMapping.toScala3/unrepresentableReason widened: ordinary applied generic types (Box<String>) map recursively, including through BUILTINS; only a genuinely higher-kinded reference (an applied type-parameter reference, unreachable from real Kotlin syntax) stays refused"
  - "KotlinToScala3Mapper.mapFunction maps a function's own type parameters via the existing mapTypeParam helper, for top-level, extension, and class/object member functions alike"
  - "Scala3TreePickler: a narrow, DEFDEF-scoped address-patching mechanism (Picked/Patch/resolvePatches, private) letting a method's own type parameter be referenced from its own receiver/parameter/return type and from another of its own type parameters' bounds -- the one shape TASTY's own grammar has no by-name encoding for"
  - "Scala3TreePickler.classParentApply threads the owning class through to typeRef, so a class extending an applied generic parent referencing its own type parameter (Arrow's own inheritance shape) pickles correctly"
  - "CaseClassSynthesis/KotlinToScala3Mapper: a GENERIC data class's synthesized companion apply/unapply now declare their own type parameters mirroring the class's; the Mirror.Product surface is deliberately skipped for generic data classes (unmeasured TASTY shape, MIRROR-01 already deferred)"
  - "RuntimeBackingSpec.facadeForwarders no longer filters out generic methods -- their erasure is computed via JvmDescriptors' existing type-parameter/applied-type erasure rules"
  - "JvmDescriptors.descriptorOf handles any applied type (not only scala.Array), erasing to its raw head per ordinary JVM generic erasure"
affects: [08-07, 08-08, 08-09, 08-10, 08-11]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "TASTY address-based back-referencing (TYPEREFdirect + a fixed-width nat patched via dotty.tools.tasty.TastyBuffer.putNat), scoped narrowly to one DEFDEF's own type-parameter self-references and resolved exactly once at Scala3TreePickler.pickle()'s own top level -- the one place 'offset 0' truly means 'the start of the ASTs section'. This is a deliberate, documented, narrow exception to the pickler's established 'no address back-references, write the referenced node again by name' policy (03-03/02-04), not a reversal of it: every other node shape in the file is completely unaffected, proven by GOLDEN_BOX_ASTS staying byte-identical."
    - "A per-defDef()-call unique label scope (Scala3TreePickler.patchScopeCounter) is required wherever a self-reference label is keyed by a type-parameter's bare name, since two sibling generic methods sharing a type-parameter name (very common -- 'T', 'A') would otherwise collide once their labels are merged into one flat map."

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/AppliedGenericMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AppliedGenericShapeAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericSignatureAcceptanceTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/UnsupportedFeatureRegistryTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/DataClassMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnumMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ExtensionMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SealedMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsupportedFeatureSkipAcceptanceTest.kt

key-decisions:
  - "RuntimeBackingSpec.facadeForwarders: decision (a) taken (drop the typeParams filter, compute the erased descriptor) over decision (b) (keep the filter, record a skip reason) -- the erasure rule was already correct for bare type-parameter references (JvmDescriptors.descriptorOf's isTypeParamRef branch, unchanged) and only needed extending to applied types generally (not just scala.Array), which 08-06 Task 1 already made representable. Proven correct end to end by GenericSignatureAcceptanceTest's generic-extension-function test, which explicitly exists to catch a wrong choice here (would fail with NoSuchMethodError, not a compile error)."
  - "Method-level DEFDEF TYPEPARAM reuses constructorLevelTypeParam unchanged, per 08-03's own measurement (flags match constructorLevelTypeParam exactly, differ from classLevelTypeParam) -- no methodLevelTypeParam writer was added, only a KDoc citing the evidence."
  - "A reference to a method's own type parameter (from its receiver/parameter/return type, or from another of its own type parameters' bounds) requires genuine TASTY address back-referencing -- TastyFormat.scala's own grammar comment on TYPEREFdirect is explicit there is no by-name alternative for a local (unprefixed) symbol. This is scoped as narrowly as possible: fully contained within defDef()'s own construction and resolved once in pickle(), never touching any other function's byte output (GOLDEN_BOX_ASTS proves it)."
  - "A generic data class's synthesized companion apply/unapply gain their own type parameters (mirroring the class's, forced INVARIANT); the Mirror.Product surface is skipped entirely for generic data classes rather than guessed at, since its real TASTY shape for a generic MirroredMonoType has never been measured and MIRROR-01 is already a deliberately deferred v2/Phase-10 requirement unrelated to ARROW-02's stated scope."
  - "ARROW-02/ARROW-03 stay [ ] Pending in REQUIREMENTS.md after this plan -- per this project's established multi-plan-requirements bookkeeping discipline (08-01/08-03/08-04/08-05 all left them Pending) and ROADMAP.md's own explicit statement that 08-11 is 'the only plan permitted to tick ARROW-01/02/03'."

patterns-established:
  - "A real full-downstream-gate run against real, un-curated third-party source (not just this project's own hand-picked fixtures) is the actual proof a widened mapper gate is safe -- three of this plan's five production bugs (classParentApply's owner, CaseClassSynthesis's generic companion, constructorLevelTypeParam's bound self-reference) were found ONLY by Task 5's real Arrow gate run, not by any of the four preceding tasks' own (still real-scalac, but hand-built or synthetic) tests."

requirements-completed: []  # ARROW-02/ARROW-03 deliberately left [ ] Pending -- only 08-11 may tick ARROW-01/02/03 (ROADMAP.md's own explicit statement, and 08-01/08-03/08-04/08-05's established precedent)

# Metrics
duration: 91min
completed: 2026-08-27
---

# Phase 8 Plan 6: Applied Generics + Method-Level Type Parameters Summary

**Lifted the two stale mapper gates blocking every Arrow signature (applied generic types, method-level type parameters), fixed a hidden third gap where `toScala3` silently dropped type arguments, and — while proving it against real Arrow source rather than only hand-built fixtures — found and fixed three further real bugs (an owner-threading gap in class-parent pickling, a companion-synthesis gap for generic data classes, and a type-parameter-bound self-reference gap), landing a small, deliberately narrow TASTY address-patching mechanism to make a method's own type parameter referenceable from its own signature at all.**

## Performance

- **Duration:** 91 min
- **Started:** 2026-08-27T18:31:20Z
- **Completed:** 2026-08-27T20:02:32Z
- **Tasks:** 5 (plus one same-scope fix commit folded into Task 5's own gate-verification work)
- **Files modified:** 21 (3 created, 18 modified)

## Accomplishments

- `Scala3TypeMapping.unrepresentableReason`/`toScala3` now mirror `Scala3TreePickler.requireSupportedReference`'s actual boundary exactly: an ordinary applied type (`Box<String>`, `List<Int>`, Arrow's own `Either<out A, out B>`) is representable and maps its type arguments RECURSIVELY (including through the `BUILTINS` table, fixing a real bug where `toScala3` previously dropped every applied type's arguments even where the gate had already been lifted); only a genuinely higher-kinded reference (an applied type-parameter reference, added as `UnsupportedConstruct.HIGHER_KINDED_TYPE`) stays refused.
- `KotlinToScala3Mapper.mapFunction` maps a function's own type parameters via the existing `mapTypeParam` helper for every routing (top-level, extension, class member, object member) — matching 08-03's measured DEFDEF-level TYPEPARAM flags exactly, so no new pickler writer was needed for the TYPEPARAM node itself.
- `AppliedGenericMappingTest` (7 tests, mapper-unit level) and `AppliedGenericShapeAcceptanceTest` (4 tests, hand-built shapes through the real pickler and real scalac, both matrix legs) prove the widened representability boundary, including the load-bearing negative control (`unwrap(Box[Int])` must fail to compile where `Box[String]` is required — proves type ARGUMENTS reached scalac, not just the head).
- `GenericSignatureAcceptanceTest` (5 tests, both matrix legs) proves real Kotlin generic signatures shaped like Arrow's own surface — an applied parameter type, declaration-site variance at use-site depth, a generic extension function with its own type parameter, a generic top-level function, and a higher-kinded-analogue refusal — survive the FULL real pipeline (real kotlinc + `KettlePluginRegistrar`, real scalac, real JVM execution).
- Discovered (via real-scalac ground-truth spikes, not guesswork) that a reference to a method's own type parameter — from its own receiver/parameter/return type, or from another of its own type parameters' bounds — has NO by-name TASTY encoding (`TastyFormat.scala`'s own grammar comment: "a reference to a local symbol, without a prefix"), unlike a class type parameter (which already had a working owner-qualified encoding). Implemented a small, deliberately narrow, fully-contained TASTY address-patching mechanism (`Picked`/`Patch`/`resolvePatches`, private to `Scala3TreePickler`, resolved exactly once at `pickle()`'s own top level using the same `TastyBuffer.putNat` primitive real dotc's own pickler uses) — proven not to disturb any other shape (`GOLDEN_BOX_ASTS` and every other pre-existing pickler test pass byte-identical/unchanged).
- Ran the full downstream gate against the REAL, un-curated vendored Arrow subset (`ArrowSourceFixtureTest`, previously blocked since 08-01) for the first time, which surfaced and led to fixing three further real production bugs no hand-built fixture had exercised: `classParentApply`'s hardcoded `owner = null` (broke a class extending an applied generic parent referencing its own type parameter — Arrow's own `arrow.atomic.Atomic` inheritance shape), a generic data class's companion `apply`/`unapply` never declaring their own type parameters (broke Arrow's own `Option.Some<out T>`), and a type parameter's bound referencing another of the same method's own type parameters (broke Arrow's own `arrow.atomic.Atomic.update`'s `<V, U: V, R>`).
- Full downstream gate (`:kettle-model:test :kettle-model:checkModelPurity :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test`) green on both matrix legs: `-PscalaTestVersion=3.3.8` `BUILD SUCCESSFUL in 4m 54s` (46 actionable tasks, 0 `FAILED` occurrences), `-PscalaTestVersion=3.8.4` `BUILD SUCCESSFUL in 4m 58s` (46 actionable tasks, 0 `FAILED` occurrences) — both confirmed by an actual blocking wait on the real gradle output, not assumed.

## Task Commits

Each task was committed atomically:

1. **Task 1: Recursive applied-type mapping in Scala3TypeMapping, higher-kinded still refused** - `817ec69` (feat)
2. **Task 2: Method-level type parameters through mapFunction** - `cf2c922` (feat)
3. **Task 3: AppliedGenericMappingTest and AppliedGenericShapeAcceptanceTest** - `00b7942` (test)
4. **Task 4: GenericSignatureAcceptanceTest — rung 3, real Kotlin generics** - `405b072` (test)
5. **Task 5: Full downstream gate, real-Arrow-exposed production fixes** - `d3beece` (fix)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - recursive applied-type mapping; only higher-kinded refused
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - method-level type parameters mapped; generic-companion self-type/type-param threading
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt` - `apply`/`unapply` accept and declare their own `typeParams` for generic data classes
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` - added `UnsupportedConstruct.HIGHER_KINDED_TYPE`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - `Picked`/`Patch`/`resolvePatches` address-patching mechanism; `selfAwareTpt`/`selfAwareTypeRef`/`selfAwareApplied`/`selfReference`/`selfAwareConstructorLevelTypeParam`; `classParentApply` owner threading
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` - applied-type erasure generalized beyond `scala.Array`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `facadeForwarders` no longer filters out generic methods
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/AppliedGenericMappingTest.kt` - new, 7 mapper-unit tests
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/AppliedGenericShapeAcceptanceTest.kt` - new, 4 hand-built-shape real-scalac tests
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericSignatureAcceptanceTest.kt` - new, 5 real-Kotlin rung-3 tests
- Nine pre-existing test files updated where their fixtures asserted a now-stale refusal (applied types / method type parameters), switched to genuinely-still-unrepresentable constructs (nested-class references, multiple upper bounds) per Rule 1 — see Deviations below.

## Decisions Made

See `key-decisions` in frontmatter. The two load-bearing ones:

1. **`RuntimeBackingSpec.facadeForwarders`'s generic-method-forwarder coupling**: decision (a) taken — drop the `typeParams.isEmpty()` filter and compute the erased descriptor, rather than (b) keep the filter and record a skip reason. The erasure rule was already correct for bare type-parameter references; it only needed generalizing (alongside `JvmDescriptors.descriptorOf`'s applied-type erasure, also generalized this plan) to applied types whose argument is a type parameter. `GenericSignatureAcceptanceTest`'s "a generic extension function with its own type parameter executes" test is the proof this was the right choice — a wrong choice here would surface as `NoSuchMethodError` at runtime, not a compile error, and the test passed on the first real run.
2. **The TASTY address-patching mechanism's scope**: kept as narrow as physically possible — entirely private to `Scala3TreePickler`, fully contained within `defDef()`'s own construction (plus the two call sites `defDef()` reaches into — `selfAwareConstructorLevelTypeParam` for bounds, and `classParentApply`'s owner threading, both proven not to touch any unrelated shape), resolved exactly once at `pickle()`'s own top level. This is a documented, narrow EXCEPTION to the pickler's established "no address back-references" policy, not a reversal of it — proven by every pre-existing golden-byte test staying byte-identical.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `toScala3` silently dropped type arguments even for an applied builtin's own arguments**
- **Found during:** Task 1 (writing `unrepresentableReason`/`toScala3`)
- **Issue:** The plan's own objective flagged this as a known, must-fix hidden bug (`toScala3` returned `Scala3TypeRef(packageName, simpleName)` with no `typeArguments` for any reference, including a BUILTINS-table entry, which would silently erase e.g. `List<String>`'s own `String` argument even after the mapper gate itself was lifted).
- **Fix:** `toScala3` now maps `ref.typeArguments` recursively and re-attaches them via `it.copy(typeArguments = mappedArguments)` on the BUILTINS branch.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`
- **Verification:** `AppliedGenericMappingTest`'s "an applied builtin keeps its arguments" test; whole `:kettle-mapper:test` module green.
- **Committed in:** `817ec69` (Task 1 commit)

**2. [Rule 1 - Bug] Nine pre-existing tests asserted a now-stale refusal**
- **Found during:** Tasks 1 and 2 (running the whole `:kettle-mapper:test`/`:kettle-tasty-emitter:test`/`:kettle-compiler-plugin:test` modules after each production change)
- **Issue:** Several pre-existing tests used "an applied generic type" or "a function with its own type parameters" as their example of an unrepresentable/refused construct — both now representable, so these tests either asserted a refusal that no longer happens, or (in one pickler test) compared against real-scalac measured bytes that included a `SHAREDtype` back-reference form Kettle's own "never write address back-references, write the node again by name" policy doesn't produce.
- **Fix:** Each fixture was switched to a construct still genuinely unrepresentable (a nested-class dotted reference, or a type parameter with multiple upper bounds), or (where the test's whole point was proving success) rewritten to assert the new mapped/success behavior; the one pickler byte-comparison test was corrected to substitute `TERMREFpkg` for the measured `SHAREDtype`, per the pickler's own established substitution rule.
- **Files modified:** `UnsupportedFeatureRegistryTest.kt`, `DataClassMappingTest.kt`, `EnumMappingTest.kt`, `ExtensionMappingTest.kt`, `KotlinToScala3MapperTest.kt`, `SealedMappingTest.kt` (kettle-mapper); `JvmDescriptorsTest.kt`, `Scala3TreePicklerTest.kt` (kettle-tasty-emitter); `KettleTastyPipelineTest.kt`, `UnsupportedFeatureSkipAcceptanceTest.kt` (kettle-compiler-plugin, found only once Task 5's full gate ran).
- **Verification:** Whole `:kettle-mapper:test`/`:kettle-tasty-emitter:test`/`:kettle-compiler-plugin:test` modules green after each fix.
- **Committed in:** `817ec69`, `cf2c922`, `d3beece`

**3. [Rule 1 - Bug] Method-owned type-parameter self-references have no by-name TASTY encoding**
- **Found during:** Task 3 (writing `AppliedGenericShapeAcceptanceTest`'s "identity" test — the simplest possible `fun <A> identity(a: A): A` shape)
- **Issue:** `Scala3TreePickler.defDef()`'s existing `tpt()`/`typeRef()` functions require an enclosing `Scala3ClassDef` owner to resolve any type-parameter reference (via a THIS/TYPEREF/TERMREFpkg chain); a method's own type parameter has no such owner, and `TastyFormat.scala`'s own grammar comment on `TYPEREFdirect` confirms there genuinely is no by-name alternative for a local (unprefixed) symbol reference — real scalac itself writes an address there.
- **Fix:** Added a small, DEFDEF-scoped address-patching mechanism (`Picked`/`Patch`/`resolvePatches`, plus `selfAwareTpt`/`selfAwareTypeRef`/`selfAwareApplied`/`selfReference`), private to `Scala3TreePickler`, resolved exactly once at `pickle()`'s own top level using `dotty.tools.tasty.TastyBuffer.putNat` — real dotc's own address-patching primitive.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- **Verification:** `AppliedGenericShapeAcceptanceTest`'s "identity" test passing under real scalac on both matrix legs; whole `:kettle-tasty-emitter:test` module (including `GOLDEN_BOX_ASTS`) green, byte-identical for every non-generic-method shape.
- **Committed in:** `00b7942` (Task 3 commit)

**4. [Rule 1 - Bug] A label-collision bug in the address-patching mechanism itself**
- **Found during:** Task 4 (writing `GenericSignatureAcceptanceTest`'s Arrow-shaped fixture, which has TWO sibling generic functions — `boxed`/`unboxOrDefault` — both declaring their own "A" in the same file facade)
- **Issue:** The Task 3 mechanism's address labels were keyed by the type parameter's bare name ("A") only; when two sibling generic methods in the same object/class each declared their own "A", `concatPicked`'s label-merging let the LATER method's "A" silently overwrite the EARLIER method's label, so the earlier method's self-reference patch resolved to the wrong TYPEPARAM's address. Real scalac genuinely rejected the resulting call (`Found: ("hi": String), Required: A` — it no longer even recognized the method as an extension).
- **Fix:** Every label/patch is now keyed by a scope unique to its own `defDef()` call (`Scala3TreePickler.patchScopeCounter`), not the bare type-parameter name.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- **Verification:** `GenericSignatureAcceptanceTest`'s "a generic extension function with its own type parameter executes" test passing on both matrix legs; whole `:kettle-tasty-emitter:test` module green.
- **Committed in:** `405b072` (Task 4 commit)

**5. [Rule 1 - Bug] `classParentApply` hardcoded `owner = null`**
- **Found during:** Task 5 (the real, full downstream gate against the vendored Arrow subset — `ArrowSourceFixtureTest`)
- **Issue:** A class extending an APPLIED generic parent that references its OWN class type parameter (e.g. `class Left<A>(a: A) : Either<A, Nothing>()` — Arrow's own case-class-extends-generic-base shape, and directly `arrow.atomic.Atomic`'s real inheritance) crashed with `"type-parameter reference 'T' has no enclosing class to qualify it"`, because `classParentApply` never threaded the owning class through to `typeRef`, unlike the (already-correct) trait/mixin-parent path in the same function.
- **Fix:** `classParentApply` now accepts an `owner: Scala3ClassDef? = null` parameter, threaded from `pickleParents(cls)`; the object-parent call site (which has no class-level type parameters to qualify against) keeps the default `null`, preserving its exact prior behavior.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- **Verification:** `ArrowSourceFixtureTest` compiling the full vendored Arrow subset; whole `:kettle-tasty-emitter:test` module green.
- **Committed in:** `d3beece` (Task 5 commit)

**6. [Rule 1 - Bug] A generic data class's synthesized companion `apply`/`unapply` never declared their own type parameters**
- **Found during:** Task 5 (same real Arrow gate run — `arrow.core.Option.Some<out T>`)
- **Issue:** `CaseClassSynthesis.companionMembers`'s synthesized `apply`/`unapply` are companion (object) members, pickled with `owner = null`; their parameter/return types reference the class's own type parameter (`T`), which — unlike `copy` (a CLASS member, already correctly resolving `T` via the owner-qualified chain) — had no enclosing scope to resolve against, crashing the same way item 3 above did, just for a mapper-synthesized (not user-written) declaration.
- **Fix:** `apply`/`unapply` now declare their own type parameters mirroring the class's (forced `INVARIANT`, matching 08-06 Task 2's method-type-parameter convention), resolved through the SAME self-reference machinery items 3/4 already built. The `Mirror.Product` surface (`mirrorParent`/`mirrorTypeAlias`/`fromProduct`) is deliberately NOT synthesized for a generic data class — its real TASTY shape for a generic `MirroredMonoType` has never been measured, and `MIRROR-01` is already a deliberately deferred v2/Phase-10 requirement unrelated to `ARROW-02`.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Verification:** `ArrowSourceFixtureTest` compiling the full vendored Arrow subset (including `Option.Some`); whole `:kettle-mapper:test` module and the existing (non-generic) `DataClass*`/`Point`-owned acceptance tests green, unmodified.
- **Committed in:** `d3beece` (Task 5 commit)

**7. [Rule 1 - Bug] A method type parameter's own bound can reference another of the same method's type parameters**
- **Found during:** Task 5 (same real Arrow gate run — `arrow.atomic.Atomic.update`'s real `<V, U: V, R>` shape)
- **Issue:** `constructorLevelTypeParam`'s bound-writing (`TYPEBOUNDStpt`) always called the plain, non-self-aware `typeRef`, so a bound referencing a SIBLING type parameter of the same method (`U : V`) crashed the same way, one level deeper than item 3.
- **Fix:** Added `selfAwareConstructorLevelTypeParam`, used only by `defDef()`; `primaryConstructor`'s (class-level) call site keeps calling the plain, unaware `constructorLevelTypeParam`, unchanged.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- **Verification:** `ArrowSourceFixtureTest` compiling the full vendored Arrow subset (including `arrow.atomic.Atomic`); whole `:kettle-tasty-emitter:test` module green.
- **Committed in:** `d3beece` (Task 5 commit)

---

**Total deviations:** 7 auto-fixed (all Rule 1 — bugs directly caused by or exposed by this plan's own widening, with real-compiler/real-Arrow evidence for each).
**Impact on plan:** All seven were necessary for correctness; none are scope creep — each is a bug this plan's OWN change (or the resulting increase in real, generic-Arrow-shaped Kotlin source the pipeline now attempts) directly caused or exposed for the first time. No architectural change was made — the address-patching mechanism (items 3/4/6/7) is a narrow, fully-contained, documented exception to one existing policy, proven not to touch any other shape.

## Issues Encountered

None beyond the deviations above, which were resolved within this plan's own scope. The address-patching mechanism required careful empirical verification against real scalac at each step (a naive first attempt, resolving addresses locally within `defDef()` rather than bubbling to `pickle()`'s own top level, produced a genuine `[E046] Cyclic Error` from real scalac before being corrected — documented in the Task 3 commit message).

## User Setup Required

None - no external service configuration required.

## Vendored Arrow Source Measurement (Task 5)

Measured via a scratch (uncommitted, deleted afterward per the plan's own instruction) JUnit run of `KettleEmittedClasspath.fromFiles(tmp, ArrowSourceFixture.sources())` over the full pinned vendored Arrow subset (28 files, `ARROW-PIN.md`):

| Metric | Value |
|---|---|
| `.tasty` files emitted | **36** (`out.files.count { it.endsWith(".tasty") }`, confirmed equal to `out.attribution.total`) |
| Total `UnsupportedFeature` warnings | **47** |
| Grouped by `UnsupportedConstruct` | `nested-class type reference` = 36, `nested class` = 8, `sealed hierarchy with an unemittable child` = 3 |

**Before/after against 08-01's own run:** 08-01's own scope was explicitly measurement-free beyond "does it compile, and does `Either` extract as `isSealed`" (`ArrowSourceFixtureTest`'s original two tests) — it recorded no `.tasty` count or `UnsupportedFeature` count, so there is no literal prior number to diff against; this plan is the first to take that measurement. Qualitatively, the before/after is unambiguous: before this plan, `Scala3TypeMapping.unrepresentableReason` refused EVERY applied generic type outright and `KotlinToScala3Mapper.mapFunction` refused every function declaring its own type parameters — since Arrow's real public surface (`Either<out A, out B>`, `Option<out A>`, `.left()`/`.right()`/`.some()`, `Atomic<V>.update`, etc.) is built almost entirely from these two shapes, the vendored subset would have emitted dramatically fewer than 36 `.tasty` files and its `UnsupportedFeature` breakdown would have been dominated by `APPLIED_GENERIC_TYPE`/`METHOD_TYPE_PARAMETER` rather than today's breakdown (`nested-class type reference`/`nested class`/`sealed hierarchy with an unemittable child` — all pre-existing, unrelated-to-08-06 gaps already correctly attributed to 08-07's own future scope by 08-03's SUMMARY). This plan's 36/47 numbers are the concrete baseline 08-10's own Arrow-scale smoke test can now measure against.

## Next Phase Readiness

- 08-07 (nested classes) can proceed directly against this plan's measured `47` warnings, `36` of which (`nested-class type reference`) and `8` of which (`nested class`) are exactly 08-07's own stated scope — a concrete, real-Arrow-derived target count for what 08-07's fix should reduce.
- 08-08/08-09 (Either/Option/Ior acceptance, Arrow extension-function acceptance) can now rely on: ordinary applied generics, method-level type parameters (including on companion `apply`/`unapply` for Arrow's own generic case classes), and a class extending an applied generic parent referencing its own type parameter — all proven end to end against real Arrow source, not just hand-built fixtures.
- **ARROW-02/ARROW-03 deliberately remain `[ ]` Pending in REQUIREMENTS.md** — this plan closes a load-bearing prerequisite gap (without it, essentially none of Arrow's public surface could be represented at all), but per this project's established multi-plan-requirements bookkeeping discipline and ROADMAP.md's own explicit statement, only 08-11 may tick `ARROW-01`/`ARROW-02`/`ARROW-03`.
- No blockers for 08-07, which does not depend on any of this plan's own open questions (the address-patching mechanism is complete and fully tested; the sealed-hierarchy/nested-class warnings this plan measured are already 08-07's own, previously-known scope per 08-03's SUMMARY).

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-27*

## Self-Check: PASSED

All claimed files (`AppliedGenericMappingTest.kt`, `AppliedGenericShapeAcceptanceTest.kt`,
`GenericSignatureAcceptanceTest.kt`, `Scala3TypeMapping.kt`, `Scala3TreePickler.kt`, this SUMMARY.md) and all
five task commit hashes (`817ec69`, `cf2c922`, `00b7942`, `405b072`, `d3beece`) confirmed present on disk /
in `git log` before proceeding to state updates.
