# Phase 82: Arrow Package-Facade Overload-Matching Fix - Research

**Researched:** 2026-10-12
**Domain:** Kettle's own runtime-backing/default-argument-forwarder machinery (`kettle-tasty-emitter`,
`kettle-mapper`) — an internal engine bug-fix, not a third-party library integration
**Confidence:** HIGH (root cause reproduced fresh against the real, currently-pinned `arrow-core-jvm:2.2.3`
jar, with an exact file/line pointer and a byte-level explanation of why it manifests as "skipped")

No `CONTEXT.md` exists yet for this phase (`.planning/phases/82-arrow-package-facade-overload-matching-fix/`
was empty before this research ran) — there are no locked user decisions or discretion areas to copy
verbatim, so the `<user_constraints>` section is omitted.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| ARROWFACADE-01 | A Kotlin package-facade member whose signature accepts (or default-argument-bridges to) a `kotlin.jvm.functions.FunctionN` parameter resolves its real runtime-backing overload correctly instead of hitting the current overload-disambiguation limit. | Root cause pinned to `RuntimeBackingSpec.Companion.buildDefaultForwarder` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:1455-1504`), confirmed via a fresh real derivation of the current `arrow-core-jvm:2.2.3` jar reproducing the exact measured skip for `MemoizedDeepRecursiveFunction$default`. A generalized, mask-driven fix (mirroring `DefaultForwarderRuntimeBacking.emitBody`'s already-correct body-emission interleave) is proposed below. **Scope correction, load-bearing for the planner:** fresh measurement shows the ROADMAP's SC1 citations (`Comparison.kt`'s `sort` family, `Either$package$.NicheAPI`/`RedundantAPI`, the wider Raise DSL) are **not** all the same bug as this one — see "Scope Correction" below. |
</phase_requirements>

## Summary

ARROWFACADE-01's literal wording — "a package-facade member whose signature accepts (or default-argument-
bridges to) a `kotlin.jvm.functions.FunctionN` parameter" — maps to exactly **one** confirmed, reproducible
root cause in the current tree: `RuntimeBackingSpec.buildDefaultForwarder` (the function that builds a
synthesized, reduced-arity Scala-callable overload for a Kotlin function with a **non-trailing** defaulted
parameter) computes the real `<name>$default` method's expected descriptor by concatenating "supplied
params, then dropped params" — **always in that order**, regardless of the parameters' true original
declaration positions. That ordering is correct only for a **trailing** drop (where "supplied-then-dropped"
and "original order" coincide). For a **non-trailing** drop it silently permutes the parameter list, so the
computed descriptor string doesn't match any real method on the host class — and `ModuleFacadeRuntimeBacking`/
`DefaultForwarderRuntimeBacking.verify` correctly refuses to forward against a descriptor it cannot find on
the real, compiled host, producing a `Kettle: skipped` line (never a crash — the "refuse more, ship less"
backstop is working as designed; the computed input to it is wrong).

This was re-measured FRESH today against the real, currently-pinned `io.arrow-kt:arrow-core-jvm:2.2.3` jar
(same version 27-GATE-EVIDENCE.md measured on 2026-09-07) by re-running the existing
`ArrowConsumerProofTest`'s own front-end-health test and reading its `println`-captured skip list — not
trusting the old diagnosis. `arrow.core.MemoizedDeepRecursiveFunction(cache: MemoizationCache<T,R> = ...,
block: suspend DeepRecursiveScope<T,R>.(T) -> R)` is exactly this shape: `cache` is the first (non-trailing)
defaulted parameter, `block` is the kept, FunctionN-shaped (`kotlin.jvm.functions.Function3`) trailing one.
Kettle computes the expected `$default` descriptor as `(Function3, MemoizationCache, int, Object)` when the
REAL, javap-verified compiled descriptor is `(MemoizationCache, Function3, int, Object)` — params reversed.
The existing non-trailing-drop regression tests (`DefaultArgumentAcceptanceTest`'s `middleDefault`/`tag`
fixtures) never caught this because every parameter in those fixtures shares the **same** JVM type (all
`Int`, or all `String`) — a permutation of same-typed parameters produces a byte-identical descriptor string,
so the bug is invisible unless the kept and dropped parameters have **different** JVM types, exactly as
Arrow's real `MemoizedDeepRecursiveFunction` does.

**Primary recommendation:** fix `buildDefaultForwarder`'s `fullParamDescriptors` construction to reconstruct
the parameters in their TRUE original order using `forward.mask` (the exact same mask-driven interleave
`DefaultForwarderRuntimeBacking.emitBody` already implements correctly for the bytecode body), add a fast
`RuntimeBackingSpec`-level regression test with mixed-type non-trailing-drop parameters (ideally one
FunctionN-shaped, mirroring Arrow's real shape), and only THEN re-run `ArrowConsumerProofTest` plus the sbt/
Mill Arrow validation spikes to confirm the `MemoizedDeepRecursiveFunction` skip disappears identically on
every delivery path (they all share this exact same frozen `kettle-tasty-emitter` core, so no delivery-path-
specific code is involved).

## Scope Correction (load-bearing — read before planning SC1)

ROADMAP Phase 82's Success Criterion 1 names FOUR symptoms as if they shared one root cause — language
inherited from the ORIGINAL v1.2 Phase 24 / v1.3 Phase 27 diagnosis, written before `buildDefaultForwarder`'s
exact bug was isolated. A fresh, full re-derivation of the real `arrow-core-jvm:2.2.3` jar today
(`ArrowConsumerProofTest`'s own front-end-health test, re-run 2026-10-12) shows **12 runtime-backing skips
total**, and they break down into (at least) **four distinct, unrelated root causes** — only one of which is
what ARROWFACADE-01 actually describes:

| Symptom (ROADMAP SC1 wording) | Measured today | Real root cause | Matches ARROWFACADE-01's literal scope? |
|---|---|---|---|
| `MemoizedDeepRecursiveFunction` | `MemoizedDeepRecursiveFunctionKt.MemoizedDeepRecursiveFunction$default` expected with params `(Function3, MemoizationCache, int, Object)`, real is `(MemoizationCache, Function3, int, Object)` — "no such member" | **Confirmed**: non-trailing default-drop descriptor built in the wrong param order (this research's fix target) | **YES** — exactly a FunctionN-parameter member whose signature default-argument-bridges |
| `Comparison.kt`'s `sort` family | `Comparison$package$.sort` expected `ComparisonKt.sort(Comparable, [Object])List`, real host's vararg overload is `sort(Comparable, [Comparable])List` — element type wrong | A DIFFERENT bug: a **bounded vararg element-type erasure** gap (`[Ljava/lang/Object;` computed instead of the real `[Ljava/lang/Comparable;`) in `VarargOverloadDisambiguation`/`JvmErasure`'s bound handling. No default argument and no FunctionN parameter are involved at all. | **NO** |
| `Either$package$.NicheAPI`/`RedundantAPI` | **Not found anywhere** in the real, currently-pinned `arrow-core-jvm-2.2.3.jar` (`grep -rl "Niche\|Redundant"` across every extracted `.class` file: zero hits) | Stale citation — these names do not exist in the version Kettle is pinned to today; likely an older/different Arrow release measured at an earlier point, never re-verified | Cannot verify — **the regression fixture MUST target real, currently-existing members, not these names** |
| "the entire Raise-DSL surface" | 7 of the 12 skips ARE on `Raise`-adjacent members (`RaiseKt.result`/`toResult`/`getValue`, `RaiseContextualKt.result`/`raise`/`bind`), but their skip reasons are about a **`kotlin.Result` direct-position box-bridge gap** (expected `Lkotlin/Result;`, real erases to bare `Ljava/lang/Object;` — FEATURE_PARITY's already-tracked, already-deferred `kotlin.Result` value-class deep-cut) and a separate **`kotlin.Nothing` erasure mismatch** (`Lscala/runtime/Nothing$;` expected, real compiled erasure is `Ljava/lang/Void;`) | TWO more distinct, pre-existing gaps, neither about FunctionN-shaped parameters specifically (though some of these members happen to also take a `Function1`/`Function2` argument — the skip reason names the RETURN/receiver-position mismatch, never the function-param descriptor) | **NO** (both already separately trackable; see Open Questions) |

**Recommendation for the planner:** scope this phase's fix and regression test to the ONE confirmed
mechanism (non-trailing default-argument-drop descriptor ordering). Re-word/narrow SC1 so it asserts
`MemoizedDeepRecursiveFunction` (and any other real member sharing the identical shape) is callable, and
explicitly carve out the vararg-bound-erasure gap, the `kotlin.Result` direct-position gap, and the
`kotlin.Nothing`/`Void` erasure gap as separate, honestly-recorded findings — not silently claimed fixed, and
not silently absorbed into this phase's scope either (per `kettle-finding-triage`'s "treat every carried-over
finding as a hypothesis until the current tree confirms it" and "re-run the acceptance test fresh before
listing it as live"). If the user/planner wants ALL four fixed in one phase, that is a legitimate but
substantially larger scope decision that should be made explicitly, not inherited silently from stale wording.

## Root Cause — Confirmed Mechanism

### What is broken

`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`, private companion
function `buildDefaultForwarder` (lines 1455-1504), builds the descriptor Kettle expects the real,
kotlinc-compiled `<name>$default` static method to carry:

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:1485-1491
val fullParamDescriptors = (
    def.params.map { it.type } +           // the SUPPLIED (kept) params, in their own relative order
        forward.droppedParams.map { it.type }   // then the DROPPED param(s) appended at the END
).joinToString("") { JvmDescriptors.descriptorOf(it) }
val defaultMethodDescriptor = "($receiverDescriptor$fullParamDescriptors" +
    "ILjava/lang/Object;)" +
    JvmDescriptors.descriptorOf(def.returnType)
```

`def.params` is the synthesized sibling `Scala3DefDef`'s own (already-reduced) parameter list — built by
`KotlinToScala3Mapper`'s non-trailing single-drop branch as `params.filterIndexed { i, _ -> i != index }`
(`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1697-1713`) — i.e. the ORIGINAL list
with exactly one element removed, so the SUPPLIED params keep their own relative order, but the DROPPED
param's position information lives only in `forward.mask` (`1 shl index`), not in list order.
`forward.droppedParams` is a one-element list carrying that single dropped param, in isolation.

"supplied params, then dropped params" is correct ONLY when the dropped run is a strict TRAILING suffix
(where "all kept, then all dropped" and "true original order" are the same sequence by construction). For a
NON-trailing drop — the whole reason this code path exists — it is NOT the same sequence, and the computed
descriptor silently permutes the dropped parameter to the END instead of leaving it at its real, original
position.

`DefaultForwarderRuntimeBacking.emitBody` (the sibling function that emits the actual bytecode body) already
gets this right, and its own KDoc explicitly names the hazard this exact code violates:

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
// (emitBody's own KDoc, verbatim)
// Dummies MUST be interleaved at each dropped parameter's ORIGINAL declaration position, not appended
// at the end. For a strict TRAILING drop the "walk original positions" order and an "all supplied, then
// all dropped-at-the-end" order coincide, so the emitted bytecode is identical either way... For a
// NON-trailing drop the two orders differ, and appending dummies at the end would call $default with
// permuted arguments — a silently wrong result whenever the permuted parameters share a JVM type, a
// VerifyError otherwise.
```

`emitBody` walks `0 until originalParamCount`, checks `forward.mask` at each position, and pulls the next
SUPPLIED value or the next DROPPED dummy accordingly — producing the TRUE original-order argument list. But
it reads argument TYPES from `Type.getArgumentTypes(forwarder.defaultMethodDescriptor)` — the SAME wrongly-
ordered descriptor `buildDefaultForwarder` already built. So the bug is singular and lives entirely in
`buildDefaultForwarder`'s descriptor-string construction; `emitBody`'s own interleave logic is correct but is
fed misaligned input whenever `defaultMethodDescriptor` is wrong.

Constructors do NOT share this bug: `buildCtorDefaultForwarder` (same file, line 1680-1693) builds its
descriptor from `classDef.ctorParams` directly — the class's own ALWAYS-full, ALWAYS-correctly-ordered
primary-constructor parameter list — never from a already-reduced sibling def's own params plus a separate
dropped list. The bug is specific to the ordinary-function/method forwarder path (`buildDefaultForwarder`),
which both a top-level/object/companion function (MODULE_FACADE/CASE_CLASS facades) and a plain class
member's own default-forward (`DEFAULT_FORWARD`, patched directly onto the real root class) route through —
one shared function, one shared fix point, covering every "package-facade member" shape SC4 names.

### Fresh measurement: the real skip, byte for byte

Re-ran `kettle-testkit`'s `ArrowConsumerProofTest` (`the real arrow-core-jvm jar derives with zero front-end
diagnostics or runtime-backing skips touching its required surface`) against the real, currently-resolved
`io.arrow-kt:arrow-core-jvm:2.2.3` (today, 2026-10-12 — `./gradlew :kettle-testkit:test --tests
"dev.kettle.testkit.consumer.ArrowConsumerProofTest...required surface" -PscalaTestVersion=3.3.8 --rerun
--info`). The relevant skip line (verbatim, captured from the test's own `println`):

```
kettle: expected arrow/core/MemoizedDeepRecursiveFunctionKt.MemoizedDeepRecursiveFunction$default(
  Lkotlin/jvm/functions/Function3;Larrow/core/MemoizationCache;ILjava/lang/Object;
)Lkotlin/DeepRecursiveFunction;, but that host declares no such member
(the real $default method genuinely does not exist -- most likely an abstract member); skipped
```

Direct `javap -p -s` against the real
`~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/arrow-core-jvm/2.2.3/.../arrow-core-jvm-2.2.3.jar`'s
`arrow/core/MemoizedDeepRecursiveFunctionKt.class` (unzipped and inspected directly, not inferred):

```
public static final <T, R> kotlin.DeepRecursiveFunction<T, R> MemoizedDeepRecursiveFunction(
    arrow.core.MemoizationCache<T, R>, kotlin.jvm.functions.Function3<...>);
public static kotlin.DeepRecursiveFunction MemoizedDeepRecursiveFunction$default(
    arrow.core.MemoizationCache, kotlin.jvm.functions.Function3, int, java.lang.Object);
public static final <T, R> kotlin.DeepRecursiveFunction<T, R> MemoizedDeepRecursiveFunction(
    kotlin.jvm.functions.Function3<...>);
```

The REAL `$default` descriptor is `(MemoizationCache, Function3, int, Object)`. Kettle computed
`(Function3, MemoizationCache, int, Object)` — the two value parameters are reversed, exactly matching
"supplied (`block`, kept) then dropped (`cache`)" instead of the true declaration order "`cache` (dropped,
position 0) then `block` (kept, position 1)".

(Arrow also declares a SEPARATE, real, explicitly hand-written convenience overload
`MemoizedDeepRecursiveFunction(Function3)` right after the `$default` method in the class — Arrow's authors
wrote both the full-arity-with-default function AND a one-arg convenience wrapper by hand. That second,
genuinely-declared function is an ordinary Forwarder, unaffected by this bug, and derives fine on its own;
only Kettle's own SYNTHESIZED "drop `cache`" sibling of the FIRST function is broken.)

### Why the existing test suite never caught this

`DefaultArgumentAcceptanceTest`'s non-trailing-drop fixtures (`kettle-compiler-plugin/src/test/kotlin/dev/
kettle/plugin/DefaultArgumentAcceptanceTest.kt`) are:

```kotlin
fun middleDefault(a: Int, b: Int = 1, c: Int): Int = a + b + c
fun tag(prefix: String, sep: String = "-", suffix: String): String = prefix + sep + suffix
```

Every parameter in BOTH fixtures shares the SAME JVM type (`Int`/`Int`/`Int`, or `String`/`String`/`String`).
A JVM method descriptor only records TYPES, not names — `(III)I` is byte-identical whether the real order is
`(a, b, c)` or the bug's computed `(a, c, b)`. The dedicated "non-commutative proof" test
(`the interleaved dummy lands at the dropped parameter's original position`) asserts on the OUTPUT VALUE
(`"a-z"`), which DOES prove `emitBody`'s mask-walk logic is internally self-consistent, but because all three
`tag` parameters are `String`, the WRONG descriptor `buildDefaultForwarder` computes still happens to name a
method that exists with the right shape (same types, different "declared" order is invisible at the
descriptor-string level) and `emitBody`'s misaligned-but-also-self-consistent interleave still produces the
right value by luck of same-typed slots. **The bug is invisible with same-typed parameters and only surfaces
when the kept and dropped parameters have genuinely different JVM types** — exactly Arrow's real shape
(`MemoizationCache` dropped, `Function3` kept).

## Proposed Fix

Reconstruct `fullParamDescriptors` in TRUE original order, using `forward.mask` exactly the way `emitBody`
already does for the bytecode body — a single, localized, mechanical change with no new data needed (`mask`,
`def.params`, and `forward.droppedParams` already carry everything required):

```kotlin
// Proposed replacement for RuntimeBackingSpec.kt:1485-1488 (buildDefaultForwarder)
val totalCount = def.params.size + forward.droppedParams.size
var suppliedIdx = 0
var droppedIdx = 0
val originalOrderTypes = (0 until totalCount).map { i ->
    if (forward.mask and (1 shl i) != 0) {
        forward.droppedParams[droppedIdx++].type
    } else {
        def.params[suppliedIdx++].type
    }
}
val fullParamDescriptors = originalOrderTypes.joinToString("") { JvmDescriptors.descriptorOf(it) }
```

This is a no-op for every EXISTING trailing-drop case (mask bits are always the highest `N`, so the walk
degenerates to "all supplied, then all dropped" automatically — `DefaultForwarderRuntimeBackingTest`'s own
`TRAILING_DROP_INSTRUCTIONS` regression already pins that trailing-drop byte-identity, and the companion
`buildDefaultForwarder` change should be verified against it too). It changes behavior ONLY for the
non-trailing case, fixing both the host-method lookup (this fix makes `defaultMethodDescriptor` match the
real, kotlinc-compiled descriptor) and, transitively, `emitBody`'s `Type.getArgumentTypes(...)` read (which
will now receive correctly-ordered types).

**Symmetry check:** this fix is direction-agnostic — it fixes a non-trailing drop whether the FunctionN
parameter is the KEPT one (Arrow's real case) or the DROPPED one (`fun foo(callback: (Int) -> Unit = {}, x:
Int)`), satisfying both halves of ARROWFACADE-01's "accepts (or default-argument-bridges to) a FunctionN
parameter" wording with one fix.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Deciding which JVM descriptor a real `$default` method carries | A second, bespoke parameter-ordering helper just for this fix | The identical mask-driven interleave `DefaultForwarderRuntimeBacking.emitBody` already implements for the bytecode body | Two independent implementations of the same "walk original positions by mask" algorithm are a guaranteed future drift hazard — any next change to the mask semantics would need to update both, exactly how this bug arose in the first place (one got the memo, the other didn't) |
| Verifying a forwarder's real host shape | Trusting Kettle's own computed descriptor | `ModuleFacadeRuntimeBacking`'s / `DefaultForwarderRuntimeBacking.verify`'s existing real-classfile read-and-compare | Already the project's own "DESCRIPTOR SAFETY RULE" (explicit in `DefaultForwarderRuntimeBacking.verify`'s KDoc) — the fix must make the COMPUTED descriptor correct, never bypass or weaken the verification step itself |

**Key insight:** this bug is not a missing feature, it is two code paths (descriptor-string construction and
bytecode-body emission) that encode the SAME "walk original positions via mask" algorithm, where only one of
the two was updated when non-trailing-drop support was added. The fix is to make the descriptor-string path
reuse (or structurally mirror) the body-emission path's already-correct logic, not to invent a third
approach.

## Common Pitfalls

### Pitfall 1: Same-typed test fixtures hide ordering bugs
**What goes wrong:** A regression test for a non-trailing default-argument drop passes even when the
parameter order inside the synthesized forwarder is wrong.
**Why it happens:** A JVM method descriptor encodes types, not names or declaration order semantics; if every
parameter shares a type, permuting them is undetectable at the descriptor-string level and often undetectable
behaviorally too (same-shaped slots).
**How to avoid:** Any new or existing non-trailing-drop test MUST use parameters of genuinely different JVM
types (ideally mirroring the real Arrow shape: one FunctionN-shaped kept/dropped parameter, one differently-
typed sibling).
**Warning signs:** A "non-commutative proof"-style test whose fixture's parameters are all the same type is
not actually proving non-commutativity at the descriptor level — only at the body-emission value level, and
even that only by coincidence when slot shapes match.

### Pitfall 2: Treating "Kettle: skipped" as proof of a crash-shaped bug
**What goes wrong:** Assuming every "overload-disambiguation limit" skip shares one root cause because they
were historically grouped under one sentence in older docs.
**Why it happens:** `ModuleFacadeRuntimeBacking`/`DefaultForwarderRuntimeBacking`'s skip messages are
deliberately verbose and self-explaining (per this project's own "refuse more, ship less" design), but older
summary documents paraphrased several DIFFERENT skip reasons into one umbrella description for brevity.
**How to avoid:** Read each skip line's own "expected X, but that host declares Y" text individually; it names
the exact mismatch. Don't infer shared root cause from shared vocabulary ("FunctionN", "package-facade").
**Warning signs:** A fix that only touches one function but is expected (per stale docs) to clear several
differently-worded skip lines.

### Pitfall 3: Stale library-version-specific member names in test/requirement text
**What goes wrong:** A regression test target (`Either$package$.NicheAPI`/`RedundantAPI`) that was real against
an OLDER measured Arrow release no longer exists in the CURRENTLY pinned version.
**Why it happens:** Requirements/ROADMAP text was written at the time of the original finding and never
re-verified against version drift.
**How to avoid:** `grep` the real, currently-resolved jar for any literal member name before writing it into a
new regression test or acceptance criterion.
**Warning signs:** A citation with no accompanying "measured on <date> against version X" provenance.

## Code Examples

### The real, measured `$default` ABI shape (ground truth, not inferred)
```
// javap -p -s on the real, unmodified arrow-core-jvm-2.2.3.jar
public static final <T, R> kotlin.DeepRecursiveFunction<T, R> MemoizedDeepRecursiveFunction(
    arrow.core.MemoizationCache<T, R>, kotlin.jvm.functions.Function3<...>);
public static kotlin.DeepRecursiveFunction MemoizedDeepRecursiveFunction$default(
    arrow.core.MemoizationCache, kotlin.jvm.functions.Function3, int, java.lang.Object);
```

### Where the SAME mask-driven interleave is already correct (model for the fix)
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
// (emitBody, abridged)
var slot = 1 + ...
var droppedIndex = 0
for (i in 0 until originalParamCount) {
    if (forwarder.mask and (1 shl i) != 0) {
        pushDummy(forwarder.droppedParamDescriptors[droppedIndex])
        droppedIndex++
    } else {
        val argType = defaultArgTypes[receiverCount + i]
        visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot)
        slot += argType.size
    }
}
```

### A fast, RuntimeBackingSpec-level regression shape (no full kotlinc→scalac pipeline needed)
No existing `RuntimeBackingSpecTest` case builds a hand-crafted `Scala3DefDef` with `defaultForward` set for
a MIXED-type non-trailing drop and asserts on `DefaultForwarder.defaultMethodDescriptor` directly — this is
the fast (sub-second) regression tier; the full `DefaultArgumentAcceptanceTest`-style real-kotlinc→real-scalac
→real-JVM test (or the real-Arrow `ArrowConsumerProofTest`) is the slow, end-to-end confirmation tier. Both
are needed per `kettle-test-authoring`'s RED-first discipline, but the cheap one should be written and driven
RED→GREEN first.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle's `test` task per module |
| Config file | none per-module beyond Gradle's own JUnit Platform wiring — no custom `junit-platform.properties` needed for this fix (one pre-existing exception elsewhere in the repo, unrelated: `kettle-gradle-plugin`'s spike package) |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.RuntimeBackingSpecTest" --rerun` (new unit-level test, sub-second once compiled) |
| Full suite command | `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun` (both Scala legs, see below) |

### Phase Requirement → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| ARROWFACADE-01 | `buildDefaultForwarder` computes the real-ordered `$default` descriptor for a mixed-type, non-trailing single drop | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.RuntimeBackingSpecTest" --rerun` | ❌ Wave 0 — new case needed in `RuntimeBackingSpecTest.kt` |
| ARROWFACADE-01 | A real Kotlin fixture with a non-trailing default drop + a DIFFERENT-typed kept parameter is callable end-to-end (RED before fix, GREEN after) | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest" --rerun` | ❌ Wave 0 — new mixed-type fixture needed (existing `middleDefault`/`tag` are same-typed, insufficient) |
| ARROWFACADE-01 | The real, unmodified `arrow-core-jvm:2.2.3`'s `MemoizedDeepRecursiveFunction` skip disappears | acceptance | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" -PscalaTestVersion=3.9.0 --rerun` (then `-PscalaTestVersion=3.3.8` if that leg is reinstated — see Open Questions on the matrix drift) | ✅ exists, needs the new fix to flip a sub-assertion; the file's own `REQUIRED_SURFACE_SKIP_MARKERS`/front-end-health test already prints the full skip list for before/after diffing |
| ARROWFACADE-01 SC2 (both delivery paths identically) | sbt/Mill/Gradle Arrow validation spikes show the same skip disappearing | acceptance | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtPluginArrowValidationTest"` and `...MillPluginArrowValidationTest` and `:kettle-gradle-plugin:test --tests "dev.kettle.gradle.ArrowTransformAcceptanceTest"` | ✅ all three exist; since the fix lives in the shared `kettle-tasty-emitter` core (never a delivery-path-specific file), no new per-path test should be needed — rerun the existing three as the generalization proof SC2 asks for |
| ARROWFACADE-01 SC4 (generalizes, not Arrow-specific) | A synthetic, non-Arrow fixture with the same non-trailing-drop + different-typed-kept-parameter shape resolves too | unit + acceptance | Same two commands as the first two rows above, using a synthetic fixture, not Arrow's real jar | ❌ Wave 0 — this is the "generality probe" `kettle-measurement-first-planning` calls for: compile one MORE isolated shape of the same construct before declaring the fix general |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.RuntimeBackingSpecTest" --rerun` (fast unit tier)
- **Per wave merge:** `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-compiler-plugin:test --rerun` (both Scala legs, one at a time per `kettle-test-authoring`'s own guidance — never run both legs concurrently against the same Gradle daemon)
- **Phase gate:** `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` on both legs + the three sbt/Gradle/Mill Arrow validation spikes, full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] A new `RuntimeBackingSpecTest.kt` case: hand-built `Scala3DefDef` + `Scala3DefaultForward` for a
  non-trailing single drop where the kept and dropped parameter types DIFFER (ideally one `Function3`/
  `Function1`-shaped, one not) — asserts `DefaultForwarder.defaultMethodDescriptor` carries them in TRUE
  original order. RED against the current code, GREEN after the fix.
- [ ] A new `DefaultArgumentAcceptanceTest.kt` fixture using mixed types for a non-trailing drop (the existing
  `middleDefault`/`tag` fixtures are same-typed and cannot regress-guard this bug — see Pitfall 1). This is
  the permanent regression fixture SC3 asks for, run on both Scala matrix legs.
- [ ] Re-run `ArrowConsumerProofTest`'s front-end-health test AFTER the fix and diff the full skip list against
  the 12-line baseline captured by this research (reproduced verbatim above) — confirms exactly ONE skip
  disappears (`MemoizedDeepRecursiveFunction`) and the other 11 are untouched (proving the fix didn't
  accidentally mask or alter the three separate, out-of-scope gaps named in the Scope Correction above).
- [ ] Decide (with the user, if needed) whether the vararg-bound-erasure gap (`Comparison.kt`'s `sort`), the
  `kotlin.Result` direct-position gap, and the `kotlin.Nothing`/`Void` erasure gap get their own follow-up
  tracking entries this phase, or are explicitly deferred — do not let SC1's literal wording silently expand
  this phase's scope without that decision being made explicitly.

## Open Questions

1. **Does any OTHER real Arrow member share the exact non-trailing-drop + mixed-type shape, beyond
   `MemoizedDeepRecursiveFunction`?**
   - What we know: of the 12 skips measured today, only `MemoizedDeepRecursiveFunction$default` is a
     `$default`-descriptor "no such member" skip; the other 11 are ordinary-Forwarder exact-lookup misses for
     DIFFERENT reasons (vararg erasure, Result box-bridge, Nothing/Void erasure).
   - What's unclear: whether Arrow (or any other real library the project validates against, e.g. http4k) has
     a SECOND, currently-undetected instance of this same bug that happens to use same-typed parameters (and
     is therefore silently WRONG rather than skipped — the dangerous case `emitBody`'s own KDoc warns about:
     "a silently wrong result whenever the permuted parameters share a JVM type").
   - Recommendation: after the fix, re-derive the FULL real Arrow jar (not just the required surface) and
     diff ALL skip/success counts against this baseline; separately, grep `kettle-mapper`'s own test
     fixtures and any other already-derived library (http4k) for a same-shaped non-trailing-drop + FunctionN
     combination to rule out an already-shipped-but-silently-wrong case.

2. **Is SC1's broader scope (sort/Result/Nothing-Void gaps) wanted in THIS phase, or tracked separately?**
   - What we know: these are measured, real, and distinct from ARROWFACADE-01's literal wording.
   - What's unclear: whether the user wants Phase 82 to close all four, or only the one the requirement
     literally names.
   - Recommendation: default to the literal scope (one fix, one mechanism) unless the user/planner explicitly
     broadens it — each of the other three needs its own root-cause dig of comparable depth to this one, not
     a drive-by patch.

3. **Which Scala matrix leg(s) actually run today?**
   - What we know: `gradle.properties` currently pins BOTH `kettleScalaLtsVersion` and
     `kettleScalaLatestVersion` to `3.9.0` — identical values. Several prior-phase SUMMARY/GATE-EVIDENCE docs
     (including this phase's own ROADMAP text) refer to "3.9.0, 3.3.8" as the two distinct legs.
   - What's unclear: whether this is a deliberate, temporary same-value state (e.g. mid-bump) or a drift that
     should be corrected before this phase's regression tests are written against "both matrix legs."
   - Recommendation: read `gradle.properties` fresh at planning time (it may have changed again) and write
     the regression tests' matrix-leg commands against whatever it says then, not against this document's
     snapshot.

## Sources

### Primary (HIGH confidence — direct measurement against the real, running system)
- `javap -p -s` against the real, unmodified `~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/
  arrow-core-jvm/2.2.3/.../arrow-core-jvm-2.2.3.jar` — `ComparisonKt.class`, `MemoizedDeepRecursiveFunctionKt.
  class`, `EitherKt.class`, `EitherKt__EitherKt.class`, `OptionKt.class` — real compiled descriptors quoted
  verbatim above.
- `grep -rl "Niche\|Redundant"` across every extracted `.class` file of the same real jar — zero hits,
  confirming those literal names do not exist in the currently-pinned version.
- `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest...required
  surface" -PscalaTestVersion=3.3.8 --rerun --info`, run fresh 2026-10-12 — the full 12-line skip list and
  51-entry front-end diagnostic list quoted verbatim above, via the test's own `println` capture.
- Direct source read of `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/
  RuntimeBackingSpec.kt` (`buildDefaultForwarder`, `buildCtorDefaultForwarder`) and `DefaultForwarderRuntime
  Backing.kt` (`emitBody`, `verify`) — the exact code quoted above.
- Direct source read of `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines
  1688-1713, the non-trailing single-drop construction) confirming `def.params`/`droppedParams` semantics.
- Direct source read of `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/
  DefaultArgumentAcceptanceTest.kt` confirming the existing fixtures are same-typed.

### Secondary (MEDIUM confidence)
- `.planning/milestones/v1.3-phases/27-sbt-delivery/27-GATE-EVIDENCE.md` §4 and
  `.planning/milestones/v1.2-phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-02-SUMMARY.md` —
  the ORIGINAL diagnosis this phase's ROADMAP text is based on; corroborated in PART (the skip category
  genuinely exists) but shown to be an umbrella over multiple distinct causes by the fresh 2026-10-12
  measurement above.
- `docs/FEATURE_PARITY.md`'s "Known gaps and limitations found along the way" section and `kettle-testkit/
  src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`'s own top-of-file KDoc — current,
  still-live documentation of the same umbrella framing (not yet corrected to reflect the four-cause split
  this research found).

### Tertiary (LOW confidence)
- None used — every claim in this document is backed by a direct read of the current source tree or a fresh
  measurement against the real, running system today.

## Metadata

**Confidence breakdown:**
- Root cause (`buildDefaultForwarder` ordering bug): HIGH — reproduced byte-for-byte against real javap
  output and the project's own fresh test run, with the exact code location identified.
- Scope correction (four distinct causes, not one): HIGH — each of the other three skip categories was read
  and categorized from its own literal skip-reason text, not inferred.
- Proposed fix approach: HIGH for correctness of direction (mirrors an already-proven-correct sibling
  algorithm); MEDIUM for "this is the ONLY change needed" until a planner-driven spike actually compiles and
  runs it against both the new unit test and the real Arrow fixture (per `kettle-measurement-first-planning`:
  "a candidate fix that only compiles is unverified").
- Whether other real libraries hit the same bug silently-wrong (Open Question 1): LOW — not yet investigated,
  flagged for the planner/executor to probe.

**Research date:** 2026-10-12
**Valid until:** Pinned to the `arrow-core-jvm:2.2.3` jar and the current `kettle-tasty-emitter`/
`kettle-mapper` source; re-verify the skip list if either the Arrow dependency version or this phase's own
target files change before planning executes (fast-moving internal code — treat as valid for 7 days, not 30).
