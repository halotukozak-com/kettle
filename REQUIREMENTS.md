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

## v2 Requirements

Deferred to future release. Tracked but not in current roadmap.

### Extended Fidelity (v1.x)

- **FIDELITY-01**: Default and named parameters translated from Kotlin to Scala 3
- **FIDELITY-02**: Operator overloading translated (Kotlin `operator fun` → Scala symbolic methods)
- **FIDELITY-03**: Nullable type (`T?`) fidelity — resolve `T | Null` vs. plain-type decision once a real downstream
  consumer exists to validate against
- **FIDELITY-04**: Delegated properties exposed as plain get/set-backed members
- **FIDELITY-05**: Companion factory patterns re-exposed as Scala 3 `apply`
- **FIDELITY-06**: `internal` visibility translated to a Scala 3 equivalent (e.g. package-private) rather than
  leaking as public-with-a-mangled-name (Kotlin's own `internal` compilation strategy on the JVM)
- **FIDELITY-07**: Kotlin function types (`(A) -> B`, including extension-function types) translated to real Scala 3
  function types (`A => B`), with lambda-parameter/SAM bridging at the JVM call boundary. Discovered and measured
  by Phase 8: the single dominant real-Arrow representability gap — 239 of 241 `UnsupportedFeature` refusals
  measured in `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md` are this one cause,
  blocking every Arrow higher-order member (`.map`, `.fold`, `.flatMap`, `.filter`, the whole `Raise` DSL surface,
  `Atomic.update`, and more)
- **FIDELITY-08**: Kotlin `typealias` declarations preserved/emitted as Scala 3 type aliases. Discovered by Phase 8:
  currently silently un-extracted (`IrModuleExtractor` has no `IrTypeAlias` branch), so a Kotlin typealias vanishes
  from Kettle's output with no diagnostic at all — measured against real Arrow's own `IorNel` typealias (see
  `ArrowIorAcceptanceTest` and `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md`)
- **FIDELITY-09**: A data class's own companion object members beyond the synthesized `apply`/`unapply` given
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
  companions only ever exercise the synthesized `apply`/`unapply`). Worked around in the example project by not
  calling `Point.origin()` from the Scala side until this is fixed.

### Future (v2+)

- **FUTURE-01**: Inline functions with `reified` type parameters
- **FUTURE-02**: Context receivers / Kotlin `Raise` DSL translation — scoped by **CTXREC-01** below (Phase 10, deferred)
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

### Context Receivers & Mirror Support (Phase 10, deferred — added 2026-08-27)

- **CTXREC-01**: Kotlin context receivers (`context(Foo)`) translated into Scala 3 context functions (`Foo ?=> R`)
  in emitted TASTY, so a Scala 3 caller can supply the context via `given`/context-function application. Supersedes
  FUTURE-02's Kotlin-side framing with the concrete target Scala 3 shape (`?=>`) the user named.
- **MIRROR-01**: Kettle-emitted Kotlin data classes and sealed hierarchies get real Scala 3 `scala.deriving.Mirror`
  instances (`Mirror.Product` for data classes, `Mirror.Sum` for sealed hierarchies) usable by Scala 3's own
  `derives` clause and typeclass-derivation machinery — not just the narrower `MirroredMonoType`/`values`/`valueOf`/
  `fromOrdinal` enum scaffolding Phase 4 (04-06) already built for `scala.reflect.Enum` support
- **PARITY-01**: A maintained feature-parity document tracks, per Kotlin language construct, its target Scala 3
  shape and current support status (Complete / Partial / Planned / Out of Scope) — see `.planning/FEATURE-PARITY.md`

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature                                                                 | Reason                                                                                                                       |
|-------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------|
| Coroutines/`suspend` semantic translation                               | No Scala 3 equivalent exists; open-ended continuation-passing-style transform, closer to a second project than a feature     |
| Kotlin Multiplatform constructs (`expect`/`actual`)                     | Project is explicitly JVM-only                                                                                               |
| Full Java-interop annotation semantics (`@JvmStatic`, `@JvmName`, etc.) | These target `javac`-facing interop, a different consumer than Scala 3; translating from Kotlin's own semantic model instead |
| Context receivers / `Raise` DSL (v1 scope only)                         | Still experimental and evolving in Kotlin itself; validate against Arrow's stable surface instead for v1. Deferred, not permanently excluded — see CTXREC-01 (Phase 10) |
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

**Coverage:**

- v1 requirements: 24 total
- Mapped to phases: 24
- Unmapped: 0 ✓

---
*Requirements defined: 2026-08-01*
*Last updated: 2026-08-28 — Phase 8 (Arrow Real-World Validation) closed: ARROW-01/02/03 marked `[x]` Complete in
08-11 with real-Arrow-through-real-pipeline evidence cited inline; added FIDELITY-07 (Kotlin function types ->
Scala 3 function types, the dominant measured Arrow gap) and FIDELITY-08 (Kotlin `typealias` support) as new v1.x
requirements discovered by this phase; see `ARROW-COVERAGE-BASELINE.md` for the full measured breakdown. Added
FIDELITY-09 (case-class companion custom methods lack runtime forwarders -> `NoSuchMethodError`), discovered
building the `examples/arrow-showcase` example project end-to-end.*
