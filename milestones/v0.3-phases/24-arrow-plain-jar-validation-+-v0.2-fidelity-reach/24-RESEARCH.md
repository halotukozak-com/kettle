# Phase 24: Arrow Plain-Jar Validation + v0.2 Fidelity Reach - Research

**Researched:** 2026-09-06
**Domain:** Consuming a real, already-published plain Kotlin jar (`io.arrow-kt:arrow-core`) through the
Kettle consumer-side pipeline; layering the v0.2 fidelity surface onto that path; the v0.3 milestone's
falsifiable acceptance gate.
**Confidence:** HIGH for the measured artifact facts (Arrow jar shape, bytecode version, `@Metadata`
version, second-kotlinc availability, `-Ycheck` spelling, the two carried-forward code gaps). MEDIUM for
the effort tags on the v0.2 reach list (the mapper/emitter logic exists and is front-end-agnostic, but no
metadata-path fixture has exercised most of it end-to-end).

## Summary

Every hard measurement in this phase went the *easy* way. The real published `arrow-core` JVM artifact
(`io.arrow-kt:arrow-core-jvm:2.2.3`, already in the local Gradle cache, exact match with `ARROW-PIN.md`)
is a **plain jar — not signed, not multi-release** — compiled to **Java 8 bytecode (class major 52)**,
which means it carries **no `PermittedSubclasses` attribute anywhere**. Its `@Metadata` is `mv=[2,2,0]`,
comfortably below Kettle's pinned reader ceiling `[2,4,0]`, so `readLenient` reads it cleanly with **no
module-level version-skew diagnostic**. `arrow-core-jvm` pulls only three tiny sibling jars
(`arrow-atomic-jvm`, `arrow-annotations-jvm`, `arrow-exception-utils-jvm`, ~5-34 KB each) plus
`kotlin-stdlib:2.4.0`.

Two things do need real work. **(a)** The `MetadataTypeMapper.classifierRef` dot-vs-`$` gap (carried
unexercised since Phase 20) **will** surface: Arrow's `Either`/`Ior` sealed subclasses are nested classes
(`Either.Left`, `Ior.Both`, …) and `classifierRef` resolves the raw dot-joined metadata name against a
`$`-joined `ClasspathIndex`, producing a spurious "unresolved classifier" diagnostic (and, for a *nested
value class*, a silently-missed `isValueClass`). The drop-in fix — the same `ClassName.toAsmInternalName()`
normalization `MetadataClassExtractor` already applies at its own resolve sites — is a
`kettle-metadata-frontend/src/main`-only change. **(b)** Phase 23's Gradle transform derives *every*
`@Metadata`-bearing jar on the classpath, which now includes the real `kotlin-stdlib` (an MRJAR with
`@Metadata` on every class) — it must be made to skip the Kotlin stdlib/reflect family.

The v0.2 fidelity reach (CPARITY-06) is mostly "add a plain-kotlinc fixture, run it through the real
pipeline rung-3 on both legs, confirm the already-written mapper logic fires from a metadata-sourced
`KModule`". Nullable types, `typealias`, interface delegation, class-member operators, delegated/mutable
properties, companion factories, and default arguments are all low-effort. Inner classes are the first real
code-exercise (the `$outer`-param synthesis in `MetadataClassExtractor` is fully general but has *never*
been fixture-tested). `@JvmInline value class` is medium and partly out of v0.2's own scope. A second real
kotlinc for CVALID-02 **is** obtainable (`kotlin-compiler-embeddable-1.9.25`/`2.1.0` via a direct
`K2JVMCompiler` `JavaExec`).

**Primary recommendation:** Close the `classifierRef` gap early (small, well-understood, unblocks the
Arrow sealed surface cleanly). Do the Arrow gate through the **headless** `DerivedJarAssembler` +
`ConsumerJarOracle` path first (feed only `arrow-core-jvm.jar` as `plainJar`, everything else resolve-only),
then one full `dev.kettle.consumer` Gradle-plugin end-to-end run after adding the stdlib denylist. Document
EXTRACT-02's `PermittedSubclasses` as still-deferred with the measured reason (real Arrow is Java 8 — the
attribute does not exist to consume). Attempt the v0.2 reach in the order below; "refuse more, ship less"
naturally lands after inner classes or a partial value-class.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**The Arrow gate (CVALID-01)**
- **Real published `io.arrow-kt:arrow-core`, resolved from Maven Central**, NOT the vendored source
  subset `examples/arrow-showcase/kotlin-lib` compiles locally. The exact version and its transitive
  shape (does it pull `arrow-annotations` / `arrow-atomic`; is the jar an MRJAR; is it signed; is it a
  plain JVM jar or a `-jvm` variant of a multiplatform module) is a **research question** — resolved
  below.
- The consumer exercises at minimum `Either` / `Option` / `Ior`, extension functions, and
  generics-with-variance. The existing `examples/arrow-showcase/scala-consumer/Main.scala` is the
  starting point for the consumer program — re-pointed at the derived jar via the `dev.kettle.consumer`
  Gradle plugin (Phase 23) rather than the vendored-lib path.
- **`-Ycheck` on the generated TASTY**: `ConsumerJarOracle.run` already takes
  `options: List<String> = listOf("-Werror")` — pass `listOf("-Werror", "-Ycheck:all")` (confirm the
  exact flag spelling for both 3.3.8 and 3.8.4 in research; `-Ycheck:all` is the long-standing dotty
  form). At least one leg per criterion 1 and 2.
- **kotlin-stdlib on the consumer classpath — the first real exercise of this** (flagged since Phase 23's
  C4). Arrow's runtime classpath pulls `org.jetbrains.kotlin:kotlin-stdlib`, which HAS `@Metadata` and IS
  an MRJAR. **Decision: the transform must NOT derive kotlin-stdlib** — a Scala 3 consumer never consumes
  Kotlin stdlib types as native Scala, stdlib is huge, and it is a large MRJAR. The mechanism (an explicit
  skip for `org.jetbrains.kotlin:kotlin-stdlib*` / `kotlin-reflect` / `kotlin-stdlib-jdk*` coordinates in
  `KettleDerivedJarTransform`, or — cleaner — transform only the artifacts the consumer configuration
  *directly* declares, not transitive runtime libraries) is a **research/planning decision**. Whichever
  mechanism: kotlin-stdlib passes through unchanged and is on the consumer's runtime classpath for
  `Intrinsics` etc.

**Version-skew slice (CVALID-02)**
- "At least two different kotlinc majors." **Preferred: at least one genuinely different real kotlinc**
  (e.g. a 1.9.x-built fixture jar alongside the pinned-2.4.0 one) if a second kotlinc is obtainable in the
  build environment. **Fallback: the synthetic `-Xmetadata-version` / metadata-version-patch technique
  Phase 19 established** (`MetadataVersionGroundTruthTest`, permanent) to simulate the skew — documented
  explicitly as synthetic if a real second kotlinc isn't available, not silently substituted. Research
  decides which is feasible here.
- The skew fixture is a SMALL library (not Arrow) — its own construct surface just needs to be broad
  enough that a metadata-shape difference between the two kotlinc majors would actually surface. Reuse an
  existing fixture shape (`coreFixture` / `dataEnumSealedFixture`) if it serves.
- "Consumed correctly OR cleanly skipped-with-diagnostic" — either outcome ticks CVALID-02, as long as
  the skip is located and carries a Java-interop fallback (never a silent gap).

**v0.2 fidelity reach (CPARITY-06) — "refuse more, ship less" pre-blessed**
- **Attempt, in rough reach order** (each: a small plain-kotlinc fixture through the real consumer
  pipeline, rung-3 both legs where it works, a located skip-with-warning where it doesn't):
  nullable types / nullable-primitive boxing; operators (class-member — extension operators already
  shipped in Phase 22); delegated & mutable properties; companion factory methods; default arguments
  (`copy()` / non-trailing / constructor); `typealias`; interface delegation; inner classes;
  `@JvmInline value class` + unsigned primitives; generic-constructor inference.
- **The `MetadataTypeMapper.classifierRef` nested-class-name (dot-vs-`$`) gap** — carried forward
  unexercised since Phase 20 — **will surface here** if any fidelity-reach fixture (inner classes,
  typealias to a nested type) or the Arrow surface references a nested classifier through the mapper's own
  resolve path. **This phase must either close that gap (apply the same `toAsmInternalName()`
  normalization `MetadataClassExtractor` already uses, at `MetadataTypeMapper.classifierRef`'s resolve
  call site — a `kettle-metadata-frontend` change, NOT a pickler-boundary change) or explicitly defer it
  with a located diagnostic.** Prefer closing it — it's a small, well-understood normalization and
  `MetadataClassExtractor` already proves the fix shape.
- **EXTRACT-02's `PermittedSubclasses` partial** (captured-but-unconsumed since Phase 20) — Arrow's
  `Option`/`Either`/`Ior` are real Kotlin `sealed` classes with real JVM `PermittedSubclasses`
  attributes. If the derived-jar assembly needs that attribute consumed/patched for the sealed hierarchy
  to typecheck `-Werror` on the consumer side (as v0.1's FIDELITY-12 needed on the plugin path), **close
  it here**; otherwise document it as still-deferred with the reason.
- Constructs that don't clear the rung-3 bar in the reach budget: located skip-with-warning +
  Java-interop fallback, recorded in the gate evidence and the parity doc. Not a phase failure.

**Production-code boundary**
- `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` `src/main` stay **byte-unchanged** — same as
  Phase 23, **no pre-blessed exception this phase**. Anything that looks like it needs a mapper/pickler
  change is a signal the metadata front-end isn't populating `kettle-model` faithfully — fix the
  front-end (`kettle-metadata-frontend/src/main`), which IS in scope, as are `kettle-consumer/src/main`
  and `kettle-gradle-plugin/src/main`.
- `kettle-compiler-plugin/src/main` (the IR oracle) may be touched ONLY if the differential equivalence
  suite finds a genuine pre-existing bug in the oracle itself — with that finding named.

**The falsifiable framing**
- This is a GATE. If Arrow-core as a real published jar genuinely cannot be consumed on both legs even
  after reasonable front-end fixes, that is a **milestone finding** to surface. The "refuse more, ship
  less" latitude applies to the *v0.2 fidelity reach* (CPARITY-06) and to *individual skew outcomes*
  (CVALID-02), NOT to CVALID-01's core `Either`/`Option`/`Ior` surface — that must actually compile
  `-Werror` and execute, or the milestone doesn't close clean.

**Bookkeeping discipline**
- Phase 24 requirement IDs: CVALID-01, CVALID-02, CPARITY-06. Non-closing plans carry `requirements: []`;
  only the designated closing plan ticks all three, only after all four ROADMAP success criteria hold
  with evidence.
- Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every `gsd-tools` call.
- Sequential plan execution (concurrent-Gradle-build hazard); doubly so where nested `GradleRunner`
  builds are involved.
- Both matrix legs for every rung-3 measurement; `-Ycheck` on at least one.

### Claude's Discretion
- Plan decomposition (how many plans; how the Arrow gate, the skew slice, the fidelity-reach fixtures,
  and the classifier-gap fix are grouped and ordered).
- The exact fidelity-reach budget — how many v0.2 constructs to attempt before calling "refuse more,
  ship less" on the remainder.
- Whether the Arrow consumer runs through the real `dev.kettle.consumer` Gradle plugin (Phase 23)
  end-to-end, or through `ConsumerJarOracle` + a headless `DerivedJarAssembler` call, or both. Recommend:
  at least the headless rung-3 path for every construct, plus one full Gradle-plugin end-to-end Arrow run
  for CVALID-01's "as a dependency" wording.
- Exact fixture source beyond the shapes above.

### Deferred Ideas (OUT OF SCOPE)
- sbt / Mill / scala-cli plugins reusing headless `kettle-consumer` — v0.4+.
- v0.4 consumer-side Scala 3 compiler plugin reading Kotlin metadata directly — post-v0.3.
- BOUNDS-01 / BOUNDS-02 (deferred to v2 in v0.2) — not revisited here.
- The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy (21-05) — cleanup, not
  required.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| **CVALID-01** | Arrow, consumed as its own real published jars (no Kettle in Arrow's build), produces derived jars against which a real Scala 3 consumer compiles `-Werror` and executes on **both** matrix legs — the milestone's falsifiable bar, with a `-Ycheck` pass on ≥1 leg. | Measured Arrow artifact shape (§ Resolved Measurements #1) — plain jar, Java 8, no `PermittedSubclasses`, `mv=[2,2,0]` reads clean; the `classifierRef` fix (#5) unblocks the sealed surface; the stdlib denylist (#2) keeps the transform sane; headless path uses the existing `DerivedJarAssembler.assemble(plainJar, classpath, …)` shape. |
| **CVALID-02** | A version-skew slice — the same fixture library published by ≥2 different kotlinc majors — consumed correctly OR cleanly skipped-with-diagnostic on both legs, plus a `-Ycheck` pass. | Real second kotlinc IS obtainable (#3: `kotlin-compiler-embeddable-1.9.25`/`2.1.0` via direct `K2JVMCompiler` `JavaExec`); synthetic `-Xmetadata-version` fallback (`MetadataVersionGroundTruthTest`) documented. Both directions are ≤ the `[2,4,0]` reader ceiling → `readLenient` clean. |
| **CPARITY-06** | The v0.2 fidelity surface layered onto the consumer path additively as reach allows; unreached constructs stay located skip-with-warning + Java-interop fallback. | Reach-ordered list with effort tags (#7); most mapper logic is already written and front-end-agnostic (SPIKE-VERDICT §4 field table); the `classifierRef` fix (#5) is a shared prerequisite; inner-class `$outer` synthesis exists but is untested (#7 row 8). |
| (ROADMAP criterion 4, no own ID) | Full downstream gate + differential-equivalence suite green both legs; `REQUIREMENTS.md` traceability + `FEATURE-PARITY.md` reflect final v0.3 status. | `.planning/FEATURE-PARITY.md` is the single parity doc (no per-milestone file; v0.2 used the same one) — add a "Consumer-Side (v0.3)" section. Differential suite = `DifferentialEquivalenceTest` + `DataEnumSealedDifferentialTest` in `kettle-compiler-plugin/src/test`. |
</phase_requirements>

## Resolved Measurements (the seven research questions)

### 1. Real `io.arrow-kt:arrow-core` shape — MEASURED, HIGH confidence

Probed directly against the copy already in `~/.gradle/caches/modules-2/.../io.arrow-kt/`, cross-checked
against Maven Central `maven-metadata.xml` and `ARROW-PIN.md`.

| Fact | Value |
|------|-------|
| Current stable version | **2.2.3** (2.3.0 has only `-alpha.*` as of 2026-09; `ARROW-PIN.md` pins 2.2.3, Kotlin 2.4.0 — exact match, no drift) |
| Resolvable JVM artifact | `arrow-core` is a KMP root (`.module` + `.pom`, **no jar**). Gradle variant-selects **`io.arrow-kt:arrow-core-jvm:2.2.3`** → `arrow-core-jvm-2.2.3.jar` (171 entries). A plain-Maven consumer resolving `arrow-core` gets `arrow-core-jvm` transitively via the `.module` metadata. |
| Signed? | **NO** — no `META-INF/*.SF` / `*.RSA` / `*.DSA` / `*.EC`. `SignedJarHygiene` path is a byte-for-byte no-op. |
| MRJAR? | **NO** — no `META-INF/versions/`. `Multi-Release` absent from the manifest. `MultiReleaseJarSupport` path is a no-op. |
| Manifest | `Manifest-Version: 1.0` + `Automatic-Module-Name: arrow.core` only. |
| Bundled | `META-INF/io.arrow-kt_arrow-core.kotlin_module` (module-visibility metadata; the front-end already ignores `.kotlin_module`). |
| **Bytecode version** | **class file major 52 = Java 8** for every class checked (`Either`, `Option`, `Ior`, `Either$Left`, `EitherKt`, `EitherKt__EitherKt`). |
| **`PermittedSubclasses`** | **ABSENT** on `Either` / `Option` / `Ior` (and anywhere — JEP 409 sealing is only emitted at `-jvm-target 17+`). `Either` is a plain `ACC_PUBLIC ACC_ABSTRACT` class; sealed-ness lives only in `@Metadata` (`Modality.SEALED` + `sealedSubclasses`). See #6. |
| `@Metadata` version | **`mv=[2,2,0]`** on `Either` (spot-checked; Arrow 2.2.3 built with Kotlin 2.4.0, metadata format 2.2). `[2,2,0] < [2,4,0]` reader ceiling → `readLenient` reads cleanly, **zero module-level version diagnostic**, no lenient-drop risk. |
| Transitive deps (from `arrow-core-jvm-2.2.3.pom`) | `arrow-atomic-jvm:2.2.3` (13 entries, ~34 KB), `arrow-annotations-jvm:2.2.3` (9 entries, ~5 KB), `arrow-exception-utils-jvm:2.2.3` (9 entries, ~5 KB), `org.jetbrains.kotlin:kotlin-stdlib:2.4.0` (compile + runtime). All three sibling jars carry `@Metadata`. |
| Multi-file class facades | **YES** — `arrow/core/EitherKt.class` is a `MultiFileClassFacade` (`@Metadata k=4`); `arrow/core/EitherKt__EitherKt.class` is a `MultiFileClassPart` (`k=5`). `IorKt`, `OptionKt`, `NonEmptyListKt` similar. Pitfall 4 applies — but `MetadataModuleExtractor` **already handles** `FileFacade` / `MultiFileClassPart` / `MultiFileClassFacade` in its `when` (`MetadataModuleExtractor.kt:96,117,141`), proven in Phase 20's `@JvmMultifileClass` CoreSurfaceProofTest. |
| Nested classes | `Either$Companion`, `Either$Left`, `Either$Right`, `Ior$Left`, `Ior$Right`, `Ior$Both`, `Option$Companion`. `@Metadata.sealedSubclasses` reports these DOT-joined (`arrow/core/Either.Left`) — **forces the `classifierRef` gap, see #5.** |
| Consumable surface | Mirrors `examples/arrow-showcase/scala-consumer/Main.scala`'s Arrow section: `Either.Left`/`Right` construct + exhaustive match, `Either.swap()`, `Option`/`Some`/`None` (with `None` an `object`), `Ior.Left`/`Right`/`Both` three-way match, extension functions that don't take `kotlin.jvm.functions.FunctionN` (`left`, `right`, `merge`), generics-with-variance (`Either<out A, out B>`). `EitherKt.flatMap`/`getOrElse`/`recover` etc. take `Function1`/`Function2` and are **already refused** (v0.1 registry) — the consumer program must not call them. |

**Fixture-build hygiene:** `arrow-core-jvm` is a real Maven Central artifact — nothing in this phase builds
Arrow, so "grep the fixture build for `dev.kettle`" is trivially satisfied (there is no Arrow build). The
grep-assert target is any *glue* fixture (see below).

**Glue library:** `Main.scala`'s Arrow section calls helper functions (`parsePositive`, `lookupGreeting`,
`noScores`/`oneScore`/`bothScores`) that live in the *vendored* `com.example.showcase` lib, not in Arrow.
For CVALID-01 either (a) the Scala consumer calls Arrow directly (`arrow.core.Either.Right(99)`,
`arrow.core.Some("x")`, `arrow.core.None`, pattern-match), OR (b) add a small **plain-kotlinc glue fixture
source set** (`arrowGlueFixture`, depends on `arrow-core`, no Kettle) providing those helpers, itself run
through the derived-jar pipeline (exercises "a consumer of Arrow, derived"). Recommend (b) — it mirrors the
existing showcase exactly and is the more honest "consumed as a dependency" shape.

### 2. kotlin-stdlib handling — CONFIRMED hazard, concrete design below

- `kotlin-stdlib-2.4.0.jar` (already cached): **`Multi-Release: true`**, `META-INF/versions/9/module-info.class`
  (only a module-info, no versioned classes), `@Metadata` on essentially every class, manifest carries
  `Implementation-Title: kotlin-stdlib` + `Kotlin-Runtime-Component: Main` + `Kotlin-Version: 2.4`, and
  `META-INF/kotlin-stdlib.kotlin_module` / `-jdk7` / `-jdk8`.
- Phase 23's `KettleDerivedJarTransform.transform()` guards only on "carries **any** `kotlin/Metadata`
  constant-pool marker" → stdlib passes that guard → **would be sent to `ConsumerMain` and
  `DerivedJarAssembler.assemble()`**. Catastrophic: stdlib is large, full of constructs the front-end
  refuses, slow, and a Scala 3 consumer must keep `kotlin.collections.*` etc. as Java-interop, never
  native Scala. This is Phase 23 concern **C4**, now due.

**Recommended mechanism — filename/manifest denylist in `KettleDerivedJarTransform`** (mirrors the
`checkConsumerPurity` filename-scan idiom; keeps `kettle-consumer/src/main` byte-unchanged since the change
is in `kettle-gradle-plugin/src/main`):

```
transform(): if the input jar is a Kotlin runtime jar → outputs.file(input); return   // pass-through, same as the non-@Metadata branch

"Kotlin runtime jar" = jar name starts with any of:
    kotlin-stdlib, kotlin-stdlib-jdk7, kotlin-stdlib-jdk8, kotlin-stdlib-common,
    kotlin-reflect, kotlinx-coroutines-, annotations-   (org.jetbrains:annotations)
  OR its META-INF/MANIFEST.MF contains a "Kotlin-Runtime-Component:" line
  OR it contains META-INF/kotlin-stdlib*.kotlin_module
```

The manifest / `.kotlin_module` checks are the robust backstop (a renamed/relocated stdlib still trips
them). Add a `kettle-gradle-plugin` test (`ConsumerTransform*` family) with a real `kotlin-stdlib` on the
fixture's `implementation` classpath asserting the transform emits it unchanged (`outputs.file(input)`,
byte-identical) and `:compileScala` still succeeds.

**"Transform only directly-declared deps" (CONTEXT's cleaner option) is NOT cleanly possible** from inside a
`TransformAction`: Gradle runs the transform on *every* artifact matching the requested attribute on the
resolved graph; a `TransformAction` has no "is this a direct dependency" signal. The genuine version of that
idea is an **opt-in allowlist DSL** on the plugin (`kettle { derive("io.arrow-kt:arrow-core") }`) that sets
`dev.kettle.derived=true` per-declared-dependency (via an `afterEvaluate` walk of the configuration's
`dependencies` + a per-`ModuleDependency` `attributes {}` block, or `ArtifactView` with a `componentFilter`)
instead of on the whole configuration. That also handles `arrow-annotations`/`arrow-atomic` (which otherwise
get derived — harmless but noisy) for free. **Recommendation:** ship the denylist for Phase 24's minimal
reach; note the allowlist DSL as a clean follow-on (candidate v0.4 or a late Phase 24 stretch if the
denylist proves brittle).

**Headless path is unaffected:** `DerivedJarAssembler.assemble(plainJar = arrow-core-jvm.jar,
classpath = [arrow-annotations-jvm, arrow-atomic-jvm, arrow-exception-utils-jvm, kotlin-stdlib], …)` —
only `arrow-core-jvm` is exploded/derived; the rest are resolve-only for classifier/supertype resolution.
`ConsumerJarOracle.run` already appends the real `kotlin-stdlib` (via `Unit::class` codeSource) to the
execution classpath for `Intrinsics`.

### 3. Second real kotlinc for CVALID-02 — AVAILABLE, HIGH confidence

- `kotlin-compiler-embeddable` jars **already in the local Gradle cache**: `1.8.20`, `2.1.0`, `2.1.20`,
  `2.2.21`, `2.4.0`, `2.4.10`. `1.9.25` confirmed present on Maven Central (`HTTP 200` on the jar URL).
- kctfork 0.13.0 (the in-process compiler harness) is pinned to **one** `kotlin-compiler-embeddable` at a
  time (2.4.0) — it *cannot* drive a second major. But `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler`
  (the CLI entry point inside any `kotlin-compiler-embeddable-<v>.jar`) can be invoked directly with a
  Gradle **`JavaExec`** task — no KGP/Gradle-version-compat constraint, since it's just
  `java -cp kotlin-compiler-embeddable-1.9.25.jar org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -d out.jar -classpath <stdlib> <srcs>`.

**Recommendation:** build the CVALID-02 skew fixture jar twice from **one** small Kotlin source set:
once with the pinned 2.4.0 kotlinc (an ordinary fixture source set, `mv=[2,2,0]`) and once with a real
`kotlin-compiler-embeddable-1.9.25` (or `2.1.0`) via a dedicated `JavaExec` task (`mv=[1,9,0]` /
`[2,1,0]`). Both are **backward** of the `[2,4,0]` reader ceiling → both `readLenient` cleanly; expect
"consumed correctly on both legs" as the CVALID-02 outcome (the "cleanly skipped-with-diagnostic" branch is
the acceptable fallback if a real proto-shape delta trips something). "Two different kotlinc majors"
genuinely satisfied (1.9 vs 2.4).

**Fallback (only if the `JavaExec` route is flaky):** Phase 19's synthetic technique — `-Xmetadata-version`
on the pinned kotlinc, or ASM `mv`-array patch — pinned in the permanent `MetadataVersionGroundTruthTest`.
Document explicitly as *synthetic* per CONTEXT, not silently substituted.

**Skew fixture shape:** reuse a `coreFixture`-like surface (a data class, an enum, a generic class with
variance, a sealed pair) so a metadata proto-shape difference between majors would actually surface. Keep
it small — this is not Arrow.

Add a `-Ycheck:all` pass on the skew fixture's generated TASTY on ≥1 leg (CONTEXT).

### 4. `-Ycheck` flag — CONFIRMED spelling, HIGH confidence

- The setting is `dotty.tools.dotc.config.ScalaSettings.Ycheck` in **both** `scala3-compiler_3:3.3.8` and
  `:3.8.4` (verified by `javap` / string scan of the cached compiler jars). It is a phases-list setting;
  the canonical long-standing form **`-Ycheck:all`** is valid on both legs and was **not** renamed in
  3.4+.
- Pass it via the `options` parameter of `ConsumerJarOracle.compile(...)` / `assertRoundTrips(...)` —
  **NOT** `ConsumerJarOracle.run(...)`, which takes no options (it only invokes the compiled object).
  `options = listOf("-Werror", "-Ycheck:all")`.
- `-Ycheck:all` runs the tree consistency checker after every phase of the *consumer* compile; since the
  consumer's trees are populated by unpickling Kettle's generated TASTY, this exercises the generated
  TASTY's well-formedness (Pitfall 10). It is the right flag for "a `-Ycheck` pass on the generated TASTY".
- **Wave-0 measurement (cheap, ~90s):** pass `-Ycheck:all` through an already-green rung-3 fixture
  (`DataEnumSealedProofTest` via `assertRoundTrips`) on both legs and confirm it still passes, before
  relying on it in the Arrow gate. If `-Ycheck:all` is too broad on one leg, `-Ycheck:typer` is the
  minimal fallback.

### 5. The `MetadataTypeMapper.classifierRef` dot-vs-`$` gap — CONFIRMED, close it

**Exact call site:** `MetadataTypeMapper.kt:151` —
`val resolved = if (name in KOTLIN_BUILTIN_CLASSIFIERS) null else index.resolve(name)` — passes the raw,
dot-joined metadata `ClassName` (e.g. `arrow/core/Either.Left`) straight to `ClasspathIndex.resolve`, which
is **always** keyed by the `$`-joined ASM internal name (`arrow/core/Either$Left`). The lookup fails →
line 155 emits `diagnostics.skip(name, "unresolved classifier on the classpath", location)` (spurious), and
line 157 `kmClass` is `null` → `isValueClass = false`, `valueClassUnderlying = null` (silently wrong **iff
the nested classifier is a value class**; correct for a data class / plain class).

**The `KTypeRef` itself is still structurally fine:** `splitClassName("arrow/core/Either.Left")` →
`("arrow.core", "Either.Left")`, the correct dot-nested `simpleName` for a type reference. So for Arrow's
`Either.Left` / `Either.Right` / `Ior.Left` / `Ior.Right` / `Ior.Both` (all `data class`, not value class)
the only symptom is diagnostic noise. It becomes a **functional** bug only for a *nested `@JvmInline value
class`* referenced as a type (missed erasure).

**The drop-in fix** — already proven in `MetadataClassExtractor.kt`: the file-private
`private fun ClassName.toAsmInternalName(): String = replace('.', '$')` (line 342), applied at that class's
own three resolve sites (lines 133 supertype, 231 nested, 280 sealed-subclass). Apply the identical
normalization at `MetadataTypeMapper.kt:151`:
`index.resolve(name.toAsmInternalName())`. Requires promoting `toAsmInternalName` from file-private to
`internal` (package-visible) in `MetadataClassExtractor.kt`, or duplicating the one-liner in
`MetadataTypeMapper.kt`. **Scope: `kettle-metadata-frontend/src/main` only** — not a pickler/mapper/model
change (confirmed: `KTypeRef` construction, `KClassDecl` shape, and `Scala3TreePickler` are all untouched).

**Arrow forces this path:** `MetadataClassExtractor.toKSealedSubclass` (line 287) builds the subclass's
`KTypeRef` via `types.toKTypeRef(KmType{ classifier = Class("arrow/core/Either.Left") }, …)` →
`MetadataTypeMapper.classifierRef`. So `Either.sealedSubclasses` and `Ior.sealedSubclasses` each drive two
spurious diagnostics per parent unless the gap is closed. `Option`'s subclasses (`Some`, `None`) are
top-level in `arrow.core` (`arrow/core/Some`, `arrow/core/None` — no dot), so `Option` alone would *not*
surface it — but `Either`/`Ior` do.

**Recommendation: close it** (CONTEXT prefers this; it is small and the fix shape is proven). Add a
`kettle-metadata-frontend` unit test with a nested-supertype/nested-sealed-subclass fixture asserting zero
spurious diagnostics, plus a differential-equivalence check.

### 6. EXTRACT-02 `PermittedSubclasses` — NOT forced by CVALID-01; document as still-deferred

**Measured:** the real published `arrow-core-jvm-2.2.3.jar` is **Java 8 bytecode (major 52)** — it carries
**no `PermittedSubclasses` attribute at all**. Kotlin `sealed class` at `-jvm-target 8` compiles to a plain
`abstract class` + private constructor; the sealed hierarchy is expressed *only* in `@Metadata`
(`Modality.SEALED` + `KmClass.sealedSubclasses`). The JVM verifier never checks permitted-subclass
membership for a major-52 class, so even Kettle synthesizing a Scala-facing `None$` MODULE_FACADE for
Arrow's `object None` loads fine.

**Therefore consuming real Arrow does NOT require the assembler to consume/patch `PermittedSubclasses`.**
This is a scoping *relief* — item 6 is a non-issue for the Arrow gate, not "the phase's hardest item".

**Why the CONTEXT note expected otherwise:** v0.1's FIDELITY-12 (`None$`/`Some$`) arose because
`examples/arrow-showcase/kotlin-lib/build.gradle.kts` **recompiles the vendored Arrow subset at
`jvmToolchain(21)` / `JvmTarget.JVM_21`** (its own header comment says so explicitly) → class major 65 →
real `PermittedSubclasses` listing only the real Kotlin subclass names → Kettle's synthesized `None$`
rejected by the verifier → fixed on the *plugin* path via `ClassFileEditor.addPermittedSubclass`
(`RuntimeBackingPass.kt:172`). Phase 24 consumes the *real published* jar, which never went through
`-jvm-target 17+`.

**What Kettle already handles on the consumer path:** the Kettle test fixtures (`dataEnumSealedFixture`,
`coreFixture`) **do** compile at class major 65 (`kettle-testkit` uses `jvmToolchain(21)`; `Shape.class`
carries a real `PermittedSubclasses`). Phase 21's sealed hierarchy typechecked `-Werror` on the consumer
path anyway, because its subclasses are all plain Kotlin classes already in kotlinc's own permitted list →
the shared `RuntimeBackingPass` → `ClassFileEditor.addPermittedSubclass` returns `AlreadyListed` (no-op)
and no Scala-facing class outside the list is synthesized. So "parent has `PermittedSubclasses` +
plain-class subclasses" is already covered on the consumer path.

**Residual, genuinely still-deferred:** the combination *[fixture compiled at `-jvm-target 17+`]* ×
*[sealed hierarchy with an `object` subclass that needs a MODULE_FACADE]* on the **consumer path** — the
metadata front-end would have to populate the `RuntimeBackingSpec` with "this synthesized facade must be
added to the parent's `PermittedSubclasses`" the way the IR path does, and Phase 21's fixture had no
`object` subclass to exercise it. `AsmClassFacts.permittedSubclassesOf` (`kettle-metadata-frontend`) is
captured and never-throws but is still **unconsumed by any mapping logic**.

**Recommendation:** document EXTRACT-02's `PermittedSubclasses` as **still-partial / deferred with the
measured reason** ("real published Arrow is Java 8 → no attribute exists; the Phase-21 consumer-path sealed
fixture has no `object` subclass; no CVALID-01 or v0.2-reach construct forces it"). Do **not** add a
bespoke jvm-21-sealed-object fixture solely to close it — a sealed hierarchy with an `object` subclass is a
v0.1 construct (CPARITY-03, already Validated on the consumer path for the plain-class case), not a v0.2
reach item. If the planner elects to close it: scope = a dedicated `-jvm-target 21` fixture
(`sealed interface X { object A : X; class B(val n: Int) : X }`) + a `kettle-metadata-frontend` change to
carry the facade-needs-permitting fact into the `RuntimeBackingSpec` + confirming
`RuntimeBackingPass.addPermittedSubclass` fires on the consumer path. This is the single hardest item if
attempted; it is cleanly deferrable and the recommendation is to defer.

### 7. v0.2 fidelity reach (CPARITY-06) — reach-ordered list with effort tags

Basis: `19-SPIKE-VERDICT.md` §4 field-by-field table (most fields are `full` from `@Metadata`), the
already-shipped, front-end-agnostic `kettle-mapper`/`kettle-tasty-emitter` logic (v0.2), and direct reads
of the current `kettle-metadata-frontend`. Effort: **XS** = fixture + rung-3 only; **S** = fixture +
verify a spec/runtime-backing path fires from a metadata-sourced `KModule`; **M** = real code exercise or
a known partial.

| # | Construct (v0.2 requirement) | Metadata-path status today | Gap / risk | Effort |
|---|---|---|---|---|
| 1 | **Nullable types / nullable-primitive boxing** (FIDELITY-03) | `KmType.isNullable` is first-class, per-position, lossless (SPIKE §4, MEASURED probe 3). Mapper already maps reference `T?`→`T`, nullable primitive→boxed `java.lang.*`. | None known. | **XS** |
| 2 | **Class-member operators** (`operator fun plus`) (FIDELITY-02) | `KmFunction.isOperator` read (`MetadataMemberExtractor.kt:127`). Phase 22 shipped the *extension* operator alias; class-member alias is `RuntimeBackingKind.OPERATOR_ALIAS` patched onto the root class. | Verify the metadata path emits the `OPERATOR_ALIAS` spec for a plain class member (Phase 22 only proved the extension form). | **S** |
| 3 | **Delegated & mutable properties** (FIDELITY-04) | `KmProperty.isVar`→`isMutable` read (`:170`). A delegated property appears as an ordinary `KmProperty`; kotlinc's synthetic `$$delegate_0` field is not a Kotlin source property so it is naturally absent from `KmClass.properties`. | Verify `PlainAccessorRuntimeBacking`'s getter/setter-method fallback fires from a metadata-sourced spec (IR path is "zero code" — DELEG-01/FIDELITY-04). | **S** |
| 4 | **Companion factory methods** (FIDELITY-05) | Not a distinct mechanism — a `companion object { operator fun invoke }` is #2's `invoke`→`apply` alias on a companion member. Phase 20/21 already proved `object` + companion + `MODULE$` backing on the consumer path (CPARITY-01/02). | Verify the plain-class-companion `MODULE$` backing + the companion-receiver operator alias from metadata. | **S** |
| 5 | **Default arguments** (`copy()` / non-trailing / constructor) (DEFARG / FIDELITY-01) | `KmValueParameter.declaresDefaultValue`→`hasDefault` (`toKValueParam`, MEASURED). Metadata carries the flag, not the expression — which is all Kettle needs. | `DefaultForwarderRuntimeBacking` / `CtorDefaultForwarderRuntimeBacking` must be driven from the metadata-sourced spec. v0.2 scope was top-level classes only; nested-class default args stay refused. | **S–M** |
| 6 | **`typealias`** (TYPEALIAS-01/02) | `KmTypeAlias` is native and "as good as / better than IR" (SPIKE §4 MEASURED probe 5). `MetadataModuleExtractor` reads `KmPackage.typeAliases`; `MetadataTypeMapperImpl` deliberately reads `.classifier` (expanded), not `.abbreviatedType`. | Monomorphic only (generic typealias needs type-lambda TASTY — refused, same as IR). A typealias whose target is a *nested* class routes through `classifierRef` → depends on #5 of the measurements above being closed. | **XS–S** |
| 7 | **Interface delegation** (`class S : Repo by backing`) (DELEG-01) | IR path is literally zero production code (kotlinc's `DELEGATED_MEMBER` forwarders are ordinary members with real bodies; `$$delegate_0` dropped). Metadata lists those forwarders as ordinary `KmFunction`s. | Should be zero-code on the metadata path too — verify. Monomorphic generic-supertype case (`by GRepo<Int>`) hits the pre-existing `APPLIEDtpt`/162 pickler gap → refuse with the existing diagnostic (same as IR). | **XS** |
| 8 | **Inner classes** (INNER-01) | `KmClass.isInner` is `full`. `MetadataClassExtractor` implements the `$outer` leading-param synthesis (`OUTER_BASE_NAME`, lines 26-30, 172-183) and `isOuterGeneric` (`index.kmClassOf(owner)`, line 182) **fully general** — but per its own KDoc these paths are **UNTESTED** ("Phase 20's fixture set has no inner class … Phase 21+ owns exercising it against a real fixture"). | First real fixture exercise of the metadata `isInner` path. The v0.2 IR-side work (Phase 13, `13-INNER-VERDICT.md`, outer-param folding) is the oracle. | **M** — code exists, never fixture-tested |
| 9 | **`@JvmInline value class` + unsigned primitives** (VALCLASS-01/02, FIDELITY-05/06) | `KmClass.isValue` is `full` for detection — **BUT `MetadataClassExtractor.extractClass` line 79 SKIPS a value-class *declaration*** (out-of-scope guard, mirrors the IR early-return). `MetadataTypeMapper.classifierRef` *does* read `kmClass.isValue` / `valueClassUnderlying` / `valueClassHasExtraSupertype` for a value-class-*typed* param/return (works once #5 is closed for nested ones). The mangled JVM method name is free off `KmFunction.signature` (SPIKE §5, MEASURED probe 7). | v0.2's own shipped scope is **top-level functions only** ("erase-everywhere", `ModuleFacadeRuntimeBacking` mangled-name resolution). The class's own declaration being skipped matches that. Reach = "a top-level `fun` taking/returning a `@JvmInline value class` over a primitive/`String` is callable and executes from Scala; everything else refused with `FUTURE-05`". `kotlin.UInt`/`ULong`/`UByte`/`UShort` ride the same mechanism (they are stdlib value classes — but see #2 of measurements: stdlib is denylisted from *deriving*, not from *resolving*, so `classifierRef` still resolves `kotlin/UInt` for the erasure). | **M** |
| 10 | **Generic-constructor type inference** (GENINFER-02) | Shipped in the mapper/pickler in v0.2 (Phase 16) — front-end-agnostic. | The known `class X : Interface<Concrete>` `APPLIEDtpt`/162 pickler gap: **refuse with the existing diagnostic, do NOT fix** (SPIKE §7; ROADMAP v0.3 cross-cutting rule). Class-level f-bounds already refused (`CLASS_LEVEL_APPLIED_FBOUND`). | **XS** (refusal already wired) |

**Suggested reach budget:** items 1→7 are XS–S and mostly "fixture + rung-3 + confirm the already-written
path fires" — attempt all. Item 8 (inner classes) is the first genuine code-exercise risk — attempt, but
it is the natural "refuse more, ship less" boundary if it fights back. Item 9 (value class) is M and
partly out of v0.2's own scope — attempt the top-level-`fun` slice only. Item 10 is a pre-existing
refusal — free to "close" (it's already correct behaviour).

**Contradictions with CONTEXT locked decisions:** NONE. Two CONTEXT *anticipations* are softened by
measurement, neither of which is a locked decision: (a) `PermittedSubclasses` "will surface here for
Arrow" — it does not, because real published Arrow is Java 8 (CONTEXT's own text offers "otherwise
document it as still-deferred with the reason", which the measurement supports); (b) the `classifierRef`
gap "will surface here" — **confirmed**, and CONTEXT's preferred resolution (close it in
`kettle-metadata-frontend`) is exactly what the measurement recommends.

## Standard Stack

No new libraries. Everything is already pinned.

| Library | Version | Purpose | Notes |
|---------|---------|---------|-------|
| `io.arrow-kt:arrow-core` (→ `arrow-core-jvm`) | **2.2.3** | The real-world acceptance dependency (CVALID-01) | Current latest stable; already in the local Gradle cache; exact match with `ARROW-PIN.md`. Resolve as an ordinary Maven dependency — do not build it. |
| `org.jetbrains.kotlin:kotlin-metadata-jvm` | 2.4.0 (`gradle/libs.versions.toml` `kotlinMetadataJvm`) | `@Metadata` reader in `kettle-metadata-frontend` | `readLenient` always. Ceiling `[2,4,0]` (`MetadataReaderCeiling`). Latest published is `2.4.20-RC3` — do **not** bump; the `MetadataVersionGroundTruthTest` fails loudly if the pin drifts. |
| `org.jetbrains.kotlin:kotlin-compiler-embeddable` | **1.9.25** (or `2.1.0`) | CVALID-02 second-kotlinc fixture build, via `JavaExec` on `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` | Cache already has `1.8.20`/`2.1.0`/`2.2.21`/`2.4.0`/`2.4.10`; `1.9.25` on Central (HTTP 200). Independent of kctfork's single-version pin. |
| `org.ow2.asm:asm` / `asm-tree` | 9.10.1 | JVM-fact reads (`AsmClassFacts`, `JvmSignatureFacts`) | Already the front-end's dependency. |
| `org.scala-lang:tasty-core_3` | 3.8.4 (`tastyCore`, production pin — independent of the test matrix) | pickler primitives | Unchanged. |
| Scala 3 matrix | 3.3.8 LTS + 3.8.4 (`gradle.properties`) | rung-3 both legs | `-Ycheck:all` valid on both. |
| JUnit Jupiter | 5.14.4 | test framework | via Gradle `useJUnitPlatform()`. |
| Gradle | 9.6.1 (wrapper) | build + nested `GradleRunner` | The `dev.kettle.consumer` end-to-end run uses nested `GradleRunner` — strictly sequential. |

**Version verification performed (2026-09-06):**
- `arrow-core-jvm` `maven-metadata.xml` → `<version>2.2.3</version>` newest stable (2.3.0 alphas only).
- `kotlin-metadata-jvm` `<latest>2.4.20-RC3</latest>` — Kettle stays on 2.4.0 deliberately.
- `kotlin-compiler-embeddable-1.9.25.jar` on `repo1.maven.org` → HTTP 200.

## Architecture Patterns

### The Arrow gate — two paths, run both

1. **Headless rung-3** (`ConsumerJarOracle` + `DerivedJarAssembler.assemble`) — for every construct,
   both legs. Fast, already both-legs-wired, isolates pipeline bugs.
   ```
   DerivedJarAssembler.assemble(
       plainJar = <arrow-core-jvm-2.2.3.jar resolved from a scratch configuration>,
       classpath = [arrow-annotations-jvm, arrow-atomic-jvm, arrow-exception-utils-jvm, kotlin-stdlib-2.4.0],
       workRoot = <temp>, outJar = <temp>/arrow-core-jvm-2.2.3-kettle-derived.jar)
   ConsumerJarOracle.assertRoundTrips(
       sources = <Scala 3 consumer of Either/Option/Ior/extension/variance>,
       derived = DerivedJarResult(derivedJar, skipped = report.skipped),
       ... , options = listOf("-Werror", "-Ycheck:all"))   // -Ycheck on >= 1 leg
   ```
   Note `ConsumerJarOracle.compile` puts ONLY the derived jar on the classpath (substitution, not
   prepend). For Arrow the consumer also needs the three sibling jars + stdlib on the classpath — use
   `ConsumerJarOracle.compileAgainst(sources, outDir, classpath = [derivedArrowCore, arrow-annotations-jvm,
   arrow-atomic-jvm, arrow-exception-utils-jvm, kotlin-stdlib], options)` (the "deliberately explicit
   classpath" escape hatch), and `ConsumerJarOracle.run` needs the same set on the exec classpath.
   **Wave-0:** `ConsumerJarOracle` currently only appends `kotlin-stdlib` to the run classpath — a
   multi-jar `run(...)` overload (or a `DerivedJarResult` that carries extra runtime jars) is a small
   testkit addition.

2. **One full `dev.kettle.consumer` Gradle-plugin end-to-end run** (nested `GradleRunner`, single) — for
   CVALID-01's literal "consumed as a dependency" wording. A Scala 3 project: `plugins { scala;
   id("dev.kettle.consumer") }` + `implementation("io.arrow-kt:arrow-core:2.2.3")` +
   `implementation("<arrowGlueFixture coordinate>")`, `:compileScala` SUCCESS + real JVM execution +
   `TASTY`-attribute assertion on the substituted `arrow-core-jvm` derived jar. **Requires the stdlib
   denylist (#2) landed first** or the transform chokes on `kotlin-stdlib`.

### Glue fixture pattern (mirrors Phase 20-22 fixture source sets)

`kettle-testkit/build.gradle.kts` already defines `coreFixture` / `dataEnumSealedFixture` /
`extContextFixture` as plain-KGP source sets producing jars + `*Elements` outgoing configurations, each
with a `*HygieneTest` grep-asserting no `dev.kettle`. Add:
- `arrowGlueFixture` — depends on `io.arrow-kt:arrow-core:2.2.3` (`arrowGlueFixtureImplementation`),
  provides `parsePositive`/`lookupGreeting`/`noScores`/… over real Arrow. Hygiene test: no `dev.kettle`.
- `skewFixture` — a small `coreFixture`-shaped source set, built twice (pinned + second-kotlinc `JavaExec`).
- One reach fixture per v0.2 construct group (nullable, operators+delegation+companion, defaults,
  typealias, inner, valueclass) — or a small number of combined fixtures at the planner's discretion.

### `-Ycheck` placement

`-Ycheck:all` goes in the `options` list of `compile`/`assertRoundTrips`, on **≥1 leg per criterion**
(CVALID-01 and CVALID-02). Wave-0-verify it against an existing green fixture first.

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---------|-------------|-------------|-----|
| Nested-class name normalization | A bespoke dot↔`$` parser in `MetadataTypeMapperImpl` | Promote/reuse `MetadataClassExtractor.kt`'s `ClassName.toAsmInternalName()` (`replace('.', '$')`) | Already proven at 3 sites; the package segment never contains a literal `.`, so it is lossless for any `ClassName`. |
| Building a second kotlinc harness | A new kctfork-style in-process wrapper | `JavaExec` → `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` in `kotlin-compiler-embeddable-<v>.jar` | Zero KGP/Gradle-compat surface; the CLI entry point is stable across every Kotlin version. |
| Detecting "is this the Kotlin stdlib jar" | Package-scan heuristics | Filename prefix + `Kotlin-Runtime-Component:` manifest line + `META-INF/kotlin-stdlib*.kotlin_module` presence | The manifest marker is stdlib-exclusive and survives relocation. |
| MRJAR / signed-jar handling for Arrow | Anything | Nothing — real `arrow-core-jvm` is neither. `SignedJarHygiene` / `MultiReleaseJarSupport` are proven no-ops on plain jars (Phase 22). | Measured. |
| `PermittedSubclasses` patching for Arrow | A consumer-path `addPermittedSubclass` wiring | Nothing — real Arrow is Java 8, no attribute exists. | Measured (#6). |
| Reconstructing multi-file facade↔part linkage | New logic | `MetadataModuleExtractor`'s existing `MultiFileClassPart`/`MultiFileClassFacade` `when` branches | Shipped + proven in Phase 20. |
| A per-milestone parity doc | `24-FEATURE-PARITY.md` | Extend the single `.planning/FEATURE-PARITY.md` with a "Consumer-Side (v0.3)" section | v0.2 used the same single file; criterion 4 says "`FEATURE-PARITY.md`". |

## Common Pitfalls

### Pitfall A: Feeding the whole Arrow classpath to the assembler
`DerivedJarAssembler.assemble` takes ONE `plainJar`. Feeding `arrow-annotations-jvm` / `arrow-atomic-jvm`
/ `kotlin-stdlib` as `plainJar` (instead of `classpath`) derives them too — slow, noisy, and stdlib is
huge. **Only `arrow-core-jvm` is the `plainJar`; the rest are resolve-only `classpath`.**

### Pitfall B: `ConsumerJarOracle.compile` drops sibling jars
`compile(...)` deliberately puts *only* the derived jar on the classpath. Arrow's derived `arrow-core-jvm`
still references `arrow.core.raise.*`, `arrow.core.NonFatal` etc. from the sibling jars, and executes
against `kotlin.jvm.internal.Intrinsics`. Use `compileAgainst(..., classpath = [derived, siblings…,
stdlib])` and extend `run(...)` to carry the same set.

### Pitfall C: `-Ycheck:all` surfacing a latent TASTY malformation the plain compile tolerated
This is the *point* of `-Ycheck` (Pitfall 10 in `PITFALLS.md`), but it means a green Phase-21/22 rung-3
fixture might newly fail under `-Ycheck:all`. Wave-0-measure it against `DataEnumSealedProofTest` before
the Arrow gate depends on it, so a `-Ycheck` failure is attributed to the right construct.

### Pitfall D: The stdlib denylist landing after the end-to-end Gradle run is written
The `dev.kettle.consumer` end-to-end Arrow run cannot pass until `KettleDerivedJarTransform` skips
`kotlin-stdlib`. Sequence the denylist plan before the end-to-end acceptance plan.

### Pitfall E: `gsd-tools` corrupting `STATE.md`/`ROADMAP.md` on phase close
Documented on every v0.3 phase close (STATE.md Phase 23 close section). Hand-verify every frontmatter /
Progress-row edit before commit. Only the closing plan ticks CVALID-01/02 + CPARITY-06.

### Pitfall F: Concurrent Gradle builds
Both-legs runs + nested `GradleRunner` (the Arrow end-to-end) must be strictly sequential against one
checkout. No background `./gradlew`. Wrap any probe in an explicit 120-180s timeout.

### Pitfall G: Inner-class `$outer` synthesis has never run against a real fixture
`MetadataClassExtractor`'s `OUTER_BASE_NAME` / `isOuterGeneric` paths are "fully general but UNTESTED"
(its own KDoc). Expect the inner-class reach fixture to be the first to actually exercise them; budget
debugging time and diff against the Phase-13 IR oracle.

## Code Examples

### Resolving the real Arrow jar into a test (scratch configuration, no build-graph coupling)
```kotlin
// kettle-testkit/build.gradle.kts
val arrowCoreProbe = configurations.create("arrowCoreProbe") { isCanBeResolved = true; isCanBeConsumed = false }
dependencies { "arrowCoreProbe"("io.arrow-kt:arrow-core:2.2.3") }
tasks.named<Test>("test") {
    // arrowCoreProbe resolves to: arrow-core-jvm-2.2.3.jar + arrow-annotations-jvm + arrow-atomic-jvm
    //                             + arrow-exception-utils-jvm + kotlin-stdlib-2.4.0.jar
    systemProperty("kettle.arrowCore.files", arrowCoreProbe.asPath)
}
```

### The `classifierRef` fix (`kettle-metadata-frontend/src/main`)
```kotlin
// MetadataClassExtractor.kt — promote from private to internal:
internal fun ClassName.toAsmInternalName(): String = replace('.', '$')

// MetadataTypeMapper.classifierRef (line ~151):
val resolved =
    if (name in KOTLIN_BUILTIN_CLASSIFIERS) null
    else index.resolve(name.toAsmInternalName())   // was: index.resolve(name)
if (resolved == null && name !in KOTLIN_BUILTIN_CLASSIFIERS) {
    diagnostics.skip(name, "unresolved classifier on the classpath", location)
}
```

### Second-kotlinc fixture build (CVALID-02)
```kotlin
// kettle-testkit/build.gradle.kts
val kotlin19Compiler = configurations.create("kotlin19Compiler") { isCanBeResolved = true }
dependencies { "kotlin19Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:1.9.25") }
tasks.register<JavaExec>("skewFixtureJar19") {
    classpath = kotlin19Compiler
    mainClass.set("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler")
    args("-d", "$buildDir/skew19/classes", "-classpath", <kotlin-stdlib-1.9.25 path>,
         "-no-stdlib", *skewSources)
    // then a Jar task zips $buildDir/skew19/classes -> skew-fixture-kt19.jar
}
```

### `-Ycheck` through the oracle
```kotlin
ConsumerJarOracle.assertRoundTrips(
    sources = mapOf("Main.scala" to consumerSrc),
    outDir = tmp, derived = derivedResult,
    objectFqn = "example.Main", methodName = "run", expected = 42,
    options = listOf("-Werror", "-Ycheck:all"),   // >= 1 leg
)
```

## State of the Art

| Old assumption (from CONTEXT / earlier research) | Measured reality (2026-09-06) | Impact |
|---|---|---|
| Real Arrow might be an MRJAR / signed / a KMP `-jvm` variant | `arrow-core-jvm-2.2.3.jar` — plain, unsigned, single-release; `arrow-core` root is metadata-only, Gradle selects `-jvm` | `SignedJarHygiene` / `MultiReleaseJarSupport` are no-ops; DJAR-04 machinery not exercised by Arrow. |
| Arrow's real `sealed` classes carry JVM `PermittedSubclasses` → EXTRACT-02 must close here | Arrow is **Java 8 bytecode** → no `PermittedSubclasses` anywhere | EXTRACT-02 `PermittedSubclasses` stays deferred with a measured reason; not the phase's hardest item. |
| Metadata-version skew might trip Arrow | `mv=[2,2,0]` < ceiling `[2,4,0]` | `readLenient` clean, zero module diagnostic for Arrow. |
| A second real kotlinc may not be obtainable | `kotlin-compiler-embeddable` 1.8.20/2.1.0/2.2.21/2.4.x cached; 1.9.25 on Central | CVALID-02 gets a *real* skew, not just the synthetic technique. |
| `classifierRef` dot-vs-`$` might not surface | Arrow `Either`/`Ior` nested sealed subclasses force it | Close the gap (small, `kettle-metadata-frontend` only). |

**Deprecated/irrelevant here:** the vendored `examples/arrow-showcase/kotlin-lib` recompile path
(`jvmToolchain(21)`, `-Xmulti-platform`, `@IgnorableReturnValue` flags) — Phase 24 consumes the published
jar and builds none of that.

## Open Questions

1. **Does `-Ycheck:all` pass on the *existing* Phase-21/22 rung-3 fixtures on both legs?**
   - Known: the setting exists and is spelled `-Ycheck:all` on 3.3.8 and 3.8.4.
   - Unclear: whether Kettle's already-shipped consumer-path TASTY is `-Ycheck:all`-clean (it has only
     ever been compiled without `-Ycheck`).
   - Recommendation: **Wave-0 probe** — `assertRoundTrips(..., options = listOf("-Werror", "-Ycheck:all"))`
     on `DataEnumSealedProofTest`'s fixture, both legs. If it fails, that is a genuine finding to fix or
     scope before the Arrow gate; fall back to `-Ycheck:typer` only if `:all` is unreasonably broad.

2. **Which Arrow sibling jars does the Scala consumer actually need on the classpath at compile + run
   time?** `arrow-core-jvm` imports `arrow.core.raise.*` and `arrow.core.NonFatal`.
   - Known: `arrow-atomic-jvm` + `arrow-annotations-jvm` + `arrow-exception-utils-jvm` + `kotlin-stdlib`
     are the full transitive set.
   - Unclear: whether the *specific* consumer surface (`Either`/`Option`/`Ior`/`swap`/a few extensions)
     pulls all of them or a subset at typecheck time.
   - Recommendation: put all four on the classpath (resolve-only for the front-end, full for scalac +
     JVM); it is cheap and removes a guessing game.

3. **Does the metadata path emit a clean `RuntimeBackingSpec` for a plain-class-member `operator fun` and
   for a delegated `var`?** Phase 22 proved only the *extension* operator alias and read-only delegated
   `val`.
   - Recommendation: the reach fixture for items #2–#4 is where this is measured; if a spec is missing,
     the fix is in `kettle-metadata-frontend` (populate it), never in `kettle-tasty-emitter`.

4. **Allowlist DSL vs denylist for the transform.** The denylist (kotlin-stdlib family) is enough for
   CVALID-01. If `arrow-annotations`/`arrow-atomic` being derived produces noisy diagnostics or a slow
   end-to-end run, the allowlist DSL (`kettle { derive("io.arrow-kt:arrow-core") }`) is the clean
   alternative.
   - Recommendation: start with the denylist; escalate to the allowlist only if measured pain.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 5.14.4 (`gradle/libs.versions.toml`), run via Gradle `useJUnitPlatform()` |
| Config file | none — per-module `build.gradle.kts` |
| Quick run command | `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.<ClassName>"` (front-end unit) · `./gradlew :kettle-testkit:test --tests "*<ProofTest>*" -PscalaTestVersion=3.3.8` (rung-3, one leg) |
| Full suite command | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` (both legs, strictly sequential — concurrent-Gradle-build hazard) |
| Rung-3 harness | `dev.kettle.testkit.ConsumerJarOracle` (`assertRoundTrips` / `compileAgainst` + `run`) — real derived jar → real `scalac -Werror` [+ `-Ycheck:all` ≥1 leg] → real JVM value assertion |
| Differential-equivalence suite | `kettle-compiler-plugin/src/test`: `DifferentialEquivalenceTest`, `DataEnumSealedDifferentialTest` (IR-plugin path = oracle) — must stay green; extend per new reach construct |
| Estimated runtime | ~9-10 min per leg full gate; ~60-120 s module-scoped; the Arrow end-to-end nested `GradleRunner` run re-downloads a Scala toolchain per isolated user home (~30-60 s each) |

### Phase Requirements → Test Map
*(Task IDs provisional — planner assigns.)*

| Req | Behaviour | Test type | Automated command | File exists? |
|-----|-----------|-----------|-------------------|--------------|
| CPARITY-06 (classifier gap) | `classifierRef` normalizes dot→`$`; zero spurious diagnostic on a nested supertype/sealed-subclass | unit + differential | `./gradlew :kettle-metadata-frontend:test --tests "*ClassifierRef*"` | ❌ Wave 0 |
| CVALID-01 (Arrow headless) | Real `arrow-core-jvm-2.2.3.jar` → `DerivedJarAssembler` → Scala consumer of `Either`/`Option`/`Ior`/extension/variance compiles `-Werror` + executes, both legs, `-Ycheck:all` ≥1 leg | e2e rung-3, both legs | `./gradlew :kettle-testkit:test --tests "*ArrowConsumerProofTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ Wave 0 |
| CVALID-01 (Arrow end-to-end) | `dev.kettle.consumer` plugin + `implementation("io.arrow-kt:arrow-core:2.2.3")` → `:compileScala` SUCCESS + real JVM execution + `TASTY` attribute on the substituted jar | e2e nested `GradleRunner`, both legs | `./gradlew :kettle-gradle-plugin:test --tests "*ArrowTransformAcceptanceTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ Wave 0 |
| CVALID-01 (stdlib denylist) | `KettleDerivedJarTransform` passes a real `kotlin-stdlib` / `kotlin-reflect` jar through unchanged (`outputs.file(input)`, byte-identical); `:compileScala` still succeeds | integration | `./gradlew :kettle-gradle-plugin:test --tests "*StdlibPassThrough*"` | ❌ Wave 0 |
| CVALID-02 (real skew) | Same small fixture built by kotlinc 1.9.25 AND 2.4.0 → both derived + consumed (or cleanly skipped-with-diagnostic) on both legs, `-Ycheck:all` ≥1 leg | e2e rung-3, both legs | `./gradlew :kettle-testkit:test --tests "*VersionSkewConsumerProofTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ Wave 0 |
| CVALID-02 (synthetic fallback) | `-Xmetadata-version` / ASM `mv`-patch skew still reads leniently, one module diagnostic, no abort | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataVersionGroundTruthTest*"` | ✅ exists (Phase 19, permanent) |
| CPARITY-06 (nullable) | Nullable ref `T?`→`T`, nullable primitive→boxed; rung-3 executes | e2e rung-3, both legs | `./gradlew :kettle-testkit:test --tests "*FidelityReachProofTest*"` | ❌ Wave 0 |
| CPARITY-06 (operators / delegation / companion) | class-member `operator fun`, delegated `val`/`var`, companion `invoke`→`apply`; rung-3 executes | e2e rung-3, both legs | same class or per-construct proof test | ❌ Wave 0 |
| CPARITY-06 (default args) | `copy()` partial, non-trailing drop, ctor omission from a metadata-sourced spec; rung-3 | e2e rung-3, both legs | `*FidelityReachProofTest*` | ❌ Wave 0 |
| CPARITY-06 (typealias) | monomorphic top-level alias resolves transparently + through `Mirror` + pattern match; rung-3 | e2e rung-3, both legs | `*FidelityReachProofTest*` | ❌ Wave 0 |
| CPARITY-06 (interface delegation) | `class S : Repo by backing` usable where `Repo` expected, zero front-end code; rung-3 | e2e rung-3, both legs | `*FidelityReachProofTest*` | ❌ Wave 0 |
| CPARITY-06 (inner classes) | `inner class` with `$outer` folded param; `isOuterGeneric`; rung-3 executes; differential vs Phase-13 IR oracle | e2e rung-3 + differential, both legs | `*InnerClassConsumerProofTest*` + `DataEnumSealedDifferentialTest`-style | ❌ Wave 0 |
| CPARITY-06 (value class, top-level fun) | top-level `fun` taking/returning a `@JvmInline value class` over primitive/`String` erases + executes; everything else refused `FUTURE-05` | e2e rung-3, both legs | `*ValueClassConsumerProofTest*` | ❌ Wave 0 |
| CPARITY-06 (generic-ctor / APPLIEDtpt) | `class X : Interface<Concrete>` refused with the existing `162` diagnostic (not fixed) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*"` (refusal assertion) | partial (refusal wired) |
| criterion 4 | full gate + differential suite green both legs; `FEATURE-PARITY.md` + `REQUIREMENTS.md` updated | full gate + `git status --porcelain` | `./gradlew build --continue` both legs | ✅ existing suites |
| regression | `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` byte-unchanged (NO pre-blessed exception) | full gate + `git diff --stat` | `git diff --stat <phase-base>^..HEAD -- kettle-model/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main` | ✅ |

### Sampling Rate
- **Per task commit:** the single-module `--tests` command the task's acceptance criteria name
  (front-end unit ~60-90 s; one-leg rung-3 ~2-3 min).
- **Per wave merge:** the owning module's full test suite + `git status --porcelain` on the three frozen
  `src/main` trees (must be empty — no pre-blessed exception this phase).
- **Phase gate (closing plan):** full `./gradlew build --continue` green on 3.3.8 then 3.8.4, strictly
  sequential; differential suite green both legs; both showcases rebuilt; `-Ycheck:all` on ≥1 leg for
  CVALID-01 and CVALID-02.

### Wave 0 Gaps
- [ ] `MetadataTypeMapper.classifierRef` fix + `toAsmInternalName` promoted to `internal`
      (`kettle-metadata-frontend/src/main`) — shared prerequisite for Arrow sealed surface + typealias +
      value-class reach.
- [ ] `kettle-metadata-frontend/src/test/.../ClassifierRefNormalizationTest` — nested supertype /
      nested sealed-subclass fixture, zero spurious diagnostic + differential-equivalence check.
- [ ] `arrowGlueFixture` source set (`kettle-testkit/build.gradle.kts`) — depends on
      `io.arrow-kt:arrow-core:2.2.3`, provides the `Main.scala` helper surface; `ArrowGlueFixtureHygieneTest`
      (no `dev.kettle`).
- [ ] `arrowCoreProbe` scratch resolvable configuration exposing the resolved `arrow-core-jvm` + siblings +
      stdlib file list to `:kettle-testkit:test` as a system property.
- [ ] `ConsumerJarOracle` multi-jar `run(...)` overload (or `DerivedJarResult.extraRuntimeJars`) — the
      current `run` only appends `kotlin-stdlib`; Arrow needs the sibling jars on the exec classpath.
- [ ] `ArrowConsumerProofTest` (`kettle-testkit/src/test/.../consumer/`) — headless rung-3, both legs,
      `-Ycheck:all` ≥1 leg.
- [ ] `KettleDerivedJarTransform` stdlib denylist + `StdlibPassThroughTest` (`kettle-gradle-plugin`).
- [ ] `ArrowTransformAcceptanceTest` (`kettle-gradle-plugin`) — one full nested-`GradleRunner`
      `dev.kettle.consumer` + real `io.arrow-kt:arrow-core` run, both legs.
- [ ] `skewFixture` source set + `skewFixtureJar19` `JavaExec` task
      (`kotlin-compiler-embeddable:1.9.25`) + `VersionSkewConsumerProofTest`.
- [ ] Reach fixture source set(s) (nullable / operators+delegation+companion / defaults / typealias /
      inner / valueclass) + `FidelityReachProofTest` + `InnerClassConsumerProofTest` +
      `ValueClassConsumerProofTest` + differential-suite extensions.
- [ ] `-Ycheck:all` Wave-0 probe against `DataEnumSealedProofTest` (both legs) — settle Open Question 1
      before the gate depends on it.
- [ ] `.planning/FEATURE-PARITY.md` "Consumer-Side (v0.3)" section skeleton (filled at phase close).

## Sources

### Primary (HIGH confidence — direct measurement, 2026-09-06)
- `~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/arrow-core-jvm/2.2.3/.../arrow-core-jvm-2.2.3.jar`
  + `.pom` — `unzip -l` / `unzip -p META-INF/MANIFEST.MF` / `javap -v` on `Either`/`Option`/`Ior`/
  `Either$Left`/`EitherKt`/`EitherKt__EitherKt`: plain jar, unsigned, non-MRJAR, class major 52,
  `@Metadata mv=[2,2,0]`, `k=4`/`k=5` facade/part, nested `$`-classes, `PermittedSubclasses` absent.
- `~/.gradle/caches/.../kotlin-stdlib/2.4.0/.../kotlin-stdlib-2.4.0.jar` — `Multi-Release: true`,
  `Kotlin-Runtime-Component: Main`, `META-INF/kotlin-stdlib*.kotlin_module`.
- `~/.gradle/caches/.../kotlin-compiler-embeddable/` — cached 1.8.20 / 2.1.0 / 2.1.20 / 2.2.21 / 2.4.0 /
  2.4.10 jars.
- `~/.gradle/caches/.../scala3-compiler_3/{3.3.8,3.8.4}.jar` — `javap -p` / string-scan of
  `dotty.tools.dotc.config.ScalaSettings` → `Ycheck` present in both.
- `repo1.maven.org/maven2/io/arrow-kt/arrow-core-jvm/maven-metadata.xml` → latest stable 2.2.3.
- `repo1.maven.org/.../kotlin-metadata-jvm/maven-metadata.xml` → `<latest>2.4.20-RC3</latest>`.
- `repo1.maven.org/.../kotlin-compiler-embeddable/1.9.25/...jar` → HTTP 200.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` (line 151 resolve
  site, `splitClassName`, `KOTLIN_BUILTIN_CLASSIFIERS`), `MetadataClassExtractor.kt` (`toAsmInternalName`
  line 342, its 3 resolve sites, the value-class skip line 79, `OUTER_BASE_NAME` synthesis),
  `MetadataMemberExtractor.kt` (`isOperator:127`, `isVar:170`), `MetadataModuleExtractor.kt` (multifile
  `when` :96/:117/:141), `AsmClassFacts.kt` (`permittedSubclassesOf` captured-unconsumed).
- `kettle-consumer/src/main/.../DerivedJarAssembler.kt`, `ConsumerMain.kt` — `assemble(plainJar,
  classpath, workRoot, outJar)` shape, signed/MRJAR no-op branches.
- `kettle-gradle-plugin/src/main/.../consumer/KettleDerivedJarTransform.kt` — `carriesKotlinMetadata`
  `@Metadata`-marker scan, `outputs.file(input)` pass-through.
- `kettle-testkit/src/main/.../ConsumerJarOracle.kt` — `compile` (derived jar only), `compileAgainst`
  (explicit classpath), `run` (appends only `kotlin-stdlib`), `assertRoundTrips`.
- `examples/arrow-showcase/kotlin-lib/build.gradle.kts` (`jvmToolchain(21)` / `JVM_21` + the
  FIDELITY-12 `PermittedSubclasses` header comment), `scala-consumer/Main.scala` (the consumable Arrow
  surface + which extension functions are refused).
- `kettle-compiler-plugin/src/test/resources/arrow/ARROW-PIN.md` (Arrow 2.2.3, Kotlin 2.4.0 exact match).
- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` §1/§2/§4/§5/§6/§7.
- `.planning/research/PITFALLS.md` (Blocker A/B, Pitfalls 1-12).
- `.planning/STATE.md` Phase 21/22/23 close sections; `.planning/phases/23-.../23-VERIFICATION.md` (C4).
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` §Phase 24, `.planning/FEATURE-PARITY.md`,
  `.planning/config.json` (`nyquist_validation: true`), `gradle/libs.versions.toml`, `gradle.properties`,
  `gradle/wrapper/gradle-wrapper.properties`.

### Secondary (MEDIUM confidence)
- `.planning/FEATURE-PARITY.md` "Extended Fidelity (v1.x)" table — the v0.2 construct → shipped-status
  mapping used to build the reach list (#7); the mapper logic is shipped but has not been exercised
  from a metadata-sourced `KModule`.
- `-Ycheck:all` as the correct form across 3.0-3.8 — the setting name is verified; the exact acceptance
  of `:all` vs a phase list on each leg is flagged as Open Question 1 (Wave-0 probe).

### Tertiary (LOW confidence — flagged for Wave-0)
- Effort tags on the CPARITY-06 reach list — extrapolated from "logic exists + field is `full`"; each
  needs its own fixture to confirm the runtime-backing spec is emitted from metadata.
- Whether `-Ycheck:all` passes on existing shipped consumer-path TASTY (Open Question 1).

## Metadata

**Confidence breakdown:**
- Arrow artifact shape (#1), stdlib MRJAR (#2), second-kotlinc availability (#3), `-Ycheck` spelling (#4),
  `classifierRef` gap (#5), Arrow `PermittedSubclasses` absence (#6): **HIGH** — direct measurement of
  the real artifacts and the current source.
- v0.2 reach list ordering + effort (#7): **MEDIUM** — the mapper/emitter logic is shipped and
  front-end-agnostic, but no metadata-path fixture has exercised most of it; inner-class `$outer`
  synthesis is explicitly untested.
- `-Ycheck:all` passing on existing shipped TASTY: **LOW** — never compiled with `-Ycheck`; Wave-0 probe
  required.

**Research date:** 2026-09-06
**Valid until:** ~2026-10-06 for the Arrow/stdlib/compiler facts (stable pinned artifacts); re-check
`arrow-core` latest-stable and `kotlin-metadata-jvm` ceiling if the phase slips a month.
