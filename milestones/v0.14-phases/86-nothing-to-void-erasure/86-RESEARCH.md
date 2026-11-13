# Phase 86: Nothing-to-Void Erasure - Research

**Researched:** 2026-10-16
**Domain:** Kettle's JVM-descriptor erasure table (`kettle-mapper`/`kettle-tasty-emitter`), `kotlin.Nothing` erasure
**Confidence:** HIGH — root cause isolated to one literal table entry (duplicated in two hand-synced files), reproduced against real kotlinc 2.4.20 and the real published `arrow-core-jvm:2.2.3` jar in this session; zero existing test relies on the wrong value.

## User Constraints

No `CONTEXT.md` exists for this phase (`.planning/phases/86-nothing-to-void-erasure/` was empty before this research). No locked decisions or discretion areas to carry forward; plan from this research directly.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| ERASURE-02 | `Nothing` erases to `java.lang.Void` (matching kotlinc's own real erasure) instead of `scala.runtime.Nothing$` wherever Kettle derives a `Nothing`-typed parameter or return, closing the erasure mismatch found in parts of Arrow's `Raise` DSL during v0.13 Phase 82. | Root cause measured and isolated (see Summary below): both `REFERENCE_ALIASES` tables map `"scala.Nothing"` to `"Lscala/runtime/Nothing$;"` instead of `"Ljava/lang/Void;"`. Confirmed against real kotlinc 2.4.20 (in-process compile + `javap`) and the real `arrow-core-jvm:2.2.3` jar (`javap` on the real jar, and a live `DerivedJarAssembler.assemble` run showing exactly 2 of 10 current skip entries are this bug). |

</phase_requirements>

## Summary

The gap is real, narrow, already root-caused, and — unlike Phase 85's bug — is a pure literal-value defect, not a control-flow/recursion defect. Both hand-synced erasure tables (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`'s `REFERENCE_ALIASES` and `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`'s `REFERENCE_ALIASES`) contain the identical wrong row today:

```kotlin
"scala.Nothing" to "Lscala/runtime/Nothing$;",
```

Real kotlinc 2.4.20 erases `Nothing` to `java.lang.Void` (`Ljava/lang/Void;`) in both parameter and return position — measured three independent ways in this session:

1. **Isolated fixture, this session**: `fun impossible(): Nothing = throw IllegalStateException()` compiled in-process via `KettleCompilation.compile(...)` (the project's own kctfork-based real-kotlinc harness) and read with `javap -p -s` → `descriptor: ()Ljava/lang/Void;`. `fun takesNothing(x: Int, n: Nothing): Int = x` → `descriptor: (ILjava/lang/Void;)I`. Both parameter and return position confirmed, independent of Arrow.
2. **Real `arrow-core-jvm:2.2.3` jar, `javap -p -s` directly on the published jar** (same jar already resolved in `~/.gradle/caches`, same one `ArrowConsumerProofTest` uses):
   - `arrow.core.raise.RaiseKt.getValue(RaiseAccumulate.Value<? extends A>, java.lang.Void, KProperty<?>)` → `descriptor: (Larrow/core/raise/RaiseAccumulate$Value;Ljava/lang/Void;Lkotlin/reflect/KProperty;)Ljava/lang/Object;` — `Nothing` in PARAMETER position.
   - `arrow.core.raise.context.RaiseContextualKt.raise(Raise<? super Error>, Error)` → `descriptor: (Larrow/core/raise/Raise;Ljava/lang/Object;)Ljava/lang/Void;` — `Nothing` in RETURN position.
3. **Real, unmodified Kettle pipeline, live `DerivedJarAssembler.assemble` run over the real `arrow-core-jvm:2.2.3` jar** (ran `ArrowConsumerProofTest`'s existing front-end-health test in this session, captured from the JUnit XML's `system-out`): the real `d.skipped` list currently has exactly **10 entries**, of which exactly **2** are this bug —
   - `arrow/core/raise/RaiseKt$package$.getValue expected arrow/core/raise/RaiseKt.getValue(Larrow/core/raise/RaiseAccumulate$Value;Lscala/runtime/Nothing$;Lkotlin/reflect/KProperty;)Ljava/lang/Object;, but that host declares under 'getValue': [getValue(Larrow/core/raise/RaiseAccumulate$Value;Ljava/lang/Void;Lkotlin/reflect/KProperty;)Ljava/lang/Object;]`
   - `arrow/core/raise/context/RaiseContextualKt$package$.raise expected arrow/core/raise/context/RaiseContextualKt.raise(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing$;, but that host declares under 'raise': [raise(Larrow/core/raise/Raise;Ljava/lang/Object;)Ljava/lang/Void;]`

   These are byte-for-byte the two symbols the ROADMAP's own SC1 names (`RaiseKt.getValue`/`RaiseContextualKt.raise`), confirming the ROADMAP's citation is accurate and current. The OTHER 8 entries in the same list are unrelated: 5 are `kotlin.Result` direct-position mismatches (`Result$package$.flatMap`, `RaiseKt.result`/`toResult` x2, `RaiseContextualKt.result`) and 2 "no such member" entries belonging to that same `kotlin.Result` family — all owned by `VALCLASS-12` (Phase 88), explicitly a *different*, already-shipped-representability re-diagnosis; 1 is `RaiseContextualKt.bind`'s overload-set ambiguity, owned by `RAISE-01` (also Phase 88). None of those 8 involve `Nothing`/`Void` and none should be touched by this phase.

**Why this is "a different root cause than Phase 85's" (per the ROADMAP's own framing), despite living in the same two files**: Phase 85's bug was a *control-flow* defect — a recursive call silently dropping a caller-supplied parameter (`typeParamBounds`) one hop into the `Array` branch. This phase's bug is a *pure data* defect — a static `Map<String,String>` literal (`REFERENCE_ALIASES`) holding the wrong string for one key, reached directly by a flat map lookup with **no recursion, no branch logic, and no parameter-threading involved at all**. The fix is not "forward a map correctly"; it is "correct one literal value, written twice."

**Primary recommendation:** Change `"scala.Nothing" to "Lscala/runtime/Nothing$;"` to `"scala.Nothing" to "Ljava/lang/Void;"` in both `REFERENCE_ALIASES` maps (`JvmDescriptors.kt` and `JvmErasure.kt`), add targeted unit coverage pinning the corrected value plus a table-agreement test (SC2), and add a real end-to-end acceptance test exercising Arrow's actual `RaiseKt.getValue`/`RaiseContextualKt.raise` through a real derived facade and a real Scala 3 consumer call (SC1), then re-measure `ArrowConsumerProofTest`'s `d.skipped` list to confirm exactly these 2 entries are gone and the other 8 (owned by Phase 88) are unaffected (SC3).

## Standard Stack

Not applicable in the usual sense — this is an internal engine erasure-table fix, not new third-party dependency selection. No new libraries are needed.

**Version verification (pinned, already in `gradle.properties`, re-confirmed this session):**
- `kettleKotlinVersion=2.4.20` — the real kotlinc used for all ground-truth measurement in this research (confirmed via `javap` against a real in-process `KettleCompilation.compile(...)` output in this session).
- `kettleScalaLtsVersion=kettleScalaLatestVersion=3.9.0` — single Scala leg (commit `8c34f2c8`, 2026-10-02). Do not reintroduce a second `-PscalaTestVersion` leg anywhere in plans or gates.
- `io.arrow-kt:arrow-core:2.2.3` (resolves to `arrow-core-jvm:2.2.3`) — already a test-only dependency wired into `ArrowConsumerProofTest` via `kettle.arrowCore.files`. No new dependency needed; the real jar already sits in `~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/arrow-core-jvm/2.2.3/`.

## Architecture Patterns

### Where the bug lives (production source, not `.planning/`)

```kotlin
// kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt (line 46)
private val REFERENCE_ALIASES: Map<String, String> = mapOf(
    "scala.Any" to OBJECT_DESCRIPTOR,
    "scala.AnyRef" to OBJECT_DESCRIPTOR,
    "java.lang.Object" to OBJECT_DESCRIPTOR,
    "scala.Nothing" to "Lscala/runtime/Nothing$;",   // <-- BUG: should be "Ljava/lang/Void;"
    "scala.Null" to "Lscala/runtime/Null$;",          // <-- unaffected sibling, do NOT touch (see below)
)

// kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt (line 48) -- documented, deliberate duplicate
private val REFERENCE_ALIASES: Map<String, String> = mapOf(
    "scala.Any" to OBJECT_DESCRIPTOR,
    "scala.AnyRef" to OBJECT_DESCRIPTOR,
    "java.lang.Object" to OBJECT_DESCRIPTOR,
    "scala.Nothing" to "Lscala/runtime/Nothing$;",   // <-- SAME bug, in the hand-synced duplicate
    "scala.Null" to "Lscala/runtime/Null$;",
)
```

Both maps are reached from the plain, non-applied, non-type-param `else` branch of `descriptorOf` — a flat `PRIMITIVES[...] ?: REFERENCE_ALIASES[...] ?: ...` lookup chain, with **no recursion** on this path. This is the simplest possible fix shape: a one-line value change, duplicated in two files per the project's own documented "keep in sync by hand" policy (see both files' own KDoc, already quoted verbatim in Phase 85's research and still accurate).

### How a `Nothing`-typed member reaches these tables

1. `Scala3TypeMapping.kt`'s `BUILTINS` table already maps `"kotlin.Nothing" to Scala3TypeRef.NOTHING` (line 72), where `Scala3TypeRef.NOTHING = Scala3TypeRef("scala", "Nothing")` (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`, line 79). **This mapping is correct and must stay unchanged** — it controls the TASTY-level FACADE signature a real `scalac` sees (idiomatic Scala `Nothing`, matching what a real Scala method declared to return `Nothing` would look like; Scala 3 has its own native bottom type with the same name and the same subtype-of-everything semantics, so this is the right FACADE-side choice).
2. Separately, when Kettle computes the HOST method descriptor (what the derived runtime-backing forwarder expects the real, already-compiled member to look like, so it can find and link to it — the same `RuntimeBackingSpec`/`DerivedJarAssembler` mechanism Phase 85's research describes), that computation runs the SAME `Scala3TypeRef("scala", "Nothing")` ref through `descriptorOf`'s `REFERENCE_ALIASES` lookup, which is where today's wrong literal lives. The FACADE/TASTY side (step 1) and the HOST/JVM-descriptor side (step 2) are genuinely separate concerns computed from the same `Scala3TypeRef`, and only the second one is wrong.
3. This confirms the fix is confined exactly to `descriptorOf`'s own table in both files — the mapper's `Scala3TypeMapping.kt` BUILTINS entry, and every existing test pinning it (`Scala3TypeMappingTest.kt` line 39: `"kotlin.Nothing" to "scala.Nothing"`), are correct today and must NOT be touched.

### The negative control: `scala.Null` must stay untouched

`REFERENCE_ALIASES["scala.Null"] = "Lscala/runtime/Null$;"` is the adjacent row in both tables. Grepped this session: **no production code anywhere in `kettle-mapper/src/main` or `kettle-tasty-emitter/src/main` ever constructs a `Scala3TypeRef("scala", "Null")`** — there is no `kotlin.Null`-equivalent BUILTINS entry, because Kotlin has no source-level bottom-null type analogous to Scala's `Null`. This row is dead for any Kotlin-originated derivation today (likely defensive, mirroring `descriptorOf`'s general-purpose design). It is NOT part of this bug and NOT named by ERASURE-02 or the ROADMAP — leave it exactly as-is. A fix that also "corrects" this row would be scope creep with no measured justification.

### Recommended test harness for the end-to-end acceptance proof (SC1/SC3)

Reuse `ArrowConsumerProofTest.kt`'s already-wired harness exactly as Phase 85's closing plan (85-02) did for `Comparison.sort`:
- The real, unmodified `arrow-core-jvm:2.2.3` jar is already derived by `derived(tmp)` / the front-end-health test (`the real arrow-core-jvm jar derives with zero front-end diagnostics or runtime-backing skips touching its required surface`), which already prints the full `d.skipped` list. No new plumbing needed — add a measured-literal marker constant (mirroring `COMPARISON_SORT_VARARG_SKIP_MARKER`'s pattern) for each of the two Nothing-related skip entries' literal descriptor fragment, and a test asserting their absence post-fix (mirroring 85-02's `d.skipped` before/after re-measurement pattern, `kettle-measurement-first-planning`'s "disproved premises" rule: re-measure, don't assume).
- For SC1's "real Scala 3 consumer... executes correctly on a real JVM" requirement, add a real consumer call through the derived facade. Candidate shapes to verify in planning (not yet measured which is more ergonomic from Scala):
  - `RaiseContextualKt.raise` (return position): a real `Raise` context receiver call via Arrow's context-parameter mechanism that triggers `raise(...)` and is caught, proving the forwarder links and executes (mirrors the existing `ArrowConsumerProofTest` `Either`/`Option` pattern of calling real Arrow functions from genuine Scala 3 source).
  - `RaiseKt.getValue` (parameter position): a direct static call `RaiseKt.getValue(accumulateValue, null, kProperty)` passing `null` for the `Void` parameter (the only possible value, since `Void` has no instances besides `null`) — needs a real `KProperty` instance, which may need its own small glue fixture (similar to `arrowGlueFixtureJar`) rather than being directly callable from idiomatic Scala 3 `by`-delegation syntax (Scala's own delegate-property desugaring is structurally different from Kotlin's, so a literal method call, not `by`, is the realistic shape). **Open question for planning** — see below.

### Anti-Patterns to Avoid

- **Touching `REFERENCE_ALIASES["scala.Null"]`.** Unrelated, unreached by any Kotlin-originated derivation, not named by ERASURE-02. Leave it exactly as it is (negative control, confirmed via grep in this session).
- **Touching `Scala3TypeMapping.kt`'s `"kotlin.Nothing" to Scala3TypeRef.NOTHING` BUILTINS entry.** This is the correct FACADE/TASTY-side mapping and is independently pinned by `Scala3TypeMappingTest.kt`. The bug is only in the HOST/JVM-descriptor side (`descriptorOf`'s `REFERENCE_ALIASES`), a different, downstream computation from the same ref.
- **Assuming this phase must also fix the `kotlin.Result`-family or `bind`-ambiguity skip entries** that show up in the same `d.skipped` list. Those 8 of the 10 current entries are explicitly owned by Phase 88 (`VALCLASS-12`/`RAISE-01`, see `.planning/ROADMAP.md`'s Phase 88 section and `.planning/REQUIREMENTS.md`'s Scope Note) and must stay untouched by this phase's plan.
- **Assuming there is a literal allowlist/skip-list data structure to edit.** Same mechanism Phase 85's research already documented: `DerivedJarAssembler`'s own `DerivedJar.skipped: List<String>` is populated dynamically whenever a forwarder's computed HOST descriptor doesn't match a real member. SC3 is a re-measurement, not a config edit.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Measuring real kotlinc erasure for a new shape | A fresh ad-hoc `kotlinc` CLI invocation (fails with `NoClassDefFoundError` — the standalone CLI needs the full dist classpath) | `KettleCompilation.compile(...)` (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`), the project's kctfork-based in-process real-kotlinc harness | Already wired to the pinned `kettleKotlinVersion`; this session used it directly and it worked first try |
| A real end-to-end Nothing-erasure proof | A brand-new consumer-proof harness | Extend `ArrowConsumerProofTest.kt` | The harness (real derive, real `-Werror` Scala 3 compile, real JVM execution) already exists and already surfaces exactly the two target skip entries |

**Key insight:** every piece of plumbing this phase needs (real-kotlinc test harness, real-Arrow-jar test harness, real-Scala-consumer proof harness) already exists and already reproduces the exact bug this session measured. This is a pure "one-line-times-two table-value fix + extend an existing test" phase, structurally simpler than Phase 85 (no recursion/threading logic to reason about at all).

## Common Pitfalls

### Pitfall 1: Conflating this bug with Phase 85's vararg-bound erasure bug because both live in the same two files
**What goes wrong:** Assuming the same kind of "forward a map through a recursive call" fix applies here.
**Why it happens:** Both bugs surfaced in the same Arrow `Raise`-DSL sweep (v0.13 Phase 82) and live in the same two hand-synced tables.
**How to avoid:** This bug is reached by a flat, non-recursive map lookup (`REFERENCE_ALIASES[ref.dottedName]`) on the `else` branch of `descriptorOf`/`JvmErasure.descriptorOf`, entirely separate from the `Array`/type-param branches Phase 85 fixed. The fix is "correct a literal value," not "fix a recursion."
**Warning signs:** A plan describing "forwarding a map" or "threading bounds" for this phase is describing the wrong mechanism.

### Pitfall 2: Fixing only `JvmDescriptors.kt` and leaving `JvmErasure.kt`'s duplicate out of sync
**What goes wrong:** The documented "keep in sync by hand" duplicate pair diverges.
**Why it happens:** Exactly as Phase 85's research warned: `JvmErasure`'s only production caller (`overloadKey`) may not currently reach a `Nothing`-typed parameter/return in its default-argument-collision-guard role, so a one-sided fix would not fail any CURRENT test — but the files' own KDoc makes the two tables a standing, explicit sync contract regardless of current reachability.
**How to avoid:** Mirror the one-line value fix into both files in the same commit, and add equivalent `JvmErasureTest` coverage even if no current production caller is confirmed to reach a `Nothing`-typed shape through `overloadKey`.
**Warning signs:** A `git diff` touching only `kettle-tasty-emitter/` for this bug, with no corresponding `kettle-mapper/JvmErasure.kt` change — exactly the same grep-for-duplicates discipline Phase 85's research established, now also needed here.

### Pitfall 3: Assuming kotlinc's standalone CLI is the right ground-truth tool
**What goes wrong:** Running `java -jar kotlin-compiler-2.4.20.jar ...` directly fails with `NoClassDefFoundError`.
**Why it happens:** The real `kotlinc` shell script wires a much larger classpath than a bare `java -jar`/`java -cp` invocation reconstructs (confirmed by Phase 85's research; not independently re-tested this session since `KettleCompilation.compile(...)` was used directly and worked).
**How to avoid:** Use `KettleCompilation.compile(...)` instead.

### Pitfall 4: Treating the full 10-entry `d.skipped` list as all belonging to this phase
**What goes wrong:** Writing an acceptance test that asserts `d.skipped.isEmpty()` after the fix, which will fail because 8 unrelated entries (owned by Phase 88) remain.
**Why it happens:** All 10 entries currently print together in one list from the same `println`, and the ROADMAP/docs prose groups "parts of Arrow's `Raise` DSL" loosely across several distinct root causes (`kotlin.Result`, `Nothing`, `bind` overload ambiguity).
**How to avoid:** Assert the absence of the two specific, measured marker fragments (`RaiseKt.getValue(...Lscala/runtime/Nothing$;...)` host-expectation text, `RaiseContextualKt.raise(...)Lscala/runtime/Nothing$;` host-expectation text), not list emptiness. This mirrors `kettle-measurement-first-planning`'s "narrow the criterion to the one measured cause" rule and Phase 85's own `COMPARISON_SORT_VARARG_SKIP_MARKER` pattern exactly.
**Warning signs:** A test or plan acceptance criterion written as `d.skipped.size` dropping to a specific smaller number, rather than checking for the absence of specific marker substrings — a brittle count assumption that would also need Phase 88 to land first.

## Code Examples

### The measured bug (current, unmodified tree)

```kotlin
// kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt, line 46
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt, line 48 (identical, hand-synced duplicate)
"scala.Nothing" to "Lscala/runtime/Nothing$;",   // WRONG -- kotlinc erases Nothing to java.lang.Void
```

Candidate fix (not yet applied — reverted in this session per instructions, this is the literal recommended change):

```kotlin
"scala.Nothing" to "Ljava/lang/Void;",   // matches kotlinc's own real erasure
```

### Real kotlinc 2.4.20 ground truth (measured this session, isolated fixture via `KettleCompilation.compile(...)`, `javap -p -s`)

```
public final class probe.ProbeKt {
  public static final java.lang.Void impossible();
    descriptor: ()Ljava/lang/Void;

  public static final int takesNothing(int, java.lang.Void);
    descriptor: (ILjava/lang/Void;)I
}
```

### Real `arrow-core-jvm:2.2.3` ground truth (measured this session, `javap -p -s` directly on the real published jar)

```
public final class arrow.core.raise.RaiseKt {
  public static final <A> A getValue(arrow.core.raise.RaiseAccumulate$Value<? extends A>, java.lang.Void, kotlin.reflect.KProperty<?>);
    descriptor: (Larrow/core/raise/RaiseAccumulate$Value;Ljava/lang/Void;Lkotlin/reflect/KProperty;)Ljava/lang/Object;
}

public final class arrow.core.raise.context.RaiseContextualKt {
  public static final <Error> java.lang.Void raise(arrow.core.raise.Raise<? super Error>, Error);
    descriptor: (Larrow/core/raise/Raise;Ljava/lang/Object;)Ljava/lang/Void;
}
```

### Current (pre-fix) real Kettle derivation skip entries (measured this session, via `ArrowConsumerProofTest`'s existing front-end-health test, JUnit XML `system-out`)

```
kettle: arrow/core/raise/RaiseKt$package$.getValue expected
  arrow/core/raise/RaiseKt.getValue(Larrow/core/raise/RaiseAccumulate$Value;Lscala/runtime/Nothing$;Lkotlin/reflect/KProperty;)Ljava/lang/Object;,
  but that host declares under 'getValue':
  [getValue(Larrow/core/raise/RaiseAccumulate$Value;Ljava/lang/Void;Lkotlin/reflect/KProperty;)Ljava/lang/Object;]

kettle: arrow/core/raise/context/RaiseContextualKt$package$.raise expected
  arrow/core/raise/context/RaiseContextualKt.raise(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing$;,
  but that host declares under 'raise':
  [raise(Larrow/core/raise/Raise;Ljava/lang/Object;)Ljava/lang/Void;]
```

(Full list has 10 entries; the other 8 belong to `kotlin.Result`-direct-position (`VALCLASS-12`) and `bind` overload ambiguity (`RAISE-01`), both out of scope for this phase — see Phase 88 in `.planning/ROADMAP.md`.)

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| `scala.Nothing`'s HOST-side JVM descriptor hardcoded to `Lscala/runtime/Nothing$;` (a real Scala runtime class, correct for a genuine Scala-authored `Nothing`-returning method, but never what kotlinc actually emits) | Corrected to `Ljava/lang/Void;`, matching kotlinc's real erasure of `kotlin.Nothing` | This phase (not yet landed) | Unblocks the 2 of 10 currently-skipped Arrow `Raise`-DSL facade members whose only mismatch is this one descriptor value |

**Deprecated/outdated:** None — this is a pure bug-fix phase, not a migration.

## Open Questions

1. **Exact consumer-call shape for `RaiseKt.getValue`'s SC1 proof (parameter position).**
   - What we know: the real method is `getValue(RaiseAccumulate.Value<? extends A>, Void, KProperty<?>): Object`, callable directly as a static method from Scala with `null` for the `Void` argument. Kotlin's own idiomatic call site uses `by`-delegation syntax, which Scala 3 does not share structurally.
   - What's unclear: whether a direct static-method call (`RaiseKt.getValue(accumulateValue, null, someKProperty)`) is the intended/realistic proof shape for SC1, or whether a dedicated Kotlin glue fixture (mirroring `arrowGlueFixtureJar`'s existing pattern) that exercises the REAL `by`-delegation usage from Kotlin, then calls the resulting Kotlin function from Scala, is more faithful to how this member is actually used in practice.
   - Recommendation: start with the direct static call (simplest, proves the forwarder links and executes on a real JVM, matching the literal SC1 wording "calls a Kotlin package-facade member... and it executes correctly"), and treat a `by`-delegation-shaped glue fixture as a stretch goal only if the direct call doesn't fully satisfy the planner's own acceptance-criteria wording.

2. **Does `ArrowConsumerProofTest`'s class-level KDoc need its "Nothing" mention removed once fixed, and does `docs/FEATURE_PARITY.md`'s Known-gap bullet (lines 274-277) need removing in the SAME shape 85-02 removed the `Comparison.sort` bullet?**
   - What we know: `docs/FEATURE_PARITY.md` lines 270-273 (the adjacent `kotlin.Result` bullet) must stay — that's Phase 88's gap, not this phase's. Lines 274-277 (the `Nothing` bullet) name exactly `RaiseKt.getValue`/`RaiseContextualKt.raise` and must be corrected once this phase's fix lands and is re-measured.
   - What's unclear: nothing really — this follows the exact precedent 85-02 already set (remove the Known-gap bullet, extend/add a Validated row with test citations, re-run the single-leg closing gate with fresh worktree reproductions per `kettle-gsd-phase-workflow`).
   - Recommendation: mirror 85-02's docs-correction task structure exactly.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via `libs.junit.jupiter` / `libs.junit.platform.launcher` — already declared in every touched module's `build.gradle.kts` |
| Config file | Gradle `build.gradle.kts` per module (no standalone JUnit config file); `gradle.properties` pins `kettleKotlinVersion=2.4.20`, single Scala leg `3.9.0` |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest" -q` (unit-level, seconds) |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| ERASURE-02 | `JvmDescriptors.descriptorOf`'s `REFERENCE_ALIASES["scala.Nothing"]` erases to `Ljava/lang/Void;` | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest"` | ✅ exists, ❌ Wave 0 needs a new `Scala3TypeRef.NOTHING` case added |
| ERASURE-02 | `JvmErasure.descriptorOf`'s `REFERENCE_ALIASES["scala.Nothing"]` mirrors the same fix (documented duplicate-sync policy) | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest"` | ✅ exists, ❌ Wave 0 needs a new `Scala3TypeRef.NOTHING` case added |
| ERASURE-02 (SC2) | Both erasure tables agree on `Nothing`'s descriptor (table-agreement test) | unit | New test, either in `JvmDescriptorsTest`/`JvmErasureTest` or a small new cross-check test | ❌ Wave 0 — no existing test asserts the two `REFERENCE_ALIASES` maps agree; needs adding (SC2's literal wording) |
| ERASURE-02 (SC1) | A real Scala 3 consumer calls `RaiseKt.getValue`/`RaiseContextualKt.raise` through the derived real-Arrow facade with a real `Nothing`/`Void`-shaped signature, on a real JVM | consumer-proof (integration) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ harness exists, ❌ Wave 0 needs 1-2 new test methods (see Open Question 1) |
| ERASURE-02 (SC3) | Arrow's real `RaiseKt.getValue`/`RaiseContextualKt.raise` skip entries are re-measured against real published Arrow and no longer appear in `d.skipped` | integration (real third-party jar) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ harness exists, ❌ Wave 0 needs 2 new measured-marker constants (mirroring `COMPARISON_SORT_VARARG_SKIP_MARKER`) + an absence assertion |
| ERASURE-02 (no regression) | `scala.Null`'s erasure, and every other `REFERENCE_ALIASES`/`PRIMITIVES` row, stays unchanged | regression | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest"` (existing tests, zero new assertions needed — just must stay green) | ✅ exists, no gap |
| ERASURE-02 (no regression) | The 8 unrelated `kotlin.Result`/`bind`-ambiguity skip entries (owned by Phase 88) are unaffected | regression | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` (re-run the existing front-end-health test, diff the full list) | ✅ exists, ❌ Wave 0 should add an explicit assertion that these 8 are still present/unaffected, not just absence of the 2 target entries |

### Sampling Rate
- **Per task commit:** the quick run command above (`JvmDescriptorsTest` + `JvmErasureTest`), seconds.
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --continue`, plus `:kettle-testkit:test --tests "*Arrow*"` once the fixture/consumer tests are added.
- **Phase gate:** full suite green (`:kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue`) before `/gsd:verify-work`. Per `kettle-gsd-phase-workflow`, expect the single-leg closing gate (`./gradlew build --continue`) to run roughly an hour; reproduce every pre-existing failure fresh in a disposable worktree against this phase's own pre-phase base commit, not by citing Phase 85's own reproduction (different base).

### Wave 0 Gaps
- [ ] `JvmDescriptorsTest.kt` — add a dedicated case: `JvmDescriptors.descriptorOf(Scala3TypeRef.NOTHING)` erases to `"Ljava/lang/Void;"`, not `"Lscala/runtime/Nothing$;"`.
- [ ] `JvmErasureTest.kt` — mirror the identical case for the hand-synced duplicate's own `REFERENCE_ALIASES` table.
- [ ] A table-agreement test for SC2's literal wording ("Both erasure tables... updated in sync, confirmed by a test that pins the two tables' agreement") — likely a small parameterized test over every `PRIMITIVES`/`REFERENCE_ALIASES` key shared between both files, or at minimum a dedicated `Nothing`-specific agreement assertion.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` — two new measured-marker constants (mirroring `COMPARISON_SORT_VARARG_SKIP_MARKER`'s pattern) for the `RaiseKt.getValue`/`RaiseContextualKt.raise` pre-fix skip text; an absence assertion post-fix; and 1-2 new test methods driving a real Scala 3 consumer call through the derived facade (resolve Open Question 1 on exact call shape during planning).
- [ ] Docs: `docs/FEATURE_PARITY.md`'s "`Nothing` erased to `scala.runtime.Nothing$`..." Known-gap bullet (lines 274-277, currently "Not yet fixed") needs removing/replacing with a Validated row once the fix lands and is re-measured, mirroring 85-02's precedent exactly. The adjacent `kotlin.Result` bullet (lines 270-273) must NOT be touched — different phase, different gap.

## Sources

### Primary (HIGH confidence — direct measurement on real artifacts, this session)
- Real pinned kotlinc 2.4.20, compiled in-process via `KettleCompilation.compile(...)` (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`), inspected with `javap -p -s` on the real compiled `.class` output — produced the `()Ljava/lang/Void;` / `(ILjava/lang/Void;)I` ground truth for an isolated, non-Arrow fixture.
- Real published `arrow-core-jvm:2.2.3` jar (`~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/arrow-core-jvm/2.2.3/.../arrow-core-jvm-2.2.3.jar`), inspected with `javap -p -s` directly on `arrow/core/raise/RaiseKt.class` and `arrow/core/raise/context/RaiseContextualKt.class` — confirmed the real `getValue`/`raise` descriptors.
- A live, in-session, unmodified run of `ArrowConsumerProofTest`'s existing front-end-health test (`./gradlew :kettle-testkit:test --tests "...ArrowConsumerProofTest.the real arrow-core-jvm jar derives..."`), read from `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.ArrowConsumerProofTest.xml`'s captured `system-out` — the real, current, 10-entry `d.skipped` list, confirming exactly which 2 entries are this bug and which 8 are not.
- Direct read of production source: `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`, `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`.
- Existing test files read directly: `JvmDescriptorsTest.kt`, `JvmErasureTest.kt`, `Scala3TypeMappingTest.kt`, `ArrowConsumerProofTest.kt`.
- `.planning/phases/85-bounded-vararg-element-erasure/85-RESEARCH.md`, `85-01-SUMMARY.md`, `85-02-SUMMARY.md` — read in full for the research/fix/closing pattern this phase mirrors, and for confirmation that Phase 85's own fix did not touch the `REFERENCE_ALIASES` table at all (zero overlap risk between the two phases' production-code changes).
- `.planning/ROADMAP.md` (Phases 85-88), `.planning/REQUIREMENTS.md` (Scope Note + `ERASURE-02`/`VALCLASS-12`/`RAISE-01` entries), `.planning/PROJECT.md` (Target features + Active sections), `docs/FEATURE_PARITY.md` (the two adjacent Known-gap bullets) — read in full for scope boundaries between this phase and Phase 88.
- A full repo grep confirming zero other production-code references to `Nothing$`, `runtime.Nothing`, `java.lang.Void`, or `java/lang/Void` outside the two `REFERENCE_ALIASES` tables and test/example fixture source — confirming the fix is confined to exactly these two literal table entries.

### Secondary (MEDIUM confidence)
- None needed — every claim in this document was verified directly against production source or a real measurement in this session.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — no new dependencies, HIGH confidence the existing pinned versions (`kettleKotlinVersion=2.4.20`, `arrow-core:2.2.3`, Scala `3.9.0`) are correct and already in use.
- Architecture / root cause: HIGH — isolated to one literal table value (duplicated in two files), confirmed via three independent real-artifact measurements in this session (isolated kotlinc fixture, real Arrow jar `javap`, live Kettle derivation run).
- Pitfalls: HIGH — each pitfall is grounded in either a direct measurement this session (the 10-entry skip list's exact composition) or an existing, read project convention (`kettle-gsd-phase-workflow`'s gate-reproduction rule, `kettle-measurement-first-planning`'s narrowing rule, Phase 85's own duplicate-sync precedent).

**Research date:** 2026-10-16
**Valid until:** 30 days (stable internal engine code, no external ecosystem churn risk) — re-verify `kettleKotlinVersion`/Arrow version pins if `gradle.properties` changes before this phase is planned, and re-run `ArrowConsumerProofTest`'s front-end-health test if Phase 87 or any other phase lands first and could shift the `d.skipped` list's composition.

## Post-research tree state

All probe artifacts were reverted before handoff:
- No production source was ever modified in this session (only read). `git diff` is empty for all of `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`.
- One scratch test file created during measurement (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/scratch/ScratchNothingProbeTest.kt`) was deleted after use; its containing `scratch/` directory was removed entirely.
- `git status --short` at the end of this research shows only the pre-existing, untouched `.planning/phases/{38,39,40,40.1,57}-*` directories (left exactly as found) plus this new `86-RESEARCH.md`.
