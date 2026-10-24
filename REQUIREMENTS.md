# Requirements: Kettle v2.7 — Community Gap Closure

**Defined:** 2026-10-20
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. This milestone
closes the real, disclosed Kettle engine gaps found (not fixed) during v2.6's Community Build sweep —
mirroring v2.4's Arrow sweep → v2.5 fix-milestone sequencing already established for this project.

## Scope Note

All 12 requirements below are drawn directly from `docs/FEATURE_PARITY.md`'s "Known gaps and limitations
found along the way" section, scoped to exactly the gaps v2.6's Phases 90-92 sweep disclosed (not any
earlier-known, pre-v2.6 issue). Two items from that same sweep are deliberately excluded because they hit
Kettle's permanent `REIFIED_TYPE_PARAMETER` architectural boundary (not a bug — reification happens entirely
via kotlinc inlining, with no TASTY shape a Scala caller could ever trigger) and one item is excluded because
it was confirmed to be a Scala 3/Dotty codegen limitation, not a Kettle derivation gap at all — see Out of
Scope below for all three plus the pre-existing, pre-v2.6 issues this milestone does not touch.

Several of these requirements may, on phase-level research, turn out to be bounded the same way — this
milestone treats each as a measured hypothesis to verify, not a guaranteed fix, consistent with this
project's standing "measure before designing a fix" discipline (see `LOGCRASH-01` in particular, which may
turn out to be an upstream `scalac`/Dotty limitation rather than something Kettle's own derivation can fix).

## v1 Requirements

### Serialization fixes

- [x] **SERFIX-01**: `kotlinx.serialization.json.Json.Default` is reachable from a real Scala 3 caller (a
  bare, qualified reference and an explicit `import`), resolving the derived-package name collision between
  class `Json` (companion `Default`) and the colliding top-level `Json(...)` builder function, without
  breaking the builder function's own existing default-argument forwarding.
- [x] **SERFIX-02**: `JsonObject`'s own Map-style element access (`get`/`containsKey`/`size`, inherited via
  Kotlin interface delegation `by content`) is reachable from a real Scala 3 caller against the real
  published `kotlinx-serialization-json-jvm` jar.

### Exposed-core DSL fixes

- [x] **EXPOSED-01**: A Scala subclass of exposed-core's derived `Table` (`object X extends Table("...")` or
  any class-based subclass) compiles, resolving the dangling reference to `Table`'s own refused nested
  `enum class UuidVersion` that currently blocks Scala 3's self-type completion for any `Table` subclass.
- [x] **EXPOSED-02**: Upcasting a real exposed-core `Op<Boolean>` result to `ComparisonOp` compiles,
  resolving the dangling reference to `Op`'s nested `OpBoolean` marker-interface type parameter in the
  derived `ComparisonOp.tasty`.

### Reflective-construction robustness

- [x] **REFLECT-01**: A real published jar whose every class is plain (no constructor property, companion,
  enum, or default/operator member — e.g. `moshi-kotlin`) derives successfully instead of aborting
  whole-jar derivation; the guard distinguishes "zero runtime-backing sidecars is the genuinely correct
  outcome" from "the mapper silently produced nothing." Delivered by gating the whole-jar guard on
  `RuntimeBackingSpec.allFor`'s own positive signal summed over every mapped unit, instead of mere
  presence-on-disk.

### Collections & DI fixes

- [x] **COLL-01**: A member a Kotlin interface inherits ONLY through an unresolved
  `kotlin.collections.{Collection,List,Map,Set,MutableList,MutableMap,MutableSet}` supertype classifier
  (e.g. `kotlinx-collections-immutable`'s `PersistentList.Builder.add`, `PersistentList.size`,
  `PersistentMap.containsKey`/`.get`) is visible to a real Scala 3 consumer, matching the real JVM bytecode
  which already implements the equivalent `java.util.*` interface directly. Delivered by admitting the
  `kotlin.collections.*` built-in-interface family into the metadata front-end's supertype-candidate loop by
  name alone, reusing the already-correct `KOTLIN_BUILTIN_INTERFACES` table one level up.
- [x] **DI-01**: A Kotlin `object` whose own members compile STATIC-ONLY with zero instance-dispatchable
  form at any arity (e.g. `koin-core`'s `KoinJavaComponent`) has a working runtime-backed forwarder callable
  from a real Scala 3 consumer, instead of throwing `NoSuchMethodError`. Delivered by widening the metadata
  front-end's `hasDispatchableTwin` computation to also cover a plain/companion object's own member (checking
  both the declared and the real compiled method name), and threading that corrected fact into the mapper's
  object-member runtime-backing receiver shape.

### Compiler-crash & DSL fixes

- [x] **LOGCRASH-01**: Assigning a mutable `var` property on a Kettle-derived Kotlin `object` from Scala 3
  (e.g. `kotlin-logging`'s `KotlinLoggingConfiguration.loggerFactory`) no longer crashes `scalac` itself
  with an internal compiler assertion (`setter ..._= entered ... at undeclared phase getters`) — fixed if
  the root cause is Kettle-side, or precisely diagnosed and disclosed as an upstream `scalac`/Dotty
  limitation if it is not. The root cause was Kettle-side: the pickler's own module-class path never paired
  a module/object's own mutable value with a sibling setter the way its class-body sibling already did, so
  Kettle's own pickler now pairs the two the same way, and the runtime-backing forwarder machinery now backs
  the paired setter with real JVM bytecode.
- [x] **HTMLDSL-01**: `kotlinx-html`'s duplicate-toplevel-definition collision (nearly every generated tag
  name declared both generically in one derived package facade and again in a per-container/per-letter
  facade) no longer causes dotty's TASTY unpickler to refuse the merge the instant either name is
  referenced. Delivered by a new `mergeCrossFileToplevelCollisions` mapper pass that co-locates every
  overload of a toplevel name declared by several files of one package into the one contributing facade
  whose name sorts first, each overload keeping its own real JVM owner; proven end to end against the real
  `kotlinx-html-jvm:0.12.0` jar with `body`/`div`/`p` all resolving from one derived package object
  (`true|true|true`), using Kettle's own measured single-combined-argument-list call shape for a
  default-argument tag function rather than the library's own literal curried spelling.
- [x] **HTMLDSL-02**: `kotlinx-html`'s derived package-object backing class name is sanitized the same way
  Kotlin's own compiler sanitizes a hyphenated source file name (hyphen → underscore), instead of carrying
  the literal un-sanitized hyphen through to a `NoClassDefFoundError` at real JVM execution. Delivered by a
  one-line `.replace('-', '_')` fix in `KFileDecl.facadeBaseName`, proven end to end against the real,
  hyphenated `gen-consumer-tags.kt`-derived facade on a real JVM.

### Shared-infrastructure & stdlib self-consistency fixes

- [x] **TESTINFRA-01**: `kettle-testkit`'s shared `ConsumerJarOracle.kotlinStdlibJar` helper resolves the
  real published `kotlin-stdlib` jar even inside a module (like `kettle-testkit` itself) whose own project
  dependency on `kettle-runtime` would otherwise shadow it, instead of silently substituting
  `kettle-runtime`'s own derived stdlib copy. Delivered via filename-shape classpath resolution over
  `java.class.path`, independent of classloader order.
- [x] **STDLIB-01**: `kettle-runtime`'s own derived-stdlib `kotlin.collections.ArrayDeque`/
  `AbstractMutableList` pair is internally consistent — `ArrayDeque` no longer overrides a method the
  derivation pass marked `final` on `AbstractMutableList` — so a real call path touching that pair at
  runtime no longer throws `IncompatibleClassChangeError`. Confirmed recurring (hit independently by two
  separate v2.6 sweep-wave tests before this milestone), likely the highest-value fix in this pool since it
  affects any other test exercising the same stdlib pair. Delivered via ancestor-final-aware accessor
  backing: a superclass-chain walk skips any accessor/setter whose exact name+descriptor an ancestor already
  declares final.

## Out of Scope

| Feature | Reason |
|---------|--------|
| `jackson-module-kotlin`'s entire reified-generics family (19 overloads: `readValue`, `convertValue`, ...) | Hits Kettle's permanent `REIFIED_TYPE_PARAMETER` architectural boundary — reification happens entirely via kotlinc inlining at the call site, a compiler-internal mechanism with no TASTY shape a Scala caller could ever trigger. Not a bug to fix. |
| `koin-core`'s 7 named reified refusals (`KoinComponent.get`/`.inject`, `Scope.get`/`.getOrNull`/`.inject`, `Module.single`/`.factory`) | Same permanent `REIFIED_TYPE_PARAMETER` boundary as above — the expected, already-documented outcome, not a surprise finding or a fixable gap. |
| `kotlin.time.Instant`'s mangled-method (`plus`/`minus`) reachability | Confirmed a Scala 3/Dotty codegen limitation (`scalac`'s own bytecode backend re-encodes a backtick-quoted hyphen differently than its typer resolved it) on a real, underived `kotlin-stdlib` classfile — not a Kettle derivation gap at all. |
| `kotlinx-html`'s `html` default-argument-overload collision (its 2nd of 3 disclosed causes) | Already tracked as the existing `FIDELITY-01` default-argument-collision category against a different library — not new scope for this milestone. |
| sbt/Mill `kotlin-stdlib` jar-identity probe mismatch (`SbtPluginArrowValidationTest`/`MillPluginArrowValidationTest`) | A pre-existing issue first disclosed during v2.4 Phase 82, unrelated to any v2.6 sweep finding — not part of this milestone's own disclosure pool. |
| `kettle-sbt-plugin`'s derived-jar cache-key `kettleVersion` constant, and its `build.sbt` version-drift risk | Pre-existing maintenance hazards, not new v2.6-disclosed engine gaps. |
| Cache-invalidation granularity below Gradle-transform-cache level (no Zinc per-file proof) | A pre-existing, long-disclosed scope boundary, not part of v2.6's own sweep findings. |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|--------------|-------|--------|
| SERFIX-01 | Phase 95 | Complete |
| SERFIX-02 | Phase 96 | Complete |
| EXPOSED-01 | Phase 97 | Complete |
| EXPOSED-02 | Phase 97 | Complete |
| REFLECT-01 | Phase 98 | Complete |
| COLL-01 | Phase 99 | Complete |
| DI-01 | Phase 100 | Complete |
| LOGCRASH-01 | Phase 101 | Complete |
| HTMLDSL-01 | Phase 102 | Complete |
| HTMLDSL-02 | Phase 102 | Complete |
| TESTINFRA-01 | Phase 94 | Complete |
| STDLIB-01 | Phase 94 | Complete |

**Coverage:**
- v1 requirements: 12 total
- Mapped to phases: 12/12 ✓
- Unmapped: 0

---
*Requirements defined: 2026-10-20*
*Last updated: 2026-10-24 after Phase 102 closed (12/12 complete)*
