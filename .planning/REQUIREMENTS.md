# Requirements: Kettle

**Defined:** 2026-08-01 **Core Value:** A Scala 3 project can add a Kotlin library built with Kettle as a dependency,
and `scalac` resolves and typechecks it directly from the generated TASTY — extension methods, data classes, and sealed
class hierarchies behave as if they were native Scala 3 constructs, with no Java-interop fallback needed.

## v1 Requirements

Requirements for initial release. Each maps to roadmap phases.

### Foundation & Test Harness

- [x] **INFRA-01**: Developer can run a CI pipeline that compiles Kettle against a pinned Kotlin version and both a
  pinned minimum (LTS-floor) and latest Scala 3 version
- [x] **INFRA-02**: Developer can verify emitted TASTY structurally by loading it back with `tasty-query` and inspecting
  the resulting semantic model
- [x] **INFRA-03**: Developer can verify emitted TASTY via a real `scalac`/Scala 3 compile-and-execute round trip
  against a hand-written Scala 3 consumer file, not structural parsing alone
- [x] **INFRA-04**: Project is scaffolded as separate modules (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`) with no cross-module compiler-dependency leaks

### TASTY Emitter Core

- [x] **EMIT-01**: Kettle can pickle a hand-built minimal class tree model into valid TASTY bytes that a real Scala 3
  compiler accepts as a classpath dependency (pickler lands in plan 02-04, proven end-to-end in 02-05)
- [x] **EMIT-02**: Kettle resolves external stdlib references (`scala.Any`, `scala.Product`, etc.) via read-only
  `tasty-query` lookup against a real `scala3-library` jar, not hand-encoded shapes
- [x] **EMIT-03**: Kettle targets a documented, fixed minimum Scala 3 TASTY minor version, chosen for maximum downstream
  `scalac` compatibility (version hardcoded in 02-02; downstream compatibility proven end-to-end in 02-05)

### Kotlin IR Extraction & Core Type Mapping

- [x] **TYPE-01**: Kotlin compiler plugin hooks `IrGenerationExtension` and emits a `.tasty` file alongside normal
  `.class` output during a Gradle build
- [x] **TYPE-02**: Generated TASTY represents regular Kotlin classes/interfaces and inheritance
- [x] **TYPE-03**: Generated TASTY represents generics with correct declaration-site variance (`in`/`out` ↔ `-`/`+`)
- [x] **TYPE-04**: Generated TASTY represents top-level Kotlin functions and properties without an exposed wrapper class
- [x] **TYPE-05**: Generated TASTY represents Kotlin objects and companion objects as Scala objects with correct
  companion linkage

### Data Classes & Enums

- [x] **DATA-01**: Generated TASTY represents Kotlin data classes as genuine Scala 3 case classes (correct `copy`/
  `equals`/`hashCode`/`unapply` shape, not a copy of Kotlin's synthetic methods)
- [x] **DATA-02**: Generated TASTY represents Kotlin enum classes as Scala 3 enums

### Sealed Hierarchies

- [x] **SEALED-01**: Generated TASTY represents Kotlin sealed classes/interfaces as Scala 3 sealed trait + case-class
  hierarchies (not Scala 3 `enum`)
- [x] **SEALED-02**: Sealed hierarchy subclass discovery is complete across multiple Kotlin files within the same module
  before TASTY is emitted (two-pass whole-module analysis)
- [x] **SEALED-03**: Nested/multi-level Kotlin sealed hierarchies remain exhaustiveness-checkable on the Scala 3 side at
  every level, not just the root

### Extension Functions & Objects

- [x] **EXT-01**: Generated TASTY represents Kotlin extension functions as Scala 3 extension methods with correct
  `Extension` tagging so dot-syntax resolves
- [x] **EXT-02**: Multiple generated extension methods sharing a name can be imported together in one Scala 3 file
  without spurious ambiguity errors

### Method-Body IR Translation

- [x] **BODY-01**: Generated TASTY translates Kotlin method control flow (`if`, calls) faithfully enough for a real
  Scala 3 caller to get correct typechecking and runtime behavior
- [x] **BODY-02**: A Kotlin `when` expression over a sealed hierarchy is translated into a genuine Scala 3 `match` with
  working exhaustiveness checking

### Arrow Real-World Validation

- [x] **ARROW-01**: A real Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac`
  resolves/typechecks it via generated TASTY with no Java-interop fallback (end-to-end acceptance test) (proven
  end-to-end in 08-10 `ScalaConsumerDependencyTest`: a real Gradle-built jar (`kettle-sample.jar`) placed on a real
  `scalac` classpath, typechecked under `-Werror` — case-class `apply`, pattern-match `unapply`, extension-method
  dot-syntax, and a top-level function — and EXECUTED on a real JVM returning exactly `"3/-4|7|point"`; the
  no-Java-interop-fallback clause proven by a negative control where the identical consumer against the identical
  jar with its `.tasty` entries stripped genuinely fails to compile)
- [x] **ARROW-02**: Kettle successfully processes Arrow's stable core surface (`Either`, `Option`, `Ior`, extension
  functions, generics-with-variance), excluding `Raise`/context-receiver APIs (proven end-to-end against real
  vendored `arrow-core` 2.2.3 source: `Either`/`Option`/`Ior` in 08-08's `ArrowEitherAcceptanceTest`/
  `ArrowOptionAcceptanceTest`/`ArrowIorAcceptanceTest` — every branch of all three sealed hierarchies constructed,
  exhaustively pattern-matched with negative controls, and EXECUTED on a real JVM, with declaration-site variance
  proven at the use site; extension functions in 08-09's `ArrowExtensionFunctionAcceptanceTest` — a real Arrow
  extension function (`.right()`/`.left()`) called with Scala 3 dot-syntax and EXECUTED; `Raise` exclusion proven
  by 08-09's `ArrowModuleCompileSmokeTest`, which measures `arrow.core.raise`'s function-typed DSL members
  genuinely refused via the `UnsupportedFeature` registry, with a located, categorised warning naming each one.
  **Residual, tracked gap** (outside this requirement's literally-named clause list): Kotlin function-typed members
  — the parameter/receiver shape behind `.map`/`.fold`/`.flatMap`/`.filter`/... — are not representable at all
  today; 239 of the 241 refusals measured in
  `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md` are this one cause. Tracked below as
  **FIDELITY-07**, not blocking this tick since none of ARROW-02's named clauses depend on higher-order members)
- [x] **ARROW-03**: Comprehensive automated test suite covers each supported Kotlin feature individually, not just
  happy-path cases (explicit user priority) (proven by dedicated, per-feature acceptance test classes —
  `ArrowEitherAcceptanceTest`, `ArrowOptionAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowExtensionFunctionAcceptanceTest`,
  `ArrowModuleCompileSmokeTest` (08-08/08-09), plus `ScalaConsumerDependencyTest` (08-10) — each carrying explicit
  negative/edge cases, not just the happy path: `Either.Left` AND `Right`, `Option`'s `None` AND `Some`, all three
  `Ior` branches, exhaustiveness-negative controls (a missing case genuinely diagnosed) at every hierarchy,
  declaration-site-variance narrowing rejected, a wrong-receiver-type rejection, a registry-refusal proof
  (`Either.flatMap` refused and diagnosed), and the stripped-TASTY negative control in `ScalaConsumerDependencyTest`)

### Configurable Scala & Kotlin Versions

- [x] **VERSCFG-01**: The Scala 3 versions the test matrix resolves (LTS floor and latest) are set by Gradle
  properties whose defaults live in `gradle.properties` (`kettleScalaLtsVersion` / `kettleScalaLatestVersion`),
  overridable per invocation with `-PscalaTestVersion=<X>`, and are not hardcoded in any `build.gradle.kts`,
  `settings.gradle.kts`, or `gradle/libs.versions.toml`. Kettle's own production `tasty-core` compile dependency
  keeps an independent pin (`tastyCore` in the version catalog) so a test-matrix change can never silently change
  what Kettle itself compiles against. (Proven by `gradle.properties`' `kettleScalaLtsVersion`/
  `kettleScalaLatestVersion` properties, every module's `scalaOracle` configuration reading them via
  `findProperty`, `tastyCore` staying independently pinned in `gradle/libs.versions.toml`, and 09-03's
  hardcode-literal guard failing the build if a Scala test-matrix version literal appears outside
  `gradle.properties`.)
- [x] **VERSCFG-02**: The Kotlin version Kettle builds and tests against is set by a single Gradle property
  (default `kettleKotlinVersion` in `gradle.properties`, overridable with `-PkotlinVersion=<X>`) that drives all
  four consumption sites together: the Kotlin Gradle Plugin applied to every module (via
  `pluginManagement { plugins { ... } }` in `settings.gradle.kts`), `org.jetbrains.kotlin:kotlin-compiler` in
  `kettle-compiler-plugin`, `org.jetbrains.kotlin:kotlin-gradle-plugin-api` in `kettle-gradle-plugin`, and the
  `kettle.kotlinVersion` system property feeding `KettleSampleProject`'s GradleRunner fixture build. (Proven by
  `./gradlew -q printResolvedVersions` reporting `kettleKotlinVersion` and `kettleKotlinGradlePluginStdlib` both
  tracking `gradle.properties`, plus `kettle-compiler-plugin`'s `kotlin-compiler` resolution and the
  `KettleGradlePluginFunctionalTest` GradleRunner build all driven from the same property.)
- [x] **VERSCFG-03**: CI derives its Scala 3 matrix from `gradle.properties` rather than a hardcoded YAML array,
  asserts the requested Scala 3 and Kotlin versions are actually resolved, and enforces (rather than contradicts)
  the "not hardcoded" invariant with a guard that fails if any Kotlin/Scala test-matrix version literal appears
  outside `gradle.properties`. (Proven by 09-03's CI workflow matrix generated from `gradle.properties`, the
  version-assertion step confirming the requested versions were actually resolved, and the anti-hardcode guard
  test failing the build on a stray version literal.)
- [x] **VERSCFG-04**: `ExtensionAmbiguityAcceptanceTest`'s SIP-54 skip is driven by the actually-resolved Scala
  version rather than a hardcoded `3.3.8` condition, proven by a test, so bumping the LTS floor property to any
  Scala 3 >= 3.4.0 automatically un-skips EXT-02's multi-source extension-resolution assertions with zero
  test-code changes. The `3.LTS`/`3.NEXT` symbolic-channel evaluation is recorded as a documented negative
  finding (they are not resolvable dependency coordinates anywhere in the Scala toolchain). (Proven by the shared,
  unit-tested `dev.kettle.testkit.ScalaVersions.atLeast` helper (`ScalaVersionsTest`, 10 cases including the
  two-digit-minor and RC-suffix traps), `ExtensionAmbiguityAcceptanceTest.currentScalaHasSip54()` delegating to
  it, a new unconditional test proving the gate is version-driven on both matrix legs (2 passed/3 skipped on
  `-PscalaTestVersion=3.3.8`, 5 passed/0 skipped on `-PscalaTestVersion=3.8.4`), and
  `docs/version-configuration.md`'s "Why 3.LTS / 3.NEXT are not usable" section recording the sourced negative
  finding.)

## v2 Requirements

Deferred to future release. Tracked but not in current roadmap.

### Extended Fidelity (v1.x)

- **FIDELITY-01**: Default and named parameters translated from Kotlin to Scala 3
- **FIDELITY-02**: Operator overloading translated (Kotlin `operator fun` → Scala symbolic methods)
- **FIDELITY-03**: Nullable type (`T?`) fidelity — resolve `T | Null` vs. plain-type decision once a real downstream
  consumer exists to validate against. **Confirmed broken 2026-08-28** by that real downstream consumer
  (`examples/arrow-showcase`): a nullable Kotlin PRIMITIVE parameter (`Int?`, boxed to `java.lang.Integer` by
  kotlinc) currently gets an unboxed primitive `Int` descriptor in Kettle's TASTY signature, crashing a real
  Scala caller with `NoSuchMethodError`. Worked around in the example by using `Option<Int>` instead (a
  reference type, no primitive/boxed erasure decision involved) rather than by fixing the mapper.
- **FIDELITY-04**: Delegated properties exposed as plain get/set-backed members
- **FIDELITY-05**: Companion factory patterns re-exposed as Scala 3 `apply`
- **FIDELITY-06**: `internal` visibility translated to a Scala 3 equivalent (e.g. package-private) rather than
  leaking as public-with-a-mangled-name (Kotlin's own `internal` compilation strategy on the JVM)
- **FIDELITY-07 (RESOLVED 2026-08-28)**: Kotlin function types (`(A) -> B`, including extension-function types)
  made callable from Scala 3 with an ordinary lambda literal. Discovered and measured by Phase 8: the single
  dominant real-Arrow representability gap — 239 of 241 `UnsupportedFeature` refusals measured in
  `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md` were this one cause, blocking
  every Arrow higher-order member (`.map`, `.fold`, `.flatMap`, `.filter`, the whole `Raise` DSL surface,
  `Atomic.update`, and more).
  **Fixed** the same day, with a simpler mechanism than this entry's own original wording anticipated: rather
  than mapping to Scala's OWN `scala.FunctionN` (which would need an explicit runtime bridge/adapter at the
  JVM call boundary, since its SAM method is `apply`, not `invoke`), `Scala3TypeMapping.kt` maps `kotlin.FunctionN`
  (a SOURCE-level marker with no real classfile) to the REAL `kotlin.jvm.functions.FunctionN` class directly.
  javap-verified against real `kotlin-stdlib:2.4.0`: that class declares exactly ONE abstract method
  (`invoke`), a genuine Single Abstract Method (SAM) type — Scala 3's OWN SAM conversion (zero bridging code
  anywhere in Kettle) turns a Scala lambda LITERAL passed at a call site into a real instance of it directly.
  Type arguments map through the ordinary recursive path with no special-cased boxing (Kotlin already always
  boxes primitives inside a `FunctionN` type argument; Scala's own generic erasure does the same).
  **Trade-off, deliberately accepted**: passing an EXISTING `scala.Function1` VALUE (not a fresh lambda
  literal) needs a one-line eta-wrap (`x => f(x)`) to pass here, since SAM conversion only applies to
  literals — considered acceptable for a v1 fix given the overwhelming majority of real usage passes a
  literal directly. Kotlin `suspend` function types (`kotlin.coroutines.SuspendFunctionN`, a genuinely
  different real class) are unaffected either way, still excluded from v1 per `PROJECT.md`.
  **A second, closely related gap found and fixed the same session**: `kotlin.collections` interface types
  (`List`, `Set`, `Map`, `Collection`, `Iterable`, `Iterator`, and their `Mutable*` siblings) are ALSO
  Kotlin-compiler-only SOURCE-level views that erase to the REAL `java.util.*` classes — found building
  `examples/arrow-showcase`'s own `mapAll(xs: List<Int>, f: (Int) -> Int): List<Int>`: once the function-type
  refusal stopped blocking it, the SAME function's `List<Int>` parameter surfaced this second, previously-
  hidden mismatch. Fixed in the same `BUILTINS` table.
  **Proven real-pipeline**: `FunctionTypeAcceptanceTest` (`kettle-compiler-plugin`, 3 tests: a top-level
  function, an instance method, a `List`-returning function, each called with a real Scala lambda literal and
  EXECUTED) and `ArrowExtensionFunctionAcceptanceTest`'s `mapLeft` test (a real Arrow higher-order member,
  executed against real vendored Arrow source) — plus unit tests in `Scala3TypeMappingTest`. The coverage
  ratchet in `ArrowModuleCompileSmokeTest`/`ARROW-COVERAGE-BASELINE.md` measured the real-world impact:
  `unsupportedCount` dropped from 241 to 2 (only the already-tracked, unrelated `RaiseCancellationException`
  sealed-child gap remains), `emittedTastyCount` rose from 29 to 36.
  **What this does NOT close**: `arrow.core.raise`'s own `Raise<E>.() -> A`-shaped members still need
  CTXREC-01 (Kotlin context-receiver support, Phase 10) on top of this fix — a context-receiver-shaped
  function type is architecturally distinct from a plain `kotlin.FunctionN`. `kotlin.Result`'s own JVM
  erasure (`Object`, not `Result`) surfaced as a new, narrower, unrelated runtime-backing mismatch specific
  to Kotlin's inline value-class ABI — not attempted, out of scope, and only reachable via the
  already-excluded `Raise` surface.
- **FIDELITY-08**: Kotlin `typealias` declarations preserved/emitted as Scala 3 type aliases. Discovered by Phase 8:
  currently silently un-extracted (`IrModuleExtractor` has no `IrTypeAlias` branch), so a Kotlin typealias vanishes
  from Kettle's output with no diagnostic at all — measured against real Arrow's own `IorNel` typealias (see
  `ArrowIorAcceptanceTest` and `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md`)
- **FIDELITY-09 (RESOLVED 2026-08-28)**: A data class's own companion object members beyond the synthesized `apply`/`unapply` given
  real runtime backing (a JVM forwarder into kotlinc's real companion bytecode), not just TASTY-level type
  signatures. Discovered 2026-08-28 building the `examples/arrow-showcase` example project end-to-end: a Kotlin
  `data class Point(...) { companion object { fun origin(): Point = ... } }` typechecks fine from Scala 3
  (`Point.origin()` resolves — `KotlinToScala3Mapper.mapDataClassCompanion` correctly merges the Kotlin
  companion's own members into the TASTY companion signature), but **crashes at runtime** with
  `NoSuchMethodError: Point$.origin()`, because `RuntimeBackingSpec.allFor()` gives a case class's companion
  (`RuntimeBackingKind.CASE_CLASS`) only `apply`/`unapply` bytecode forwarders — `forwarders` is populated only
  for `RuntimeBackingKind.MODULE_FACADE` (plain objects/`$package` facades), never for `CASE_CLASS`. This is a
  silent TASTY/bytecode mismatch, not a diagnosed `UnsupportedFeature` refusal, and is a plausible common
  real-world pattern (Kotlin data classes very often carry a custom companion factory). Not caught by Phase 8's
  Arrow acceptance tests because none of them call a custom-named companion method on a case class specifically
  (Either/Option/Ior's own companions are `MODULE_FACADE`-backed and work correctly; Either.Left/Right's nested
  companions only ever exercise the synthesized `apply`/`unapply`). **Fixed** the same day: `RuntimeBackingSpec`'s
  `CASE_CLASS` kind now also carries `forwarders` (built from the companion's own `Scala3ObjectDef`, same helper
  MODULE_FACADE uses); `CaseClassRuntimeBacking.moduleClass()` emits them into the companion module class,
  verified against the real host `.class` file exactly like `ModuleFacadeRuntimeBacking` does. This also
  surfaced and fixed a second, more fundamental bug in `IrModuleExtractor`: a NESTED class's own
  `jvmOwnerInternalName` (a companion is always nested) was computed as if it were top-level (e.g.
  `kettle/sample/Companion` instead of the real `kettle/sample/Point$Companion`) — now threads the real
  `$`-joined owner chain through recursively. A companion's singleton is ALSO reached differently from a plain
  object's (`GETSTATIC <outer>.<CompanionName>`, not `GETSTATIC <companion>.INSTANCE` — Kotlin never puts an
  `INSTANCE` field on a companion class itself), now modeled as `Forwarder.companionOuterInternalName`/
  `companionFieldName`. Proven end-to-end (real kotlinc + real scalac + real JVM execution, both matrix legs) by
  `PropertyAndAccessorRuntimeBackingAcceptanceTest` (`kettle-compiler-plugin`) and unit-level by
  `RuntimeBackingSpecTest`'s own FIDELITY-09 tests (`kettle-tasty-emitter`).
- **FIDELITY-10 (RESOLVED 2026-08-28)**: Kotlin top-level/module `val` properties given a real runtime backing forwarder, the same way
  top-level `fun`s already get one. Discovered 2026-08-28, same session as FIDELITY-09: a Kotlin top-level
  `val defaultOrigin: Point = ...` also typechecks fine from Scala 3 (`Scala3ObjectDef.values` carries it into
  TASTY) but **crashes at runtime** with `NoSuchMethodError: Point$package$.defaultOrigin()`, because
  `RuntimeBackingSpec.facadeForwarders()` walks only `objectDef.methods` (`Scala3DefDef`) — `objectDef.values`
  (`Scala3ValDef`) is never consulted, for ANY `MODULE_FACADE`-kind class (top-level properties, plain-object
  properties, and companion-object properties alike), not only case-class companions. This means no Kotlin
  property is runtime-callable from Scala today, full stop — broader than FIDELITY-09's case-class-companion
  scope. `TopLevelAndObjectAcceptanceTest`'s existing "top-level function and property" test only asserts
  typecheck success (`ok.success`), never executes `topVal`, which is why this shipped undetected through Phase
  8. **Fixed** the same day: `RuntimeBackingSpec.facadeForwarders()` now also walks `objectDef.values`, giving
  each one a `Forwarder` whose `hostName` is Kotlin's own `get<Name>` getter-method convention (a NEW field,
  since a `val`'s Scala-visible name never matches its real JVM getter name the way a `fun`'s does).
  `ModuleFacadeRuntimeBacking` now dispatches on `hostName`, not `name`, when verifying against and invoking the
  real host. Proven end-to-end by `PropertyAndAccessorRuntimeBackingAcceptanceTest` and unit-level by
  `RuntimeBackingSpecTest`'s FIDELITY-10 tests.
- **FIDELITY-11 (RESOLVED 2026-08-28)**: A plain (non-data, non-enum) Kotlin class's own constructor `val`/`var` property accessor
  callable from Scala 3 by its Kotlin-source name. This was already a KNOWN gap, named directly in a code
  comment in `GenericSignatureAcceptanceTest.kt` ("a plain (non-data, non-enum) Kotlin class's property
  accessor is a real, pre-existing, out-of-08-06-scope gap... `Scala3ValDef` has no `jvmOwnerInternalName`
  forwarding at all") — but was never promoted to a tracked requirement, and `FEATURE-PARITY.md` row 17
  ("Property accessor interop") incorrectly listed it "✅ Likely Complete". Confirmed as a live, rung-3 runtime
  failure 2026-08-28 building `examples/arrow-showcase`: `class Box<out T>(val value: T)`'s `.value` typechecks
  from Scala (`Box.value` resolves) but crashes with `NoSuchMethodError` (`kotlinc` emits `getValue()`, Scala
  TASTY calls `value()`, and unlike `CASE_CLASS` runtime backing's `accessors` list, a plain class gets no
  `RuntimeBackingSpec` at all). Case-class constructor properties already work correctly (proven throughout
  Phase 5-8's own tests via `RuntimeBackingKind.CASE_CLASS`'s `accessors`); this is scoped to PLAIN classes
  only. **Fixed** the same day: new `RuntimeBackingKind.PLAIN_ACCESSORS` gives a plain class's own
  constructor properties the same real-field `GETFIELD` accessor treatment `CASE_CLASS`'s `accessors` already
  proved (`PlainAccessorRuntimeBacking.kt`, `kettle-tasty-emitter`) — needs no companion at all, patching the
  root `.class` directly. Proven end-to-end by `PropertyAndAccessorRuntimeBackingAcceptanceTest` and
  unit-level by `RuntimeBackingSpecTest`'s FIDELITY-11 tests; `FEATURE-PARITY.md` row 17 corrected back to
  Complete.
- **FIDELITY-12 (RESOLVED 2026-08-28)**: Sealed hierarchies (`Either`, `Option`,
  `Ior`, any Kotlin `sealed class`/`sealed interface`) usable at runtime when the CONSUMING Kotlin library
  targets JVM bytecode 17 or newer (JVM 21 — a common modern default, e.g. Gradle's `kotlin { jvmToolchain(21)
  }` — well within that range). Discovered 2026-08-28 building `examples/arrow-showcase` end-to-end, root-caused
  precisely (isolated with a 4-line reproduction, `kotlinc -jvm-target 21` vs `-jvm-target 11`, both against
  real Kotlin 2.4.0/2.0.21 compilers):
  - At `-jvm-target 17` or higher, `kotlinc` itself emits a real JVM `PermittedSubclasses` attribute for its
    own `sealed class` (Kotlin honoring JEP 409), listing the REAL Kotlin subclass names (e.g. `arrow/core/None`,
    `arrow/core/Some` — no trailing `$`, since a Kotlin `object` compiles to a class named exactly `None`, not
    `None$`).
  - Kettle's `RuntimeBackingKind.MODULE_FACADE` mechanism synthesizes an ADDITIONAL class (`None$`, `Some$` —
    the Scala-facing `MODULE$`-bearing singleton Scala 3's object convention requires) that ALSO extends the
    same real `Option` class, to satisfy Scala 3's own sealed-hierarchy/exhaustiveness expectations.
  - Because `None$`/`Some$` are not literally named in `Option`'s real `PermittedSubclasses` list, the JVM's
    OWN class-loading verifier rejects them outright: `java.lang.IncompatibleClassChangeError: class
    arrow.core.None$ cannot inherit from sealed class arrow.core.Option` — this happens at class-LOADING time,
    unconditionally, whenever `None$` is loaded at all (not only during pattern matching).
  - At `-jvm-target` below 17, `kotlinc` never emits `PermittedSubclasses`, so this does not trigger — which is
    exactly why NONE of Phase 8's Arrow acceptance tests caught it: they all compile through kctfork
    (`kotlin-compile-testing`), which defaults to an older JVM target unless explicitly overridden, and none of
    those tests explicitly requested 17+.
  - **This is more architecturally significant than FIDELITY-09/10/11**: it is not a missing forwarder for one
    member shape, but a structural conflict between Kotlin's own (relatively new) JVM sealed-class enforcement
    and Kettle's whole MODULE_FACADE strategy for giving Kotlin `object`s a Scala-shaped runtime identity. A
    real fix likely needs the `PermittedSubclasses` attribute Kettle's own `ClassFileEditor`/`TastyAttributionPass`
    patches onto the real `Option`/parent `.class` file to ALSO include the facade class names, not just
    whatever kotlinc itself already wrote — i.e. treating `PermittedSubclasses`, not only `MODULE$`, as
    something `RuntimeBackingSpec`/`TastyAttributionPass` must patch when a `MODULE_FACADE` extends a sealed
    real parent. **Not attempted as part of this discovery** — out of the declared scope of the
    `examples/arrow-showcase` side task.
  - Was worked around in the example project by pinning `compilerOptions.jvmTarget` to `JVM_11` explicitly;
    that workaround is no longer needed and has been removed now that this is fixed.
  - **Fixed** the same day: `ClassFileEditor.addPermittedSubclass` (`kettle-tasty-emitter`) patches the real
    sealed parent's own `PermittedSubclasses` attribute to also list Kettle's `MODULE_FACADE` class, IF that
    attribute is already present (i.e. only when kotlinc itself compiled the parent at JVM 17+ — a parent with
    no such attribute at all is not JVM-enforced, so nothing is patched, exactly per the fix direction this
    entry already named). `RuntimeBackingPass` invokes it right after building a `MODULE_FACADE` whose
    `spec.parentInternalName` is set, reading/rewriting the real parent `.class` file on disk. Proven
    real-pipeline, JVM-17-compiled, by `SealedObjectJvm17AcceptanceTest` (`kettle-compiler-plugin`) — a Kotlin
    `object` sealed child is both loadable and pattern-matchable from Scala 3 at `-jvm-target 17` — and
    unit-level by three new `ClassFileEditorTest` cases (append/no-op-when-already-listed/no-op-when-absent).
- **FIDELITY-13 (Kotlin→Scala direction RESOLVED 2026-08-28; Scala→Kotlin direction STILL OPEN)**: A Kotlin `object` case of a sealed
  hierarchy (e.g. `Option.None`) pattern-matches correctly from Scala 3 REGARDLESS of which code path produced
  the value — not only when a Scala source file constructs it literally. Discovered 2026-08-28, same session as
  FIDELITY-12, building `examples/arrow-showcase`: a Kotlin function that internally returns Arrow's own
  `None` (e.g. `Option.fromNullable(null)`, real vendored code: `public fun <A> fromNullable(a: A?): Option<A>
  = if (a != null) Some(a) else None`) crosses into Scala as the value real Kotlin code actually produced — the
  REAL Kotlin singleton `arrow.core.None`, not Kettle's `MODULE_FACADE`-synthesized `None$`. Scala's `case None
  =>` matches against `None$` (what `import arrow.core.None` resolves to), so the match FAILS at runtime with
  `scala.MatchError: Option.None (of class arrow.core.None)`, even though the SAME hierarchy's `Some` branch
  (a genuine `data class`, patched in place rather than facade-duplicated) works correctly either way. Root
  cause: `MODULE_FACADE` creates a PARALLEL class for a Kotlin `object` rather than making the real Kotlin
  singleton and Scala's view of it the same runtime identity, so only values a Scala source file constructs
  directly (`val n: Option[Int] = None`) route through the facade — any value a Kotlin function returns
  internally never does. **This narrows what `ArrowOptionAcceptanceTest`'s existing None coverage actually
  proves**: its own None-branch test (`an exhaustive match over None and Some...`) constructs `None` as a
  Scala-side literal (`val n: Option[Int] = None`), not by calling a real Arrow function that returns it —
  meaning "call a real Arrow function and pattern-match its result" (arguably the single most common
  real-world usage shape) was never actually exercised for the `None` case, only for `Some`. Does not retroact
  ARROW-02's own tick (its literal wording — process Either/Option/Ior/extension functions/variance — still
  holds on the evidence that DOES exist), but is exactly the kind of gap Phase 8 was meant to surface. Worked
  around in the example project by not calling `lookupGreeting("nope")` from Scala until this is fixed.
  **Confirmed bidirectional 2026-08-28, same session**: the reverse direction breaks too, with a THIRD distinct
  runtime error — a Scala-constructed `None` (`val n: Option[Int] = None`, the facade instance) passed as an
  argument INTO a real Kotlin function that does `is None` (an `Option<Int>` parameter, real Kotlin `when`
  branching) throws `ClassCastException: class arrow.core.None$ cannot be cast to class arrow.core.Some` —
  Kotlin's own `is`/smart-cast machinery does not recognize the facade as the real singleton either. Worked
  around in the example by not routing any Scala-constructed `Option` value into a Kotlin function that
  pattern-matches on it (`combineScores` was rewritten to take no `Option`-shaped parameters at all).

  **Kotlin→Scala direction fixed** the same day (2026-08-28): javap-verified against a real scalac 3.3.8
  compile that a Scala 3 stable-id pattern (`case None =>`) compiles to `None$.MODULE$.equals(scrutinee)` —
  the FACADE is the `equals()` RECEIVER, the real Kotlin value is only the argument. `ModuleFacadeRuntimeBacking`
  now emits an `equals(Object)` override on every `MODULE_FACADE` that fronts a real host class (`this ==
  other || other instanceof <real host>`), added entirely on Kettle's own generated bytecode with no change to
  the real Kotlin class at all — sound because a stateless singleton has exactly one value, so any instance of
  the real class IS that value. Proven real-pipeline by `SealedObjectIdentityAcceptanceTest` (a real Kotlin
  function returns the singleton, a Scala 3 exhaustive match over it executes correctly) and unit-level by two
  new `ModuleFacadeRuntimeBackingTest` cases. `hashCode()` is deliberately left unchanged (a known, accepted
  gap — see below).

  **Scala→Kotlin direction remains open**: the `equals()` fix does not, and cannot, touch this — Kotlin's `is
  None` is a hard JVM `instanceof`/class-hierarchy check, entirely unaffected by any `equals()` override.
  javap-verified this same day: real vendored `arrow.core.None` compiles as `public final class... private
  None()` — both `final` (no subclass at all, so the facade can never be made `instanceof None` by extending
  it) and a private constructor (no accessible construction path even if `final` were lifted). Closing this
  gap would need patching the REAL class's own `final`/constructor-visibility, a materially larger change than
  this fix's equals-override — not attempted. Also still open, and now doubly true given the above: `equals`
  is one-directional and `hashCode` is unpatched, so a facade instance and a real instance are not
  hash-consistent — a latent gap for any `HashSet`/`HashMap` mixing both, not exercised by any current test.

### Future (v2+)

- **FUTURE-01**: Inline functions with `reified` type parameters
- **FUTURE-02**: Kotlin `Raise` DSL translation. **CTXREC-01** (Phase 10) delivered Kotlin context PARAMETERS
  (`context(name: Type)`) as a leading Scala 3 `using` clause; FUTURE-02 now covers only the residual `Raise` DSL
  surface (a compound of context parameters plus `Raise`'s own DSL usage), not context parameters themselves
- **FUTURE-03**: Coroutines/`suspend` function translation
- **FUTURE-04**: Scala 2 → TASTY generation path (`.class` + Scala 2 pickled metadata reader, no compiler plugin)
- **FUTURE-05**: `@JvmInline value class` translated with real Scala 3 `AnyVal`/opaque-type semantics, resolving
  Kotlin's method-name-mangling scheme (e.g. `-impl` suffixes) rather than exposing the mangled JVM signature
- **FUTURE-06**: Unsigned primitive types (`UInt`, `ULong`, `UByte`, `UShort`) translated with real unboxing —
  depends on FUTURE-05 since Kotlin implements them internally as inline value classes
- **FUTURE-07**: Function literals with receiver (`T.() -> R`) translated to a Scala 3 shape that preserves
  receiver/DSL scoping, not collapsed to a plain `(T) => R`
- **FUTURE-08**: Kotlin compiler contracts (`contracts { ... }`) translated to Scala 3 smart-casting guarantees
  where a Scala 3 equivalent exists
- **FUTURE-09**: `@DslMarker` scope-isolation semantics translated or otherwise preserved for Scala 3 consumers
  of Kotlin DSL builders
- **FUTURE-10**: Callable and property references (`::foo`, `KProperty`, `KFunction`) bridged to Scala 3
  function types/reflection rather than left as unusable `kotlin-reflect` handles
- **FUTURE-11**: Kotlin functional interfaces (`fun interface`, SAM conversion) trigger automatic Scala 3 lambda
  conversion at Kettle-emitted call sites

### Context Parameters & Mirror Support (Phase 10 — complete 2026-08-28)

- [x] **CTXREC-01**: Kotlin CONTEXT PARAMETERS (`context(name: Type)` — Kotlin 2.4.0's stable form; the older unnamed
  `context(Foo)` context receivers are deprecated upstream and deliberately not targeted) translated into a
  leading Scala 3 `using` clause in emitted TASTY, so a Scala 3 caller supplies the context via `given` or by
  explicit `using` application. The literal `Foo ?=> R` context-function-VALUE encoding was measured
  (`ContextParameterGroundTruthTest`) to erase to the identical JVM descriptor and support identical caller
  syntax, so the cheaper `using`-clause encoding was chosen; the requirement's caller-visible intent is met
  in full. Proven by `ContextParameterAcceptanceTest` (real Kotlin → real plugin → real scalac → real JVM
  execution, both matrix legs).
- [x] **MIRROR-01**: Kettle-emitted Kotlin data classes and sealed hierarchies get real Scala 3 `scala.deriving.Mirror`
  instances (`Mirror.Product` for data classes, `Mirror.Sum` for sealed hierarchies) usable by Scala 3's own
  `derives` clause and typeclass-derivation machinery — not just the narrower `MirroredMonoType`/`values`/`valueOf`/
  `fromOrdinal` enum scaffolding Phase 4 (04-06) already built for `scala.reflect.Enum` support. Proven by
  `MirrorAcceptanceTest` with ZERO Kettle-side Mirror code — Scala 3's own typer synthesizes `Mirror` from the
  `isCase` flag and companion `apply`/`unapply` arity that Kettle's DATA-01/SEALED-01..03 encoding already
  produces; covered for a monomorphic AND a generic data class, and for a flat AND a nested sealed hierarchy at
  both root and intermediate node.
- [x] **PARITY-01**: A maintained feature-parity document tracks, per Kotlin language construct, its target Scala 3
  shape and current support status (Complete / Partial / Planned / Out of Scope) — see `.planning/FEATURE-PARITY.md`.
  Kept current through Phase 10 — see `.planning/FEATURE-PARITY.md`.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature                                                                 | Reason                                                                                                                       |
|-------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------|
| Coroutines/`suspend` semantic translation                               | No Scala 3 equivalent exists; open-ended continuation-passing-style transform, closer to a second project than a feature     |
| Kotlin Multiplatform constructs (`expect`/`actual`)                     | Project is explicitly JVM-only                                                                                               |
| Full Java-interop annotation semantics (`@JvmStatic`, `@JvmName`, etc.) | These target `javac`-facing interop, a different consumer than Scala 3; translating from Kotlin's own semantic model instead |
| `Raise` DSL surface (v1 scope only)                                     | CTXREC-01 (Phase 10) delivered Kotlin context PARAMETERS (`context(name: Type)`); only the `Raise` DSL's own usage of the (now-represented) context-parameter mechanism remains out of scope — see FUTURE-02 |
| HKT emulation (`Kind<F, A>`)                                            | Historical, pre-0.11 Arrow pattern; not used by current maintained Arrow                                                     |
| Scala 2 → TASTY generation                                              | Sequencing choice — Kotlin path ships first and must be proven before this milestone begins                                  |
| Byte-for-bit Scala `lazy val` reconstruction for delegated properties   | Plain forwarding getter/setter is functionally correct; not worth the internal-bytecode-shape complexity                     |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase   | Status   |
|-------------|---------|----------|
| INFRA-01    | Phase 1 | Complete |
| INFRA-02    | Phase 1 | Complete |
| INFRA-03    | Phase 1 | Complete |
| INFRA-04    | Phase 1 | Complete |
| EMIT-01     | Phase 2 | Complete |
| EMIT-02     | Phase 2 | Complete |
| EMIT-03     | Phase 2 | Complete |
| TYPE-01     | Phase 3 | Complete |
| TYPE-02     | Phase 3 | Complete |
| TYPE-03     | Phase 3 | Complete |
| TYPE-04     | Phase 3 | Complete |
| TYPE-05     | Phase 3 | Complete |
| DATA-01     | Phase 4 | Complete |
| DATA-02     | Phase 4 | Complete |
| SEALED-01   | Phase 5 | Complete |
| SEALED-02   | Phase 5 | Complete |
| SEALED-03   | Phase 5 | Complete |
| EXT-01      | Phase 6 | Complete |
| EXT-02      | Phase 6 | Complete |
| BODY-01     | Phase 7 | Complete |
| BODY-02     | Phase 7 | Complete |
| ARROW-01    | Phase 8 | Complete |
| ARROW-02    | Phase 8 | Complete |
| ARROW-03    | Phase 8 | Complete |
| VERSCFG-01  | Phase 9 | Complete |
| VERSCFG-02  | Phase 9 | Complete |
| VERSCFG-03  | Phase 9 | Complete |
| VERSCFG-04  | Phase 9 | Complete |
| CTXREC-01   | Phase 10 | Complete |
| MIRROR-01   | Phase 10 | Complete |
| PARITY-01   | Phase 10 | Complete |

**Coverage:**

- v1 requirements: 28 total
- Mapped to phases: 28
- Unmapped: 0 ✓
- v2 requirements shipped ahead of schedule via a dedicated phase: CTXREC-01, MIRROR-01, PARITY-01 (Phase 10,
  2026-08-28) — see the "Context Parameters & Mirror Support" section above

---
*Requirements defined: 2026-08-01*
*Last updated: 2026-08-28 — Phase 8 (Arrow Real-World Validation) closed: ARROW-01/02/03 marked `[x]` Complete in
08-11 with real-Arrow-through-real-pipeline evidence cited inline; added FIDELITY-07 (Kotlin function types ->
Scala 3 function types, the dominant measured Arrow gap) and FIDELITY-08 (Kotlin `typealias` support) as new v1.x
requirements discovered by this phase; see `ARROW-COVERAGE-BASELINE.md` for the full measured breakdown. Added
FIDELITY-09 (case-class companion custom methods lack runtime forwarders -> `NoSuchMethodError`), FIDELITY-10
(no Kotlin `val` property has a runtime forwarder at all, top-level or otherwise), FIDELITY-11 (a plain
class's own constructor property accessor -> `NoSuchMethodError`, correcting FEATURE-PARITY.md row 17's
"Likely Complete"), FIDELITY-12 (HIGH PRIORITY — sealed hierarchies break under JVM 17+ bytecode targets: kotlinc's own real
`PermittedSubclasses` doesn't list Kettle's `MODULE_FACADE` classes, root-caused precisely), and FIDELITY-13
(HIGH PRIORITY, same root cause — a Kotlin `object` singleton returned by real Kotlin code, not constructed
as a Scala literal, fails pattern matching with a genuine `MatchError`, narrowing what existing None coverage
actually proved), all discovered/confirmed building the `examples/arrow-showcase` example project end-to-end.*
*Last updated: 2026-08-28 — FIDELITY-09/10/11 RESOLVED (real CASE_CLASS companion forwarders, val-property
getter forwarders, and PLAIN_ACCESSORS for plain classes, all proven real-pipeline by
`PropertyAndAccessorRuntimeBackingAcceptanceTest`); FIDELITY-12 RESOLVED (`PermittedSubclasses` patched onto
the real sealed parent, proven at a real `-jvm-target 17` compile by `SealedObjectJvm17AcceptanceTest`);
FIDELITY-13's Kotlin→Scala direction RESOLVED (facade `equals()` override, proven by
`SealedObjectIdentityAcceptanceTest`) — its Scala→Kotlin direction (`is None` in real Kotlin code) remains
open, root-caused to the real class being both `final` and privately-constructed, a larger change than this
session's equals-override fix.*
*Last updated: 2026-08-28 — FIDELITY-07 RESOLVED (Kotlin function types mapped to the real
`kotlin.jvm.functions.FunctionN` class, relying on Scala 3's own SAM conversion; `kotlin.collections.List`/
`Set`/`Map`/etc. also fixed to their real `java.util.*` erasure, a second gap found in the same session): the
real-Arrow coverage ratchet's `unsupportedCount` dropped from 241 to 2, `emittedTastyCount` rose from 29 to 36
(`ARROW-COVERAGE-BASELINE.md`); proven real-pipeline by `FunctionTypeAcceptanceTest` and
`ArrowExtensionFunctionAcceptanceTest`'s `mapLeft` test.*
*Last updated: 2026-08-28 — Phase 9 (Configurable Scala & Kotlin Versions) closed: VERSCFG-01/02/03/04 marked
`[x]` Complete in 09-04, the only plan in Phase 9 permitted to tick them, after the full downstream gate
(`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-gradle-plugin`/
`kettle-testkit` tests, `./gradlew build --continue`, and `checkModelPurity`) ran green on both
`-PscalaTestVersion=3.3.8` and `=3.8.4` matrix legs. VERSCFG-04's SIP-54 skip is now driven by a shared,
unit-tested `dev.kettle.testkit.ScalaVersions.atLeast` comparison instead of a hardcoded literal; the
`3.LTS`/`3.NEXT` symbolic-channel evaluation is recorded as a documented negative finding in the new
`docs/version-configuration.md`.*
*Last updated: 2026-08-28 — Phase 10 (Context Parameters & Mirror Support) closed: CTXREC-01/MIRROR-01/PARITY-01
marked `[x]` Complete in 10-06, the only plan in Phase 10 permitted to tick them, after the full two-leg gate
(`./gradlew build --continue` on both `-PscalaTestVersion=3.3.8` and `=3.8.4`, plus `:kettle-model:checkModelPurity`)
ran green and all six new Phase 10 test classes were confirmed genuinely executing. CTXREC-01 shipped as the
measured `using`-clause encoding targeting Kotlin 2.4.0's stable context PARAMETERS, not the deprecated unnamed
context receivers `FUTURE-02`'s original wording named; MIRROR-01 required zero production code. Terminology
corrected throughout this file and `FEATURE-PARITY.md` (context receivers → context parameters), and in
`UnsupportedFeature.kt`'s `CONTEXT_RECEIVER_OR_RAISE` label.*
