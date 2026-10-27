# Phase 85: Bounded Vararg Element Erasure - Research

**Researched:** 2026-10-16
**Domain:** Kettle's JVM-descriptor erasure table (`kettle-tasty-emitter`), `vararg`/bounded-type-parameter interaction
**Confidence:** HIGH — root cause isolated to one line, reproduced on the real pinned kotlinc, fix verified in isolation, zero regression observed on the affected test suites.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| VARARG-02 | A bounded type parameter used as a `vararg` element type (e.g. Arrow's `Comparison.kt` `sort` family) erases to its real bound instead of `Object`, so the derived facade forwarder resolves instead of being skipped. | Root cause measured and isolated (see Summary + Pitfall below): `JvmDescriptors.descriptorOf`'s `scala.Array[T]` branch drops the caller's `typeParamBounds` map on its element-type recursion. Confirmed against real kotlinc 2.4.20 (`javap`) and the real `arrow-core-jvm:2.2.3` jar. Candidate one-line fix verified end-to-end in this session (reverted before handoff, per instructions). |

</phase_requirements>

## Summary

The gap is real, narrow, and already root-caused. `JvmDescriptors.descriptorOf` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`) already supports bounded type-parameter erasure in general — a single-bound, self-referencing method type parameter (`fun <T : Comparable<T>> maxOf(a: T, b: T): T`) has erased correctly to its bound since Phase 37 (`FBOUND-01`), confirmed by `JvmDescriptorsTest`'s own `boundTable`/`pipelineTable` coverage. The ONE place this breaks is the `scala.Array[T]` branch of `descriptorOf`: when recursing into the array's element type to build the bracketed descriptor, it calls `descriptorOf(ref.typeArguments[0])` — **without forwarding the caller's `typeParamBounds` map** — so the element type always falls through to the `Ljava/lang/Object;` default, regardless of what bound the type parameter actually has. Since a `vararg T` parameter maps to `scala.Array[T]` (see Phase 40's own shipped mechanism, below), this is exactly the bug VARARG-02 describes: the vararg's bracketed element descriptor is always `Object`, never the bound.

This was measured directly in this session:
- Real kotlinc 2.4.20 (the pinned `kettleKotlinVersion`), via `javap -p -s`, compiles `fun <T : Comparable<T>> sortedOf(vararg xs: T): List<T>` to descriptor `([Ljava/lang/Comparable;)Ljava/util/List;` — the vararg's array element is `Comparable`, not `Object`. The sibling unbounded case `fun <T> echo(vararg xs: T): List<T>` compiles to `([Ljava/lang/Object;)Ljava/util/List;`, confirming the unbounded case is genuinely different (and already correct).
- The current (unmodified) Kettle pipeline, run end-to-end through `KotlinToScala3Mapper.map()` + `VarargOverloadDisambiguation.descriptorsOf` on an equivalent hand-built `KModule` fixture, computes host descriptor `([Ljava/lang/Object;)Lkotlin/List;` — the bug, reproduced live.
- A one-line candidate fix (forward `typeParamBounds` into the Array branch's recursive call) makes the SAME pipeline compute `([Ljava/lang/Comparable;)Lkotlin/List;` — matching kotlinc. This was verified in-session and then reverted; it is not yet in the tree.
- The real, published `arrow-core-jvm:2.2.3` jar's `ComparisonKt.sort(A, vararg A)` overload really does compile to `(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/util/List;` (measured via `javap` on the jar in `~/.gradle/caches`), confirming `docs/FEATURE_PARITY.md`'s description and giving a real-world fixture target.
- The fix also needs to be mirrored into `kettle-mapper`'s deliberately-duplicated copy, `JvmErasure.kt`, which has the identical bug in its own `scala.Array` branch (`callRecursive(ref.typeArguments[0] to emptyMap())`). That duplicate is currently dead for this specific bug in production (its only production caller, `overloadKey`, always passes `emptyMap()` for bounds, by its own documented, unrelated design choice — do not touch that), but the file's own KDoc makes keeping the two tables in sync a standing project policy, so the planner should include it as a small "mirror the fix" task even though no currently-reachable production path depends on it.

**Primary recommendation:** Apply a one-line fix in `JvmDescriptors.descriptorOf`'s `scala.Array` branch (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`) to forward `typeParamBounds` into the element-type recursion, mirror the identical one-line fix into `JvmErasure.kt`'s `scala.Array` branch (`kettle-mapper`) to keep the documented duplicate pair in sync, add targeted unit coverage in `JvmDescriptorsTest`/`JvmErasureTest` plus a real end-to-end acceptance test (kotlinc-compiled fixture, real Scala 3 `T*` call, real JVM execution, mirroring `VarargFixtureTest`/`RepeatedParamShapeAcceptanceTest`), and re-measure the real Arrow jar via `ArrowConsumerProofTest`-style derivation to confirm the `Comparison.sort` runtime-backing skip is gone.

## User Constraints

No `CONTEXT.md` exists for this phase (none was found at `.planning/phases/85-bounded-vararg-element-erasure/`). No locked decisions or discretion areas to carry forward; plan from this research directly.

## Standard Stack

Not applicable in the usual sense — this is an internal engine erasure-table fix, not new third-party dependency selection. No new libraries are needed.

**Version verification (pinned, already in `gradle.properties`):**
- `kettleKotlinVersion=2.4.20` — the real kotlinc used for all ground-truth measurement in this research (confirmed via `javap` against a real in-process `kctfork` compile in this session).
- `kettleScalaLtsVersion=kettleScalaLatestVersion=3.9.0` — single Scala leg (commit `8c34f2c8`, 2026-10-02). Do not reintroduce a second `-PscalaTestVersion` leg anywhere in plans or gates.
- `io.arrow-kt:arrow-core:2.2.3` (resolves to `arrow-core-jvm:2.2.3`) — already a test-only dependency in `kettle-testkit/build.gradle.kts` (`arrowCoreProbe`, `arrowGlueFixtureImplementation`), used by `ArrowConsumerProofTest`. No new dependency needed; the real jar already sits in `~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/arrow-core-jvm/2.2.3/`.

## Architecture Patterns

### Where the bug lives (production source, not `.planning/`)

```
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
  fun descriptorOf(ref: Scala3TypeRef, typeParamBounds: Map<String, Scala3TypeRef> = emptyMap()): String
    ...
    ref.isApplied -> if (ref.simpleName == "Array") {
        "[" + descriptorOf(ref.typeArguments[0])              // <-- BUG: typeParamBounds dropped here
    } else { ... }

kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt   (documented, deliberate duplicate -- "keep in sync by hand")
  val descriptorOf = DeepRecursiveFunction<Pair<Scala3TypeRef, Map<String, Scala3TypeRef>>, String> { (ref, typeParamBounds) ->
    ...
    if (ref.simpleName == "Array") {
        "[" + callRecursive(ref.typeArguments[0] to emptyMap())   // <-- SAME bug, currently dead in production
    } ...
```

Both functions' own KDoc already documents the general bounded-type-param rule correctly ("A BOUNDED type parameter erases to the caller-supplied bound's raw erasure... An UNBOUNDED parameter... keeps the default Object erasure") — the Array branch simply forgot to apply that rule recursively to its own element type. This is the exact shape of a narrow, one-line, well-isolated engine fix, matching this project's own `kettle-measurement-first-planning` skill's expectations.

### How a vararg element reaches `descriptorOf`'s Array branch (already-shipped Phase 40 mechanism, read directly from source — do NOT read `.planning/phases/40-generic-array-vararg-support/`)

1. `KotlinToScala3Mapper` (method around line 1505-1526 of `KotlinToScala3Mapper.kt`) maps a Kotlin `vararg xs: T` parameter's `vp.type` (`vp.type.toScala3()`) into a `Scala3Param(vp.name, mapped, isVararg = true)` where `mapped` is `scala.Array[T]` (the ARRAY shape; the element type is tracked separately as `KValueParam.varargElementType`, consumed earlier in the pipeline by `kettle-compiler-plugin`'s `IrModuleExtractor` — confirmed live via `VarargIrProbeTest`).
2. `VarargOverloadDisambiguation.descriptorsOf(def: Scala3DefDef)` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt`) builds `typeParamBounds` from `def.typeParams.associate { it.name to it.upperBound }`, then:
   - computes `host` via `JvmDescriptors.methodDescriptor(leading + own + trailing, effectiveReturn, typeParamBounds)` where `own` includes the vararg parameter's own `Array[T]` type — this is where the host method descriptor (what the derived facade forwarder expects kotlinc's real method to look like) goes wrong for a bounded `T`.
   - separately computes `arrayDescriptor = JvmDescriptors.descriptorOf(varargParam.type, typeParamBounds)` to extract the vararg element's own internal name (for the vararg-overload-disambiguation naming scheme) — also wrong for a bounded `T` today.
3. Both call sites already pass `typeParamBounds` correctly into `descriptorOf`/`methodDescriptor` — the map never reaches the Array branch's own recursive call for the element type is the ONLY break in the chain.

### Pattern: how the already-shipped non-vararg bounded case works (Phase 37, `FBOUND-01`)

`JvmDescriptorsTest`'s `a bounded type parameter erases to its bound's raw erasure` test and the `boundTable`/`pipelineTable` parameterized tests pin this exactly: a `T`-typed (non-array) parameter or return type correctly erases through the `ref.isTypeParamRef -> typeParamBounds[ref.simpleName]?.let { descriptorOf(it, emptyMap()) } ?: OBJECT_DESCRIPTOR` branch, which DOES look the bound up correctly. The mapper's own `KotlinToScala3Mapper.mapTypeParam` (around line 1888-1926) narrowed its `FBOUNDED_METHOD_TYPE_PARAMETER` refuse in Phase 37 to permit exactly the single-bound self-referencing case (`T : Comparable<T>`) end-to-end, while deliberately still refusing the multi-bound self-referencing case (`T : Comparable<T>, T : Serializable`) for an unrelated, permanent v2-deferred reason (Kotlin erases multi-bound to its FIRST bound; Scala's `TypeErasure.erasedGlb` uses a lexicographic tie-break). **Do not touch that multi-bound refuse; it is out of scope and `FBoundedMethodTypeParamNarrowingTest` pins it as permanent.**

### Recommended test harness for the end-to-end acceptance proof (SC1/SC2)

Mirror the already-shipped `varargFixture` pattern:
- `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` is a real, plain-kotlinc-compiled fixture source set (built separately, injected into `kettle.varargFixture.jar` system property). Add a bounded-vararg function here (e.g. `fun <T : Comparable<T>> sortedOf(vararg xs: T): List<T> = xs.sorted()`, or an Arrow-`sort`-shaped `fun <T: Comparable<T>> pick(first: T, vararg rest: T): T`), mirroring the existing fixture's doc-comment style (`/** SC1-shaped: ... Compiles to ... */`).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` drives the real `DerivedJarAssembler.assemble` over that fixture jar, then (per its existing structure) a real Scala 3 consumer compiled with `-Werror` using `T*` call syntax, executed on a real JVM — this is the exact harness the phase's own SC1/SC2 success criteria need, and it already exists; only a new fixture function + a new test method are needed, not new plumbing.
- For SC3 (Arrow's real `Comparison.sort` family specifically), `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` already derives the full real `arrow-core-jvm:2.2.3` jar and prints `d.skipped` (line ~170: `"[ArrowConsumerProofTest] ALL runtime-backing skips deriving real arrow-core-jvm (...): ${d.skipped}"`). After the fix, re-run this test and confirm no skip entry mentions `Comparison`/`sort` (grep the printed list, or add an assertion). This file's own KDoc (lines 16-24) currently narrates the Comparison.sort skip as a known, accepted cause of the full-jar not being skip-free — that KDoc needs updating once the fix lands (remove the Comparison.kt mention from the narrative, and from `docs/FEATURE_PARITY.md`'s "Bounded vararg element type erased to `Object`" bullet, moving it from the "not yet fixed" list to Validated).

### Anti-Patterns to Avoid

- **Widening the multi-bound `FBOUNDED_METHOD_TYPE_PARAMETER` refuse.** Out of scope, permanently refused for an unrelated, documented reason (`erasedGlb` ordering divergence). `FBoundedMethodTypeParamNarrowingTest`'s own KDoc says "narrow, never delete" — this phase touches neither; do not let a plan accidentally widen it while editing nearby code.
- **Passing `typeParamBounds` through the Array branch's OWN element recursion if that element is itself an Array (nested arrays) or a type-param bound that is itself a bare type parameter.** The existing termination rule — "the bound is looked up ONCE and resolved with an EMPTY map" — must be preserved for the type-param branch. The fix only forwards the ORIGINAL `typeParamBounds` map into the Array branch's immediate recursive call on its element type; it must NOT thread bounds further than the existing single-hop-then-empty-map rule already in place for `ref.isTypeParamRef`. (Verified safe in this session: the recursive call inside the type-param branch itself still passes `emptyMap()`, unchanged.)
- **Touching `JvmErasure.overloadKey`'s `emptyMap()` default.** Its own KDoc explicitly calls this "deliberate" and flags widening it as "an anti-pattern to avoid" — it is an unrelated design decision for the default-argument overload-collision guard, not part of this bug.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Measuring real kotlinc erasure for a new shape | A fresh ad-hoc `kotlinc` CLI invocation (the standalone kotlinc CLI needs the full dist' classpath — the compiler jar alone throws `NoClassDefFoundError`) | `KettleCompilation.compile(...)` (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`), a kctfork-based in-process real-kotlinc harness already used by `VarargIrProbeTest` and dozens of others. Its `result.outputDirectory` holds the real compiled `.class` files — `javap -p -s` directly on those confirms ground truth. | Already wired to the pinned `kettleKotlinVersion`, inherits the right classpath, and is the project's standing convention for "real kotlinc, no Gradle build needed" ground truth. |
| A real end-to-end bounded-vararg proof | A brand-new consumer-proof harness | Extend the existing `varargFixture` source set + `VarargFixtureTest`, or extend `ArrowConsumerProofTest` | Both harnesses already do real derive + real Scala 3 compile + real JVM execution; only new fixture declarations and new assertions are needed. |

**Key insight:** every piece of plumbing this phase needs (real-kotlinc test harness, real-Arrow-jar test harness, real-Scala-consumer `T*` proof harness) already exists and is exercised by sibling tests. This phase is a pure "narrow erasure-table bug fix + extend existing fixtures/tests" phase, not an infrastructure phase.

## Common Pitfalls

### Pitfall 1: Assuming the bug is in the mapper or the vararg-mapping layer
**What goes wrong:** Chasing `KotlinToScala3Mapper`'s vararg-handling code (around line 1481-1526) or `VarargOverloadDisambiguation`'s own logic as the fix site.
**Why it happens:** Both of those layers correctly thread `typeParamBounds` already — `VarargOverloadDisambiguation.descriptorsOf` builds the map correctly from `def.typeParams` and passes it into both `methodDescriptor` and the standalone `descriptorOf` call for the array descriptor.
**How to avoid:** The break is exactly one level deeper, inside `JvmDescriptors.descriptorOf`'s own `Array` branch, which receives the correct map but fails to forward it one more hop into its own element-type recursion.
**Warning signs:** If a fix touches `VarargOverloadDisambiguation.kt` or the mapper's vararg-parameter-mapping block, it is touching the wrong file — verify against `JvmDescriptorsTest`'s pre-fix failure (currently all green, because no existing test exercises a BOUNDED vararg element) before committing to a fix location.

### Pitfall 2: Fixing only `JvmDescriptors.kt` and leaving `JvmErasure.kt`'s duplicate out of sync
**What goes wrong:** The documented "keep in sync by hand" duplicate (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`) silently diverges further from `JvmDescriptors.kt`.
**Why it happens:** `JvmErasure`'s only production caller (`overloadKey`) never exercises the Array branch with a non-empty bounds map today, so the divergence causes no visible test failure right now — but the file's own KDoc makes the two tables a standing, explicit sync contract, independent of current reachability.
**How to avoid:** Mirror the one-line fix into both files in the same plan/commit, and add (or extend) `JvmErasureTest` coverage for a bounded `Array[T]` shape even though no current production caller reaches it, matching the file's own documented intent.
**Warning signs:** A `git diff` touching only `kettle-tasty-emitter/` for this bug, with no corresponding `kettle-mapper/JvmErasure.kt` change.

### Pitfall 3: Treating `kotlinc`'s standalone CLI as the right ground-truth tool
**What goes wrong:** Running `java -jar kotlin-compiler-2.4.20.jar ...` or `java -cp kotlin-compiler-embeddable.jar ...` directly fails with `NoClassDefFoundError: kotlin/jvm/internal/markers/KMappedMarker` (missing stdlib) or, once stdlib is added, `NoClassDefFoundError: kotlinx/coroutines/CoroutineScope` (missing further transitive deps) — reproduced in this session.
**Why it happens:** The real `kotlinc` shell script wires a much larger classpath (script-runtime, daemon-embeddable, coroutines, reflect, etc.) that a bare `java -jar`/`java -cp` invocation does not reconstruct.
**How to avoid:** Use `KettleCompilation.compile(...)` (kctfork, in-process, already wired correctly) instead of hand-assembling a kotlinc classpath.
**Warning signs:** `NoClassDefFoundError` from any manual kotlinc invocation — stop and switch to the project's own in-process harness rather than chasing more jars onto the classpath.

### Pitfall 4: Conflating "not in a hardcoded skip list" with "derivation succeeds"
**What goes wrong:** Assuming there is a literal allowlist/skip-list data structure somewhere naming `Comparison.sort` that needs an entry removed.
**Why it happens:** The phase goal and `docs/FEATURE_PARITY.md` both use the word "skip" / "skip list" loosely.
**How to avoid:** There is no such data structure. The mechanism is `DerivedJarAssembler`'s own runtime-backing report (`DerivedJar.skipped: List<String>`), populated dynamically whenever a forwarder's computed host descriptor doesn't match a real member on the host class. `ArrowConsumerProofTest` narrates (in its own KDoc) which skips it currently tolerates for the full, non-required Arrow surface, but there is no hardcoded allowlist keyed by `Comparison.sort`'s name to edit. SC3 ("no longer appears in the derivation skip list") means: re-run the real derivation and confirm `d.skipped` no longer contains an entry referencing `Comparison`/`sort` — a measurement, not a config edit.
**Warning signs:** Grepping for a literal string "Comparison" or "sort" in a config/allowlist file and finding nothing — that absence is expected, not a dead end.

## Code Examples

### The measured bug, reproduced live (reverted after this session)

```kotlin
// kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
// Current (buggy) Array branch inside descriptorOf:
if (ref.simpleName == "Array") {
    require(ref.typeArguments.size == 1) { /* ... */ }
    "[" + descriptorOf(ref.typeArguments[0])              // typeParamBounds silently dropped
} else { /* ... */ }
```

Candidate fix (verified in-session, then reverted per instructions — not yet in the tree):

```kotlin
if (ref.simpleName == "Array") {
    require(ref.typeArguments.size == 1) { /* ... */ }
    "[" + descriptorOf(ref.typeArguments[0], typeParamBounds)   // forward the caller's bounds map
} else { /* ... */ }
```

The identical change mirrors into `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`'s `DeepRecursiveFunction` Array branch:

```kotlin
if (ref.simpleName == "Array") {
    require(ref.typeArguments.size == 1) { /* ... */ }
    "[" + callRecursive(ref.typeArguments[0] to typeParamBounds)   // was: to emptyMap()
} else { /* ... */ }
```

### Real kotlinc 2.4.20 ground truth (measured this session, via `javap -p -s` on a real `KettleCompilation.compile(...)` output)

```
public final class probe.FixtureKt {
  public static final <T extends java.lang.Comparable<? super T>> java.util.List<T> sortedOf(T...);
    descriptor: ([Ljava/lang/Comparable;)Ljava/util/List;

  public static final <T> java.util.List<T> echo(T...);
    descriptor: ([Ljava/lang/Object;)Ljava/util/List;
}
```

### Real `arrow-core-jvm:2.2.3` ground truth (measured this session via `javap -p -s` on the real jar)

```
public final class arrow.core.ComparisonKt {
  public static final <A extends java.lang.Comparable<? super A>> kotlin.Pair<A, A> sort(A, A);
    descriptor: (Ljava/lang/Comparable;Ljava/lang/Comparable;)Lkotlin/Pair;

  public static final <A extends java.lang.Comparable<? super A>> kotlin.Triple<A, A, A> sort(A, A, A);
    descriptor: (Ljava/lang/Comparable;Ljava/lang/Comparable;Ljava/lang/Comparable;)Lkotlin/Triple;

  public static final <A extends java.lang.Comparable<? super A>> java.util.List<A> sort(A, A...);
    descriptor: (Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/util/List;
  // ^ THIS is the VARARG-02 overload: leading Comparable param already erases correctly
  //   (Phase 37's shipped fix); the vararg element erases to Object today -- the live bug.

  // Unbounded sibling overloads (Comparator-based, not F-bounded) are UNAFFECTED --
  // they genuinely erase to Object in real kotlinc too, so they must NOT change:
  public static final <A> java.util.List<A> sort(A, A[], java.util.Comparator<A>);
    descriptor: (Ljava/lang/Object;[Ljava/lang/Object;Ljava/util/Comparator;)Ljava/util/List;
}
```

### Current (pre-fix) Kettle-computed descriptor, reproduced live via the real pipeline

```
// KotlinToScala3Mapper.map() + VarargOverloadDisambiguation.descriptorsOf(def), unmodified tree:
FACADE=(Lscala/collection/immutable/Seq;)Lkotlin/List;
HOST=([Ljava/lang/Object;)Lkotlin/List;              // BUG: should be [Ljava/lang/Comparable;
VARARG_ELEMENT_INTERNAL_NAME=java/lang/Object        // BUG: should be java/lang/Comparable

// After the one-line candidate fix, same pipeline, same fixture:
FACADE=(Lscala/collection/immutable/Seq;)Lkotlin/List;
HOST=([Ljava/lang/Comparable;)Lkotlin/List;          // matches kotlinc's own [Ljava/lang/Comparable;
VARARG_ELEMENT_INTERNAL_NAME=java/lang/Comparable
```

(The `Lkotlin/List;` vs real kotlinc's `Ljava/util/List;` difference above is an unrelated, pre-existing hand-built-fixture artifact — the test fixture used in this session did not go through the full mapper's `kotlin.List -> java.util.List` BUILTINS table; it is irrelevant to this bug and will not appear when the plan's own fixture goes through the real end-to-end pipeline.)

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| Bounded method type parameter (non-vararg position) erased to `Object`, mismatching kotlinc | Erases to the bound's own raw erasure via `typeParamBounds` threaded through `descriptorOf`/`methodDescriptor` | Phase 37 (`FBOUND-01`) | Single-bound self-referencing non-vararg case already fixed; this phase is the narrow remaining vararg-array-element gap in the SAME mechanism. |

**Deprecated/outdated:** None — this is a pure bug-fix phase, not a migration.

## Open Questions

1. **Exact fixture shape for SC1/SC2 — extend `varargFixture` or add a new dedicated fixture?**
   - What we know: `varargFixture`'s `Echo.kt` already has the right harness (real kotlinc compile, real derive, real Scala `T*` consumer, real JVM execution) and SC-style doc-comments naming each function's purpose.
   - What's unclear: whether the planner should add a bounded-vararg function directly to `Echo.kt` (simplest, reuses existing plumbing) or create a separate, Arrow-`sort`-shaped fixture (e.g. a leading non-vararg bounded param PLUS a trailing bounded vararg, mirroring Arrow's real two-parameter `sort(A, vararg rest: A)` shape more closely for SC1).
   - Recommendation: add BOTH a minimal single-param case (`fun <T : Comparable<T>> sortedOf(vararg xs: T): List<T>`) to `Echo.kt` for isolated unit-level proof, AND drive the REAL Arrow jar's actual `sort(A, vararg A)` through `ArrowConsumerProofTest` for SC1+SC3 together (a real Scala consumer calling `arrow.core.sort(3, 1, 2)` with `T*` syntax through the derived facade) — this satisfies SC1 ("Arrow's `Comparison.sort` family... or an equivalent fixture") and SC3 in one motion, with the `Echo.kt` addition serving as a faster, isolated regression unit test.

2. **Does `ArrowConsumerProofTest`'s current structure assert anything that must flip from a documented-skip narrative to a positive assertion?**
   - What we know: the file's class-level KDoc currently narrates the Comparison.sort skip as an accepted, known cause of the full jar not being skip-free (lines 16-24), and no `REQUIRED_SURFACE_*` constant currently names `Comparison.kt` or a `sort` marker.
   - What's unclear: whether the closing plan should add `Comparison.kt`/`sort`-shaped markers to `REQUIRED_SURFACE_FILES`/`REQUIRED_SURFACE_SKIP_MARKERS` (making it a permanently asserted, narrow regression guard like `Either`/`Option`/`Ior` already are), or whether a dedicated new test method (closer to `VarargFixtureTest`'s `deriveRecording` pattern) is cleaner.
   - Recommendation: per the `kettle-measurement-first-planning` skill's "disproved premises" rule, re-measure `d.skipped` after the fix lands and write whichever assertion the real result makes natural — likely a new, explicit `sort` call executed through the derived facade (matching this project's "regression fixtures are GREEN-first, mix JVM types" test-authoring convention), plus removing the stale KDoc narrative and the `docs/FEATURE_PARITY.md` bullet.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via `libs.junit.jupiter` / `libs.junit.platform.launcher` — already declared in every touched module's `build.gradle.kts` |
| Config file | Gradle `build.gradle.kts` per module (no standalone JUnit config file); `gradle.properties` pins `kettleKotlinVersion=2.4.20`, single Scala leg `3.9.0` |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" --tests "dev.kettle.emitter.VarargOverloadDisambiguationTest" -q` (unit-level, seconds) |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| VARARG-02 | `JvmDescriptors.descriptorOf`'s Array branch forwards `typeParamBounds` to its element-type recursion | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest"` | ✅ exists, ❌ Wave 0 needs a new bounded-`Array[T]` test case added |
| VARARG-02 | `JvmErasure.descriptorOf`'s Array branch mirrors the same fix (documented duplicate-sync policy) | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest"` | ✅ exists, ❌ Wave 0 needs a new bounded-`Array[T]` test case added |
| VARARG-02 | `VarargOverloadDisambiguation.descriptorsOf` computes the correct host descriptor for a bounded vararg | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.VarargOverloadDisambiguationTest"` | ✅ exists, ❌ Wave 0 needs a bounded-vararg case added |
| VARARG-02 (SC1/SC2) | A real Scala 3 consumer calls a derived bounded-vararg forwarder with real `T*` syntax, on a real JVM | consumer-proof (integration) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.VarargFixtureTest"` | ✅ harness exists, ❌ Wave 0 needs a bounded-vararg function added to `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` + a new test method |
| VARARG-02 (SC2, javap) | The forwarder's computed host descriptor matches kotlinc's real compiled descriptor, confirmed via `javap` | integration (bytecode assertion) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.VarargFixtureTest"` (reuses `ClassFileFacts`/ASM-based assertions already used by sibling tests in this file) | ✅ harness exists, ❌ Wave 0 needs the specific assertion added |
| VARARG-02 (SC3) | Arrow's real `Comparison.sort` family is re-measured and no longer appears in the derivation skip list | integration (real third-party jar) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ harness exists, ❌ Wave 0 needs a new assertion (or a `REQUIRED_SURFACE_*` addition) plus a real-consumer-call test |
| VARARG-02 (SC4, no regression) | The unbounded generic-array vararg mechanism (Phase 40) is unaffected | regression | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.RepeatedParamShapeAcceptanceTest" --tests "dev.kettle.emitter.VarargOverloadDisambiguationTest"` + `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.VarargFixtureTest"` | ✅ all exist already, no gap |

### Sampling Rate
- **Per task commit:** the quick run command above (`JvmDescriptorsTest` + `VarargOverloadDisambiguationTest`), seconds.
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --continue`, plus `:kettle-testkit:test --tests "*Vararg*" --tests "*Arrow*"` once the fixture/consumer tests are added.
- **Phase gate:** full suite green (`:kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue`) before `/gsd:verify-work`. Expect this to run several minutes; the project's single-Scala-leg collapse (commit `8c34f2c8`) keeps this well under the old two-leg timing noted in `kettle-gradle-build-hygiene`.

### Wave 0 Gaps
- [ ] `JvmDescriptorsTest.kt` — add a parameterized or dedicated case: a bounded `Array[T]` (e.g. `Array[Comparable[T]]`-bound `T`) erases to `[Lbound;`, not `[Ljava/lang/Object;` — covers the exact bug.
- [ ] `JvmErasureTest.kt` — mirror the identical case, to keep the documented duplicate pair's test coverage in sync (even though the production caller doesn't reach it yet).
- [ ] `VarargOverloadDisambiguationTest.kt` — a bounded-vararg `Scala3DefDef` fixture whose `descriptorsOf(def).host`/`.varargElementInternalName` must reflect the bound, not `Object`.
- [ ] `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` — add a bounded-vararg function (e.g. `fun <T : Comparable<T>> sortedOf(vararg xs: T): List<T> = xs.sorted()`), doc-commented in the file's existing `/** SCn-shaped: ... */` style.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` — a new test method exercising the new fixture function with real `T*` call syntax on a real JVM, plus a `javap`/ASM-based descriptor assertion (mirroring `ClassFileFacts` usage already in this file).
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` — after the fix, re-measure `d.skipped` for any `Comparison`/`sort` entry; add a positive assertion (and ideally a real consumer call through the derived facade) once confirmed absent.
- [ ] Docs: `docs/FEATURE_PARITY.md`'s "Bounded vararg element type erased to `Object`" bullet (currently "not yet fixed") and `ArrowConsumerProofTest`'s own class KDoc narrative both need updating once the fix lands, to stop naming this as a known residual gap.

## Sources

### Primary (HIGH confidence — direct measurement on real artifacts, this session)
- Real pinned kotlinc 2.4.20 (`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-compiler/2.4.20/.../kotlin-compiler-2.4.20.jar`), compiled in-process via `KettleCompilation.compile(...)`, inspected with `javap -p -s` — produced the `([Ljava/lang/Comparable;)...` vs `([Ljava/lang/Object;)...` ground truth.
- Real published `arrow-core-jvm:2.2.3` jar (`~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/arrow-core-jvm/2.2.3/.../arrow-core-jvm-2.2.3.jar`), inspected with `javap -p -s` on `arrow/core/ComparisonKt.class` — confirmed the real `sort(A, A...)` overload's descriptor and the unaffected `Comparator`-based siblings.
- Direct read of production source: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`, `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (vararg-mapping block and F-bound narrowing block).
- A live, in-session, isolated repro of the bug AND the one-line candidate fix (patched, tested, reverted) through the real `KotlinToScala3Mapper.map()` + `VarargOverloadDisambiguation.descriptorsOf` pipeline.
- Existing test files read directly: `JvmDescriptorsTest.kt`, `FBoundedMethodTypeParamNarrowingTest.kt`, `VarargMappingTest.kt`, `VarargIrProbeTest.kt`, `RepeatedParamShapeAcceptanceTest.kt`, `VarargFixtureTest.kt`, `ArrowConsumerProofTest.kt`, `Echo.kt` (varargFixture).

### Secondary (MEDIUM confidence)
- None needed — every claim in this document was verified directly against production source or a real measurement in this session.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — no new dependencies, HIGH confidence the existing pinned versions (`kettleKotlinVersion=2.4.20`, `arrow-core:2.2.3`, Scala `3.9.0`) are correct and already in use.
- Architecture / root cause: HIGH — isolated to one line, reproduced the bug and the fix live against the real pipeline and real kotlinc/Arrow artifacts in this session.
- Pitfalls: HIGH — each pitfall was either hit directly in this session (standalone kotlinc CLI classpath failures) or is pinned by an existing, read test/KDoc in the codebase (multi-bound refuse boundary, duplicate-sync policy, skip-list mechanism).

**Research date:** 2026-10-16
**Valid until:** 30 days (stable internal engine code, no external ecosystem churn risk) — re-verify `kettleKotlinVersion`/Arrow version pins if `gradle.properties` changes before this phase is planned.

## Post-research tree state

All probe artifacts were reverted before handoff:
- `git diff` is empty for production source (`JvmDescriptors.kt` was patched and reverted via `git checkout --`).
- The two scratch test files created during measurement (`kettle-compiler-plugin/.../ScratchBoundedVarargProbeTest.kt`, `kettle-tasty-emitter/.../ScratchBoundedVarargDescriptorProbeTest.kt`) and their stray JUnit XML reports were deleted.
- `git status --short` at the end of this research shows only the pre-existing, untouched `.planning/phases/{38,39,40,40.1,57}-*` directories (left exactly as found) plus this new `85-RESEARCH.md`.
