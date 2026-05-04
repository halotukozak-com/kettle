# Architecture Research — v2.6 Coverage Expansion + Function3+ Bridge

**Domain:** Kotlin-to-Scala 3 code generator (incremental jar coverage + Function bridge generalization)
**Researched:** 2026-04-30
**Confidence:** HIGH for Function3+ (direct source verification — bridge already arity-22-capable); HIGH for kotlinx-collections-immutable wiring (verified via Cellar against the actual jar); MEDIUM for builder-DSL surface (depends on what MetadataReader actually emits — needs Phase-0 spike)

---

## Top-Line Findings

1. **Function3+ bridge is already physically present** in `CodeGenerator.scala`. `adaptFunctionArg` (line 902) supports arity 2..22 via `functionNWrapper`. `isSimpleType` (line 1294) accepts any non-empty inline function-type param. **There is no remaining compile-time gate.** Phase 33 closed FUNC2-02/03 by removing entries from `missingJvmClassMethods` — and the Function2 cases now generate. **Function3+ likely already generates today** for any extension function whose metadata is not in `missingJvmClassMethods` and that passes `BytecodeVerifier`. The v2.5 deferral language ("Function3+ deferred to v3") refers to *real-world test surface*, not generator capability. **FUNCN-01 is therefore an emission-coverage + test-surface task, not a code-generation task.**
2. **kotlinx-collections-immutable adds zero new TypeMapper rules.** All five core types (`PersistentList`, `PersistentSet`, `PersistentMap`, `ImmutableList`, `ImmutableMap`, `ImmutableSet`) live in package `kotlinx.collections.immutable.*`, NOT `kotlin/collections/`. The `deriveCollectionMapping` rule (Phase 25 v2.4) only fires for `kotlin/collections/*` and `kotlin/{Throwable,Exception,Error}`. Everything in `kotlinx.collections.immutable.*` falls through to `mapClassName`'s default `name.replace('/', '.')` path — which is exactly what's wanted (`kotlinx/collections/immutable/PersistentList` → `kotlinx.collections.immutable.PersistentList`).
3. **Five-jar MilestoneGate extension is mechanical.** Three files (`MilestoneGateTest.scala`, `SkipReductionTest.scala`, `TestUtils.scala`) need exactly one new lazy val + one new list element each. Threshold tuning is the only unknown: `PostPhaseAvoidableThreshold = 15` may need to absorb new immutable-jar offenders before reclassification. Per v2.6 lock (STATE.md line 40) the post-coverage target is **avoidable == 0** across 5 jars — so the threshold should ultimately stay at the 10+5 floor; jar-specific spikes during phase work are tolerable.
4. **Builder DSL is the highest-risk integration point.** `PersistentVectorBuilder[E] extends AbstractMutableList[E] with PersistentList.Builder[E]`. The builder's `add`/`set`/`remove` return `Boolean`/`E` (Java contract) NOT `PersistentVectorBuilder[E]` — this is a member-method API, not a fluent DSL. So generic threading concerns are minimal. However, `mutate { builder -> ... }` (the entry point at `ExtensionsKt`) **is a real Function1<Builder<E>, Unit> extension function on PersistentList<E>** — this is one of the headline cases.
5. **No new BytecodeVerifier or runtime-shim work required for v2.6 baseline.** The verifier's `kotlinTypeToJvm` only translates `kotlin/*` names; `kotlinx/*` names pass through unchanged, which matches JVM reality (the JVM class is `kotlinx/collections/immutable/PersistentList`). No relay file is needed because there is no Kotlin-stdlib-style classfile-broken issue in this jar.

---

## Existing System (post-v2.5)

### Component Map

```
┌────────────────── plugin/src/main/scala/kotlininterop/ ──────────────────┐
│                                                                          │
│  GeneratorMain (orchestrator)                                            │
│    │                                                                     │
│    ├── MetadataReader.scanJarFull(jar) ──► ScanResult                    │
│    │       (functions, properties, topLevelFunctions, inlineClasses)     │
│    │                                                                     │
│    ├── ScanResult.merge × N ────────────► merged ScanResult              │
│    │                                                                     │
│    ├── TypeMapper.registerInlineClasses(scanResult.inlineClasses)        │
│    ├── BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)  │
│    │                                                                     │
│    ├── WrapperGenerator.generate(...)        ──► WrapperResult           │
│    │     • renderWrapper        (opaque type companion)                  │
│    │     • renderConflictingWrapper (type alias + factory, no companion) │
│    │     • generateConflictingRelays   (kotlin.interop._xxxInterop)      │
│    │     • generateOpaqueOperatorRelays (UArray apply/update Phase 29)   │
│    │                                                                     │
│    ├── BytecodeVerifier.verify(extensions, staticMethods, conflicting)   │
│    │                                                                     │
│    ├── InlineDecompiler.decompileJar(jar) ──► inlineBodies               │
│    │                                                                     │
│    └── CodeGenerator.generateFilesFull(...) ──► GenerationResult         │
│          • renderPackageFile (groups by receiver, emits extension {…})   │
│          • adaptFunctionArg @ line 883 (Function0/1/2..22 bridge)        │
│          • functionNWrapper @ line 1215 (the actual Function2..22 emit)  │
│          • buildMethodDef (sumOf, decompiled bodies, deprecated mods)    │
│                                                                          │
└──────────────────────────────────────────────────────────────────────────┘
                                  │
                                  ▼
┌──── output: example/target/scala-3.8.3/src_managed/kotlin-interop/ ──────┐
│   <pkg>_wrapper.scala         (opaque type wrappers)                     │
│   <pkg>_extensions.scala      (extension {…} blocks per receiver)        │
│   kotlin_interop_xxxOps_relay.scala  (UArray operator relays)            │
│   kotlin_interop_xxx_relay.scala     (Duration/UInt/etc. relays)         │
│   kotlin_interop_all.scala     (re-exports for `import kotlin.interop.*`)│
└──────────────────────────────────────────────────────────────────────────┘
                                  │
                                  ▼
┌──── consumers ──────────────────────────────────────────────────────────┐
│  example/        end-to-end tests (621 tests, runs against generated)   │
│  runtime/        hand-written shims (DurationSyntax, ULongRangeSyntax,  │
│                    ArrayContentEqualsSyntax) + KotlinScalaConversion    │
└──────────────────────────────────────────────────────────────────────────┘
```

### File Sizes (post-v2.5)

| File | Lines | Role |
|------|------:|------|
| `CodeGenerator.scala` | 1603 | Extension emission, function adapters, dedup, `isSimpleType` filter |
| `WrapperGenerator.scala` | 796 | Opaque types, conflicting-class relays, UArray operator relays |
| `BytecodeVerifier.scala` | 282 | JVM signature verification, ambiguous-overload detection |
| `TypeMapper.scala` | 215 | Kotlin → Scala type mapping, `deriveCollectionMapping` rule |
| `MilestoneGateTest.scala` | 530 | 6-gate regression suite, 4-jar pipeline scope |
| `SkipReductionTest.scala` | 177 | `PostPhaseAvoidableThreshold = 15` honest-floor gate |

---

## Integration Point 1 — Add `kotlinx-collections-immutable` as 5th Jar

### 1A. `build.sbt` — Three Modules Touched

| Module | Current | Add |
|--------|---------|-----|
| `plugin` (Test scope) | 4 jars | `"org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.3.7" % Test` |
| `runtime` | — | not needed (no shim required) |
| `example` (Compile scope) | 4 jars | `"org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.3.7"` |

The `generateKotlinExtensions` task in `example/` filters classpath jars to those containing "kotlin" or "arrow" (build.sbt:97). `kotlinx-collections-immutable-jvm` matches "kotlin" so it picks up automatically — **no filter change needed**.

### 1B. `TestUtils.scala` — One New Lazy Val

```scala
lazy val kotlinxCollectionsImmutableJar: String = resolveFromClassloader("kotlinx-collections-immutable-jvm") {
  resolveFromCoursierCache(f =>
    f.getName.startsWith("kotlinx-collections-immutable-jvm-") &&
      f.getName.endsWith(".jar") && !f.getName.contains("sources")
  ).getOrElse(sys.error("Cannot find kotlinx-collections-immutable-jvm jar"))
}
```

Pattern is identical to `kotlinxIoCoreJar` (lines 26-30). Coursier cache fallback is required — sbt classloader doesn't always expose Test-scope jars to the test process.

### 1C. `MilestoneGateTest.scala` and `SkipReductionTest.scala` — Add Jar to List

Both tests have a `val jars = List(...)` block (MilestoneGateTest:47, SkipReductionTest:27). Append `TestUtils.kotlinxCollectionsImmutableJar`. **No other test logic changes** — `ScanResult.merge` and the rest of the pipeline are size-agnostic.

### 1D. Threshold Behavior (Per-Jar vs Aggregate)

| Assertion | Per-Jar or Aggregate | Scaling Concern |
|-----------|---------------------|----------------|
| GATE-01a `avoidable.size <= 15` | **Aggregate** | New jar can spike avoidable count temporarily during phase work. Either bump threshold during in-flight phases, or close offenders in lockstep. |
| GATE-01b strict-zero categories (`DeprecatedOverload`, `BoxingMismatch`, `ComparatorParam`, `OverloadConflict`, `NullableReceiver`, `OperatorName`) | **Aggregate** | These are reclassified as inherent. New jar offenders trigger reclassification, not threshold bump. |
| GATE-01b `MissingFacadeMethod <= 10` | **Aggregate** | Currently floor 10 (8 ArraysJvmKt contentEquals + 2 deprecated maxWith/minWith). New jar may add cases — same close-vs-bump tradeoff. |
| GATE-03 `totalDefs >= 1950` | **Aggregate** | New jar only ADDS methods; this gate trivially scales upward. Phase work should bump the floor (e.g. >= 2050). |
| GATE-02a `Reduction >= 90%` | **Aggregate** | Computed against `V2_0_BASELINE = 496`. Adding a 5th jar will skew this — should be re-baselined post-Phase-0 spike. |
| GATE-03b `inherent.nonEmpty` | **Aggregate** | Trivial — inherent skips will only grow. |

`PostPhaseAvoidableThreshold` (SkipReductionTest:115) and `MilestoneGateTest`'s GATE-01a both currently hard-code `15`. **Lockstep-update both** when adjusting.

### 1E. TypeMapper Impact — Zero New Entries Required (HIGH confidence)

**Verified via Cellar against `kotlinx-collections-immutable-jvm:0.3.7`:**

```
JVM class names (from cellar list-external):
  kotlinx/collections/immutable/PersistentList
  kotlinx/collections/immutable/PersistentSet
  kotlinx/collections/immutable/PersistentMap
  kotlinx/collections/immutable/ImmutableList
  kotlinx/collections/immutable/ImmutableSet
  kotlinx/collections/immutable/ImmutableMap
  kotlinx/collections/immutable/PersistentCollection
  kotlinx/collections/immutable/ImmutableCollection
  kotlinx/collections/immutable/ExtensionsKt   (top-level facade)
  kotlinx/collections/immutable/adapters/ImmutableList
  kotlinx/collections/immutable/implementations/immutableList/PersistentVectorBuilder
```

`TypeMapper.classNameMap` and `deriveCollectionMapping` (TypeMapper.scala:164) only handle `kotlin/collections/*` and `kotlin/{Throwable,Exception,Error}`. Everything in `kotlinx/collections/immutable/*` skips both lookups and lands in the default `mapClassName` fallback (line 181):

```scala
.getOrElse(name.replace('/', '.'))
```

`kotlinx/collections/immutable/PersistentList` → `kotlinx.collections.immutable.PersistentList`. The Scala 3 compiler resolves this directly against the jar's classfile (no encoding issue — verified: this is a Kotlin trait, not an inline class). **No work needed.**

`PersistentList.Builder[E]` — nested type. Inspect output: cellar shows JVM class `kotlinx/collections/immutable/PersistentList$Builder`. The default mapper transforms `$` only via `name.replace('/', '.')` (it does NOT replace `$`). However `PersistentList$Builder` as Scala source resolves via the inner-class convention `PersistentList.Builder` only if the metadata uses `/` separators. **Verify in Phase 0 spike** whether `MetadataReader` emits inner classes with `$` or `.` separator.

### 1F. `deriveCollectionMapping` for ImmutableList → java.util.List? (HIGH confidence — answer: NO)

The `kotlinx.collections.immutable.ImmutableList[E] extends List[E]` (where `List` is `kotlin.collections.List`, which is `java.util.List` on JVM). So at the **JVM bytecode level** an `ImmutableList<E>` IS-A `java.util.List<E>`.

Should TypeMapper map it down? **No.** Reasons:
- Information loss: callers writing `xs: PersistentList[Int]` should keep that signature, not see `java.util.List[java.lang.Integer]`.
- BytecodeVerifier already handles JVM erasure: `ImmutableList<E>` erases to `java.util.List` on the JVM, and the verifier's `receiverTypeMatches` (BytecodeVerifier.scala:164) checks erased forms. As long as the Kotlin-metadata receiver type stays `kotlinx/collections/immutable/PersistentList` (preserving Scala signature precision), and the JVM static method's first param is `java/util/List` (the erased form), `kotlinTypeToJvm("kotlinx/collections/immutable/PersistentList")` returns `kotlinx/collections/immutable/PersistentList` (default fallback at line 247). **This will not match `java/util/List`** in `staticMethod.paramTypes.head`.

So either:
- **Option A** (preferred — minimal): Add `kotlinx/collections/immutable/PersistentList` (and Set/Map/Immutable variants) to `BytecodeVerifier.kotlinTypeToJvm` returning `java/util/List`/`java/util/Set`/`java/util/Map`. Mirrors how `kotlin/collections/List` already maps.
- **Option B** (heavier): Extend `deriveCollectionMapping` in `TypeMapper` to also handle `kotlinx/collections/immutable/*`. This would be wrong: TypeMapper deals with surface-level Scala types (we want signature precision); BytecodeVerifier deals with JVM erasure (we want broad matches).

**Recommendation: Option A.** Add ~6-12 lines to `BytecodeVerifier.kotlinTypeToJvm`:
```scala
case "kotlinx/collections/immutable/ImmutableList" |
     "kotlinx/collections/immutable/PersistentList" => "java/util/List"
case "kotlinx/collections/immutable/ImmutableSet" |
     "kotlinx/collections/immutable/PersistentSet" => "java/util/Set"
case "kotlinx/collections/immutable/ImmutableMap" |
     "kotlinx/collections/immutable/PersistentMap" => "java/util/Map"
case "kotlinx/collections/immutable/ImmutableCollection" |
     "kotlinx/collections/immutable/PersistentCollection" => "java/util/Collection"
```

### 1G. PersistentList Builder DSL — Mutable In Place

```scala
class PersistentVectorBuilder[E] extends AbstractMutableList[E] with PersistentList.Builder[E]
```

Builder methods (`add`, `set`, `remove`) return `Boolean`/`E` — Java contract. The fluent threading is via `mutate { it.add(…); it.add(…) }` which returns `PersistentList[E]`. **No special generic-threading code path is needed**; this is a regular extension method `mutate(self: PersistentList[E], block: (Builder[E]) -> Unit): PersistentList[E]`.

The Kotlin metadata for `mutate` will surface as a function whose only function-type param is **Function1**, not Function3+. So `mutate` exercises the existing Function1 path (already proven via `let`/`run`/`apply` in 4-jar pipeline).

### 1H. WrapperGenerator Impact — None Expected (MEDIUM confidence)

`WrapperGenerator.generate` only fires for `InlineClassInfo` entries. None of the kotlinx-collections-immutable types are inline classes (verified: all are traits/abstract classes). `MetadataReader` will not emit them via the inline-class path. **No wrapper file generation expected.**

The only risk: if MetadataReader incorrectly classifies anything in this jar as `Attributes.isValue == true`, the wrapper path fires. Mitigation: Phase 0 dry-run inspection of WrapperResult contents.

### 1I. Runtime Shim Need — None Anticipated (HIGH confidence)

The Duration cyclic-ref blocker (v1.1) was specific to `kotlin/time/Duration.class` (Kotlin stdlib special encoding). `kotlinx-collections-immutable` is a third-party library using standard Kotlin classfile encoding (verified via `cellar deps`: it has only stdlib + annotations as transitive deps; no special compiler-plugin output). Scala 3 compiler reads it without ICE.

The InlineClassMangledMethod / FacadeReplacedByOrNull / DeprecatedRemoved bookkeeping is also irrelevant — none of the immutable types are inline classes, and all extension functions are top-level on `ExtensionsKt` with no `*OrNull` deprecation history.

---

## Integration Point 2 — Function3+ Bridge (FUNCN-01)

### 2A. Where Exactly Is the Filter? (HIGH confidence — answer: there is NO Function3+ filter)

**Direct source verification** at `CodeGenerator.scala`:

| Line | Code | Effect |
|-----:|------|--------|
| 902 | `else if arity >= 2 && arity <= 22 then` | adaptFunctionArg accepts Function2..Function22 |
| 906 | `s"(${functionNWrapper(arity, pName)}).asInstanceOf[kotlin.jvm.functions.Function$arity[$anyTypes]]"` | Emits the bridge instantiation |
| 1215 | `private def functionNWrapper(arity: Int, paramName: String): String =` | Builds `new kotlin.jvm.functions.FunctionN[Any, …, Any] { def invoke(_arg0, …): Any = paramName(…) }` for arity 0–22 |
| 1294-1305 | `isSimpleType` | Accepts inline function-type params with `arguments.nonEmpty` (i.e. arity ≥ 0) |

The arity check `arity >= 2 && arity <= 22` (line 902) is a strict superset of "Function2 through Function22". **Function3, Function4, …, Function22 already generate.**

Phase 33 closed FUNC2-02/03 (`zip`/`zipWithNext`) by:
- Edit 1: widening `isSimpleType` from `<= 2` to `nonEmpty` (line 1297 comment confirms)
- Edit 2: confirming the arity branch (line 902, already present)
- Edit 3: removing entries from `missingJvmClassMethods` map (lines 1369-1379)

The work *for v2.5* was the unblocking pattern. **For v2.6 Function3+, the equivalent task is to find blocking entries in `missingJvmClassMethods` (or other classification filters) AND identify candidate stdlib/arrow/immutable extension functions of arity 3+ that should generate.**

### 2B. Real-World Function3+ Surface

stdlib-known candidates (inline functions with arity-3 lambdas):
- `kotlin.collections.foldIndexed(initial: R, operation: (Int, R, T) -> R): R` — Function3
- `kotlin.collections.reduceIndexed(operation: (Int, S, T) -> S): S` — Function3
- `kotlin.collections.foldRightIndexed(initial: R, operation: (Int, T, R) -> R): R` — Function3
- `kotlin.collections.zip(other, transform: (T, R) -> V)` — already Function2
- `kotlin.collections.scanIndexed`, `runningFoldIndexed`, `runningReduceIndexed` — Function3

**Open question (Phase-0 spike):** Are any of these currently being skipped? If `isSimpleType` accepts them and `missingJvmClassMethods` doesn't block them, they may already be emitting. If they're in the avoidable-skip list under `MissingFacadeMethod` or similar, they need the Phase-33 close-out treatment (remove from map).

### 2C. WrapperGenerator Parallel Changes Needed?

**No.** `WrapperGenerator` operates exclusively on inline classes (`InlineClassInfo` instances). Function-type params are a CodeGenerator concern. The opaque-receiver relays (`generateOpaqueOperatorRelays`) emit `apply`/`update` for UArray inline classes — orthogonal to function-arity work.

The runtime/ shim layer also has no Function3+ surface (Duration, ULongRange, Array contentEquals shims handle data-shape issues, not lambda arity).

### 2D. Test Surface (Unit + Integration)

Existing `KotlinFunction2BridgeTest.scala` (example/src/test/scala, 86 lines) is the proven pattern. Function3+ test surface should mirror it:

```scala
class KotlinFunction3BridgeTest extends FunSuite:
  test("foldIndexed sums values with index"):
    val xs = java.util.Arrays.asList(10, 20, 30)
    val result = xs.foldIndexed(0, (i, acc, v) => acc + i * v)
    assertEquals(result, 0*10 + 1*20 + 2*30)
```

CodeGenerator unit tests already exercise arity 6/10/22 via `topLevelFnWithArity` (CodeGeneratorTest.scala:370-427) — but only for `generateTopLevelDelegation` (the line 1194 path), not for `adaptFunctionArg` (line 902). **A unit test for `adaptFunctionArg` arity 3..22** is the missing surface.

### 2E. Synthetic Test Fixtures (Per STATE.md Lock)

STATE.md line 43: "Function3+ bridge is HARD requirement (FUNCN-01) — ship even if `kotlinx-collections-immutable` does not surface real Function3+ cases. Build via synthetic test fixtures if needed."

If real-world coverage is sparse, synthetic fixtures should:
1. Construct `KotlinExtensionFunction` with a `Function3` typed parameter (existing pattern in CodeGeneratorTest:370 lifted to extension functions).
2. Run through `CodeGenerator.generateFilesFull` and assert the emitted file contains `kotlin.jvm.functions.Function3` and `def invoke(_arg0: Any, _arg1: Any, _arg2: Any): Any`.

This is plugin-tier work (no example/ jar dependency).

---

## Integration Point 3 — Build Order (Recommended)

### Dependency Rationale

| Phase | Work | Blocks/Blocked By |
|-------|------|-------------------|
| **Phase 0 (Discovery)** | Add jar to plugin Test classpath only (no example yet). Run a one-off probe: scan `kotlinx-collections-immutable` via `MetadataReader.scanJarFull`, run through `WrapperGenerator.generate` + `CodeGenerator.generateFilesFull`. Capture the SkipReason histogram. | Blocks Phases 1–3. Identifies actual avoidable-skip surface, builder-DSL emission shape, and any unexpected wrapper triggers. |
| **Phase 1 (Verifier wiring)** | Add the 4 `kotlinx/collections/immutable/* → java/util/{List,Set,Map,Collection}` cases to `BytecodeVerifier.kotlinTypeToJvm`. | Blocks Phase 2 — without verifier mapping, immutable-receiver extensions silently fail verification. |
| **Phase 2 (Test-scope expansion)** | Wire the jar into `TestUtils.scala`, `MilestoneGateTest.scala`, `SkipReductionTest.scala`. Re-run gates: capture new offender list. | Blocks Phase 3 — establishes 5-jar baseline numbers. |
| **Phase 3 (Avoidable-skip closure)** | Address every avoidable-skip category that surfaces from Phase 0/2. Likely shapes: MissingFacadeMethod for inline functions where bytecode name diverges from metadata; possibly OperatorName if any `+`/`-` operators on PersistentList exist (need spike). | Blocks Phase 5. |
| **Phase 4 (Function3+ bridge)** | Independent track. Add CodeGenerator unit tests for `adaptFunctionArg` arity 3..22 (synthetic). Audit `missingJvmClassMethods` for arity-3 candidates blocked by name-mismatch (`foldIndexed`, etc.) and remove. Add `KotlinFunction3BridgeTest.scala` integration test against generated extensions. | Independent of Phases 1–3 (no immutable-jar dependency). Can run in parallel. |
| **Phase 5 (Example consumer + integration tests)** | Add jar to `example/` Compile scope. Write `KotlinxCollectionsImmutableTest.scala` covering: `persistentListOf`, `mutate`, `toPersistentList`, `plus`/`minus` operators, builder DSL. | Final integration. Cements that the generator output compiles AND the methods work at runtime. |
| **Phase 6 (Skip-floor lock)** | Re-baseline `PostPhaseAvoidableThreshold` and GATE-01a back to floor 10 + 5 tolerance. Update `V2_0_BASELINE` derived metrics if reduction percentage shifts. | Blocked by Phases 3 + 4. |

### Parallelism

**Phase 4 (Function3+) can run simultaneously with Phases 1–3 (immutable jar).** They share no source file (CodeGenerator.scala is touched by Phase 4 only via `missingJvmClassMethods` removals; BytecodeVerifier.scala is touched by Phase 1 only).

The synthetic-fixture path (STATE.md lock) means Phase 4 does not depend on what Phase 0 finds. Real arity-3 surface from immutable's ExtensionsKt would be a bonus, not a prerequisite.

---

## NEW vs MODIFIED Files Summary

### NEW

| File | Module | Purpose |
|------|--------|---------|
| `example/src/test/scala/KotlinxCollectionsImmutableTest.scala` | example | Integration tests (Phase 5) |
| `example/src/test/scala/KotlinFunction3BridgeTest.scala` | example | Function3+ end-to-end (Phase 4/5) |
| `plugin/src/test/scala/kotlininterop/Function3BridgeTest.scala` (or extend `CodeGeneratorTest.scala`) | plugin | Synthetic Function3..22 unit tests (Phase 4) |

### MODIFIED

| File | Edit | Phase |
|------|------|-------|
| `build.sbt` | Add immutable jar to `plugin` Test scope, `example` Compile scope | 0 |
| `plugin/src/test/scala/kotlininterop/TestUtils.scala` | Add `kotlinxCollectionsImmutableJar` lazy val | 2 |
| `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` | Append jar to list; possibly bump `<= 15` thresholds during phase work | 2, 6 |
| `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` | Append jar to list; tune `PostPhaseAvoidableThreshold` | 2, 6 |
| `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` | Add 4–6 cases to `kotlinTypeToJvm` for immutable types → java.util.* | 1 |
| `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` | Remove any `missingJvmClassMethods` entries blocking arity-3+ candidates (Phase-0 spike output drives this) | 4 |

### NOT TOUCHED (HIGH confidence — verified directly)

- `TypeMapper.scala` — default fallback handles `kotlinx/*` correctly
- `WrapperGenerator.scala` — no inline classes in immutable jar
- `runtime/` — no shim needed (no Duration-style ICE)
- `InlineDecompiler.scala` — bridge work is at emission level, not bytecode level
- `MetadataReader.scala` — jar uses standard Kotlin metadata
- `SealedClassGenerator.scala` / `DataClassGenerator.scala` — no sealed/data classes in immutable's surface

---

## Sources

- **Direct source inspection** (HIGH confidence):
  - `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 880–909, 1180–1220, 1290–1310, 1369–1380
  - `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/TypeMapper.scala` lines 106–172
  - `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` lines 206–249
  - `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` (full)
  - `/Users/bkozak/IdeaProjects/kettle/plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` lines 43–107
  - `/Users/bkozak/IdeaProjects/kettle/plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` lines 27–123
  - `/Users/bkozak/IdeaProjects/kettle/plugin/src/test/scala/kotlininterop/TestUtils.scala`
  - `/Users/bkozak/IdeaProjects/kettle/build.sbt`
  - `/Users/bkozak/IdeaProjects/kettle/example/src/test/scala/KotlinFunction2BridgeTest.scala`
- **Cellar inspection of `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.3.7`** (HIGH confidence):
  - `cellar list-external` output for `kotlinx.collections.immutable` package: trait/object inventory
  - `cellar list-external` output for `kotlinx.collections.immutable.implementations.immutableList`: PersistentVectorBuilder hierarchy
  - `cellar deps`: only `kotlin-stdlib:1.9.21` + `annotations:13.0` as transitive (no compiler-plugin payload)
  - `cellar get-external` output for `kotlinx.collections.immutable.PersistentMap`: confirmed extends ImmutableMap, has `Builder` nested type, `merge`/`computeIfPresent` Java contract
- **Project state** (HIGH confidence):
  - `/Users/bkozak/IdeaProjects/kettle/.planning/PROJECT.md` lines 95–110, 122–125
  - `/Users/bkozak/IdeaProjects/kettle/.planning/STATE.md` lines 39–46

---
*Architecture research for: v2.6 Coverage Expansion + Function3+ Bridge*
*Researched: 2026-04-30*
