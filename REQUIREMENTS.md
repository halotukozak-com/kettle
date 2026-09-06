# Requirements: Kettle v1.2 — Consumer-Side TASTY Generation

**Defined:** 2026-09-04
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from generated TASTY, with native fidelity and no Java-interop fallback — *now including
already-published, plain Kotlin jars whose authors never ran Kettle.*

Requirements derived from `.planning/research/SUMMARY.md` (+ STACK / FEATURES / ARCHITECTURE / PITFALLS).
All 4 research streams independently agree v1.2 is low-architectural-risk at its core (`kettle-model` is
verified front-end-agnostic; ~31 of ~35 v1.0/v1.1 constructs recoverable from `@Metadata` alone; the
pickler + runtime-backing cores reuse unchanged) with risk concentrated in 2 spike-able foundation
blockers. Phase numbering continues from **19** (v1.1 ended at Phase 18).

## v1 Requirements

### Foundation Spike

- [x] **CSPIKE-01**: A written **go / adjust-scope verdict** for consumer-side generation exists, backed by
  ground-truth measurement of: (a) exactly how Scala 3 (both matrix legs) loads a jar whose `.class` files
  carry an added `TASTY` attribute alongside generated `.tasty` — is a derived jar sufficient, and does a
  standalone-`.tasty` classpath mode exist on the newest leg; (b) `kotlin-metadata-jvm` `readStrict` vs
  `readLenient` behavior across a kotlinc-version-skew matrix (older, pinned, too-new `@Metadata`); (c) a
  field-by-field walk of `kettle-model` (`KotlinDecls.kt`) confirming every field is fillable from
  `@Metadata` + ASM or documenting the loss; (d) the metadata-vs-bytecode source-of-truth matrix; (e)
  whether `kettle-mapper` survives with zero changes or needs the pre-blessed `KSourceLocation.UNKNOWN`
  tolerance. Near-zero production code (mirrors v1.1 Phase 11's Row-27 spike).
  **Validated (both legs)** — see `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md`
  (verdict: GO).

### Extraction Front-End

- [x] **EXTRACT-01**: Kettle reads a compiled Kotlin class's `@Metadata` (via `kotlin-metadata-jvm`) and
  reconstructs its declaration surface — kind, type parameters (variance, reified), supertypes with type
  arguments, functions, properties, primary/secondary constructors, visibility (including `internal`),
  modality, `isData`/`isValue`/`isInner`, enum entries, `sealedSubclasses`, companion, nested classes.
  **Validated** — see `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-GATE-EVIDENCE.md`
  (criterion 1): `MetadataClassExtractor`/`MetadataModuleExtractor` (20-04) + `MetadataMemberExtractor`/
  `MetadataTypeMapper` (20-03) reconstruct the full declaration surface, proven against the real core
  fixture jar and cross-checked structurally equal to the IR-plugin oracle by the differential test.
- [x] **EXTRACT-02**: Kettle reads `.class` bytecode (via the ASM version already pinned for the emitter)
  for the JVM-level facts `@Metadata` omits — the real erased descriptor / `@JvmName` / value-class-mangled
  name of each method, `SourceFile`, `InnerClasses` nesting + static-ness, `ACC_SYNTHETIC`/`ACC_BRIDGE`
  screening, `PermittedSubclasses`.
  **Validated (PermittedSubclasses: captured, unconsumed)** — see `20-GATE-EVIDENCE.md` (criterion 1):
  `AsmClassFacts`/`JvmSignatureFacts` (20-02) supply every named JVM-level fact from the real core fixture.
  `AsmClassFacts.permittedSubclassesOf` is proven never-throws but is not yet consumed by any mapping
  logic — no Phase 20 fixture has a sealed hierarchy to consume it against; consumption is deferred to
  Phase 21 alongside the sealed-hierarchy construct, documented explicitly rather than silently claimed
  closed.
- [x] **EXTRACT-03**: Kettle resolves classifier references that point outside the class being read by
  indexing every entry in the dependency jar up front (and resolve-only into transitive supertypes from
  other jars), so every type-parameter and supertype reference is fully qualified and class-vs-interface is
  known.
  **Validated** — see `20-GATE-EVIDENCE.md` (criterion 2): `ClasspathIndex`/`ResolvedClassifier` (20-02)
  indexes every root up front, resolves class-vs-interface via `KmClass.kind` or the ASM fallback, and
  degrades an unresolved classifier to a located skip-with-warning, never a crash — proven against a real
  N-root classpath, a real exploded directory, and two negative controls (unresolved supertype,
  `@Metadata`-stripped class).
- [x] **EXTRACT-04**: A dependency jar compiled by a kotlinc version newer or older than Kettle's pinned
  `kotlin-metadata-jvm` is read **leniently** — recognized constructs emit, unrecognized constructs are
  skipped with a located diagnostic plus one module-level metadata-version warning, never an abort; a jar
  with stripped/obfuscated (`@Metadata`-less) classes is detected and refused with a clear message.
  **Validated (both legs)** — see
  `.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-GATE-EVIDENCE.md`
  (criterion 3): `MetadataModuleExtractor.extract()` emits exactly one `<module>`-subject diagnostic for a
  too-new `mv` (synthetic `99.0.0` > pinned `2.4.0`), the module still fully extracts (`result.module`
  byte-identical to the un-patched extraction), and the derived jar still rung-3 EXECUTES
  `Money.copy(amount=5)` → `8` on Scala 3.3.8 and 3.8.4 (`TooNewMetadataVersionDiagnosticTest` +
  `TooNewMetadataVersionAssemblyTest`, 22-04); the shipped `@Metadata`-less-class per-class refusal
  (Phase 20) is separate and unaffected. Scope bound named explicitly: no genuinely newer Kotlin metadata
  format exists to test a real unrecognized-construct against — the version-ceiling comparison and
  module-level emission are what is proven, per the BOUNDS-01/EXTRACT-02 partial-close precedent.
- [x] **EXTRACT-05**: The extraction front-end produces the **same `kettle-model` intermediate
  representation** the IR-based front-end produces for the same source, verified by a differential test
  that compiles a fixture both ways (Kettle plugin path as oracle) and diffs the emitted `kettle-model` /
  `.tasty`.
  **Validated** — see `20-GATE-EVIDENCE.md` (criterion 4): `KModuleNormalizer` + `DifferentialEquivalenceTest`
  (20-05) compile the core fixture once, extract via both front-ends, and prove `data class`-equal
  `KModule` trees after normalization (zero diagnostics, per-construct attribution, a falsifiability
  control) — caught and fixed three genuine metadata-front-end bugs before this tick.
- [x] **EXTRACT-06**: `kettle-metadata-frontend` carries no `kotlin-compiler` / dotc / Scala dependency on
  its runtime classpath, enforced by a `checkFrontendPurity` Gradle task (mirror of `checkModelPurity`),
  with `kotlin-metadata` added to a denylist tripwire so the front-end can't be smuggled into
  `kettle-model`.
  **Validated** — see `20-GATE-EVIDENCE.md` (criterion 5b): `checkFrontendPurity` (scaffolded Phase 19,
  proven green after every Phase 20 plan) and `checkModelPurity`'s `kotlin-metadata`/`asm` denylist
  tripwires both green at this phase's close.

### Derived Jar

- [x] **DJAR-01**: Kettle emits a **derived jar** for a plain Kotlin dependency — the original `.class`
  files with a `TASTY` attribute added, plus the generated `.tasty` files, plus any runtime-backing classes
  — such that a real `scalac` (both matrix legs) loads the TASTY and typechecks the library with full
  fidelity.
  **Validated (both legs)** — see `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-GATE-EVIDENCE.md`
  (criterion 1): the real `kettle-consumer` `DerivedJarAssembler.assemble()` emits a derived jar for the
  `dataEnumSealedFixture` jar (original `.class` + TASTY attribute + `.tasty` + runtime-backing classes),
  proven by `DerivedJarAssemblerTest`/`DeterministicAssemblyTest`; both legs' `scalac -Werror` typecheck and
  execute the full construct set (criterion 2 evidence).
- [x] **DJAR-02**: Runtime-backing forwarders the compiler-plugin path patches in place are present in the
  derived jar — as replacement copies of the real classes where the JVM resolves against the real type
  (case-class / enum / plain-accessor synthesized members), or as Kettle-authored companion / Scala-3
  `extension` members otherwise (operator aliases, default forwarders) — with
  `attribution.runtimeBacking.skipped` empty for every shipped construct, proven by real JVM execution.
  **Validated (both legs)** — see `21-GATE-EVIDENCE.md` (criterion 3): the measured
  `TastyAttributionPass.Report` for the whole data/enum/sealed fixture shows `runtimeBacking.skipped=[]` on
  both legs, proven by `DataEnumSealedProofTest`'s real JVM execution of every shipped construct.
- [x] **DJAR-03**: The derived jar is **deterministic** — byte-identical for byte-identical inputs — so a
  build cache keys on it cleanly.
  **Validated** — see `21-GATE-EVIDENCE.md` (criterion 1 and criterion 4): two independent assemblies of the
  real `dataEnumSealedFixture` jar via the REAL production assembler produce byte-identical SHA-256
  (`13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf`), proven by `DeterministicAssemblyTest`.
- [x] **DJAR-04**: A signed or multi-release dependency jar is handled correctly (signature stripped/
  re-derived, MRJAR versioned entries preserved) or refused with a diagnostic naming why.
  **Validated (both legs)** — see `22-GATE-EVIDENCE.md` (criterion 4). Both shapes closed via **full
  support**, not the permitted refusal fallback: a real `jarsigner`-produced self-signed jar assembles
  with `*.SF`/`*.RSA` stripped + `META-INF/MANIFEST.MF` regenerated (`*-Digest` and `Sealed:` dropped,
  `Multi-Release` preserved) and executes `Ticket(1,"gold").label.length` → `4` on Scala 3.3.8 and 3.8.4
  (`SignedJarHygiene.kt` / `SignedJarHygieneTest` / `SignedJarAssemblerProofTest`, 22-05); a toy JEP 238
  MRJAR assembles with every `META-INF/versions/9/` class copy patched to carry the base `.tasty`'s 16-byte
  UUID (`[0, 69, 81, 125, 22, 117, -12, -4, 0, …]`), `Multi-Release: true` preserved, and executes
  `Coupon("SAVE10").codeLength()` → `6` against the JDK-21-resolved versioned copy on both legs
  (`MultiReleaseJarSupport.kt` / `MultiReleaseJarSupportTest` / `MultiReleaseJarAssemblerProofTest`,
  22-06). Unsigned / no-`versions` inputs proven byte-for-byte inert (derived-jar SHA-256 unchanged from
  `21-03-SUMMARY.md`).

### Delivery

- [x] **DELIVER-01**: A Scala 3 Gradle project adds Kettle with one configuration block and its Kotlin
  dependencies are automatically substituted with derived jars before `scalac` runs — via a Gradle
  **artifact transform** (not a Scala 3 compiler plugin: a `PluginPhase` runs after the frontend has fixed
  the classpath and loaded dependency symbols, so it physically cannot inject the Kotlin dep's TASTY).

  **Validated (both legs)** — see
  `.planning/phases/23-gradle-artifact-transform-delivery-caching/23-GATE-EVIDENCE.md` (criterion 1):
  `ConsumerTransformAcceptanceTest` (23-02) — a real nested `GradleRunner` build of a Scala 3 project
  applying `dev.kettle.consumer` + a normal `implementation("com.example:kettle-dataenum-fixture:1.0")` of
  a plain-kotlinc jar: `:compileScala` `SUCCESS` and a real JVM executes the compiled program to `8`
  against the transform's derived jar, with no manual step. `BUILD SUCCESSFUL` on `-PscalaTestVersion=3.3.8`
  (`43s`) and `3.8.4` (`24s`). Delivery is the `KettleDerivedJarTransform` `@CacheableTransform`
  (`dev.kettle.derived` custom attribute), invoking `ConsumerMain` out of process via `ExecOperations` —
  not a scalac plugin.
- [x] **DELIVER-02**: The derived jar for a given (dependency jar content hash, Kettle version, Scala 3
  version) is generated once and cached; an unchanged dependency does not regenerate, and incremental
  compilation (Zinc/Bloop) treats the derived jar as a stable binary dependency.

  **Validated (both legs)** — see `23-GATE-EVIDENCE.md` (criterion 2): `ConsumerTransformCachingTest`
  (23-03), 4 methods, each an isolated Gradle user home. Transform-run signal = `ConsumerMain`'s own
  `"Kettle: derived"` stdout marker. Second consecutive build: `:compileScala` `UP_TO_DATE`, marker count
  **`0`** (served from the transform cache). Unrelated-source touch: marker **`0`**. Dependency
  content-hash bump: marker **`>= 1`** (cache MISS). `scalaVersion` `@Input`-parameter bump on the
  identical jar: marker **`>= 1`** on both builds (cache MISS). Gradle's transform-output cache key
  `(input hash + @Input params)` satisfies the `(jar hash, Kettle version, Scala version)` triple with no
  hand-rolled cache. Proven at transform-cache-invalidation granularity (not Zinc per-file).
- [x] **DELIVER-03**: The consumer pipeline runs **headless** — a plain entry point plus a
  `ConsumerJarOracle` test harness (a published-jar analogue of v1.0/v1.1's `ScalaOracle`) — independent of
  the Gradle plugin, so pipeline bugs and delivery bugs stay separable.

  **Validated (both legs)** — see `23-GATE-EVIDENCE.md` (criterion 3): `checkConsumerPurity` (23-04), a new
  `kettle-consumer` task using the same four-classpath filename-scan idiom as `checkModelPurity` /
  `checkFrontendPurity`, denylist keyed on the measured-real Gradle 9.6.1 API jar names
  (`gradle-api-`, `gradle-test-kit-`, `gradle-installation-beacon-`). `BUILD SUCCESSFUL` — zero
  `org.gradle` artifacts on any `kettle-consumer` classpath; green on both legs in the phase gate.
  `grep -rn "org.gradle" kettle-consumer/src/main/` → none. `kettle-consumer/src/main` byte-unchanged this
  phase (only its `build.gradle.kts` gained the gate). The transform action shells out to `ConsumerMain`
  as a plain `main()`.

### Consumer-Side Parity

- [x] **CPARITY-01**: The core v1.0 surface consumed from a plain published jar — classes/interfaces/
  inheritance, generics with variance, objects/companions, top-level functions and properties, method
  bodies (body-less `DEFDEF` dispatching to the real bytecode already on the classpath) — compiles and
  **executes** from a real Scala 3 consumer, both matrix legs.
  **Validated (both legs)** — see `20-GATE-EVIDENCE.md` (criterion 3): `CoreSurfaceProofTest` (20-06)
  drives the real `MetadataModuleExtractor`'s `KModule` into the derived-jar assembler; a real Scala 3
  consumer compiles `-Werror` and executes a concrete value for a plain class (`p.x + p.sum() == 4`), both
  variance directions (`Crate<out T>` widening to `7`, `Sink<in T>` narrowing to `1`), interface
  inheritance (`"hi bob"`), an object + companion (`Registry`/`Widget.create(5).id == 5`), and the
  `@JvmMultifileClass` facade (`alpha(1)+beta(3)+alphaTag.length == 13`) — identically on Scala 3.3.8 and
  3.8.4, `runtimeBacking.skipped` empty, zero front-end diagnostics.
- [x] **CPARITY-02**: Kotlin data classes and enums consumed from a plain published jar work as Scala 3
  case classes / enums — `apply`/`unapply`/`copy`, `values` — real JVM execution, both legs.
  **Validated (both legs)** — see `21-GATE-EVIDENCE.md` (criterion 2): `DataEnumSealedProofTest` drives the
  real `kettle-consumer` assembler and executes `Money`'s `copy`/pattern-match-`unapply` round-trip (`8`),
  `Suit.values.length + fromOrdinal(2).ordinal` (`5`), and the bodied-entry enum
  `Palette.values.length + valueOf("GREEN").ordinal` (`4`) — identically on Scala 3.3.8 and 3.8.4.
- [x] **CPARITY-03**: Kotlin sealed hierarchies (multi-file, nested) consumed from a plain published jar
  are exhaustiveness-checked in Scala 3 `match` at every level, both legs.
  **Validated (both legs)** — see `21-GATE-EVIDENCE.md` (criterion 2): the genuinely multi-file, two-level
  `Shape`/`Circle`/`Polygon`/`Square`/`Triangle` hierarchy is exhaustively matched at both levels
  (`area(Circle(1)) + area(Square(2)) + area(Triangle(3, 4)) == 33`), with a falsifiable exhaustivity
  control (dotty `E029`, both legs) and `SealedRefusalTest`'s cross-class refuse-to-seal negative control
  (a missing subclass degrades to an unsealed parent with a located diagnostic, never a dangling `@Child`).
- [x] **CPARITY-04**: Kotlin extension functions and context parameters consumed from a plain published jar
  resolve via Scala 3 dot-syntax / `using` clauses and execute, both legs.
  **Validated (both legs)** — see `22-GATE-EVIDENCE.md` (criterion 1): via the real `kettle-consumer`
  assembler over 22-01's plain-kotlinc `extContextFixture` jar, a real Scala 3 consumer executes
  `Point(3,4).doubled().x` → `6` (plain extension function, dot-syntax), `weight(5)` with an implicit
  `given Logger` → `15` and `weight(using myLogger)(5)` (explicit leading `using` clause) → `15` (context
  parameter), and `(Point(1,1) + Point(2,2)).x` → `3` (extension **operator** via symbolic Scala 3 syntax)
  — identically on Scala 3.3.8 and 3.8.4 (`ExtensionContextParamProofTest`, 22-01;
  `ExtensionOperatorAliasProofTest`, 22-02). The operator alias routes through a Kettle-authored
  `Point$package$` facade `Forwarder` (`INVOKESTATIC` to the real `PointKt.plus`); the dependency jar's own
  `PointKt.class`/`WeighingKt.class` are SHA-256-identical before and after assembly.
  `attribution.runtimeBacking.skipped` empty for every construct, both legs.
- [x] **CPARITY-05**: `scala.deriving.Mirror` derivation works for types consumed from a plain published
  jar, both legs.
  **Validated (both legs)** — see `22-GATE-EVIDENCE.md` (criterion 2): `MirrorFormalValidationTest` (22-03)
  — CPARITY-05's OWN dedicated evidence, independent of Phase 21's opportunistic `DataEnumSealedProofTest`
  proof — derives and EXECUTES `summon[Mirror.ProductOf[Money]].fromProduct((11,"USD"))` (both fields:
  `amount` → `11`, `currency` → `"USD"`) and `summon[Mirror.SumOf[Shape]].ordinal` (measured, discriminating:
  `Circle(1)` → `1`, `Square(2)` → `0`) from the plain `dataEnumSealedFixture` jar via the real assembler,
  on Scala 3.3.8 and 3.8.4. Zero hand-rolled `scala.deriving.Mirror` instance in any module's `src/main`
  (falsifiable pin: a measured 10-file baseline for the standard companion Mirror-surface synthesis sites);
  scalac synthesizes the `given Mirror` at the consumer site from the pickled companion surface, exactly as
  for a native case class.
- [x] **CPARITY-06**: The v1.1 fidelity surface (nullable types, operators, delegated properties, companion
  factories, default arguments, `typealias`, interface delegation, inner classes, `@JvmInline value class` /
  unsigned primitives, generic-constructor inference) is layered onto the consumer path additively as reach
  allows; anything not reached stays a located skip-with-warning with a Java-interop fallback, never a
  silent gap — a "refuse more, ship less" close is an acceptable milestone outcome (v1.1 precedent).
  **Validated (both legs)** — see `24-GATE-EVIDENCE.md` (criterion 3) and
  `.planning/phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-REACH-LEDGER.md`: all 10 v1.1
  construct groups have a SHIPPED slice on both Scala 3 matrix legs (`FidelityReachProofTest`,
  `InnerClassConsumerProofTest`, `ValueClassConsumerProofTest`) — nullable types (`NullableHolder` → `3`),
  class-member operators (`Vec + Vec` → `3`), delegated/mutable properties (`Config` → `"L1|9"`), companion
  factories (`Widget` → `5`), default arguments (`Prefs` → `"dark/14/false|light/14/false|light/20/false"`),
  monomorphic `typealias` incl. alias-to-nested-type (`LeafAlias` → `21`), interface delegation
  (`CachingRepo` → `5`), single-level non-generic-outer inner classes (`Outer.Inner.describe()` →
  `"x:5"`), the `@JvmInline value class` top-level-`fun` slice + unsigned primitives (`render(mint(42L))` →
  `"user-42"`, `twice(21)` (UInt) → `42`), and generic-constructor inference (shipped in v1.1,
  front-end-agnostic). A "refuse more, ship less" close: 1 LOCATED SKIP (generic-outer inner class,
  `isOuterGeneric`) and a bounded set of REFUSED cases — every one a pre-existing v1 representability limit
  matching the IR-plugin path exactly (generic `typealias`; generic-supertype delegation and any
  `class X : Interface<Concrete>`, the pre-existing `APPLIEDtpt`/162 pickler gap; companion-`apply`
  arbitrary-subset default omission; nested-class default omission; every value-class shape outside the
  top-level-`fun` slice, located `FUTURE-05`) — never a new gap, never silent. The
  `MetadataTypeMapper.classifierRef` dot-vs-`$` nested-classifier gap (carried since Phase 20) is CLOSED
  (24-01), unblocking Arrow's own nested `Either.Left`/`Ior.Both` shapes.

### Validation

- [x] **CVALID-01**: **Arrow**, consumed as its own real published jars (no Kettle plugin anywhere in
  Arrow's build), produces derived jars against which a real Scala 3 consumer compiles `-Werror` and
  executes on **both** matrix legs — the milestone's falsifiable acceptance bar (mirrors v1.0 Phase 8 /
  v1.1 Phase 18).
  **Validated (both legs)** — see `24-GATE-EVIDENCE.md` (criterion 1): the real published
  `io.arrow-kt:arrow-core-jvm:2.2.3.jar`, resolved from Maven Central (Arrow's own build grep-asserted free
  of `dev.kettle` — `ArrowGlueFixtureHygieneTest`), produces a derived jar through the real
  `DerivedJarAssembler` that a real Scala 3 consumer compiles `-Werror` and EXECUTES on Scala 3.3.8 AND
  3.8.4 — `ArrowConsumerProofTest` (headless, 8 tests, both legs: `Either`/`Option`/`Ior` exhaustive
  matching, `Either.swap()`, declaration-site variance, a real Arrow extension function) AND
  `ArrowTransformAcceptanceTest` (end-to-end via the real `dev.kettle.consumer` Gradle plugin, both legs:
  `:compileScala` `SUCCESS`, `TASTY` attribute on the substituted `arrow-core-jvm` jar, executed
  `Right(42),Left(negative: -7);Some(Hello from Kettle!),None;Left(no scores provided),Right(5),Both(both
  scores provided, summing, 7);1;99`). `-Ycheck:all` PASSED on BOTH legs (exceeding the "at least one leg"
  bar).
- [x] **CVALID-02**: A version-skew slice — the same fixture library published by at least two different
  kotlinc majors — is consumed correctly (or cleanly skipped-with-diagnostic) on both matrix legs, plus a
  `-Ycheck` pass on the generated TASTY.
  **Validated (both legs)** — see `24-GATE-EVIDENCE.md` (criterion 2): one `kettle.skew.*` fixture compiled
  TWICE by two genuinely different real kotlinc majors — the pinned Kotlin Gradle Plugin 2.4.0
  (`@Metadata mv=[2,4,0]`) and a REAL `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` 1.9.25
  (`mv=[1,9,0]`, no synthetic fallback) — `VersionSkewConsumerProofTest`: BOTH jars derived with ZERO
  front-end diagnostics / ZERO runtime-backing skips and CONSUMED CORRECTLY, a real Scala 3 consumer of
  `Pair2`/`Season`/`Box`/`Node` compiling `-Werror` and executing `2|2|7|A3|By` on Scala 3.3.8 AND 3.8.4.
  `-Ycheck:all` PASSED on the kotlinc-1.9.25 generated TASTY on BOTH legs.

## v2 Requirements

Deferred, tracked, not in this roadmap.

### From v1.1 (deferred to v2 by explicit user decision)

- **BOUNDS-01**: rung-3 runtime round-trip for all-interface multiple-upper-bound types (Kotlin↔Scala
  `erasedGlb` erasure divergence + Kettle's `JvmErasure` Object-erasure). Emission half shipped in v1.1.
- **BOUNDS-02**: f-bounded type parameters, class-level and method-level (a `classLevelTypeParam` TASTY tag
  bug + the same erasure residual).
- Value-class deep-cut (generic/nullable/`Any` position, non-primitive underlying, nested, interface-
  implementing, `kotlin.Result`); unsigned-arithmetic semantics; abstract-member default arguments.

### From v1.2 scoping

- **`.klib` input** — Kotlin/Native / Multiplatform container format; a genuinely separate binary
  format/problem. v1.2 committed scope is `.class` + `kotlin-metadata-jvm` (JVM domain) only.
- **Scala 2 → TASTY** — a post-hoc `.class` + Scala 2 pickled-metadata reader; structurally the same class
  of "read a compiled artifact, no build cooperation" as v1.2's Kotlin path, but a different metadata
  format. Still deferred (sequencing choice, not a rejection).
- **Full transitive Kotlin dependency emit** — v1.2 MVP does direct deps + resolve-only for transitive
  supertypes; emitting derived jars for the whole transitive graph is a follow-on.
- **sbt / Mill delivery plugins** — v1.2 ships the Gradle artifact transform; other build tools follow the
  same headless `kettle-consumer` core.

## Out of Scope

| Feature | Reason |
|---------|--------|
| A Scala 3 compiler plugin as the delivery mechanism | A `PluginPhase` runs after the classpath is fixed and dependency symbols loaded — it cannot inject the Kotlin dep's TASTY; also drags `kotlin-metadata-jvm`/ASM into dotc and forces a fragile per-binary-version dotc dependency. Research-confirmed. |
| Reconstructing expression-level Kotlin method bodies | Unnecessary and the top anti-feature — the consumer already has the real kotlinc bytecode on its runtime classpath; body-less `DEFDEF` + real dispatch (v1.0 Phase 7) still works |
| Changing `kettle-mapper` / `kettle-tasty-emitter` pickler beyond one additive `KSourceLocation` tolerance | The whole point of the milestone is that the Scala-shape / refusal / pickler logic is front-end-agnostic and reused; a needed mapper change is a signal the front-end isn't populating `kettle-model` faithfully |
| Coroutines / `suspend`, KMP `expect`/`actual` | Permanently out of scope (no Scala 3 equivalent / JVM-only project), unchanged from v1.0/v1.1 |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| CSPIKE-01   | Phase 19 | Validated |
| EXTRACT-01  | Phase 20 | Validated |
| EXTRACT-02  | Phase 20 | Validated |
| EXTRACT-03  | Phase 20 | Validated |
| EXTRACT-04  | Phase 22 | Validated |
| EXTRACT-05  | Phase 20 | Validated |
| EXTRACT-06  | Phase 20 | Validated |
| DJAR-01     | Phase 21 | Validated |
| DJAR-02     | Phase 21 | Validated |
| DJAR-03     | Phase 21 | Validated |
| DJAR-04     | Phase 22 | Validated |
| DELIVER-01  | Phase 23 | Validated |
| DELIVER-02  | Phase 23 | Validated |
| DELIVER-03  | Phase 23 | Validated |
| CPARITY-01  | Phase 20 | Validated |
| CPARITY-02  | Phase 21 | Validated |
| CPARITY-03  | Phase 21 | Validated |
| CPARITY-04  | Phase 22 | Validated |
| CPARITY-05  | Phase 22 | Validated |
| CPARITY-06  | Phase 24 | Validated |
| CVALID-01   | Phase 24 | Validated |
| CVALID-02   | Phase 24 | Validated |

**Coverage:**
- v1.2 requirements: 22 total
- Mapped to phases: 22 ✓ (Phase 19: CSPIKE-01 · Phase 20: EXTRACT-01/02/03/05/06, CPARITY-01 · Phase 21:
  DJAR-01/02/03, CPARITY-02/03 · Phase 22: EXTRACT-04, DJAR-04, CPARITY-04/05 · Phase 23: DELIVER-01/02/03 ·
  Phase 24: CPARITY-06, CVALID-01/02)
- Unmapped: 0
- Validated: 22 (CSPIKE-01 · EXTRACT-01/02/03/04/05/06 · CPARITY-01/02/03/04/05/06 · DJAR-01/02/03/04 · DELIVER-01/02/03 · CVALID-01/02) — Pending: 0
- Every requirement maps to exactly one phase; no orphans, no duplicates. The closing/validation
  requirements (CVALID-01, CVALID-02) and the additive-reach requirement (CPARITY-06) belong to the final
  phase (24).

---
*Requirements defined: 2026-09-04*
*Last updated: 2026-09-05 — Phase 20 closed: EXTRACT-01/02/03/05/06 + CPARITY-01 Validated, backed by
20-GATE-EVIDENCE.md*
*Last updated: 2026-09-05 — Phase 21 closed: DJAR-01/02/03 + CPARITY-02/03 Validated, backed by
`.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-GATE-EVIDENCE.md`*
*Last updated: 2026-09-05 — Phase 22 closed: EXTRACT-04 + DJAR-04 + CPARITY-04/05 Validated, backed by
`.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-GATE-EVIDENCE.md`*
*Last updated: 2026-09-06 — Phase 23 closed: DELIVER-01/02/03 Validated, backed by
`.planning/phases/23-gradle-artifact-transform-delivery-caching/23-GATE-EVIDENCE.md`*
*Last updated: 2026-09-06 — Phase 24 closed: CPARITY-06, CVALID-01, CVALID-02 Validated, backed by
`.planning/phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-GATE-EVIDENCE.md`. v1.2
"Consumer-Side TASTY Generation" milestone COMPLETE: 22/22 requirements Validated, 0 Pending.*
