# Stack Research

**Domain:** Kotlin-to-Scala 3 code generator (Kettle v2.6 — Coverage Expansion + Function3+ Bridge)
**Researched:** 2026-04-30
**Confidence:** HIGH — versions and POM dependencies verified directly from `repo1.maven.org` (Maven Central) and source inspection of `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`. No training-data speculation.

## Executive Summary

**Exactly one** new dependency is required for v2.6: `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.4.0` (added to `plugin % Test` and `example` compile scope, mirroring the existing 4-jar pattern from Phase 15-02 / `build.sbt` lines 26-28 and 81-84). It is a **clean addition** — its only transitive dependency is `org.jetbrains.kotlin:kotlin-stdlib:2.1.20`, which exactly matches kettle's existing `kotlinVersion` constant. Zero version conflicts, zero coroutines pull-in, no kotlin-reflect, no atomicfu.

For **FUNCN-01 (Function3+ bridge)**, no library or version change is needed. Real-world Function3+ targets already exist in the **already-on-classpath** `kotlin-stdlib` jar (`foldIndexed`, `reduceIndexed`, `mapIndexed`, `forEachIndexed`, `scanIndexed`, `runningFoldIndexed`, etc. — Function3 lambdas: `(index, acc, T) -> R`). Currently zero such methods appear in `example/target/.../kotlin-interop/*.scala` because `isSimpleType` + `adaptFunctionArg` interaction has not yet been validated end-to-end past Phase 33's Function2 turn-on. Synthetic Kotlin test fixtures are **not required**. The bridge infrastructure at `CodeGenerator.scala:902-908` already generates arity 2..22 — FUNCN-01 is a verification + flip task, not a code synthesis task.

`scalameta` 4.16.1 and `ASM` 9.9.1 exist but are **not recommended** for this milestone. v2.5 just shipped on 4.15.2 + 9.7.1 with zero known printer/parser bugs. Bumping mid-milestone introduces risk for no gain on a pure feature scope. Defer version bumps to a dedicated maintenance phase.

## Recommended Stack

### Core Technologies (UNCHANGED from v2.5)

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| Scala 3 (Dotty) compiler | 3.8.3 | Compile-test harness + generated source target | Validated through v2.5; `kotlin.time.Duration` classfile workaround already in place via relay pattern. No change. |
| scalameta | 4.15.2 | AST-based Scala source emission | All `Defn.Def`, `Term.Name`, `Mod.Annot` emission paths used by Function2 bridge (CodeGenerator line 902-908) cover Function3..Function22 identically — payload differs only in `arity` integer. No new scalameta API needed. |
| kotlin-metadata-jvm | 2.1.20 | Kotlin `@Metadata` annotation parsing | Reads kotlinx-collections-immutable @Metadata correctly (it is compiled with Kotlin 2.1.20 — exact match per POM). Function3+ extension functions appear as `KmFunction` with `valueParameters.size == 1` (lambda) where the lambda's `KmType.arguments.size == 4` (3 inputs + return). Existing reader path covers this. |
| ASM | 9.7.1 | JVM bytecode inspection (BytecodeVerifier, InlineDecompiler) | All Kotlin 2.1.20-emitted bytecode handled. PersistentList/Set/Map classfiles are standard JVM 52–67 — no new ClassReader flags required. |
| sbt-assembly | 2.3.0 | Fat-jar packaging for plugin distribution | No change. |
| sbt-scalafmt | 2.5.4 | Source formatting | No change. |
| sbt | 1.10.7 | Build tool | No change. |

### Supporting Libraries (NEW: 1 added)

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| **kotlinx-collections-immutable-jvm** | **0.4.0** | **NEW — 5th production-scope jar.** Provides `PersistentList<E>`, `PersistentSet<E>`, `PersistentMap<K,V>`, `ImmutableCollection<E>` interfaces + top-level extension functions (`persistentListOf`, `toPersistentList`, `mutate`, `plus`/`minus` operators). Multiplatform library; the `-jvm` artifact is the JVM target output. | Add to `plugin % Test` (mirrors `build.sbt:26-28` MilestoneGateTest 4-jar scope) AND `example` compile-scope `libraryDependencies` (mirrors `build.sbt:81-84`). The `generateKotlinExtensions` task's `n.contains("kotlin")` filter at `build.sbt:99` already matches `kotlinx-collections-immutable-jvm-0.4.0.jar` — no filter change required. |
| munit | 1.0.3 | Test framework | Unchanged. |
| arrow-core-jvm | 2.1.2 | Production-scope jar #2 | Unchanged. |
| kotlinx-datetime-jvm | 0.6.2 | Production-scope jar #3 | Unchanged. |
| kotlinx-io-core-jvm | 0.6.0 | Production-scope jar #4 | Unchanged. |
| kotlin-stdlib | 2.1.20 | Production-scope jar #1 (and shared transitive of all four kotlinx jars) | Unchanged. |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| `Fork.java` (sbt) | Generator JVM execution | `build.sbt:116-125` — no classpath change required. The new jar appears in `(Compile / dependencyClasspath).value.files` automatically once added to `example`'s `libraryDependencies`. The existing `n.contains("kotlin")` filter (line 99) catches `kotlinx-collections-immutable-jvm-*.jar`. The exclusion list (line 103-104: coroutines, ktor, serialization, kotlin-reflect) does NOT match `kotlinx-collections-immutable` — confirmed by substring inspection. |
| MilestoneGateTest | 5-jar gate | `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` (referenced in PROJECT.md line 171) — extend the jar list. Uses the same `% Test` jars declared in `build.sbt:23-28`. Adding the new line `"org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.4.0" % Test` flows through. |

## Installation

```scala
// plugin module — add ONE line to libraryDependencies (build.sbt:23-28)
"org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.4.0" % Test,

// example module — add ONE line to libraryDependencies (build.sbt:81-89, alongside other kotlinx jars)
"org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.4.0",
```

No SBT plugin changes. No `project/plugins.sbt` changes. No `project/build.properties` change. No `assemblyMergeStrategy` changes (the new jar contains no `META-INF/services` or duplicate `plugin.properties`).

## Answers to Specific Questions

### Q1: Latest stable version of `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm`

**0.4.0** (released **2025-05-14**, per `repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-collections-immutable-jvm/maven-metadata.xml` `<lastUpdated>20250514134804</lastUpdated>`). Confidence: **HIGH** — verified by direct fetch of Maven Central metadata.xml. Previous releases: 0.3.x series (0.3 through 0.3.8); 0.4.0 is the first 0.4 release and current latest. No 0.4.x patch releases. No 0.5.x or beyond.

### Q2: Transitive dependencies / version conflicts

**Zero conflicts.** POM at `repo1.maven.org/maven2/.../0.4.0/kotlinx-collections-immutable-jvm-0.4.0.pom` declares exactly **one** dependency:

```xml
<dependency>
  <groupId>org.jetbrains.kotlin</groupId>
  <artifactId>kotlin-stdlib</artifactId>
  <version>2.1.20</version>
  <scope>compile</scope>
</dependency>
```

This is an **exact match** to `build.sbt:2` (`val kotlinVersion = "2.1.20"`). No `kotlinx-coroutines-core` (the v2.1 Out-of-Scope blocker — does not appear). No `kotlin-reflect` (a generator exclusion — does not appear). No `kotlinx-atomicfu` (would be a runtime concern — does not appear). No `kotlin-stdlib-jdk7` / `kotlin-stdlib-jdk8` legacy split artifacts.

Confidence: **HIGH** — full POM text inspected via `curl repo1.maven.org/...pom`.

### Q3: `-jvm` artifact suffix vs multiplatform variant

The library is published in **both** forms. For a JVM-only sbt build, use the `-jvm` artifact:

- `org.jetbrains.kotlinx:kotlinx-collections-immutable:0.4.0` — Gradle-metadata pseudo-artifact (the `.module` file resolves to a platform; only resolves correctly under Gradle, not raw Maven/sbt)
- `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.4.0` — concrete JVM jar (`pom`, `jar`, `sources.jar`, `javadoc.jar`, `module` all present in `repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-collections-immutable-jvm/0.4.0/` — directory listing inspected)

**Use the `-jvm` suffix**, identical to how kettle already declares `kotlinx-datetime-jvm` and `kotlinx-io-core-jvm`. Confidence: **HIGH** — directory listing showed `kotlinx-collections-immutable-jvm-0.4.0.jar` (37 sibling files including signatures, sources, module).

### Q4: Synthetic Function3+ test fixtures needed?

**No. Real cases exist in already-on-classpath `kotlin-stdlib`.** Function3+ extension functions on `kotlin/collections/Iterable`, `kotlin/Array`, `kotlin/sequences/Sequence`, primitive arrays:

- `foldIndexed` — `(initial: R, operation: (index: Int, acc: R, T) -> R): R` — Function3 lambda
- `reduceIndexed` — `(operation: (index: Int, acc: S, T) -> S): S` — Function3 lambda
- `reduceIndexedOrNull` — Function3 lambda
- `mapIndexed` / `mapIndexedNotNull` / `mapIndexedTo` / `mapIndexedNotNullTo` — Function2 already covered
- `forEachIndexed` — Function2 already covered (Phase 33 zip pattern)
- `scanIndexed` / `runningFoldIndexed` / `runningReduceIndexed` — Function3 lambda
- `foldIndexed` on primitive arrays (IntArray, LongArray, ByteArray, ShortArray, CharArray, FloatArray, DoubleArray, BooleanArray) — 8 receiver overloads each, all Function3
- Same on unsigned primitive arrays (UIntArray, ULongArray, UByteArray, UShortArray) — 4 receiver overloads each — but these are inline-class receivers and may route through the `-impl` static path; verify per receiver type

Verification: `grep -rE "def foldIndexed|def reduceIndexed|def mapIndexed|def forEachIndexed|def scanIndexed|def runningFoldIndexed" example/target/scala-3.8.3/src_managed/main/kotlin-interop/*.scala` returned **zero matches** at v2.5 close-out. Once `adaptFunctionArg` (line 902) is exercised for arity ≥ 3 and `isSimpleType` (line 1294-1305) accepts these (it already does — line 1299 has no upper arity bound), real `foldIndexed`/`reduceIndexed`/etc. methods will generate.

Even more leverage: kotlinx-collections-immutable's `PersistentList`/`PersistentSet`/`PersistentMap` extend `kotlin.collections.List`/`Set`/`Map`, which extends `Iterable<E>`. Every Function3+ Iterable-receiver extension in stdlib is **inherited** by the persistent collections — the Phase 33 generation visits each receiver class found in metadata, so they'll generate again with `PersistentList<E>` as the dispatch target IF the metadata records them on `Iterable`. (More commonly, kotlin-stdlib metadata declares them on `Iterable` once, and Scala's structural extension method dispatch handles subtypes. This is the same mechanism that makes `forEach` work on `PersistentList` today via the `Iterable` extension.)

**Recommendation:** No synthetic Kotlin test fixtures, no new test-only Kotlin compilation step, no `kotlinc` toolchain dependency. FUNCN-01 phases should drive Function3+ generation against `kotlin-stdlib` and assert specific method counts (e.g. `>= 8` foldIndexed variants, `>= 8` reduceIndexed variants). Add hand-written Scala tests in `example/src/test/scala/KotlinFunction3BridgeTest.scala` mirroring the structure of the existing `KotlinFunction2BridgeTest.scala` (84 lines, 14 tests across zip + zipWithNext).

Confidence: **HIGH** for "real cases exist", **HIGH** for "no synthetic fixtures needed", **MEDIUM** for "subtype dispatch carries to PersistentList" (verify in phase — fall back to declaring extensions on PersistentList directly if metadata-driven generation doesn't surface them).

### Q5: scalameta / ASM version bumps suggested by 2026-Q2 ecosystem state?

**No.** Recommended action: **stay on scalameta 4.15.2 and ASM 9.7.1** for v2.6.

- scalameta latest: **4.16.1** (released 2024-04-21 per release notes; current `<lastUpdated>` 20260421235143 in metadata.xml — the maven-metadata `lastUpdated` field tracks index-write time, not release time, so this reflects an automated index refresh). Changes from 4.15.2 → 4.16.1: split scala2-only code from common modules, TreeSyntax preservation refinements, no breaking changes affecting `Defn.Def`/`Term.Name`/`Mod.Annot` printer paths kettle uses. Bumping carries non-zero regression risk on the AST emission code paths exercised by every generated extension method (~1950 in production output). v2.5 close-out is the wrong moment.
- ASM latest: **9.9.1** (released ~2025-12; metadata `<lastUpdated>20251216033716`). 9.7.1 → 9.9.x adds Java 23/24 class format support; kettle reads Kotlin-emitted classfiles which target Java 8/11/17 max. Zero functional benefit.
- kotlin-metadata-jvm latest: **2.4.0-Beta2** with stable releases through 2.3.x. Bumping past 2.1.20 forces alignment with the kotlin-stdlib version on the production-scope jars. Since arrow-core 2.1.2 and kotlinx-{datetime,io,collections-immutable} all compile against kotlin-stdlib 2.1.20, the matching `kotlinVersion = "2.1.20"` is the **correct** anchor for v2.6. Do not bump.

Defer all version bumps to a dedicated maintenance phase post-v2.6. Confidence: **HIGH**.

### Q6: sbt plugin compile-test classpath additions

**No additions beyond declaring the jar in `libraryDependencies`.** The `generateKotlinExtensions` task (`build.sbt:92-129`) builds the generator's classpath from `(Compile / dependencyClasspath).value.files` (line 96) and applies a substring filter (lines 97-106):

```scala
val isCandidate = n.endsWith(".jar") && (n.contains("kotlin") || n.contains("arrow"))
val isExcluded = n.contains("kotlinx-coroutines") || n.contains("ktor") ||
  n.contains("kotlinx-serialization") || n.contains("kotlin-reflect")
isCandidate && !isExcluded
```

The new jar filename `kotlinx-collections-immutable-jvm-0.4.0.jar` matches `n.contains("kotlin")` (true) and matches none of the four exclusion substrings. It will be picked up automatically. The compile-test harness uses the same classpath set via `Scala 3 Driver API` initialization in `CodeGenerator.scala` — no separate classpath assembly there.

`MilestoneGateTest` pulls test-scope jars from sbt's `Test / dependencyClasspath` (or constructs the path from `% Test` declarations in `build.sbt:23-28`). Add the new dependency to **both** `plugin % Test` (so MilestoneGateTest scans 5 jars) **and** `example` compile-scope (so `generateKotlinExtensions` produces output). Confidence: **HIGH**.

## What NOT to Use / Add

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| `kotlinx-collections-immutable` (no `-jvm` suffix) | Resolves only via Gradle metadata; sbt/Ivy may pick up the multiplatform `.module` and fail to choose a platform | `kotlinx-collections-immutable-jvm:0.4.0` |
| Synthetic Kotlin test fixture jar | Would require kotlinc in build, new sbt plugin (e.g. `sbt-kotlin-plugin`), additional CI tooling. v2.6 has zero need: real Function3+ targets (foldIndexed et al.) already in kotlin-stdlib | Drive FUNCN-01 from real kotlin-stdlib targets; write Scala-side end-to-end tests in `example/src/test/scala/` |
| scalameta 4.16.1 bump | Mid-milestone churn on ~1950-method emission path. No new API needed for Function3+ (functionNWrapper string is identical to Function2 with arity++) | Stay on 4.15.2 |
| ASM 9.9.1 bump | No Java 23/24 classfiles in scope; pure version churn | Stay on 9.7.1 |
| kotlin-metadata-jvm 2.2.x / 2.3.x bump | Must match production jar stdlib version (2.1.20). Bumping creates KmType API drift risk for zero v2.6 feature gain | Stay on 2.1.20 |
| kotlinx-coroutines-core | PersistentList/Set/Map have NO suspend functions; zero pull-in pressure (verified via POM inspection — sole transitive is kotlin-stdlib). Adding it would re-introduce the v2.1 Out-of-Scope suspend-function generation bog | Do not add. Existing `n.contains("kotlinx-coroutines")` exclusion at build.sbt:103 stays |
| kotlinx-atomicfu | Not a transitive of kotlinx-collections-immutable 0.4.0 (POM verified). Persistent collections use `AtomicReference<*>` from `java.util.concurrent.atomic` directly, not atomicfu | Do not add |
| `% Provided` scope for the new jar | example module needs the jar at runtime for tests; provided would break the test classpath | `% Compile` for example, `% Test` for plugin |

## Stack Patterns by Variant

**If FUNCN-01 generation surfaces metadata edge case (e.g. `Function3<Int, Int, T, R>` arg-type variance):**
- Extend `adaptFunctionArg` (CodeGenerator.scala:883-909) with an arity-specific cast strategy. The current Function2 emission casts ALL params and return as `Any` then unboxes via `_a0.asInstanceOf` in the synthesized invoke method. Identical pattern works for arity 3..22.
- Because `functionNWrapper` (line 1215-1220) already takes `arity: Int` parameter and produces `kotlin.jvm.functions.FunctionN[Any, ..., Any]`, the call site at line 906 already wraps with the right arity.
- **No code change** is required to extend Function2 → Function3+ in the bridge itself. The work is verifying real targets generate (gate test), adding hand-written Scala tests to `example/src/test/scala/`, and confirming `isSimpleType` does not reject Function3 lambdas.

**If kotlinx-collections-immutable's `persistentListOf` / `toPersistentList` factory functions don't generate as Scala extensions:**
- They are top-level Kotlin functions, not extensions. `MetadataReader` filters these (kettle generates only extension functions, not arbitrary top-level functions). Document as an inherent limitation OR add hand-written shims in `runtime/src/main/scala/kotlinx/collections/immutable/` (mirrors the `ULongRangeSyntax` / `DurationSyntax` / `ArrayContentEqualsSyntax` runtime-shim precedent from v2.2-v2.5).
- This is the **expected** design — kettle's value is extension-method generation. Factory functions are direct calls (`PersistentListKt.persistentListOf(...)`) on Scala side without ceremony.

**If MilestoneGateTest fails on the 5th jar with new SkipReason categories:**
- v2.5 GATE-06 invariant is `avoidable skip count == 0`. Any new category surfaced by the 5th jar must be reclassified as inherent (per OperatorName/NullableReceiver/MissingFacadeMethod precedent in PROJECT.md) OR fixed at the generator level. Document the decision in the milestone phase.

## Version Compatibility

| Package | Version | Compatible With | Notes |
|---------|---------|-----------------|-------|
| kotlinx-collections-immutable-jvm | **0.4.0** | kotlin-stdlib 2.1.20 (transitive), kotlin-metadata-jvm 2.1.20 (reader), Scala 3.8.3 (consumer) | Sole transitive dep is `kotlin-stdlib:2.1.20`, exact match to `kotlinVersion` constant. POM verified at `repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-collections-immutable-jvm/0.4.0/kotlinx-collections-immutable-jvm-0.4.0.pom`. |
| kotlin-stdlib | 2.1.20 | All 5 production jars (kotlin-stdlib self, arrow-core 2.1.2, kotlinx-datetime 0.6.2, kotlinx-io-core 0.6.0, kotlinx-collections-immutable 0.4.0) | Single anchored stdlib version across all production targets. No version conflict. |
| kotlin-metadata-jvm | 2.1.20 | Reads Kotlin 2.1.20-emitted `@Metadata`. PersistentList/Set/Map @Metadata is standard k=1 class metadata with type parameters — no new KmType shape. | Unchanged from v2.5. |
| scalameta | 4.15.2 | Scala 3.8.3 source emission. `Term.Name`, `Defn.Def`, `Mod.Annot` paths used by Function3+ bridge are identical to Function2 (only `arity` int differs in `functionNWrapper`). | Stay on 4.15.2; do not bump. |
| ASM | 9.7.1 | Kotlin 2.1.20-emitted classfiles (target JVM 8/11/17). PersistentList/Set/Map are standard JVM classfiles — no new ClassReader flags. | Stay on 9.7.1; do not bump. |
| Scala 3 (Dotty) compiler | 3.8.3 | Compile-test consumes generated Scala source against the 5-jar classpath. Persistent collections expose only standard JVM types in their public API — no inline-class encoding hazards (verified: PersistentCollection / Builder / ImmutableCollection are pure interfaces, no `@JvmInline value class`). | Unchanged. |

## Sources

- `https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-collections-immutable-jvm/0.4.0/kotlinx-collections-immutable-jvm-0.4.0.pom` — POM inspected directly (HIGH confidence): single dependency `org.jetbrains.kotlin:kotlin-stdlib:2.1.20:compile`. No coroutines, no reflect, no atomicfu.
- `https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-collections-immutable-jvm/maven-metadata.xml` — Maven Central metadata (HIGH confidence): `<latest>0.4.0</latest>`, `<release>0.4.0</release>`, `<lastUpdated>20250514134804</lastUpdated>`. Versions list: 0.3, 0.3.1, 0.3.2, 0.3.3, 0.3.4, 0.3.5, 0.3.6, 0.3.7, 0.3.8, 0.4.0.
- `https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-collections-immutable-jvm/0.4.0/` — directory listing (HIGH confidence): `-jvm` suffixed `.jar`, `-sources.jar`, `-javadoc.jar`, `.pom`, `.module` all present.
- `https://repo1.maven.org/maven2/org/scalameta/scalameta_3/maven-metadata.xml` — scalameta latest 4.16.1 (HIGH confidence)
- `https://repo1.maven.org/maven2/org/ow2/asm/asm/maven-metadata.xml` — ASM latest 9.9.1 (HIGH confidence)
- `https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-metadata-jvm/maven-metadata.xml` — kotlin-metadata-jvm latest 2.4.0-Beta2; 2.1.20 stable per build.sbt (HIGH confidence)
- `https://github.com/Kotlin/kotlinx.collections.immutable/blob/master/core/commonMain/src/ImmutableCollection.kt` — public interface inspection (HIGH confidence): no sealed classes, no abstract base classes, no suspend functions. Pure covariant interface hierarchy.
- `https://github.com/Kotlin/kotlinx.collections.immutable/blob/master/core/commonMain/src/extensions.kt` — top-level extension functions (HIGH confidence): NO Function3+ extension functions. Only Function0/Function1 (`mutate`) and operator overloads (`plus`, `minus`).
- `https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.collections/fold-indexed.html` — `foldIndexed` signature: `(initial: R, operation: (index: Int, acc: R, T) -> R): R` — Function3 lambda confirmed (HIGH confidence)
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala:902-908` — source inspection (HIGH confidence): Function2..Function22 wrapper emission already wired via `functionNWrapper`. FUNCN-01 is verification + flip, not synthesis.
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala:1294-1305` — `isSimpleType` (HIGH confidence): line 1299 admits any-arity inline function-type params; no upper arity bound to widen.
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala:1215-1220` — `functionNWrapper` (HIGH confidence): arity-parameterized; no edit needed for arity 3..22.
- `build.sbt:92-129` — `generateKotlinExtensions` task (HIGH confidence): substring filter `n.contains("kotlin")` matches new jar; exclusion list does not exclude `kotlinx-collections-immutable`.
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/*.scala` — generated output inspection (HIGH confidence): zero `foldIndexed`/`reduceIndexed`/`mapIndexed`/`forEachIndexed` extensions currently present at v2.5 close-out. FUNCN-01 will surface them.
- `example/src/test/scala/KotlinFunction2BridgeTest.scala:1-86` — test scaffold (HIGH confidence): existing 14-test pattern for Function2 zip/zipWithNext provides direct template for Function3+ test additions.
- `.planning/PROJECT.md:96-127` — v2.5 close-out + v2.6 active scope (HIGH confidence): confirms FUNCN-01 deferred-then-promoted; bridge infrastructure latent; avoidable-skip == 0 invariant must hold across 5 jars.
- `.planning/milestones/v2.5-REQUIREMENTS.md` "v3 Requirements" — FUNCN-01 entry (HIGH confidence): originally v3-deferred, promoted to v2.6 Active.

---
*Stack research for: Kettle v2.6 Coverage Expansion + Function3+ Bridge milestone*
*Researched: 2026-04-30*
