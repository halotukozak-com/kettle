# Phase 87: Default-Argument Arbitrary-Subset Omission - Research

**Correction (2026-10-17, 87-03):** The shipped plan departed from this research in three places: (a)
non-trailing subsets are also combined with trailing suffixes, not enumerated as a pure power set alone;
(b) a `MAX_DEFAULT_SUBSET_CANDIDATES = 64` candidate budget with a silent same-shape fallback replaced the
unconditional power set this research recommended; (c) the `kotlin.Result`-direct-position bridge-index
reindex for a multi-drop sibling is pinned by a mapper-level unit test, not by an acceptance fixture. See
`87-01-PLAN.md`'s own objective for the reasoning behind each. The rest of this file is left as originally
researched.

**Researched:** 2026-10-16
**Domain:** Kettle's default-argument-forwarder machinery -- overload ENUMERATION in `kettle-mapper`
(`KotlinToScala3Mapper.kt`), bytecode-emission/verification in `kettle-tasty-emitter`
(`RuntimeBackingSpec.kt`, `DefaultForwarderRuntimeBacking.kt`)
**Confidence:** HIGH -- the scoping question this phase turns on (does arbitrary multi-parameter
non-trailing omission need a NEW mechanism, or does the EXISTING one already generalize?) was answered by
a real, end-to-end measurement in this session: a temporary ~20-line extension to the mapper's existing
overload-enumeration loop, with ZERO changes to the bytecode-emission/verification layer, made a genuinely
arbitrary (non-contiguous, two-parameter, non-trailing) drop compile with `-Werror`, zero Kettle warnings,
zero runtime-backing skips, and execute correctly on a real JVM through the real kotlinc `$default` bounce
method. The candidate fix was reverted after measurement, per this phase's own instructions.

No `CONTEXT.md` exists yet for this phase (`.planning/phases/87-default-argument-arbitrary-subset-omission/`
was empty before this research ran) -- no locked user decisions or discretion areas to copy verbatim, so
the `<user_constraints>` section is omitted (nothing to put in it).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| DEFARG-06 | An arbitrary, non-trailing, multi-parameter subset of a method/constructor's default-valued parameters can be omitted via Scala named-argument syntax from a real Scala 3 caller, extending the default-argument-forwarding mechanism Phase 82 fixed a bug in. | Root-cause/scoping fully measured this session (see Summary): the restriction to "trailing run" + "single non-trailing index" lives ENTIRELY in two mapper-level overload-enumeration loops (`KotlinToScala3Mapper.kt` lines ~946-968 for constructors, ~1703-1728 for functions/methods) -- the bytecode-emission layer (`RuntimeBackingSpec.buildDefaultForwarder`/`buildCtorDefaultForwarder`, `DefaultForwarderRuntimeBacking.emitBody`) is ALREADY fully mask-generic (confirmed by direct source read: all three walk `0 until totalCount` keyed off an arbitrary `mask` bitmask, with no assumption of contiguity or single-bit-ness) and needed ZERO changes in this session's end-to-end proof. The existing code comments claiming arbitrary-subset omission "needs real Scala default-getters (HASDEFAULT + DEFAULTGETTER)... deferred v2+" are empirically disproven for the measured shape -- see "Scope Correction" below for the one real constraint that DOES bound this (JVM-erasure collision, already defensively handled by the existing `resolveDefaultOverloadCollisions`). |

</phase_requirements>

## Summary

**The headline finding, load-bearing for planning:** Kettle's default-argument forwarder is NOT a native
Scala HASDEFAULT/DEFAULTGETTER mechanism -- it is (and always has been, since the trailing-run feature
first shipped) an **overload-enumeration** mechanism. For every omittable combination Kettle wants to
support, `KotlinToScala3Mapper` synthesizes one additional, fully concrete `Scala3DefDef` sibling carrying
exactly the KEPT parameters (no defaults declared on it at all), paired with a `Scala3DefaultForward`
(`droppedParams`, `mask`) that tells `kettle-tasty-emitter`'s runtime backing which original positions to
fill with a dummy and `INVOKESTATIC` kotlinc's own real `<name>$default` bounce method. Real Scala 3's
own named-argument overload resolution then picks whichever sibling's declared parameter-name set exactly
matches the caller's supplied names -- no new TASTY shape, no `HASDEFAULT`/`DEFAULTGETTER` flags, nothing
`Scala3TreePickler` doesn't already do for an ordinary overload.

Three sibling call sites already build this enumeration today, and **two of the three layers underneath
them are already fully general for an arbitrary bitmask**, confirmed by direct source read (not inferred):

1. `DefaultForwarderRuntimeBacking.emitBody` (bytecode body) -- walks `0 until originalParamCount`,
   checks `forward.mask and (1 shl i)` at every position, pushes a dummy or loads the next supplied slot.
   No assumption of contiguity or cardinality anywhere in this loop.
2. `RuntimeBackingSpec.buildDefaultForwarder` (the real `$default` descriptor Kettle computes to verify
   against kotlinc's actual compiled method) -- walks `0 until totalCount` the IDENTICAL way, reconstructing
   true original parameter order from the mask. This is the exact mechanism Phase 82 (v0.13) fixed a bug in
   (it used to naively concatenate "supplied then dropped," which only coincidentally worked for a trailing
   run); post-82-03 it is mask-generic, confirmed by direct read of the current source (lines 1594-1607).
3. `RuntimeBackingSpec.buildCtorDefaultForwarder` -- reads the full, ALWAYS-correctly-ordered
   `classDef.ctorParams` directly and passes `forward.mask` straight through with no reconstruction at all;
   never shared the ordering bug Phase 82 fixed, and is likewise mask-generic by construction.

The ONLY place still hard-coded to "trailing run" + "exactly one non-trailing index" is the mapper's own
overload-ENUMERATION policy -- which masks it chooses to generate `Scala3DefDef` siblings for, not
anything the runtime-backing layer can or cannot represent:

- Constructors: `KotlinToScala3Mapper.kt` lines 928-968 (`ctorOverloads`) -- a `for (dropCount in
  1..trailingDefaultRun)` loop (trailing suffixes) followed by a `for (index in 0 until
  trailingRunStart) if (...hasDefault)` loop (single non-trailing index only).
- Functions/methods: `KotlinToScala3Mapper.kt` lines 1674-1729 (inside `KFunctionDecl.map`) -- the
  identical two-loop shape, with its own KDoc (lines 1316-1332) and an inline comment (lines 1703-1710)
  explicitly stating the restriction and attributing it to needing "real Scala default-getters (HASDEFAULT
  + DEFAULTGETTER), which would require new Scala3TreePickler work."

**This session measured that claim directly and it does not hold for the shape DEFARG-06 asks for.** A
temporary ~20-line addition to the function-level loop -- generating one extra `Scala3DefDef` sibling per
size->=2 SUBSET of the function's non-trailing defaulted parameter indices (the power-set generalization of
the existing single-index loop, reusing the EXACT SAME `Scala3DefaultForward`/mask shape the single-index
loop already builds) -- was enough, with no other change anywhere in the codebase, to make this real,
end-to-end case pass on the first attempt (after fixing one JVM-type-collision fixture-design mistake, see
below):

```kotlin
// Probe fixture (kettle-compiler-plugin, measured this session, reverted after measurement)
fun multi(a: Int, b: Boolean = true, c: String, d: Double = 2.5, e: Long): String =
    a.toString() + "," + b.toString() + "," + c + "," + d.toString() + "," + e.toString()
```

```scala
// Real Scala 3 consumer (measured this session)
object MultiDropProbe:
  def run: String = multi(a = 1, c = "x", e = 9L)   // drops BOTH b AND d -- non-adjacent, non-trailing, two-parameter
```

Result: `out.kettleWarnings` empty, `out.attribution.runtimeBacking.skipped` empty, consumer compiles under
`-Werror`, and `ScalaOracle.invokeObjectMethod(...)` returned `"1,true,x,2.5,9"` -- i.e. kotlinc's own real
defaults (`true`, `2.5`) were correctly substituted for BOTH omitted, non-adjacent parameters in one call,
on a real JVM, through the real `multi$default` bounce method. (Test XML:
`kettle-compiler-plugin/build/test-results/test/TEST-dev.kettle.plugin.ScratchMultiDropProbeTest.xml`,
captured before revert: `failures="0" errors="0"`, `system-out` shows `kettleWarnings: []` /
`skipped: []`.)

**Scope Correction (load-bearing -- read before planning):** the FIRST fixture attempted (all five
parameters typed `Int`) did NOT prove the mechanism -- it hit a PRE-EXISTING, unrelated erasure collision
(two of the function's own ALREADY-SHIPPED single-non-trailing-drop siblings, `drop-b-only` and
`drop-d-only`, both erase to `(IIII)I` purely because every parameter shares the same JVM type) and
`resolveDefaultOverloadCollisions` correctly refused the second one with a located warning -- exactly its
documented "refuse more, ship less" behavior, firing on a collision that has nothing to do with this
phase's own new multi-drop candidate. This reproduces, in miniature, the exact lesson Phase 82's own
research already documented (same-typed parameters hide/conflate bugs at the descriptor level) and is why
the SECOND, mixed-JVM-type fixture above is the one that actually demonstrates the new mechanism. **Any
regression test or acceptance fixture this phase adds MUST use genuinely different JVM types across the
parameters involved in the targeted multi-drop**, exactly like Phase 82's own `MemoizedDeepRecursiveFunction`
regression fixture and `DefaultArgumentAcceptanceTest`'s existing `MIXED_FIXTURE_SOURCE`.

**The one real, load-bearing constraint on scope: combinatorial growth.** Generalizing "one overload per
single non-trailing index" to "one overload per non-empty SUBSET of non-trailing defaulted indices" is a
power-set generalization: for `D` non-trailing defaulted parameters that is `2^D - 1` new candidate
overloads (minus however many `resolveDefaultOverloadCollisions` defensively refuses for sharing an erased
signature). For the small `D` (2-4) real Kotlin functions typically carry, this is entirely tractable (3,
7, or 15 extra overloads) and exactly what this session measured working. For a pathologically large `D`
this grows fast; **the planner must decide explicitly** whether to (a) generate the full power set
unconditionally and let `resolveDefaultOverloadCollisions`'s existing defensive refusal absorb any erasure
collisions (simplest, reuses 100% existing machinery, matches `copy()`'s own "generate candidates, silently
dedupe by erasure" precedent -- see below), (b) cap subset size at some small `K` (e.g. "up to 3 parameters
omitted together"), or (c) some other bound. Nothing measured this session found a correctness problem with
option (a) at any subset size tested (up to the full non-trailing set); the growth concern is purely about
emitted-overload-count and derivation time for a pathological real-world class, not about any observed
runtime/typechecking failure.

**`copy()`'s own already-shipped mechanism is the closest existing precedent, and SC2 says it must NOT be
touched.** `CaseClassSynthesis.copyOverloads` (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/
CaseClassSynthesis.kt`, lines 63-99) is a STRUCTURALLY DIFFERENT, already-shipped mechanism (it reads
omitted values from the receiver's own fields via `ALOAD 0; GETFIELD`, never from a kotlinc `$default`
bounce method -- there is no kotlinc-compiled `copy$default` for Kettle to forward to; `copy` is entirely
Kettle-synthesized). It carries the IDENTICAL "trailing run + single non-final drop, arbitrary subset not
supported" scope restriction and the IDENTICAL doc-comment framing ("needs real Scala default-getters").
ROADMAP SC2 explicitly requires "zero regression to... the `copy()` partial-application... mechanism" --
not that it be extended. **This phase's scope is the `DEFAULT_FORWARD`/`CTOR_DEFAULT_FORWARD` mechanism
only** (ordinary Kotlin function/method/constructor defaults, which DO call into a real kotlinc `$default`
bounce); `copy()` stays exactly as it is today, verified unchanged by rerunning its own existing tests.

**Primary recommendation:** extend both of the two mapper-level overload-enumeration loops (constructor
and function/method) from "trailing suffixes + single non-trailing index" to "trailing suffixes + every
non-empty subset (size >= 1, i.e. including what the single-index loop already does, so the single-index
loop can be merged into the subset loop as the size-1 case) of the non-trailing defaulted parameter
indices," reusing the EXISTING `Scala3DefaultForward(droppedParams, mask)` shape unchanged and the EXISTING
`resolveDefaultOverloadCollisions` defensive refusal unchanged. Zero changes needed to
`RuntimeBackingSpec.kt`'s `buildDefaultForwarder`/`buildCtorDefaultForwarder`, zero changes to
`DefaultForwarderRuntimeBacking.emitBody`/`CtorDefaultForwarderRuntimeBacking`'s body-emission, zero changes
to `resolveDefaultOverloadCollisions`. Update the one pinned mapper-level unit test that currently asserts
the OLD restricted scope (`DefaultArgumentMappingTest.kt`'s `` `two non-trailing defaults each get their own
overload` `` -- measured this session to need its expected-overload-list extended with the combined
`[a, d]` sibling, see Wave 0 Gaps), update the KDoc/inline comments at both enumeration sites that currently
assert the false "needs real Scala default-getters" claim, and add a genuinely mixed-JVM-type real
kotlinc->scalac->JVM acceptance fixture mirroring this session's probe.

## Architecture Patterns

### The three-layer split (what changes, what doesn't)

```
KFunctionDecl.map() / primaryConstructor's ctorOverloads     <- ENUMERATION POLICY (the only layer to change)
  "which masks get a Scala3DefDef sibling built for them"
         |
         v  Scala3DefaultForward(droppedParams, mask)         <- data shape, ALREADY arbitrary-mask-capable
         |
         v
RuntimeBackingSpec.buildDefaultForwarder / buildCtorDefaultForwarder   <- ALREADY mask-generic, zero changes needed
  computes the real $default/<init> descriptor Kettle expects to find on kotlinc's compiled class,
  by walking 0 until totalCount and consulting `mask` bit by bit (buildDefaultForwarder, post-82-03)
         |
         v
DefaultForwarderRuntimeBacking.emitBody / CtorDefaultForwarderRuntimeBacking   <- ALREADY mask-generic, zero changes needed
  the actual bytecode body: walks 0 until originalParamCount, pushes a dummy or loads the next
  supplied local slot per `mask` bit, INVOKESTATIC's / INVOKESPECIAL's the real host method
         |
         v
resolveDefaultOverloadCollisions                               <- ALREADY generic, zero changes needed
  defensive per-overload erasure-collision refusal (fold over defs, keep first-seen per JVM signature,
  skip-with-diagnostic any synthesized sibling colliding with an earlier one)
```

### Pattern: power-set generalization of the existing single-index loop

**What:** replace the existing `(0 until trailingRunStart).filter { hasDefault }.forEach { index -> ... }`
single-index loop with a loop over every non-empty subset of that same index set, building ONE
`Scala3DefaultForward` per subset exactly the way the existing loop builds one per singleton.
**When to use:** both enumeration sites (constructor `ctorOverloads`, function/method `forwarders`).
**Example (measured, this session's probe -- the exact code that produced the passing result above):**
```kotlin
// Source: this session's temporary measurement patch to KotlinToScala3Mapper.kt (reverted)
val nonTrailingDefaultedIndices = (0 until trailingRunStart).filter { valueParameters[it].hasDefault }
val n = nonTrailingDefaultedIndices.size
if (n >= 2) {
    for (bits in 1 until (1 shl n)) {
        if (Integer.bitCount(bits) < 2) continue   // size-1 already covered by the existing loop
        val subsetIndices = (0 until n).filter { bits and (1 shl it) != 0 }
            .map { nonTrailingDefaultedIndices[it] }
            .toSet()
        val mask = subsetIndices.sumOf { 1 shl it }
        val droppedParams = subsetIndices.sorted().map { params[it] }
        forwarders += primary.copy(
            params = params.filterIndexed { i, _ -> i !in subsetIndices },
            isAbstract = false,
            defaultForward = Scala3DefaultForward(droppedParams = droppedParams, mask = mask),
            directBridgeParamIndices = emptySet(),   // see Open Questions -- this session's probe did not
                                                      // re-derive the correct shifted-index set for a
                                                      // multi-index drop; the real fix must generalize the
                                                      // existing single-index shift logic (lines 1723-1726)
                                                      // to a multi-drop shift, not just clear it
        )
    }
}
```
The real fix should MERGE this into the existing loop structure (rather than bolt on a second one, as this
probe did for speed) so there is exactly one enumeration path per site, and must correctly generalize the
`directBridgeParamIndices` reindexing the existing single-index loop already does (lines 1723-1726) to an
arbitrary multi-index shift -- the probe above deliberately punted on this (`emptySet()`) and is NOT
production-ready as written; it exists to answer "does the underlying mechanism generalize," not "here is
the patch."

### Anti-Patterns to Avoid

- **Building a second, bespoke "multi-drop" code path alongside the existing single-drop loop.** The probe
  above did this for measurement speed; the real implementation should unify size-1 and size->=2 into one
  subset-enumeration loop (the existing single-index loop IS the size-1 case of the general subset
  enumeration) -- two parallel implementations of "walk subsets of defaulted indices" is exactly the kind of
  drift Phase 82's own research flagged as the root cause of ITS bug (`emitBody` and `buildDefaultForwarder`
  independently encoding "walk by mask," only one kept up to date).
- **Assuming the constructor and function/method enumeration sites can share one helper verbatim.** They
  are structurally close (same subset-over-indices shape) but read parameters from different sources
  (`classDef.ctorParams` vs `params`/`valueParameters`) and build different `Scala3DefDef` shapes (`<init>`
  vs an ordinary named def) -- mirror the pattern, don't force a shared function if the existing code
  didn't already share one for the single-index case (it doesn't: lines 956-968 and 1711-1728 are two
  independent, structurally-parallel but separately-written loops today).
- **Touching `CaseClassSynthesis.copyOverloads`.** SC2 requires zero regression there, not an extension;
  it is a different mechanism (field-read, not kotlinc-`$default`-bounce) with its own separate "arbitrary
  subset needs real default-getters" doc-comment that this phase does not need to (and should not) address.
- **Trusting the inline comments at the two enumeration sites as ground truth without re-reading them
  post-fix.** Both currently assert a now-measured-false claim ("needs real Scala default-getters"); they
  must be corrected as part of this phase's own change, not left stale (mirroring the project's own
  `kettle-finding-triage` discipline of treating carried-over claims as hypotheses).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Deciding which original-position dummy/slot order a multi-drop forwarder body needs | A new interleave algorithm | `DefaultForwarderRuntimeBacking.emitBody`'s existing `0 until originalParamCount` / mask-bit walk | Already correct for an arbitrary mask (not just trailing/single-bit) -- measured working in this session with zero changes to this file |
| Computing the real `$default`/`<init>` descriptor to verify a multi-drop forwarder against | A new descriptor-reconstruction helper | `RuntimeBackingSpec.buildDefaultForwarder`/`buildCtorDefaultForwarder`'s existing mask-driven reconstruction | Same reasoning -- post-82-03 these are already mask-generic; re-deriving a parallel implementation is exactly the drift Phase 82 had to fix once already |
| Guarding against two multi-drop siblings colliding on JVM erasure | A new collision table specific to multi-drop | `KotlinToScala3Mapper.resolveDefaultOverloadCollisions`'s existing fold-based first-seen-wins refusal | Already generic over however many synthesized siblings are passed to it; measured absorbing a real collision gracefully (with a diagnostic, not a crash) in this session's first (badly-designed, all-`Int`) probe fixture |

**Key insight:** this phase needs ZERO new runtime-backing code. Every piece of machinery DEFARG-06 needs
(mask-generic descriptor computation, mask-generic bytecode emission, defensive erasure-collision
refusal) was already built -- most of it specifically BY Phase 82's own fix -- and this session's
end-to-end measurement is the proof. The entire phase is an enumeration-policy change in
`kettle-mapper`, plus test/doc updates.

## Common Pitfalls

### Pitfall 1: Same-JVM-type fixtures hide whether the new mechanism actually works
**What goes wrong:** A regression/acceptance fixture for a multi-parameter drop where every parameter
shares a JVM type will either silently pass for the wrong reason or trip an UNRELATED pre-existing
collision between two already-shipped single-drop siblings, masking whether the NEW multi-drop code path
itself works at all.
**Why it happens:** Measured directly this session -- an all-`Int`, 5-parameter fixture produced a
`resolveDefaultOverloadCollisions` refusal warning that traced back to two PRE-EXISTING single-index
overloads (`drop-b-only`, `drop-d-only`), unrelated to the new multi-drop candidate, which never even got a
chance to prove anything because the test's `kettleWarnings.isEmpty()` assertion failed first.
**How to avoid:** Every multi-drop fixture must use genuinely different JVM types for the parameters
involved, mirroring Phase 82's own `MemoizedDeepRecursiveFunction`/mixed-type lesson and
`DefaultArgumentAcceptanceTest`'s existing `MIXED_FIXTURE_SOURCE` pattern.
**Warning signs:** A test fixture where every value parameter is `Int` (or any other single shared type).

### Pitfall 2: Treating the inline KDoc/comments at the two enumeration sites as still-true scope statements
**What goes wrong:** Trusting `KFunctionDecl.map`'s own KDoc (lines 1316-1332) or the inline comment at
lines 1703-1710, which both assert arbitrary-subset omission "needs real Scala default-getters... deferred
v2+" -- measured false in this session for the actual mechanism in the current tree.
**Why it happens:** That claim was true (or at least untested) when originally written, before Phase 82's
fix made `buildDefaultForwarder` mask-generic; nobody re-verified it against the current, already-fixed
tree before this research.
**How to avoid:** Treat it as a hypothesis to re-verify (which this session did, empirically), not a fact to
cite in planning. Both comments need correcting as part of this phase's own change.
**Warning signs:** A plan that proposes adding `HASDEFAULT`/`DEFAULTGETTER` TreePickler support, new TASTY
node kinds, or any Scala3TreePickler change at all for this requirement -- none of that is needed.

### Pitfall 3: Conflating this phase's scope with `copy()`'s own identical-looking restriction
**What goes wrong:** Assuming `CaseClassSynthesis.copyOverloads`' near-identical "trailing + single
non-final drop, arbitrary subset deferred" framing means it must be extended alongside the function/ctor
mechanism.
**Why it happens:** The two mechanisms read almost identically in prose and share the same doc-comment
phrase ("needs real Scala default-getters").
**How to avoid:** ROADMAP SC2 is explicit: zero regression to `copy()`, not an extension. `copy()` is a
genuinely different mechanism (field-read body, no kotlinc `$default` bounce to forward to) and this
research did not probe whether the SAME power-set generalization would even be safe there (it plausibly
would be, structurally, but that is out of scope and unverified -- see Open Questions).
**Warning signs:** A plan task that touches `CaseClassSynthesis.kt` or `CaseClassRuntimeBacking.kt`.

### Pitfall 4: Forgetting to generalize the `directBridgeParamIndices` reindex for a multi-index drop
**What goes wrong:** The existing single-index loop (lines 1723-1726) reindexes `directBridgeParamIndices`
for the ONE dropped position (`filter { it != index }.map { if (it > index) it - 1 else it }`). A real
multi-drop implementation needs the same reindex generalized to an arbitrary SET of dropped indices
(`filter { it !in subsetIndices }.map { it - subsetIndices.count { d -> d < it } }`), not simply cleared to
`emptySet()` the way this session's quick probe did (acceptable for a measurement probe whose fixture had
no `kotlin.Result` direct-bridge interaction at all; NOT acceptable in the shipped fix).
**Why it happens:** Easy to overlook when generalizing a single-drop loop by analogy rather than by
re-deriving the index arithmetic from scratch.
**How to avoid:** Add a dedicated regression fixture combining a multi-parameter non-trailing drop with a
direct-position `kotlin.Result`-bridged parameter at an index that shifts under the drop, and assert the
bridge still targets the correct (shifted) position.
**Warning signs:** A test fixture for this phase that never combines a multi-drop with a
`kotlin.Result`-direct-position parameter.

## Code Examples

### Where today's restriction is written (function/method path, current tree)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt, lines 1703-1728
// A single defaulted parameter that is NOT part of the trailing default run gets one
// extra overload dropping only itself. Scope is deliberately exactly this: ONE
// non-trailing parameter at a time, never an arbitrary subset -- arbitrary-subset omission needs
// real Scala default-getters (HASDEFAULT + DEFAULTGETTER), which would require new
// Scala3TreePickler work and is deferred v2+. ...
val trailingRunStart = params.size - trailingDefaultRun
(0 until trailingRunStart).asSequence().filter { valueParameters[it].hasDefault }.forEach { index ->
    forwarders += primary.copy(
        params = params.filterIndexed { i, _ -> i != index },
        isAbstract = false,
        defaultForward = Scala3DefaultForward(droppedParams = listOf(params[index]), mask = 1 shl index),
        directBridgeParamIndices = directBridgeParamIndices
            .filter { it != index }
            .map { if (it > index) it - 1 else it }
            .toSet(),
    )
}
```

### Where the SAME restriction is written for constructors (current tree)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt, lines 956-968
val trailingRunStart = mappedCtorParams.size - trailingDefaultRun
for (index in 0 until trailingRunStart) {
    if (primaryConstructorParams[index].hasDefault) {
        ctorOverloads += ctorTemplate.copy(
            params = mappedCtorParams.filterIndexed { i, _ -> i != index },
            defaultForward = Scala3DefaultForward(
                droppedParams = listOf(mappedCtorParams[index]),
                mask = 1 shl index,
            ),
        )
    }
}
```

### Why the underlying bytecode-emission layer already generalizes (current tree, unchanged)
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
// emitBody -- already walks an ARBITRARY mask, not just trailing/single-bit
for (i in 0 until originalParamCount) {
    if (forwarder.mask and (1 shl i) != 0) {
        pushDummy(forwarder.droppedParamDescriptors[droppedIndex]); droppedIndex++
    } else {
        val argType = defaultArgTypes[receiverCount + i]
        visitVarInsn(argType.getOpcode(Opcodes.ILOAD), slot); slot += argType.size
    }
}
```
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt, lines 1594-1607
// buildDefaultForwarder -- already walks an ARBITRARY mask (post-Phase-82 fix), reconstructing true
// original parameter order to compute the real $default descriptor
val totalCount = def.params.size + forward.droppedParams.size
var suppliedIdx = 0; var droppedIdx = 0
val fullParamDescriptors = (0 until totalCount).joinToString("") { i ->
    val type = if (forward.mask and (1 shl i) != 0) {
        forward.droppedParams[droppedIdx++].type
    } else {
        def.params[suppliedIdx++].type
    }
    JvmDescriptors.descriptorOf(type)
}
```

### The measured passing probe (this session, reverted -- reproduce to re-verify)
```kotlin
// kettle-compiler-plugin test fixture
fun multi(a: Int, b: Boolean = true, c: String, d: Double = 2.5, e: Long): String =
    a.toString() + "," + b.toString() + "," + c + "," + d.toString() + "," + e.toString()
```
```scala
// real Scala 3 consumer, drops BOTH b and d (non-adjacent, non-trailing, two parameters, one call)
object MultiDropProbe:
  def run: String = multi(a = 1, c = "x", e = 9L)
```
Result (captured before revert): no Kettle warnings, no runtime-backing skips, `-Werror` scalac compile
succeeds, `run` returns `"1,true,x,2.5,9"` on a real JVM -- both real kotlinc defaults substituted correctly
in one call.

### The PRE-EXISTING, UNRELATED collision this session's first (bad) fixture attempt surfaced
```
w: Kettle: function Multi.multi: omitting its defaulted parameter would produce the JVM signature
multi(IIII), which another overload of the same name already occupies; that specific overload is
skipped and the parameter must be supplied explicitly [at Multi.kt:3] [default argument; tracked as
FIDELITY-01]
```
This fired from the EXISTING single-index loop's own two siblings (drop-b-only, drop-d-only on an
all-`Int` fixture), BEFORE the new multi-drop candidate was even reached -- not a sign of anything wrong
with the multi-drop mechanism, a sign the fixture's parameter types were a bad choice (see Pitfall 1).

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| Function/ctor default-argument omission limited to a trailing suffix, plus (since an earlier phase) exactly one non-trailing index at a time | Measured this session: the SAME mask-driven enumeration/backing mechanism generalizes to an arbitrary non-empty SUBSET of non-trailing defaulted indices with zero changes below the mapper's own enumeration policy | This phase (not yet landed; measured and reverted this session) | Removes the "exactly one non-trailing parameter" ceiling for real Kotlin functions/constructors with 2+ non-trailing default parameters -- the actual DEFARG-06 ask |
| `buildDefaultForwarder` built the `$default` descriptor as "supplied-then-dropped" (correct only for a trailing drop) | `buildDefaultForwarder` walks the mask to reconstruct TRUE original parameter order (mask-generic) | v0.13 Phase 82 (82-03, already landed, commit `d3f13c1d`) | This is the PRECONDITION that makes DEFARG-06's multi-drop case work at all -- without Phase 82's fix, a multi-index non-trailing drop would compute a permuted, wrong `$default` descriptor the same way the single-index case used to before 82-03 |

**Deprecated/outdated:** the inline comments at both enumeration sites claiming arbitrary-subset omission
"needs real Scala default-getters (HASDEFAULT + DEFAULTGETTER)... deferred v2+" -- measured false this
session for the overload-enumeration generalization; should be corrected as part of this phase, not carried
forward as still-true scope language. The identical claim inside `CaseClassSynthesis.copyOverloads`'s own
KDoc is a SEPARATE, not-yet-re-verified claim about a different mechanism (`copy()`) -- out of this phase's
scope (SC2 requires zero regression, not re-verification) and should NOT be "corrected" by this phase.

## Open Questions

1. **Exact enumeration bound: full power set, or a capped subset size?**
   - What we know: the mechanism measured correctly for a 2-element, non-contiguous subset; nothing
     measured this session found a correctness ceiling on subset size, only a growth-rate ceiling
     (`2^D - 1` candidates for `D` non-trailing defaulted parameters, defensively deduplicated by
     `resolveDefaultOverloadCollisions`).
   - What's unclear: whether the planner wants the full power set unconditionally (simplest, matches
     `copy()`'s own "generate candidates, let the collision guard dedupe" precedent) or a bound (e.g. cap at
     a configurable max subset size, or only generate subsets actually observed/requested rather than every
     combination).
   - Recommendation: default to the full power set (reuses 100% of existing machinery, matches the
     project's existing `copy()` precedent for how finite-candidate-generation + defensive dedupe is
     normally done here) unless the planner has evidence of a real class with pathologically many default
     parameters where derivation time/overload count would matter. Revisit if the Arrow/http4k real-library
     sweep (see Open Question 3) turns up such a case.

2. **The `directBridgeParamIndices` multi-index reindex (Pitfall 4) was not implemented or measured this
   session -- does it interact correctly with a multi-drop in practice?**
   - What we know: the existing single-index loop already does a one-index reindex for this field; the
     general multi-index version is a straightforward generalization (count how many dropped indices are
     less than a given bridged index, subtract that many), but this session's probe fixture had no
     `kotlin.Result`-direct-position parameter at all, so this path was never exercised end-to-end.
   - What's unclear: whether any subtlety (e.g. a bridged index that is ITSELF one of the dropped indices,
     which should presumably just be excluded, mirroring the single-index case's own `filter { it != index
     }`) needs explicit handling beyond the straightforward generalization.
   - Recommendation: add a dedicated acceptance fixture combining a multi-parameter non-trailing drop with
     a `kotlin.Result`-direct-position parameter at a shifting index, and verify the bridge targets the
     correct post-drop position -- this is a real Wave 0 gap, not yet covered by any existing test.

3. **Does any REAL third-party library (Arrow, http4k) already have an unexercised multi-default-parameter
   function matching this shape, beyond the single-default `MemoizedDeepRecursiveFunction` Phase 82 already
   fixed?**
   - What we know: this session unzipped the real, currently-pinned `arrow-core-jvm:2.2.3` jar and grepped
     every `.class` file for `$default` methods outside case-class `copy$default` (22 hits total, mostly
     `copy$default` on `Tuple4`-`Tuple9`/`Either`/`Ior`/`Some`/memoization-cache classes). Of the genuine
     function-level `$default` methods found, only `MemoizedDeepRecursiveFunctionKt.MemoizedDeepRecursiveFunction$default`
     (one default parameter, `cache`, already fixed by Phase 82) and
     `RaiseKt__BuildersKt.iorNel$default(Function2, Function1, int, Object)` (two real parameters, but only
     ONE of the two carries a Kotlin default -- not independently confirmed which, and not a multi-default
     shape either way) were found in `arrow-core-jvm:2.2.3`'s currently-required surface.
   - What's unclear: whether Arrow's FULL surface (not just the currently-required subset
     `ArrowConsumerProofTest` checks) or http4k has a genuine multi-default-parameter function this phase
     could validate against directly, rather than relying solely on a synthetic fixture.
   - Recommendation: a synthetic fixture (as this session used, and as `DefaultArgumentAcceptanceTest`
     already does for the single-non-trailing case) is sufficient and appropriate for SC1 -- do not block
     planning on finding a real-library instance. If one surfaces later it strengthens the regression
     corpus but is not required for this phase's success criteria.

4. **Should the two mapper-level enumeration sites (constructor, function/method) be unified into one
   shared helper as part of this fix, given they are structurally near-identical?**
   - What we know: they read from different sources (`classDef.ctorParams` vs `params`) and build
     different `Scala3DefDef` shapes, and the project's OWN existing code keeps them as two independent,
     parallel implementations even for the single-index case (no shared helper exists today).
   - What's unclear: whether introducing a shared subset-enumeration helper now (rather than mirroring the
     existing duplication) is worth the refactor risk for this phase specifically.
   - Recommendation: mirror the existing pattern (two parallel, structurally-identical loops) rather than
     introduce a new shared abstraction as part of this fix -- consistent with how the project already
     handles this exact duplication for the single-index case, and lower-risk for a phase whose main
     deliverable is the enumeration-policy change itself.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle's `test` task per module |
| Config file | none per-module beyond Gradle's own JUnit Platform wiring |
| Quick run command | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest"` (mapper-level, hand-built `KModule` fixtures, no kotlinc/scalac -- sub-second) |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test :kettle-testkit:test --continue` |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DEFARG-06 | Mapper enumerates one `Scala3DefDef` sibling per size->=2 subset of non-trailing defaulted indices (function/method path) | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest"` | PARTIAL -- file exists; the existing `` `two non-trailing defaults each get their own overload` `` case (line 130) currently PINS the OLD restricted set and must be extended (measured this session: with the probe active, this exact test failed with `expected: <[[a,b,c,d],[a,c,d],[a,b,d]]> but was: <[[a,b,c,d],[a,c,d],[a,b,d],[a,d]]>` -- the `[a,d]` entry is the new combined-drop sibling); Wave 0 needs this assertion updated plus a dedicated new case for a 3+-parameter subset |
| DEFARG-06 | Same enumeration generalization for the constructor path | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest"` (or a new ctor-specific test class if one doesn't already target `ctorOverloads` directly) | Wave 0 -- confirm whether a dedicated ctor-overload-enumeration unit test exists today (not found in this session's search of `kettle-mapper/src/test`); if absent, add one mirroring the function-level cases |
| DEFARG-06 (SC1) | A real Scala 3 consumer omits an arbitrary, non-trailing, MULTI-parameter subset via named args and executes correctly on a real JVM through a real forwarder | acceptance (real kotlinc -> real Kettle -> real scalac -> real JVM) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest"` | Wave 0 -- new mixed-JVM-type fixture needed, mirroring this session's measured `multi(a: Int, b: Boolean = true, c: String, d: Double = 2.5, e: Long)` probe (all-same-type fixtures are insufficient per Pitfall 1) |
| DEFARG-06 (SC2, no regression: trailing-run / single-non-trailing-drop / `copy()`) | Every already-shipped default-argument mechanism stays green | regression | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest" --tests "dev.kettle.plugin.DefaultArgumentCollisionAcceptanceTest" --tests "dev.kettle.plugin.DefaultArgumentGroundTruthTest" :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest"` plus whatever test class covers `CaseClassSynthesis.copyOverloads`/`copy()` partial application (confirm exact name during planning) | Exists today; this session confirmed (by running them with the probe active) that only the ONE pinned-scope assertion above needs updating -- every other existing case in these four files stayed green with the probe's multi-drop generalization active |
| DEFARG-06 (SC3, Arrow `MemoizedDeepRecursiveFunction` stays green) | The real, already-fixed (Phase 82) Arrow regression stays passing after this phase's mapper change | acceptance (real `arrow-core-jvm:2.2.3` jar) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` (specifically `` `the real MemoizedDeepRecursiveFunction default-argument overload is runtime-backed, not skipped` `` and `` `MemoizedDeepRecursiveFunction called without its defaulted cache executes on a real JVM` ``, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` lines 270-334) | Exists today; not yet re-run with this phase's actual (not probe) fix in place -- do so as part of the phase gate, since `MemoizedDeepRecursiveFunction` has only ONE default parameter (`cache`) and so exercises the UNCHANGED single-index path, making it a pure regression check for this phase, not a new-feature proof |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest"` (fast unit tier, sub-second)
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest" --tests "dev.kettle.plugin.DefaultArgumentCollisionAcceptanceTest" --continue`
- **Phase gate:** `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` plus the full single-leg build (`./gradlew build --continue`), per `kettle-gsd-phase-workflow`'s closing-gate discipline -- reproduce fresh in a disposable worktree against this phase's own pre-phase base commit

### Wave 0 Gaps
- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt` -- the `` `two
  non-trailing defaults each get their own overload` `` case (line 130) pins the OLD restricted overload
  set and must be updated to also expect the new combined `[a, d]` (drop-b-AND-c) sibling once the fix
  lands; add at least one NEW case with 3 non-trailing defaulted parameters to pin a non-trivial power-set
  size (not just the 2-element case this session measured).
- [ ] A dedicated unit test (new or extended) pinning the constructor-path (`ctorOverloads`) multi-drop
  enumeration -- this session's search of `kettle-mapper/src/test` did not find an existing test exercising
  `ctorOverloads` at the same mapper-only level `DefaultArgumentMappingTest` tests functions at; confirm
  during planning whether one exists elsewhere before assuming it needs creating from scratch.
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt` -- a new,
  genuinely mixed-JVM-type fixture and test case for a multi-parameter, non-trailing, non-contiguous drop
  (mirroring this session's measured `multi(a: Int, b: Boolean = true, c: String, d: Double = 2.5, e:
  Long)` probe), run end-to-end real kotlinc -> Kettle -> scalac -> JVM.
- [ ] A new acceptance fixture combining a multi-parameter drop with a `kotlin.Result`-direct-position
  parameter at a shifting index, to cover the `directBridgeParamIndices` multi-index reindex this session's
  probe did not implement or exercise (Pitfall 4 / Open Question 2).
- [ ] Re-run `ArrowConsumerProofTest`'s `MemoizedDeepRecursiveFunction` cases (lines 270-334) AFTER the real
  fix lands, as a pure regression check (not a new proof -- that function has only one default parameter).
- [ ] Correct the two now-measured-false inline comments/KDoc blocks asserting arbitrary-subset omission
  "needs real Scala default-getters... deferred v2+" at both enumeration sites (`KotlinToScala3Mapper.kt`
  lines ~1316-1332 and ~1703-1710 for the function path; the constructor path's own comment block around
  lines 912-926 should be checked too). Do NOT touch the structurally-identical claim inside
  `CaseClassSynthesis.copyOverloads`'s own KDoc (lines 63-81) -- that is a different, not-yet-re-verified
  mechanism, out of this phase's scope per SC2.
- [ ] `docs/FEATURE_PARITY.md` line 245 ("Arbitrary-subset default-argument omission... not built") needs
  correcting/narrowing once the fix lands and is re-measured -- but note the gap description currently
  covers BOTH the function/ctor mechanism (in scope) AND implicitly `copy()` (out of scope); the corrected
  wording must distinguish them, not claim the gap fully closed.

## Sources

### Primary (HIGH confidence -- direct measurement/source-read this session)
- Direct read of `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (constructor
  enumeration lines 912-972, function/method enumeration + KDoc lines 1308-1332 and 1674-1729,
  `resolveDefaultOverloadCollisions` lines 1226-1267) -- the exact restriction and its two independent
  enumeration sites.
- Direct read of `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`
  (`DefaultForwarder`/`Scala3DefaultForward`-adjacent KDoc lines 310-345, `buildDefaultForwarder` lines
  1564-1623, `buildCtorDefaultForwarder` lines 1790-1810+) and `DefaultForwarderRuntimeBacking.kt`
  (`emitBody` lines 105-198, `apply` lines 200-256) -- confirming mask-generic behavior with no changes
  needed.
- Direct read of `kettle-mapper/src/main/kotlin/dev/kettle/mapper/CaseClassSynthesis.kt` (`copyOverloads`
  lines 63-99) -- confirming `copy()`'s separate mechanism and identical, separate scope restriction.
- Live, in-session measurement: a temporary ~20-line probe patch to `KotlinToScala3Mapper.kt`'s function
  enumeration loop, plus a scratch `ScratchMultiDropProbeTest.kt` in `kettle-compiler-plugin`, run via
  `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ScratchMultiDropProbeTest"` --
  FIRST attempt (all-`Int` fixture) failed on an unrelated pre-existing collision (correctly diagnosed, see
  Pitfall 1); SECOND attempt (mixed-type fixture: `Int`/`Boolean`/`String`/`Double`/`Long`) passed cleanly
  (`TEST-dev.kettle.plugin.ScratchMultiDropProbeTest.xml`: `failures="0" errors="0"`,
  `system-out`: `kettleWarnings: []` / `skipped: []`), with the real Scala 3 consumer call
  `multi(a = 1, c = "x", e = 9L)` returning `"1,true,x,2.5,9"` on a real JVM.
  Both the mapper patch and the scratch test file were reverted after measurement
  (`cp` from a scratchpad backup for the mapper file; `rm` for the scratch test); `git status --short`
  post-revert shows zero diff in `kettle-mapper`/`kettle-compiler-plugin`/`kettle-tasty-emitter`/
  `kettle-model`.
- Live, in-session re-run of the FULL existing regression suite (`DefaultArgumentAcceptanceTest`,
  `DefaultArgumentCollisionAcceptanceTest`, `DefaultArgumentGroundTruthTest`,
  `DefaultArgumentMappingTest`) WITH the probe patch still active -- 9 of 10 tests passed unchanged; the
  ONE failure (`` `two non-trailing defaults each get their own overload` ``) failed in exactly the expected
  way (asserting the OLD restricted overload list, correctly missing the NEW `[a, d]` sibling the probe
  added) -- direct evidence of (a) zero regression to every other pinned behavior, and (b) exactly which
  single test encodes today's scope restriction and will need updating.
- Direct unzip + `javap -p -s` / `grep` sweep of the real, currently-pinned
  `~/.gradle/caches/.../io.arrow-kt/arrow-core-jvm/2.2.3/.../arrow-core-jvm-2.2.3.jar` this session --
  22 classes carry a `$default` method; of the genuine function-level (non-`copy$default`) ones, only
  `MemoizedDeepRecursiveFunction$default` (already Phase-82-fixed, single default parameter) and
  `RaiseKt__BuildersKt.iorNel$default` (two params, not confirmed multi-default) were found -- informing
  Open Question 3 (no second real-library multi-default instance currently in the required surface).
- `.planning/milestones/v0.13-phases/82-arrow-package-facade-overload-matching-fix/82-RESEARCH.md` (read in
  full) and `git log --oneline` for Phase 82's commits (`c0a5f056`..`6052479c`) -- confirming exactly what
  Phase 82 fixed (the `buildDefaultForwarder` ordering bug), that it is the precondition DEFARG-06's
  multi-drop case depends on, and the exact regression test (`ArrowConsumerProofTest` lines 270-334) that
  must stay green.
- `docs/FEATURE_PARITY.md` line 245 and surrounding context -- the current, still-live "Known gap" wording
  that needs correcting once this phase lands.
- Direct read of `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt`
  (full file) and `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt` (full
  file) -- exact existing test names/fixtures cited throughout this document.

### Secondary (MEDIUM confidence)
- None needed -- every claim in this document is backed by a direct source read or a fresh, real
  measurement in this session.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Root-cause/scoping (overload-enumeration-only restriction, runtime-backing layer already general): HIGH
  -- proven by a real, reverted end-to-end measurement in this session, not inferred from reading code
  alone.
- Combinatorial-growth scoping concern: MEDIUM -- the growth-rate math is certain (`2^D - 1`), but whether
  it is a REAL problem for any actual Kotlin function/constructor in this project's validated libraries is
  unmeasured (Open Question 3 found no real multi-default-parameter instance to stress-test against); the
  recommendation to default to the unbounded power set is a judgment call, not a measured necessity.
- `copy()` out-of-scope boundary: HIGH -- ROADMAP SC2's wording is unambiguous, and this session verified by
  direct source read that `copy()`'s mechanism is genuinely structurally separate (no shared code path with
  the function/ctor mechanism this phase touches).
- `directBridgeParamIndices` multi-index reindex (Pitfall 4): LOW-MEDIUM -- the generalization is
  straightforward by inspection but was NOT implemented or measured this session; flagged explicitly as an
  unverified gap for the planner/executor.

**Research date:** 2026-10-16
**Valid until:** 7 days (pinned to the current `kettle-mapper`/`kettle-tasty-emitter` source and the
already-landed Phase 82 fix it depends on; re-verify the three-layer mask-genericity claims fresh if either
file changes again before this phase is planned/executed).
