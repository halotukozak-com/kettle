# Phase 31: Data Object Derivation - Research

**Researched:** 2026-09-09
**Domain:** Kotlin `data object` (Kotlin 1.9+) end-to-end derivation — `kettle-model` invariants,
`kettle-mapper` sealed/object routing, `kettle-tasty-emitter` object pickling, real `scalac` load.
**Confidence:** HIGH — every claim below was reproduced this session against real, unmodified
`org.http4k:http4k-core:6.58.0.0` from Maven Central AND against synthetic kotlinc-built fixtures, run
through Kettle's **real production `DerivedJarAssembler`/`ConsumerMain`**, with the relaxed `require`s built
into a real `kettle-model` jar and the output **real-`scalac`-compiled (3.8.4) and real-JVM-executed**.

<user_constraints>
## User Constraints (from 31-CONTEXT.md)

### Locked Decisions

**Phase boundary / what Phase 31 owes** (ROADMAP § "Phase 31" Success Criteria, verbatim — do not re-derive):
1. `KotlinDecls.kt:404`'s `require` guard is fixed to account for `kind == KDeclKind.OBJECT`, confirmed by a
   real bare `data object` fixture deriving successfully — real scalac compile + real JVM execution of a
   singleton reference (not just a passing unit assertion). *(Also `:408` — SC1's intent is "a `data object`
   derives", not "exactly one line changed".)*
2. A `data object` nested inside a sealed hierarchy (matching http4k's own shape — a `sealed interface` with
   `data object` cases) derives successfully and participates correctly in exhaustive Scala 3 pattern
   matching, real-scalac-compiled and real-JVM-executed.
3. Real, unmodified `org.http4k:http4k-core:6.58.0.0` — containing real `BodyMode$Memory`/
   `GzipCompressionMode$Memory` `data object` singletons nested in sealed hierarchies — derives cleanly
   end-to-end (the WHOLE jar, not just the one type), confirmed by a real scalac compile and real JVM
   execution referencing these singletons.

**Frozen boundary this phase:** `kettle-model/src/main` is CERTAIN (the two `require`s at `:404`/`:408`).
`kettle-mapper/src/main` and `kettle-tasty-emitter/src/main` are IN scope **only if** research shows the
representation path is genuinely missing/broken downstream. `kettle-metadata-frontend/src/main` very
unlikely. **STILL frozen:** all 5 delivery-layer modules (`kettle-consumer`, `kettle-gradle-plugin`,
`kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin`).

**Investigation-first, no premature fix commitment.** Wave 0 = real ground-truth pass, THEN design the fix.

**Regression fixture shape:** BOTH synthetic/minimal fixtures (bare `data object`; `data object` in a sealed
hierarchy) AND the real `http4k-core:6.58.0.0` end-to-end re-run — mirroring Phase 30's
`CorruptedClassfileFixtureTest` + `OkHttpConsumerProofTest` pairing. Neither substitutes for the other.

**Where the tests run:** reuse `kettle-testkit`'s consumer-proof pattern — a new `Http4kConsumerProofTest`
mirroring `OkHttpConsumerProofTest.kt` (a new `http4kProbe` resolvable Gradle configuration + `-D` system
property), plus synthetic fixtures in a source set matching Phase 30's `corruptFixture` precedent, plus a
plain `kettle-model` unit test for the `require` behaviour.

**Scala 3 target shape:** a Kotlin `data object` → a Scala 3 **`case object`** (singleton, structural
`toString`/`equals`/`hashCode`, `Mirror.Singleton`, exhaustive-match participation). A `data object` has NO
`copy`/`componentN` by Kotlin's own design — confirm the mapper doesn't try to synthesise them.

### Claude's Discretion
- The exact fix shape for the two DOWNSTREAM gaps this research uncovered (see "Summary" + "Open Questions").
- Whether a `data object` is emitted as a plain Scala 3 `object` (minimal, proven-working) or a full
  `case object` (faithful, needs new emitter ground-truth).

### Deferred Ideas (OUT OF SCOPE)
- MULTIFILE-01/02 (Phase 33), BYTEARRAY-01/02 + ABSTRACT-01/02 (Phase 32), EXAMPLE-01 (Phase 34),
  SCALA39-01/02 (Phase 35).
- `examples/consumer-showcase/` reverting to real http4k — Phase 34.
- Any `value class` / `data class` `copy`/`componentN` fidelity re-audit — a `data object` has none by design.
- Any delivery-layer change.
- The separate `okhttp3/Handshake` `APPLIEDtpt`/162 `MatchError` (Phase 30's routed-forward finding).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| DATAOBJ-01 | A Kotlin `data object` derives successfully instead of aborting the WHOLE containing jar. Root cause: `KotlinDecls.kt:404`'s `require(!isData \|\| primaryConstructorParams.isNotEmpty())` (and `:408` `require(!isData \|\| kind == KDeclKind.CLASS)`) reject `isData=true` + `kind=OBJECT` + zero ctor params. | **Break CONFIRMED** against real http4k-core (`IllegalArgumentException` at `KotlinDecls.kt:404` on `BodyMode$Memory`, aborting the whole jar). **Bare `data object` + top-level-sibling `data object` sealed-interface case: CONFIRMED fixed by the 2-line `require` relaxation alone** — real `scalac -Werror` compile + real JVM execution (`hi from BareSingleton`, exhaustive `Shape2` match `dot`/`line(3)`). `kettle-model:test` still green with the relaxation. See "Real Investigation Log" §3–§5. |
| DATAOBJ-02 | A real regression test against real `http4k-core:6.58.0.0` confirms the jar now derives cleanly end-to-end. | **Two additional, INDEPENDENT downstream blockers found** (both pre-existing, neither `data object`-specific): (a) nested-in-class-body `data object` sealed children (`BodyMode.Memory/Stream`, `ParamMeta.FileParam`, `ServerConfig.StopMode.Immediate`) are refused by `kettle-mapper` → the sealed hierarchy is silently downgraded to an ordinary open type and the objects are unreferenceable from Scala; (b) 3 units (`org.http4k.lens.LensExtractor`/`LensInjector`/`BiDiLens`) throw in `Scala3TreePickler` — a method-level type parameter bounded by an enclosing class type parameter (`fun <R : OUT> …`) — aborting the whole jar. SC3 as literally worded is NOT reachable by the `kettle-model` fix alone. See "Summary" + "Open Questions". |
</phase_requirements>

## Summary

**The break is real and exactly where the roadmap says.** Running Kettle's real production
`ConsumerMain`/`DerivedJarAssembler` over the real, unmodified `org.http4k:http4k-core:6.58.0.0` jar throws:

```
java.lang.IllegalArgumentException: Memory is a data class but has no primary-constructor parameters;
  Kotlin requires a data class primary constructor to have at least one parameter
    at dev.kettle.model.intermediate.KClassDecl.<init>(KotlinDecls.kt:404)
    at dev.kettle.metadata.MetadataClassExtractor.extractClass(MetadataClassExtractor.kt:250)
    ...
    at dev.kettle.consumer.DerivedJarAssembler.assemble(DerivedJarAssembler.kt:77)
```

This fires during EXTRACTION (before mapping/emitting) and propagates straight out of `assemble` — the whole
jar aborts, exactly matching `examples/consumer-showcase/README.md` finding #1. `:404` fires first; `:408`
(`require(!isData || kind == KDeclKind.CLASS)`) is the second guard behind it and encodes the same
"data ⇒ class" assumption. Both must learn `data object`.

**The `kettle-model` fix is genuinely 2 lines and is confirmed sufficient for the BARE and TOP-LEVEL-SIBLING
cases.** With both `require`s relaxed (`|| kind == KDeclKind.OBJECT`), built into a real `kettle-model` jar:

- A bare `data object BareSingleton { fun greet() … }` derives, **real-`scalac`-`-Werror`-compiles and
  real-JVM-executes** a singleton reference: `BareSingleton.greet()` → `"hi from BareSingleton"` (Kotlin's own
  synthesised `data object` `toString` resolves at runtime off the real derived `.class`).
- A `sealed interface Shape2` with a **top-level sibling** `data object Dot : Shape2` and
  `data class Line(val length: Int) : Shape2` derives; a Scala `match { case Dot => … case Line(n) => … }`
  **compiles `-Werror` with NO non-exhaustiveness warning and executes** (`dot`, `line(3)`).
- `kettle-model`'s own test suite stays green with the relaxation (`./gradlew :kettle-model:test` → PASS).

**BUT `http4k-core`'s real shape hits two more, independent, PRE-EXISTING blockers — neither is about
`data object` per se, and both were previously MASKED because the jar aborted at `:404` first:**

1. **Nested-in-class-body `data object` sealed children (`kettle-mapper` gap).** http4k declares
   `sealed class BodyMode { data object Memory : BodyMode(); data object Stream : BodyMode() }` with the
   cases *nested in the class body* (same for `ParamMeta.FileParam`, `ServerConfig.StopMode.Immediate`).
   `KotlinToScala3Mapper.mapTopLevelClass` **refuses every nested `object`** (`UnsupportedConstruct.NESTED_CLASS`,
   line ~305) — this is the pre-existing 08-07 scope exclusion, and it fires for plain `object` too, not just
   `data object`. Consequence: `SealedHierarchySynthesis.unrepresentableReason` sees non-emittable children
   and `Body2` is emitted as a **plain `ABSTRACT` class with NO `@Child` annotations and NO companion** (TASTY
   dump confirms: `TYPEDEF Body2 … ABSTRACT`, nothing else). A Scala consumer writing `BodyMode.Memory` gets
   `-- [E006] … Expected a term, but found a type: Body2`. **SC2 ("participates correctly in exhaustive
   pattern matching") and SC3 ("real JVM execution referencing these singletons") both require this to be
   fixed IF the fixture / real jar uses the nested shape.** The bare + top-level-sibling case (which is how a
   great many real Kotlin `sealed interface`s are written) is already fine.

2. **Method type parameter bounded by an enclosing class type parameter (`kettle-tasty-emitter` gap).**
   Per-unit emit probe over the real http4k-core module: **204 / 207 units emit fine**; exactly 3 throw —
   `org.http4k.lens.LensExtractor`, `LensInjector`, `BiDiLens` — all with
   `IllegalArgumentException: type-parameter reference 'IN'/'OUT' has no enclosing class to qualify it`
   at `Scala3TreePickler.typeRef:1035` ← `selfAwareConstructorLevelTypeParam` ← `defDef:551`. Root cause:
   `LensInjector<IN, OUT>` declares `fun <R : OUT> invoke(IN, R): R` — a *method* type parameter whose upper
   bound references the *class's* type parameter, and `defDef` calls `selfAwareConstructorLevelTypeParam`
   with `owner = null`, so the bound's `TYPEREF` for `OUT` has no enclosing class to qualify against.
   **This is an unrelated pre-existing generics gap** (`fun <R : ClassTypeParam>`), out of the "data object"
   theme. It aborts the whole jar (the emitter loop in `DerivedJarAssembler.assembleFromModule` step 4 has no
   per-unit `try/catch`).

**Primary recommendation:**
- **Fix `kettle-model` (2 lines, `:404` + `:408`)** — this is DATAOBJ-01's core and is proven.
- **For SC2/SC3, the planner must pick a scope for the nested-`data object`-in-sealed gap.** Cleanest
  faithful fix: route a nested `object`/`data object` sealed child through the SAME companion-hosted
  mechanism `kettle-mapper` already uses for nested `data class` children (`Scala3ObjectDef.nestedClasses`/
  `nestedObjects`), emitting it as a nested `object` (minimal — plain `object` under a `sealed` parent
  already gives exhaustiveness, proven above) or `case object` (faithful — needs new emitter ground-truth
  for the `CASE`-on-module + `Mirror.Singleton` shape), and include it in `childIsEmittable` so the sealed
  hierarchy survives.
- **For the `fun <R : OUT>` emitter blocker:** either (a) thread `owner` into `defDef`'s type-param-bound
  pickling (real generics fix, `kettle-tasty-emitter`), or — smaller and matching Kettle's
  "skip with warning, never abort" contract — (b) have `kettle-mapper` detect a method/ctor type-param bound
  that references an enclosing class type-param and `refuse` that member so the jar derives with 3 skips
  instead of aborting. **This bug is arguably a v1.5 candidate** (v1.4's "no speculative gap-hunting" rule) —
  flag it to the planner; it is the gating question for whether SC3's literal "the WHOLE jar" wording is
  achievable in Phase 31.

## Real Investigation Log (what was actually run this session)

All commands run for real in this working directory / `/tmp`; nothing below is speculative.

1. **Downloaded real, unmodified `org.http4k:http4k-core:6.58.0.0`** + POM from Maven Central
   (`repo1.maven.org`). POM `compile`-scope deps: **only `org.jetbrains.kotlin:kotlin-stdlib:2.4.0`**
   (`dev.forkhandles:result4k:3.0.0.0` and `values4k:3.0.0.0` are `provided`, NOT transitive).
2. **`javap` on the real `.class` files** (`major version: 65` — Java 21; note: okhttp in Phase 30 was 52):
   - `org.http4k.core.BodyMode` — `public abstract class … implements kotlin.jvm.functions.Function1<InputStream, Body>`;
     `@Metadata` shows SEALED modality + `sealedSubclasses = [BodyMode$Memory, BodyMode$Stream]`; both listed
     in its own `InnerClasses` (nested in the class body).
   - `org.http4k.core.BodyMode$Memory` / `$Stream` — `public final class … extends BodyMode`, with
     `public static final … INSTANCE`, `private <init>()`, `static {}`, and **explicit synthesised
     `toString()` / `hashCode()` / `equals(Object)` — and NO `componentN`, NO `copy`** → the exact
     `data object` bytecode signature.
   - `org.http4k.filter.GzipCompressionMode` — `public abstract class` (sealed); its `$Memory`/`$Mixed`/
     `$Streaming` subclasses are **ordinary classes** (`public GzipCompressionMode$Memory(int)`, no `INSTANCE`,
     no synth `equals`) — **NOT `data object`s**. 31-CONTEXT.md's "`GzipCompressionMode$Memory` `data object`"
     characterisation is **inaccurate**; only `BodyMode$Memory`/`$Stream` are `data object`s. Other real
     `data object`s in http4k-core's public surface: `org.http4k.core.Wildcard` (bare top-level, implements
     `SimpleRange<*>`), `org.http4k.lens.ParamMeta.FileParam` (nested in `sealed class ParamMeta`),
     `org.http4k.server.ServerConfig.StopMode.Immediate` (nested in `sealed interface StopMode`).
3. **Ran Kettle's real production `dev.kettle.consumer.ConsumerMain`** (already-compiled module jars +
   real runtime deps from the Gradle cache) over the real http4k-core jar → threw
   `IllegalArgumentException … KotlinDecls.kt:404` on `Memory`. **Break confirmed. Whole jar aborts.**
4. **Scratch branch `phase-31-research-scratch`:** relaxed BOTH `require`s minimally —
   `require(!isData || primaryConstructorParams.isNotEmpty() || kind == KDeclKind.OBJECT)` and
   `require(!isData || kind == KDeclKind.CLASS || kind == KDeclKind.OBJECT)` — and rebuilt the real
   `:kettle-model:jar`. `./gradlew :kettle-model:test` → **PASS** (no model regression).
5. **Synthetic fixtures, built with real `kotlinc 2.0.21`** (`@Metadata mv=[2,0,0]`, within Kettle's reader
   ceiling): `data object BareSingleton`; `sealed interface Shape2` + top-level `data object Dot : Shape2` +
   `data class Line(val length: Int) : Shape2`; `sealed class Body2 { data object Mem/Str : Body2() }`.
   Real `ConsumerMain` derivation → **`patched=5 created=0 backed=4 skipped=0`, NO throw.** Derived jar
   carries `BareSingleton.tasty`, `Dot.tasty`, `Shape2.tasty`, `Line.tasty`, `Body2.tasty` (+
   `Body2$Mem.class`/`Body2$Str.class` pass-through, **no `Body2$Mem.tasty`**).
6. **Real `scalac` 3.8.4 (`dotty.tools.dotc.Main -usejavacp -Werror`) + real JVM execution** against the
   derived jar:
   - `BareSingleton.greet()` → compiles, executes → `hi from BareSingleton`.
   - `Shape2` exhaustive `match` (`Dot`, `Line(n)`) → compiles `-Werror` (no warning), executes → `dot`,
     `line(3)`. **SC1 + top-level-sibling SC2 PROVEN at rung-3.**
   - `Body2.Mem` / `Body2.Str` → **`-- [E006] Not Found Error … Expected a term, but found a type: Body2`**
     (×3). Nested `data object` sealed children unreferenceable.
7. **`DerivedJarAssembler` result inspection** (`Probe.java` calling the real API): for the `Body2` fixture,
   `mapperUnsupported` =
   `[NESTED_CLASS object kettle.dataobj.Mem "a Kotlin object nested in a class body is not representable…",
     NESTED_CLASS object kettle.dataobj.Str …,
     SEALED_HIERARCHY_NOT_EMITTABLE sealed class kettle.dataobj.Body2
       "its subclass(es) … are declared inside another class body, which Kettle does not emit; it is emitted
        as an ordinary open type instead, so Scala 3 exhaustiveness checking will not apply to it"]`.
   The jar still derives (graceful refusal) — but the fidelity is degraded.
8. **`TastyPrinter` on the derived `Body2.tasty`:** `PACKAGE → TYPEDEF Body2 → TEMPLATE(<init> extends
   java.lang.Object) … ABSTRACT` — **no `SEALED`, no `@Child`, no companion.** Confirmed downgrade to open type.
   (Trailing `KettlePadding` section present — Phase 30's fix is active.)
9. **Per-unit emit probe (`Probe2.java`) over the real http4k-core module** (relaxed `kettle-model`):
   `units=207 ok=204 fail=3`. The 3 failures: `org.http4k.lens.LensExtractor` (`'IN'`),
   `org.http4k.lens.LensInjector` (`'OUT'`), `org.http4k.lens.BiDiLens` (`'IN'`) — all
   `type-parameter reference … has no enclosing class to qualify it` at `Scala3TreePickler.typeRef:1035`.
   Root: `fun <R : OUT> invoke(IN, R): R` in `LensInjector<IN, OUT>` — a method type-param bound referencing
   a class type-param. `Wildcard` (bare `data object`) emits fine.
10. **Restored `master`** (reverted the scratch `require` edit, rebuilt the clean `:kettle-model:jar`,
    deleted the scratch branch).

## Standard Stack

No new external libraries. All work is inside Kettle's already-unfrozen engine modules.

| Component | Version | Role |
|-----------|---------|------|
| `org.http4k:http4k-core` | **6.58.0.0** (pinned; do NOT float — the exact version DATAOBJ-02 names) | DATAOBJ-02's real regression target. Real `data object`s: `BodyMode.Memory`, `BodyMode.Stream`, `Wildcard`, `ParamMeta.FileParam`, `ServerConfig.StopMode.Immediate`. |
| `org.jetbrains.kotlin:kotlin-stdlib` | 2.4.0 (http4k-core's only `compile` dep) + its transitive `org.jetbrains:annotations:13.0` | Resolve-only classpath sibling for derivation + the Scala consumer compile. |
| real `kotlinc` for synthetic fixtures | the KGP-pinned compiler (`kettle-testkit`'s existing `*Fixture` source-set mechanism) | Builds the bare / sealed-interface / sealed-class-nested `data object` fixtures. |
| real `scalac` 3.8.4 + 3.3.8 | this project's two matrix legs (`kettle-testkit` `scalaOracle`) | The only trustworthy "does the derived TASTY load" oracle. |

**`http4kProbe` Gradle configuration** — mirror `okhttpProbe` (`kettle-testkit/build.gradle.kts:488-492,
550-551, 574, 605`) verbatim in shape:

```kotlin
val http4kProbe =
    configurations.create("http4kProbe") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }
// dependencies { }
"http4kProbe"("org.http4k:http4k-core:6.58.0.0")
"http4kProbe"(kotlin("stdlib"))          // -> kotlin-stdlib + transitive org.jetbrains:annotations
// tasks.test { }
inputs.files(http4kProbe).withPropertyName("http4kProbeFiles")
// jvmArgumentProviders CommandLineArgumentProvider:
"-Dkettle.http4kJvm.files=${http4kProbe.asPath}",
```

**Resolved `http4kProbe` file list** (measured — the POM has one `compile` dep):
`http4k-core-6.58.0.0.jar`, `kotlin-stdlib-2.4.0.jar`, `annotations-13.0.jar`. That is the complete list for
deriving `BodyMode`/`Wildcard`/`ParamMeta`/`StopMode` and compiling a Scala consumer of them. `result4k` /
`values4k` are `provided` — a handful of http4k-core classes (`BiDiMapping`, `Values4kExtensionsKt`, …)
reference them and will produce front-end `diagnostics.skip` lines during derivation, exactly like okhttp's
`skipped=261`; that is expected and out of scope. The planner MAY add
`"http4kProbe"("dev.forkhandles:result4k:3.0.0.0")` + `"…:values4k:3.0.0.0"` if it wants those classes to
derive too, but no SC requires it.

**Version verification (this session):**
- `org.http4k:http4k-core:6.58.0.0` — resolvable from Maven Central, `.jar` (891 KB) + `.pom` downloaded.
- `kotlin-stdlib:2.4.0` — already in this project's Gradle cache (it is `kettleKotlinTestVersion`).

## Architecture Patterns

### The real derivation pipeline (confirmed by reading + running)

```
DerivedJarAssembler.assemble(plainJar, classpath, workRoot, outJar)
  1. MetadataModuleExtractor.extractFrom(plainJar, classpath)     -- kettle-metadata-frontend
       -> MetadataClassExtractor.extractClass  --> KClassDecl.<init>  <== :404/:408 THROW here today
  2. explode plainJar into work dir (copy-first)
  3. KotlinToScala3Mapper().map(module)                            -- kettle-mapper
       -> mapTopLevelClass: KDeclKind.OBJECT -> mapObjectDef       (isData IGNORED for objects)
       -> nested object children -> refuse(NESTED_CLASS)           <== downstream gap #1 (graceful)
       -> SealedHierarchySynthesis.unrepresentableReason           <== hierarchy downgraded to open type
  4. for each unit: Scala3TastyEmitter().writeTo(unit, work, ...)   -- kettle-tasty-emitter, NO per-unit catch
       -> Scala3TreePickler.defDef -> selfAwareConstructorLevelTypeParam(owner=null)
                                                                   <== downstream gap #2 THROWS (3 http4k units)
  5. TastyAttributionPass.run(work)  (unchanged)
  6. re-jar deterministically
```

Key source locations (all read this session):
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:404` and `:408` — the two guards.
- `kettle-metadata-frontend/.../MetadataClassExtractor.kt:97-109` (`ClassKind.OBJECT -> KDeclKind.OBJECT`),
  `:208` (`OwnerFacts(isData = kmClass.isData, kind = kind)`), `:265` (`isData = kmClass.isData` — straight
  off metadata, no filtering), `:234-248` (nested recursion).
- `kettle-metadata-frontend/.../MetadataMemberExtractor.kt:201-204` —
  `isSynthesizedMember = owner.isData && kind == MemberKind.SYNTHESIZED`. **For a `data object` this drops
  the synthesised `equals`/`hashCode`/`toString` from the model** (they read `SYNTHESIZED`). Harmless: the
  real derived `.class` still carries Kotlin's own implementations, and a singleton's identity `equals` is
  its structural `equals`. Confirmed at runtime (`toString` → `"BareSingleton"`).
- `kettle-mapper/.../KotlinToScala3Mapper.kt:267` (`KDeclKind.OBJECT -> mapObjectDef`), `:305-315` (nested
  object REFUSAL), `:323-327` (`childIsEmittable` — nested objects never included), `:332` / `:791` / `:796`
  / `:800` / `:836` (`decl.isData` branches — all guarded by `KDeclKind.CLASS` routing above them, so a
  `data object` never reaches `mapDataClassCompanion`/`CaseClassSynthesis`; it goes through
  `mapObjectDef`, which does NOT read `isData`).
- `kettle-mapper/.../SealedHierarchySynthesis.kt:43-57` (`childAnnotations` — already emits a
  **TERM** `@Child` arg for `sub.isObject`), `:83-106` (`unrepresentableReason` — downgrades on
  non-emittable children).
- `kettle-tasty-emitter/.../Scala3TreePickler.kt:638` (`pickleObject`), `:679-725` (`moduleClass` — already
  recurses `nestedClasses`/`nestedObjects`), `:769-773` (`moduleFlags` — writes `OBJECT`, never `CASE`),
  `:1025-1037` (`typeRef` — `requireNotNull(owner)` that throws for gap #2).

### Pattern: a top-level `data object` needs NOTHING beyond the `require` relaxation
`mapTopLevelClass`'s `KDeclKind.OBJECT` branch → `mapObjectDef` → `Scala3ObjectDef` → `pickleObject` →
`VALDEF <name> OBJECT` + `TYPEDEF <name>$ TEMPLATE OBJECT`. A Scala consumer references it as a term
(`BareSingleton`, `Dot`). Under a `sealed` parent with a term `@Child` arg (already produced by
`SealedHierarchySynthesis.childAnnotations` for `sub.isObject`), it participates in exhaustiveness —
**proven** with `Shape2`/`Dot`.

### Pattern: nested `data object` sealed child — the missing route
The faithful shape is to treat the nested `data object` like `kettle-mapper` already treats a nested
`data class` child (`Either.Left`, `Ior.Both`): emit it as a member of the sealed parent's companion object
(`Scala3ObjectDef.nestedClasses`/`nestedObjects`), give the parent a companion if it has none (the mapper
already synthesises one for nested-class hosting, `KotlinToScala3Mapper.kt:339-347`), and include it in
`childIsEmittable`. `Scala3TreePickler.moduleClass` already recurses nested modules; the `@Child` term arg
already handles objects. The open modelling question: `Scala3ObjectDef` has **no `isCase` field** today, so
a plain nested `object` is the low-risk option (exhaustiveness only); a real `case object` (with
`Mirror.Singleton`) is new TASTY ground-truth.

### Anti-Patterns to Avoid
- **Assuming "one line" fixes DATAOBJ.** ROADMAP/REQUIREMENTS call it "a one-line `require` guard" — that is
  the optimistic framing the CONTEXT.md itself flags. The `kettle-model` change is 2 lines; SC2/SC3 against
  the real nested shape need a `kettle-mapper` change; the whole http4k jar needs the `fun <R : OUT>`
  blocker handled too.
- **Routing a `data object` through `mapDataClassCompanion`/`CaseClassSynthesis`.** Those synthesise
  `apply`/`unapply`/`copy`/`componentN` — a `data object` has none of them by Kotlin's own design, and
  `Scala3ClassDef.init` `require(!isCase || ctorParams.isNotEmpty())` would reject a zero-param case class.
- **"Fixing" the `fun <R : OUT>` emitter bug speculatively as part of DATAOBJ.** It is a distinct generics
  gap; per v1.4's "no speculative gap-hunting" rule it is a v1.5 candidate unless the planner deliberately
  scopes it in to reach SC3's literal wording.

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---------|-------------|-------------|-----|
| Deciding whether a `data object` "derives" | A TASTY structural check | Real `ScalaOracle.compile` + `ConsumerJarOracle.run` against a `classOf[…]`/term-reference probe | Only the real dotc reader's own symbol-loading + exhaustiveness analysis is authoritative — the whole point of rung-3. |
| Reproducing the break | A unit test asserting the `require` message | The real `DerivedJarAssembler.assemble` over the real http4k-core jar (`Http4kConsumerProofTest`) | The `require` fires deep in extraction and aborts the *jar*; a model unit test proves the guard, not the end-to-end behaviour SC1/SC2/SC3 demand. |
| `data object` structural members | Synthesising `equals`/`hashCode`/`toString` in the mapper | Nothing — Kotlin already compiled them into the real `.class`, and the metadata filter (`MetadataMemberExtractor:204`) correctly drops the duplicates | Confirmed: `toString` returns `"BareSingleton"` at runtime with zero mapper work. |

## Common Pitfalls

### Pitfall 1: "the jar derives" ≠ "the jar derives *well*"
The nested-`data object` case does **not throw** — `kettle-mapper` refuses gracefully and the jar is
produced. But `BodyMode` comes out as a plain open class and `BodyMode.Memory` is unreferenceable from
Scala. A test that only asserts "`assemble` didn't throw" would pass while SC2/SC3 are unmet.
**Detection:** assert on `mapperUnsupported` (must NOT contain `SEALED_HIERARCHY_NOT_EMITTABLE` /
`NESTED_CLASS` for the `data object` types) AND real-scalac-compile a `match` + a term reference.

### Pitfall 2: masked landmines behind the `require`
On `master`, http4k-core aborts at `KotlinDecls.kt:404`. Relaxing it reveals the next blocker
(`fun <R : OUT>` in `org.http4k.lens.*`). The per-unit emit probe (`Probe2.java` pattern) is the way to
enumerate ALL of them at once rather than discovering them one Gradle run at a time. Measured: 204/207 OK,
3 fail, all the same root cause.

### Pitfall 3: `GzipCompressionMode` is not what CONTEXT.md thinks
`GzipCompressionMode$Memory`/`$Mixed`/`$Streaming` are ordinary classes with `int` constructor params, NOT
`data object`s. If the planner builds a fixture "matching `GzipCompressionMode`" it will not exercise the
`data object` path at all. The real nested-`data object`-in-sealed shape in http4k-core is **`BodyMode`**
(and `ParamMeta`, `ServerConfig.StopMode`).

### Pitfall 4: the emitter loop has no per-unit `try/catch`
`DerivedJarAssembler.assembleFromModule` step 4 emits every unit in a bare `for` loop — one throw aborts the
whole jar and no partial output survives. Any "the whole jar derives" SC is hostage to the single
worst-behaved declaration.

## Code Examples

### Reproducing the break (verified this session)
```bash
# real, unmodified jar
curl -sO https://repo1.maven.org/maven2/org/http4k/http4k-core/6.58.0.0/http4k-core-6.58.0.0.jar
# real production ConsumerMain (module jars + real runtime deps from the Gradle cache)
java -cp "$KETTLE_CP" dev.kettle.consumer.ConsumerMain \
  http4k-core-6.58.0.0.jar /abs/out.jar "$KOTLIN_STDLIB_JAR" "$ANNOTATIONS_JAR"
# => IllegalArgumentException: Memory is a data class but has no primary-constructor parameters
#      at dev.kettle.model.intermediate.KClassDecl.<init>(KotlinDecls.kt:404)
# NB: pass an ABSOLUTE outJar path -- ConsumerMain NPEs on a bare relative filename (outJar.parent == null).
```

### The `kettle-model` fix (2 lines — proven sufficient for bare + top-level-sibling cases)
```kotlin
// KotlinDecls.kt  (KClassDecl.init)
require(!isData || primaryConstructorParams.isNotEmpty() || kind == KDeclKind.OBJECT) {
    "$simpleName is a data class but has no primary-constructor parameters; …"
}
require(!isData || kind == KDeclKind.CLASS || kind == KDeclKind.OBJECT) {
    "$simpleName is marked data but its kind is $kind"
}
```
Other `KClassDecl.init` invariants checked against a `data object` (`isData=true, kind=OBJECT,
primaryConstructorParams=[], enumEntries=[], isSealed=false, sealedSubclasses=[], isCompanion` per
declaration): none else trips — `:401` companion guard, `:411` enum guard, `:414` dup-param guard,
`:417`/`:420` sealed guards all pass for the `data object` shape.

### Synthetic fixture shapes (built + derived + rung-3-proven this session)
```kotlin
package kettle.dataobj
data object BareSingleton { fun greet(): String = "hi from $this" }            // SC1

sealed interface Shape2                                                        // SC2 (top-level sibling)
data object Dot : Shape2
data class Line(val length: Int) : Shape2

sealed class Body2 {                                                           // SC2/SC3 (nested — GAP)
    data object Mem : Body2()
    data object Str : Body2()
}
```
```scala
// consumer -- compiled -Werror by real scalac 3.8.4, executed on a real JVM
BareSingleton.greet()                              // => "hi from BareSingleton"   OK
(s: Shape2) match { case Dot => "dot"; case Line(n) => s"line($n)" }            // OK, exhaustive
(b: Body2) match { case Body2.Mem => …; case Body2.Str => … }
//  -- [E006] Not Found Error: Expected a term, but found a type: Body2         GAP
```

## State of the Art

| Old (Kettle today) | Needed | Impact |
|---|---|---|
| `KClassDecl.init` encodes "data ⇒ non-empty ctor + kind==CLASS" | also accept `kind==OBJECT` with empty ctor | a `data object` reaches the mapper instead of aborting the jar at extraction |
| `mapTopLevelClass` refuses every nested `object` (`NESTED_CLASS`) | route a nested `object`/`data object` *sealed child* into the parent's companion, like nested `data class` children | `BodyMode`-shaped hierarchies stay `sealed` + exhaustive instead of degrading to an open type |
| `Scala3ObjectDef` has no `isCase`; `moduleFlags` writes only `OBJECT` | (faithful, optional) a `CASE` module flag + `Mirror.Singleton` | Kotlin `data object` → Scala `case object` structural fidelity (SC/CONTEXT "target shape") — new TASTY ground-truth |
| `defDef` calls `selfAwareConstructorLevelTypeParam(owner=null)` | thread `owner`, or `refuse` a method type-param bounded by a class type-param | 3 `org.http4k.lens.*` units stop aborting the whole jar (SC3) |

**Kotlin `data object` bytecode (for reference):** `public static final INSTANCE`, `private <init>()`,
`static {}`, synthesised `equals`/`hashCode`/`toString`, **no `componentN`, no `copy`, no `writeReplace`**.
`@Metadata` carries `k=1`, class flags with `data` set and `ClassKind.OBJECT`.

## Open Questions

1. **Scope of the nested-`data object`-in-sealed fix (`kettle-mapper`).**
   - Known: SC2 as worded ("participates correctly in exhaustive pattern matching") + SC3 ("real JVM
     execution referencing these singletons", where the singletons are http4k's *nested* `BodyMode.Memory`)
     require it. The bare + top-level-sibling case does not.
   - Unclear: whether the planner writes the SC2 fixture with *nested* cases (forcing the fix) or
     *top-level-sibling* cases (2-line fix suffices) — the CONTEXT.md text ("a `sealed interface` with
     `data object` cases") is ambiguous, but SC3's http4k reference is unambiguously nested.
   - Recommendation: implement the companion-hosted nested-`object`-child route in `kettle-mapper`
     (reuses existing `nestedClasses`/`nestedObjects` + `@Child`-term-arg machinery; plain `object` is
     enough for exhaustiveness, proven). Treat `case object`/`Mirror.Singleton` as a stretch goal gated on
     a small emitter ground-truth spike. This is a real but *contained* downstream change, not open-ended.

2. **The `fun <R : ClassTypeParam>` emitter blocker (`Scala3TreePickler`).**
   - Known: exactly 3 real http4k-core units hit it (`LensExtractor`, `LensInjector`, `BiDiLens`); it aborts
     the whole jar; it is entirely unrelated to `data object`.
   - Unclear: whether more landmines sit behind it (the per-unit probe only sees the FIRST throw per unit;
     those 3 units might have further issues, and other jars might have the same bound shape).
   - Recommendation: **flag as a v1.5 candidate** per v1.4's "no speculative gap-hunting" rule. For Phase
     31, the pragmatic path to SC3 is a `kettle-mapper` `refuse` for "method/ctor type-param bound
     references an enclosing class type-param" → the jar derives with 3 documented skips (Kettle's
     "skip with warning, never abort" contract), and `Http4kConsumerProofTest` asserts `BodyMode`/`Wildcard`
     compile+execute while `LensInjector` et al. are on the skip list. If the planner wants the genuine
     generics fix, that is a `kettle-tasty-emitter` change (thread `owner` into `defDef` type-param
     pickling) and should get its own ground-truth spike.

3. **`case object` vs plain `object` for the emitted `data object`.**
   - Known: plain `object` under a `sealed` parent already gives exhaustiveness (proven). `Scala3ObjectDef`
     has no `isCase`. Real dotc `case object` TASTY (module `CASE` flag, `Mirror.Singleton`,
     `productPrefix`/`productArity`, `Serializable` parent) is unmeasured in this project.
   - Recommendation: ship plain `object` for SC1/SC2/SC3; if `case object` fidelity is wanted, a dedicated
     `case object` ground-truth measurement (native Scala `sealed trait` + `case object` child, `javap` +
     `TastyPrinter`) precedes any emitter code — same discipline as every prior emitter shape.

4. **Java 21 (`major version 65`) classfiles.**
   - http4k-core is compiled to bytecode 65; Phase 30's okhttp was 52. ASM 9.10.1 and scalac 3.8.4/3.3.8
     both handle it, and the per-unit probe emitted 204/207 units cleanly, so no version-specific issue was
     observed — but the planner should keep it in mind if an unexpected classfile-reader error appears.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter`), via Gradle `useJUnitPlatform()` |
| Config file | `kettle-testkit/build.gradle.kts` (test-task wiring; `-D` resolved-file-list injection like `kettle.okhttpJvm.files`) |
| Quick run command | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.Http4kConsumerProofTest"` (new file — Wave 0) |
| Model quick run | `./gradlew :kettle-model:test --tests "*DataObject*"` (new test — Wave 0) |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` then the same on `-PscalaTestVersion=3.3.8` — **strictly sequential, never concurrent** |
| Phase gate | Full engine suite green on BOTH matrix legs (3.8.4 + 3.3.8), sequential, before `/gsd:verify-work` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DATAOBJ-01 | `KClassDecl` accepts `isData && kind==OBJECT && params==[]`; rejects `isData && kind==CLASS && params==[]` still | unit | `./gradlew :kettle-model:test --tests "*DataObjectRequireTest*"` | ❌ Wave 0 |
| DATAOBJ-01 | bare `data object` derives → real scalac `-Werror` compile + real JVM exec of a singleton ref | integration (real `DerivedJarAssembler` + `ConsumerJarOracle`) | `./gradlew :kettle-testkit:test --tests "*DataObjectFixtureTest*bare*"` | ❌ Wave 0 (new fixture source set) |
| DATAOBJ-01 | `data object` case of a `sealed interface` (top-level sibling) → exhaustive `match` compiles `-Werror` + executes | integration | `./gradlew :kettle-testkit:test --tests "*DataObjectFixtureTest*sealed*"` | ❌ Wave 0 |
| DATAOBJ-01 | `data object` nested in a sealed class body → sealed hierarchy survives + `Parent.Case` referenceable + exhaustive | integration | `./gradlew :kettle-testkit:test --tests "*DataObjectFixtureTest*nested*"` | ❌ Wave 0 — **RED until the `kettle-mapper` gap #1 is fixed** |
| DATAOBJ-02 | real `http4k-core:6.58.0.0` derives without throwing; `BodyMode`/`BodyMode.Memory`/`BodyMode.Stream`/`Wildcard` real-scalac-compile + real-JVM-execute | integration (mirrors `OkHttpConsumerProofTest`) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.Http4kConsumerProofTest"` | ❌ Wave 0 — RED (blocked by gap #1 AND gap #2) |
| DATAOBJ-02 | whole-jar sweep: every derived `.tasty` loads under real scalac with no reader crash | integration | same file, `*whole*jar*` method | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** the specific new test method(s) via `--tests`.
- **Per wave merge:** `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` (default leg).
- **Phase gate:** both matrix legs (`3.8.4` default + `-PscalaTestVersion=3.3.8`), strictly sequential.

### Wave 0 Gaps
- [ ] `kettle-testkit/build.gradle.kts` — add `http4kProbe` resolvable config
  (`"org.http4k:http4k-core:6.58.0.0"` + `kotlin("stdlib")`), `inputs.files(http4kProbe)`, and
  `-Dkettle.http4kJvm.files=${http4kProbe.asPath}` — mirroring `okhttpProbe` verbatim.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` — new file,
  mirroring `OkHttpConsumerProofTest.kt`: `derive()` via the real `DerivedJarAssembler`; a derivation-health
  test (records `frontEndDiagnostics`/`skipped`/`mapperUnsupported` verbatim — expect non-empty, like
  okhttp); a `BodyMode` term-reference + exhaustive-`match` probe (`-Werror`, `ConsumerJarOracle.run`); a
  `Wildcard` bare-singleton probe; a whole-jar `.tasty` load sweep. Split assertions like 30-02 did for the
  pre-existing `Handshake` defect — the `fun <R : OUT>` blocker on `LensInjector` et al. is
  **pre-existing / out of scope**; record it, don't fail the phase on it.
- [ ] A new `dataObjectFixture` source set (plain kotlinc, package `kettle.dataobj`, distinct from every
  prior fixture package) — `BareSingleton`; `sealed interface Shape2` + top-level `data object Dot` +
  `data class Line`; `sealed class Body2 { data object Mem/Str }`. Plus `-Dkettle.dataObjectFixture.jar=…`
  wiring (mirror `corruptFixture`).
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt` — the synthetic
  half of the regression bar (mirrors `CorruptedClassfileFixtureTest`).
- [ ] `kettle-model/src/test/.../DataObjectRequireTest.kt` — `KClassDecl(isData=true, kind=OBJECT,
  primaryConstructorParams=emptyList())` constructs; `kind=CLASS` + empty params still throws.
- [ ] **The fix itself** (Wave 1+): `kettle-model` `:404`/`:408` (certain); `kettle-mapper` nested-object
  sealed-child route (needed for SC2-nested + SC3); a decision + implementation for the `fun <R : OUT>`
  blocker (mapper `refuse` vs emitter fix vs route to v1.5).
- [ ] Confirm `kotlin-metadata-jvm 2.4.0` reads a `data object`'s `isData`/`ClassKind.OBJECT` correctly
  from a real fixture (extractor already does — `MetadataClassExtractor.kt:101/:265` — but assert it in a
  frontend unit test alongside the model test).

## Sources

### Primary (HIGH — run/read this session)
- Real, unmodified `org.http4k:http4k-core:6.58.0.0` `.jar` + `.pom`, Maven Central (`repo1.maven.org`).
- Real, already-compiled Kettle production classes (`kettle-consumer`, `kettle-metadata-frontend`,
  `kettle-mapper`, `kettle-tasty-emitter`, `kettle-model` `build/libs/*.jar`), invoked via
  `dev.kettle.consumer.ConsumerMain` and directly via `DerivedJarAssembler`/`MetadataModuleExtractor`/
  `KotlinToScala3Mapper`/`Scala3TastyEmitter` (`Probe.java`, `Probe2.java`).
- Real `org.scala-lang:scala3-compiler_3:3.8.4` (+ `scala-library:3.8.4`, `scala3-interfaces`, `tasty-core`)
  from this project's Gradle cache, invoked as `dotty.tools.dotc.Main -usejavacp -Werror` and
  `dotty.tools.dotc.core.tasty.TastyPrinter`.
- Real `kotlinc 2.0.21` (Homebrew) for the synthetic fixtures.
- Kettle source read in full: `KotlinDecls.kt`, `MetadataClassExtractor.kt`, `MetadataMemberExtractor.kt`,
  `KotlinToScala3Mapper.kt`, `SealedHierarchySynthesis.kt`, `Scala3Tree.kt`, `Scala3TreePickler.kt`,
  `DerivedJarAssembler.kt`, `ConsumerMain.kt`, `kettle-testkit/build.gradle.kts`,
  `OkHttpConsumerProofTest.kt`, `CorruptedClassfileFixtureTest.kt`, `corruptFixture/*.kt`.
- `javap`/`javap -v` on `BodyMode`, `BodyMode$Memory`, `BodyMode$Stream`, `GzipCompressionMode` + subclasses,
  `Wildcard`, `ParamMeta$FileParam`, `ServerConfig$StopMode$Immediate`, `LensSpec`, `LensInjector`,
  `LensExtractor`, `BiDiLens`; `TastyPrinter` on the derived `Body2.tasty`.
- `.planning/phases/30-.../30-RESEARCH.md`, `30-02-PLAN.md` (the mirror pattern).

### Secondary (MEDIUM)
- `31-CONTEXT.md`, `.planning/ROADMAP.md` § Phase 31, `.planning/REQUIREMENTS.md` DATAOBJ-01/02,
  `examples/consumer-showcase/README.md` finding #1 (reconciled + independently reproduced this session).

### Tertiary (LOW)
- None — every claim is backed by a command run or source read this session.

## Metadata

**Confidence breakdown:**
- The break (SC1 root cause): **HIGH** — reproduced from scratch against the real jar, exact file:line.
- 2-line `kettle-model` fix sufficient for bare + top-level-sibling: **HIGH** — real scalac + real JVM
  execution, `kettle-model:test` green.
- Nested-`data object`-in-sealed downstream gap: **HIGH** — reproduced (real derive + real scalac E006),
  `mapperUnsupported` inspected, TASTY dumped.
- `fun <R : OUT>` emitter blocker: **HIGH** (existence, root cause, exactly 3 http4k units) /
  **MEDIUM** (whether more landmines hide behind it).
- `http4kProbe` dependency list: **HIGH** — derived from the real POM + measured resolution.
- Fix shapes for the two downstream gaps: **MEDIUM** — mechanism is clear and reuses existing machinery, but
  not implemented/compiled this session (per "investigation-first").

**Research date:** 2026-09-09
**Valid until:** Stable — pinned against real `http4k-core:6.58.0.0` and the project's pinned Scala matrix
(3.3.8 / 3.8.4). Re-verify if either changes (esp. Phase 35's 3.9 bump).
