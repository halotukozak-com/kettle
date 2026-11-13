# Phase 103: generic-receiver-default-bridge-erasure-fix - Research

**Researched:** 2026-10-24
**Domain:** Kettle `kettle-tasty-emitter` runtime-backing descriptor computation (JVM descriptor erasure for
a generic, bounded extension-function receiver inside a Kotlin `$default` bridge forwarder)
**Confidence:** HIGH — the real compiled host descriptor was measured directly with `javap` against the
pinned `kotlinx-html-jvm:0.12.0` jar, Kettle's own currently-computed (wrong) descriptor was read verbatim
from `102-GATE-EVIDENCE.md`'s own fresh measurement, and the exact buggy source lines were located by direct
code read and cross-checked against an already-working sibling mechanism in the same codebase.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None recorded as a `## Decisions` section — 103-CONTEXT.md uses a `Claude's Discretion` framing instead (see
below). Nothing is locked beyond the phase's own ROADMAP.md Goal/Success Criteria.

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/engine-fix phase. Success
criteria are entirely technical (JVM descriptor correctness, real-scalac/real-JVM execution), with no
user-facing behavior to design. This mirrors v0.16's own gap-fix phases (95-102), none of which used
`/gsd:discuss-phase` — the roadmap's own grouping rationale (checked against the real source during
roadmapping) already fully specifies what "fixed" means.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.

### Explicit scope guard (from 103-CONTEXT.md's Specific Ideas)
This phase is independent of Phases 104-107 — no shared file or mechanism was found with any of them during
roadmapping. The fix must NOT reach into `mergeCrossFileToplevelCollisions` (Phase 105's own mechanism) or
the default-argument-overload derivation shape / curried-call-list mechanism (Phase 106's own mechanism,
`FIDELITY-01`/`HTMLDSL-04`). Those stay red/unchanged by this phase's own fix, by design.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| HTMLDSL-03 | `kotlinx-html`'s generic-receiver default-argument bridges (`html`, `body`, `div`, `p`, `htmlObject`, `htmlVar` — each currently carrying exactly 2 `$default` skip entries) resolve correctly from a real Scala 3 caller against the real published `kotlinx-html-jvm:0.12.0` jar, instead of the generic receiver's own type parameter erasing to `Object` instead of its `TagConsumer` bound when the `$default` descriptor is computed. | Root cause measured and pinned to exact file/line (`RuntimeBackingSpec.buildDefaultForwarder`, `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:1659-1723`). Real kotlinc-compiled `$default` descriptor measured via `javap` for all 6 named functions (plus 7 more unnamed siblings sharing the identical mechanism). Established, already-working sibling fix pattern (`VarargOverloadDisambiguation.descriptorsOf`) identified as the exact mirror to apply. Existing unit-test harness (`RuntimeBackingSpecTest.kt`) and real-jar gate test (`KotlinxHtmlRealLibraryConsumerProofTest.kt`) located for the RED-first fixture and the GREEN flip respectively. |
</phase_requirements>

## Summary

`kotlinx-html`'s generic-receiver tag-builder functions (`fun <T, C : TagConsumer<out T>> C.body(classes:
String? = null, block: BODY.() -> Unit = {}): T`, and ~12 more including `html`/`div`/`p`/`htmlObject`/
`htmlVar`) each compile to a real kotlinc `$default` bridge whose **receiver** parameter — the method's own
bounded type parameter `C` — erases to its bound's raw erasure, `Lkotlinx/html/TagConsumer;`, exactly the way
kotlinc erases every other bounded type parameter. Kettle's runtime-backing layer computes the `$default`
bridge's own expected descriptor in `RuntimeBackingSpec.buildDefaultForwarder`
(`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:1659-1723`), and
every `JvmDescriptors.descriptorOf`/`methodDescriptor` call inside that one function omits the
`typeParamBounds` map entirely (uses the zero-arg default, which erases every type-parameter reference to
`java.lang.Object`). The receiver, built via `JvmDescriptors.descriptorOf(def.receiverParam.type)` at line
1678 with no second argument, is the one directly implicated: `def.receiverParam.type` is a type-param
reference to `C`, and with no bounds map it falls through to `OBJECT_DESCRIPTOR`. The resulting expected host
descriptor (`Ljava/lang/Object;...`) never matches the real compiled host's descriptor
(`Lkotlinx/html/TagConsumer;...`), so the `$default` forwarder lookup fails and the whole bridge is silently
skipped (`d.skipped`), exactly the symptom `102-GATE-EVIDENCE.md`'s own Scope Decision measured and named
(`skipped=2` for each of the 6 functions).

This exact bound-erasure mechanism is **already fixed and working** for a sibling computation in the same
codebase: `VarargOverloadDisambiguation.descriptorsOf`
(`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt:46-69`), which
builds the **primary** (non-`$default`) forwarder's own descriptors, computes `val typeParamBounds =
def.typeParams.associate { it.name to it.upperBound }` once and threads it through every
`JvmDescriptors.descriptorOf`/`methodDescriptor` call, including the receiver (`leading = def.contextParams
... + listOfNotNull(def.receiverParam?.type)`). This is the documented, already-measured fix for a bounded
*method* type parameter (`KotlinToScala3Mapper.kt:2290-2310`'s own KDoc, from the earlier v0.6 Phase 37 Lens
& F-Bound Erasure Fix) — and it is the reason the *primary* `body`/`div`/`p` tag-builder overloads already
resolve correctly end to end today (`102-GATE-EVIDENCE.md`'s `true|true|true` nested-chain proof). The gap is
narrowly that `buildDefaultForwarder` never received the same treatment.

**Primary recommendation:** inside `buildDefaultForwarder`, compute `val typeParamBounds =
def.typeParams.associate { it.name to it.upperBound }` (byte-identical idiom to
`VarargOverloadDisambiguation.descriptorsOf`'s own line 47) and pass it as the second argument to every
`JvmDescriptors.descriptorOf`/`methodDescriptor` call already present in that function (the facade-side
`descriptor` at line 1668, the `receiverDescriptor` at line 1678, the per-parameter walk inside
`fullParamDescriptors` at line 1703, and the return-type erasure at line 1707). No model change, no new
field, no mapper change — `def.typeParams` and `def.receiverParam` are already populated correctly upstream
(proven by the primary forwarder already working); this is purely a four-call-site threading fix confined to
one private function in one file.

## Standard Stack

Not applicable in the usual library/framework sense — this is an internal compiler-plugin descriptor-erasure
fix inside Kettle's own `kettle-tasty-emitter` module. No new dependency, library, or tool is introduced.

### Core

| Component | Location | Purpose | Why this one |
|-----------|----------|---------|---------------|
| `RuntimeBackingSpec.buildDefaultForwarder` | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:1659-1723` | Builds the `$default` bridge's facade descriptor, receiver descriptor, and full host-method descriptor | This is the sole root-cause location; every bug symptom traces to this one function's four unbound `JvmDescriptors` calls |
| `JvmDescriptors.descriptorOf` / `methodDescriptor` | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt:136-199` | The erasure table itself | Already fully supports a `typeParamBounds: Map<String, Scala3TypeRef>` parameter (default `emptyMap()`) — no change needed here at all, only callers need to pass the map |
| `VarargOverloadDisambiguation.descriptorsOf` | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt:46-69` | Builds the **primary** forwarder's descriptors (already correct) | The exact, already-measured, already-working pattern to mirror — `val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }` then threaded through every descriptor call |

### Supporting

| Component | Location | Purpose | When relevant |
|-----------|----------|---------|----------------|
| `JvmErasure.kt` (kettle-mapper) | `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` | A **documented, deliberate duplicate** of `JvmDescriptors`, used only by `KotlinToScala3Mapper.resolveDefaultOverloadCollisions`'s erased-signature collision guard | NOT the root cause and NOT touched by this fix — confirmed by reading its own KDoc (`[overloadKey] deliberately keeps the empty-map default -- speculatively widening it is an anti-pattern to avoid`). No evidence this collision guard needs the receiver's bound; leave it alone unless a later measurement proves otherwise |
| `Scala3DefDef.typeParams` / `.receiverParam` | `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` | The already-populated model fields this fix reads | No model change needed — `typeParams`/`receiverParam` are already correctly populated for `body`/`html`/etc, proven by the primary forwarder already resolving correctly end to end |

### Alternatives Considered

| Instead of | Could use | Tradeoff |
|------------|-----------|----------|
| Threading `typeParamBounds` directly in `buildDefaultForwarder` | Extracting a shared helper that both `VarargOverloadDisambiguation.descriptorsOf` and `buildDefaultForwarder` call | A shared helper is architecturally cleaner (removes the "two near-identical `typeParamBounds` computations" duplication this fix would introduce), but `buildDefaultForwarder` is `private` inside `RuntimeBackingSpec.Companion` while `VarargOverloadDisambiguation` is a separate top-level `internal object` in a different file with a different call shape (receiver+params+return vs. receiver separate from a mask-interleaved full-arity walk) — the one-line `def.typeParams.associate { it.name to it.upperBound }` idiom is already duplicated project-wide by design (it is exactly what `VarargOverloadDisambiguation.descriptorsOf`'s own KDoc calls "computed internally, so no caller has to supply it" — each call site computes its own). Recommend keeping the duplication; it is the established project convention, not a code smell here. |

**Installation:** None — no new dependency.

**Version verification:** Not applicable (internal fix, no external package version to pin).

## Architecture Patterns

### The bug, precisely

`buildDefaultForwarder` (full text read, `RuntimeBackingSpec.kt:1659-1723`) has four `JvmDescriptors` call
sites, none of which pass `typeParamBounds`:

```kotlin
// line 1667-1671 — the FACADE-side descriptor (what the Kettle-emitted Scala signature itself declares)
val descriptor = JvmDescriptors.methodDescriptor(
    listOfNotNull(def.receiverParam?.type) + def.params.map { it.type },
    def.returnType,
)
// ...
// line 1677-1683 — the receiver descriptor, LOAD_LEADING_PARAM branch (extension-function case)
DefaultReceiverSource.LOAD_LEADING_PARAM -> {
    JvmDescriptors.descriptorOf(
        requireNotNull(def.receiverParam) { "..." }.type,
    )
}
// ...
// line 1697-1704 — the per-parameter walk building the REAL HOST `$default` method's full param list
val fullParamDescriptors = (0 until totalCount).joinToString("") { i ->
    val type = if (forward.mask and (1 shl i) != 0) {
        forward.droppedParams[droppedIdx++].type
    } else {
        def.params[suppliedIdx++].type
    }
    JvmDescriptors.descriptorOf(type)
}
// line 1705-1707 — the return-type erasure
val defaultMethodDescriptor = "($receiverDescriptor$fullParamDescriptors" +
    "ILjava/lang/Object;)" +
    JvmDescriptors.descriptorOf(def.returnType)
```

For `body`'s own real signature (`fun <T, C : TagConsumer<out T>> C.body(classes: String? = null, block:
BODY.() -> Unit = {}): T`), `def.receiverParam.type` is a type-parameter reference (`isTypeParamRef = true`,
`simpleName = "C"`). `JvmDescriptors.descriptorOf`'s own type-param branch (`JvmDescriptors.kt:154-156`):

```kotlin
ref.isTypeParamRef -> {
    typeParamBounds[ref.simpleName]?.let { descriptorOf(it, emptyMap(), kotlincHost) } ?: OBJECT_DESCRIPTOR
}
```

With an empty map (the call-site default), this falls straight to `OBJECT_DESCRIPTOR` (`Ljava/lang/Object;`).
The REAL compiled kotlinc host instead erases `C`'s own bound (`TagConsumer<out T>`) to its raw head,
`Lkotlinx/html/TagConsumer;` — measured directly below.

### Ground-truth measurement 1: the real compiled host descriptor

Direct `javap -p -s` on the pinned, unmodified `kotlinx-html-jvm-0.12.0.jar`
(`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-html-jvm/0.12.0/
5848165ef07532e4b72919ac26f527c0835b7555/kotlinx-html-jvm-0.12.0.jar`, class
`kotlinx/html/Gen_consumer_tagsKt.class`):

```
public static final <T, C extends kotlinx.html.TagConsumer<? extends T>> T body(C, java.lang.String, kotlin.jvm.functions.Function1<? super kotlinx.html.BODY, kotlin.Unit>);
  descriptor: (Lkotlinx/html/TagConsumer;Ljava/lang/String;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;

public static java.lang.Object body$default(kotlinx.html.TagConsumer, java.lang.String, kotlin.jvm.functions.Function1, int, java.lang.Object);
  descriptor: (Lkotlinx/html/TagConsumer;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;
```

The real `body$default`'s own descriptor is `(Lkotlinx/html/TagConsumer;Ljava/lang/String;
Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;` — receiver erases to the raw bound
`TagConsumer`, not `Object`. The same shape was independently confirmed for `html` (two overloads), `div`,
`htmlObject`, `htmlVar`, `p`, and — beyond the roadmap's own 6-function list — `colGroup`, `hGroup`, `map`,
`optGroup`, `rp`, `samp`, `sup` (all share the identical `<T, C extends TagConsumer<? extends T>> C.<name>`
shape; see Open Questions for the scope implication). The return type (`T`, unbounded) correctly stays
`Object` in the real descriptor too — Kettle's existing fallback-to-`Object` behavior for an *unbounded* type
parameter is already right and needs no change.

### Ground-truth measurement 2: Kettle's own currently-computed (wrong) descriptor

`102-GATE-EVIDENCE.md`'s own Scope Decision (fresh, cache-cleared run, quoted verbatim): each of the 6 named
functions produces a `KOTLINX-HTML-GATE-GAP` skip of the form

```
kettle: expected kotlinx/html/Gen_consumer_tagsKt.<name>$default(Ljava/lang/Object;...)Ljava/lang/Object;, but that host declares no such member
```

— i.e. Kettle is currently looking for a host method whose receiver slot is `Ljava/lang/Object;`, exactly
matching the `OBJECT_DESCRIPTOR` fallback traced above, and exactly contradicting the real compiled host's
`Lkotlinx/html/TagConsumer;` slot measured in measurement 1. Both sides of the mismatch are now independently
confirmed by direct measurement, not assumption.

### The already-working sibling mechanism (the fix to mirror)

`VarargOverloadDisambiguation.descriptorsOf` (full text read, lines 46-69) builds the **primary** (non-
`$default`) forwarder's own descriptors for the exact same `body`/`html`/etc. methods, and gets the receiver
right:

```kotlin
fun descriptorsOf(def: Scala3DefDef): ForwarderDescriptors? {
    val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
    val leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)
    val own = def.params.map { it.type }
    val trailing = listOfNotNull(def.trailingUsingParam?.type)
    val effectiveReturn = if (def.isSuspend) Scala3TypeRef.OBJECT else def.returnType
    val host = JvmDescriptors.methodDescriptor(
        leading + own + trailing,
        effectiveReturn,
        typeParamBounds,
        kotlincHost = true,
    )
    val facadeOwn = JvmDescriptors.methodDescriptor(leading + own + trailing, effectiveReturn, typeParamBounds)
    // ...
}
```

This is called from `facadeForwarders`'s `methodForwarders` building
(`RuntimeBackingSpec.kt:1290/1363-1365`), confirming the PRIMARY `body`/`div`/`p`/`html` forwarder already
resolves its receiver's bound correctly — which is exactly why `102-GATE-EVIDENCE.md`'s own
`kotlinx-html-nested-chain-generic-body-root` fixture already measures `true|true|true` through the primary
call path end to end. `KotlinToScala3Mapper.kt:2290-2310`'s own KDoc documents this exact mechanism's
history: it was built in the earlier v0.6 Phase 37 Lens & F-Bound Erasure Fix for a bounded *method* type
parameter (`fun <T : Comparable<T>> maxOf(a: T, b: T): T`), and the single-bound case is fully supported;
only the *multi*-bound case (`where T : A, T : B`) stays refused (`FBoundedMethodTypeParamNarrowingTest`,
unrelated to this phase — `kotlinx-html`'s `C : TagConsumer<out T>` is a single bound).

`C`, the receiver's own type, being *itself* one of `def.typeParams` (not merely referenced by a sibling
parameter) is the SAME shape this mechanism already handles — `VarargOverloadDisambiguation.descriptorsOf`
explicitly includes `def.receiverParam?.type` in its own `leading` list before computing `host`/`facadeOwn`
with the shared `typeParamBounds` map. No special-casing is needed for "the receiver is the bounded type
param" versus "a parameter is the bounded type param" — both resolve through the identical lookup
(`typeParamBounds[ref.simpleName]`).

### Recommended fix shape

Inside `buildDefaultForwarder`, immediately after `val forward = def.defaultForward ?: return null`, add:

```kotlin
val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
```

and pass `typeParamBounds` as the second argument to all four existing `JvmDescriptors` calls:
1. `JvmDescriptors.methodDescriptor(listOfNotNull(def.receiverParam?.type) + def.params.map { it.type },
   def.returnType, typeParamBounds)` (line 1668-1671)
2. `JvmDescriptors.descriptorOf(requireNotNull(def.receiverParam) { ... }.type, typeParamBounds)` (line
   1678-1683, the `LOAD_LEADING_PARAM` branch)
3. `JvmDescriptors.descriptorOf(type, typeParamBounds)` inside the `fullParamDescriptors` loop (line 1703)
4. `JvmDescriptors.descriptorOf(def.returnType, typeParamBounds)` for the return-type component (line 1707)

Calls 3 and 4 are not strictly required to fix HTMLDSL-03's own 6 (or 13) named symptoms — `body`'s own
`params`/`droppedParams` (`classes: String?`, `block: Function1<BODY,Unit>`) and its return type (`T`,
unbounded) are unaffected either way — but per the project's own "mix JVM types" / generality discipline
(`kettle-test-authoring`) and to avoid leaving a second, structurally-identical latent bug for a future
default-argument function whose *trailing parameter* (not just its receiver) references a bounded type
parameter, thread the same map through every call in the function uniformly. This matches
`VarargOverloadDisambiguation.descriptorsOf`'s own "compute once, thread everywhere" shape exactly.

### Anti-Patterns to Avoid

- **Special-casing "receiver is the bounded type param" instead of computing the general map.** The
  general `def.typeParams.associate { it.name to it.upperBound }` map already resolves this; a narrower
  `if (def.receiverParam?.type?.isTypeParamRef == true) ...` special case would duplicate logic
  `JvmDescriptors.descriptorOf`'s own type-param branch already handles generically, and would miss the
  (currently theoretical, but structurally identical) case of a bounded type parameter referenced by a
  *non-receiver* parameter or the return type of some other default-argument function.
- **Touching `JvmDescriptors.kt` or `JvmErasure.kt` themselves.** Both already fully support
  `typeParamBounds`; measured, read in full, and confirmed unchanged-needed. The bug is 100% a *caller*
  omission, not an erasure-table gap.
- **Widening `kettle-mapper`'s `JvmErasure.overloadKey`'s own empty-map default.** Its own KDoc explicitly
  warns against this ("deliberately keeps the empty-map default -- speculatively widening it is an
  anti-pattern to avoid"); no measurement in this research found a live symptom requiring it, and
  103-CONTEXT.md's scope guard forbids reaching into unrelated mechanisms.
- **Reaching into `mergeCrossFileToplevelCollisions` or the curried-call-list / default-argument-overload
  derivation shape.** Both are explicitly out of scope per 103-CONTEXT.md (Phase 105's and Phase 106's own
  mechanisms respectively) — this phase's fix must not touch either, and the pre-existing
  `kotlinx-html-nested-body-toplevel-collision` and `kotlinx-html-block-overload-gap` tripwire fixtures must
  stay red, unchanged, for the exact same measured reasons `102-GATE-EVIDENCE.md` already recorded.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Computing a bounded type parameter's own JVM erasure | A new ad-hoc "if receiver is generic, look up its bound" helper | The existing `typeParamBounds: Map<String, Scala3TypeRef>` parameter already on `JvmDescriptors.descriptorOf`/`methodDescriptor`, built via `def.typeParams.associate { it.name to it.upperBound }` | This is the exact, already-measured, already-shipped (v0.6 Phase 37) mechanism; `VarargOverloadDisambiguation.descriptorsOf` is the reference implementation to mirror verbatim |

**Key insight:** the fix for this phase is not a new mechanism — it is finishing the rollout of an
already-built, already-verified mechanism to one function (`buildDefaultForwarder`) that was missed when
the mechanism was first introduced for the primary-forwarder computation.

## Common Pitfalls

### Pitfall 1: Assuming the whole `$default` descriptor needs the bounds map, when only the receiver does for THIS symptom set
**What goes wrong:** Over-threading `typeParamBounds` into `fullParamDescriptors`/the return-type component
is harmless but could be skipped as "unnecessary", leaving a latent bug for a different default-argument
function whose trailing/dropped parameter (not the receiver) references a bounded type parameter.
**Why it happens:** `body`'s own params (`classes`, `block`) and return type (`T`, unbounded) happen not to
exercise this path, so a narrow fix (receiver only) would still pass every currently-named symptom.
**How to avoid:** Thread the map through all four call sites uniformly (see Recommended fix shape above),
matching `VarargOverloadDisambiguation.descriptorsOf`'s own "compute once, thread everywhere" convention.
**Warning signs:** A future default-argument function with a bounded type parameter referenced by a
*parameter* (not the receiver) still shows the same `Ljava/lang/Object;`-mismatch skip after this fix lands.

### Pitfall 2: Treating the roadmap's 6-function symptom list as the full blast radius
**What goes wrong:** The fix is a general mechanism change inside one shared function; it will also flip
`colGroup`, `hGroup`, `map`, `optGroup`, `rp`, `samp`, `sup` (measured via `javap` to share the IDENTICAL
`<T, C extends TagConsumer<? extends T>> C.<name>` shape) from skipped to resolved — these are NOT in the
roadmap's named list and the existing `KotlinxHtmlRealLibraryConsumerProofTest` gate test does not currently
assert on them at all.
**Why it happens:** The roadmap's "6 functions, skipped=2 each" framing came from the pre-existing gate
test's own hand-picked `gapped` list, not from an exhaustive sweep of every generic-receiver tag-builder
function in the library.
**How to avoid:** After the fix, re-derive fresh (cache cleared) and grep the WHOLE `d.skipped` list for any
remaining `$default`-shaped entry under `kotlinx/html/`, not just the 6 named functions — confirm the fix's
real reach, and decide (at plan time) whether to widen the gate test's own assertion to the full measured
set or leave the extra wins as an unasserted bonus. This is a "measure the real blast radius before closing
the gate" situation per `kettle-measurement-first-planning`'s own NOT-REACHED discipline, applied in the
positive (wider-than-named) direction instead of the usual negative one.
**Status:** Not yet measured post-fix (no code change made during this research) — flagged as an Open
Question for the plan to resolve with a fresh post-fix derivation.

### Pitfall 3: Forgetting the pre-existing, already-green `defaultMethodDescriptor` unit tests use HAND-WRITTEN descriptor strings, not `buildDefaultForwarder`'s own computation
**What goes wrong:** `DefaultForwarderRuntimeBackingTest.kt`'s existing tests (e.g. "an extension-function
forwarder loads its own receiver from local slot 1 -- DEFAULTBRIDGE-01") construct `RuntimeBackingSpec.
DefaultForwarder` objects directly with a literal `defaultMethodDescriptor` string and never call
`buildDefaultForwarder` itself — so they exercise `emitBody`'s own bytecode-emission correctness, NOT the
descriptor-computation bug this phase fixes, and will stay green and irrelevant to this fix either way.
**Why it happens:** `buildDefaultForwarder` is `private`; only tests going through the public
`RuntimeBackingSpec.of(unit)` entry point (as `RuntimeBackingSpecTest.kt` already does, e.g. "a top-level
function's trailing-default overload gets a MODULE_FACADE defaultForwarders entry", line 1048) actually
exercise the buggy computation.
**How to avoid:** Write the RED-first regression fixture against `RuntimeBackingSpecTest.kt`'s own pattern
(a `Scala3DefDef` with `receiverParam` set to a type-param-ref and a matching bounded `typeParams` entry, fed
through `RuntimeBackingSpec.of(unit)`, asserting on `spec.defaultForwarders.single().defaultMethodDescriptor`
and `.descriptor`) — not against `DefaultForwarderRuntimeBackingTest.kt`'s `emitBody`-focused harness.
**Warning signs:** A new test added to `DefaultForwarderRuntimeBackingTest.kt` that still passes before any
production code change is proof it never exercised the bug.

## Code Examples

### The exact RED-first unit-level fixture shape to write (mirrors `RuntimeBackingSpecTest.kt`'s own existing idiom)

```kotlin
// Source: direct read of RuntimeBackingSpecTest.kt lines 1001-1016 and 1047-1088 (existing idioms in this
// same file), adapted to a BOUNDED, GENERIC receiver -- the shape kotlinx-html's body/html/div/p/
// htmlObject/htmlVar/etc. all share.
private val tagConsumer = Scala3TypeRef(pkg, "TagConsumer") // stand-in for kotlinx.html.TagConsumer

@Test
fun `a trailing-default overload through a BOUNDED generic receiver erases the receiver to its bound, not Object`() {
    val primary = Scala3DefDef(
        name = "body",
        returnType = Scala3TypeRef.typeParamRef("T"), // unbounded -- stays Object, unaffected by this fix
        typeParams = listOf(
            Scala3TypeParam("T"),
            Scala3TypeParam("C", upperBound = tagConsumer), // the receiver's own bound
        ),
        receiverParam = Scala3Param("c", Scala3TypeRef.typeParamRef("C")),
        params = listOf(
            Scala3Param("classes", Scala3TypeRef.STRING),
            Scala3Param("block", someFunction1Type), // a DIFFERENT JVM type than "classes", per the
            // project's own "mix JVM types" fixture discipline (kettle-test-authoring) -- a same-typed
            // pair would stay green on the pre-fix descriptor by coincidence.
        ),
        jvmOwnerInternalName = "kettle/sample/TopsKt",
        jvmOwnerIsStatic = true,
    )
    val overload = primary.copy(
        params = listOf(Scala3Param("classes", Scala3TypeRef.STRING)),
        defaultForward = Scala3DefaultForward(
            droppedParams = listOf(Scala3Param("block", someFunction1Type)),
            mask = 2,
        ),
    )
    val objectDef = Scala3ObjectDef(
        packageName = pkg,
        simpleName = "Tops\$package",
        isSynthetic = true,
        methods = listOf(primary, overload),
        jvmFacadeInternalName = "kettle/sample/TopsKt",
    )
    val spec = requireNotNull(RuntimeBackingSpec.of(Scala3SourceUnit(pkg, "Tops\$package", objectDef = objectDef)))
    val forwarder = spec.defaultForwarders.single()

    // BEFORE the fix: "(Ljava/lang/Object;Ljava/lang/String;...)" -- receiver erased to Object.
    // AFTER the fix:  "(Lkettle/sample/TagConsumer;Ljava/lang/String;...)" -- receiver erased to its bound.
    assertTrue(forwarder.defaultMethodDescriptor.startsWith("(Lkettle/sample/TagConsumer;"))
    assertEquals(DefaultReceiverSource.LOAD_LEADING_PARAM, forwarder.receiverSource)
}
```

Per `kettle-test-authoring`'s own RED-confirmation protocol: confirm this fails for the RIGHT reason before
implementing (`git stash` the fix once written, run, read the literal wrong value in the assertion failure
message — `Ljava/lang/Object;` where `Lkettle/sample/TagConsumer;` belongs — then `git stash pop` and
proceed to GREEN).

### The real-jar GREEN flip (existing test to update, not duplicate)

`KotlinxHtmlRealLibraryConsumerProofTest.kt`'s `gapped` list (line 143: `listOf("html", "body", "div", "p",
"htmlObject", "htmlVar")`) currently asserts each name's `$default` skip IS present. Per
`kettle-test-authoring`'s own "when a real-library fix closes its last skip marker" rule: once the fix lands
and a fresh, cache-cleared derivation shows `skipped=0` for all 6, move these names into a check that asserts
NO skip entry names them (do not simply delete the `gapped` list wholesale — `html` itself still carries 2
`mapperUnsupported` FIDELITY-01 entries, a SEPARATE, still-open Phase 106 concern, so `html` cannot move
into the existing `clean` list's current two-part check without decoupling the "no skip" assertion from the
"no mapperUnsupported" assertion for that one name specifically).

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| `JvmDescriptors.descriptorOf`/`methodDescriptor` default `typeParamBounds = emptyMap()` everywhere | Call sites that need bound-aware erasure (the primary forwarder, via `VarargOverloadDisambiguation.descriptorsOf`) compute and thread a real bounds map | v0.6 Phase 37 (Lens & F-Bound Erasure Fixes, 2026-09-13) introduced the mechanism; `buildDefaultForwarder` was never updated to use it | This phase finishes that rollout for the one remaining caller that still uses the empty-map default where it shouldn't |

**Deprecated/outdated:** None — no API is being removed; this is purely closing a gap in an existing,
still-current mechanism's adoption.

## Open Questions

1. **Does the fix's real reach extend beyond the 6 roadmap-named functions?**
   - What we know: `javap` confirms `colGroup`/`hGroup`/`map`/`optGroup`/`rp`/`samp`/`sup` share the
     byte-identical `<T, C extends TagConsumer<? extends T>> C.<name>` shape and the identical `$default`
     erasure bug, unmeasured by the existing gate test's own hand-picked `gapped` list.
   - What's unclear: whether every one of these additional names is reachable through the SAME derived
     package object (`Gen_consumer_tagsKt`) with no OTHER unrelated gap blocking it (e.g. a parameter type
     this research did not individually check for each name).
   - Recommendation: after implementing the fix, re-derive fresh and grep the full `d.skipped` list for any
     remaining `$default` entries anywhere under `kotlinx/html/`; decide whether to widen SC2's own gate
     assertion to this full measured set (stronger, more honest coverage) or explicitly disclose the extra
     wins as unasserted bonus fixes in the plan's own SUMMARY.md. Either is acceptable; silently ignoring the
     wider reach is not.

2. **Should `buildDefaultForwarder`'s host-matching descriptor (`defaultMethodDescriptor`) also pass
   `kotlincHost = true`, mirroring `VarargOverloadDisambiguation.descriptorsOf`'s own `host` computation?**
   - What we know: `JvmDescriptors.descriptorOf`/`methodDescriptor` already support a `kotlincHost: Boolean =
     false` parameter that only changes behavior for a `scala.Nothing`-typed parameter/return
     (`Ljava/lang/Void;` instead of `Lscala/runtime/Nothing$;`). None of `body`/`html`/`div`/`p`/
     `htmlObject`/`htmlVar`/etc.'s own parameters or return types are `Nothing`-typed, so this flag's absence
     has ZERO measured effect on HTMLDSL-03's own symptom set.
   - What's unclear: whether some OTHER, not-yet-measured default-argument function elsewhere in the engine
     (not kotlinx-html) has a `Nothing`-typed trailing default parameter whose `$default` bridge is
     similarly silently mismatched today, for the same reason (never passing `kotlincHost = true`).
   - Recommendation: out of scope for this phase per 103-CONTEXT.md's own scope guard (no shared mechanism
     with Phases 104-107, and no evidence this is a live symptom for kotlinx-html specifically). Worth a
     one-line note in the plan's own Known Gaps / deferred-items record for a future sweep, not a blocker
     here — do not widen this phase to fix it speculatively.

3. **Does any kotlinx-html function combine a bounded-receiver `$default` bridge with a NON-trailing dropped
   parameter (the interleaved-mask case `DefaultForwarderRuntimeBacking.emitBody` already handles)?**
   - What we know: `body`/`div`/`p`/`html`/`htmlObject`/`htmlVar` all drop exactly their TRAILING `block`
     parameter (mask bit on the last param only) — the simple trailing-drop case.
   - What's unclear: whether some other generic-receiver tag-builder function in the library drops a
     NON-trailing parameter together with the receiver-bound erasure bug, which would exercise BOTH
     `fullParamDescriptors`'s per-position walk AND the bound erasure simultaneously.
   - Recommendation: the recommended fix (thread `typeParamBounds` through all four call sites uniformly,
     not just the receiver-specific one) already covers this combined shape without any extra code; no
     special-casing needed. Flagged here only so the plan's own regression-fixture design can optionally add
     a second, non-trailing-drop fixture variant for completeness (not required for HTMLDSL-03's own named
     symptoms, since none of the 6 named functions exercises this combination).

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle |
| Config file | each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no separate test-framework config file |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun` (unit-level RED/GREEN fixture) |
| Full suite command | `./gradlew :kettle-tasty-emitter:test --rerun` then `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` (real-jar gate) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| HTMLDSL-03 | A bounded generic receiver's own type parameter erases to its real bound (not `Object`) inside a `$default` bridge descriptor | unit | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun` | ❌ Wave 0 (new test method to add to the existing file) |
| HTMLDSL-03 | A fresh, cache-cleared derivation of the real `kotlinx-html-jvm:0.12.0` jar shows `skipped=0` for `html`/`body`/`div`/`p`/`htmlObject`/`htmlVar` | integration (real jar, real `DerivedJarAssembler`) | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun` | ✅ (existing test, `gapped` list needs updating — see Code Examples) |
| HTMLDSL-03 | A real Scala 3 caller invokes a tag-builder function omitting a defaulted trailing parameter, compiling under `-Werror` and executing on a real JVM with an asserted measured value | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` (new `consumerFixtures/kotlinx-html-*` folder, or an existing one updated from `expect=skip`-shaped to `expect=success`) | ❌ Wave 0 (new or updated fixture folder — none of the existing `kotlinx-html-*` fixtures currently exercise the generic-receiver `$default` path end to end with a value assertion; the existing `kotlinx-html-nested-chain-generic-body-root`/`kotlinx-html-div-toplevel-collision` fixtures exercise the PRIMARY forwarder, not the `$default` omission path) |
| HTMLDSL-03 | Zero regressions across kotlinx-html/kotlinx-datetime/Arrow/http4k default-forwarder-dependent suites | regression | `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-testkit:test --continue --rerun` | ✅ (existing suites) |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun`
- **Per wave merge:** `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --tests "*ConsumerFixtureFactoryTest*" --rerun`
- **Phase gate:** Full suite green before `/gsd:verify-work` — per `kettle-test-authoring`'s own blanket-gate discipline, use `--continue` and separately run any module a halted gate does not reach.

### Wave 0 Gaps
- [ ] A new unit test method in `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt`, mirroring the existing `a top-level function's trailing-default overload gets a MODULE_FACADE defaultForwarders entry` idiom (line 1048) but with a BOUNDED generic receiver (`typeParams` entry whose name matches `receiverParam.type.simpleName`) — covers HTMLDSL-03's own RED-first unit-level proof.
- [ ] A new or updated `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-*` folder that calls one of the 6 tag-builder functions OMITTING its defaulted trailing `block`/`classes` parameter through the single-combined-argument-list call shape (the shape `102-GATE-EVIDENCE.md`'s own `kotlinx-html-nested-chain-generic-body-root` fixture already proves resolves for the PRIMARY forwarder) and asserts a real measured value — covers Success Criterion 3's real-Scala-caller proof. Per `kettle-test-authoring`'s "never hand-write `expected.check`" rule, run once with a `PLACEHOLDER` first and copy the real `actual:` text.
- [ ] `KotlinxHtmlRealLibraryConsumerProofTest.kt`'s own `gapped`/`clean` split needs updating once the fix lands (see Code Examples) — not a new file, an edit to the existing gate test.

*(Framework itself — JUnit 5 via Gradle — is already fully present repo-wide; no new framework install needed.)*

## Sources

### Primary (HIGH confidence)
- Direct `javap -p -s` run against the pinned, unmodified `kotlinx-html-jvm-0.12.0.jar`
  (`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-html-jvm/0.12.0/
  5848165ef07532e4b72919ac26f527c0835b7555/kotlinx-html-jvm-0.12.0.jar`), class
  `kotlinx/html/Gen_consumer_tagsKt.class` — the real compiled `$default` bridge descriptors for `body`,
  `html` (both overloads), `div`, `htmlObject`, `htmlVar`, `p`, plus `colGroup`/`hGroup`/`map`/`optGroup`/
  `rp`/`samp`/`sup`.
- Direct read of `RuntimeBackingSpec.kt:1659-1723` (`buildDefaultForwarder`, the root cause),
  `JvmDescriptors.kt:1-211` (the erasure table, confirmed already bound-aware, no change needed),
  `VarargOverloadDisambiguation.kt:1-90` (the already-working sibling mechanism to mirror), and
  `KotlinToScala3Mapper.kt:2260-2320` (the v0.6 Phase 37 fix history and its own documented single-bound vs.
  multi-bound scope boundary).
- `.planning/phases/102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization/102-GATE-EVIDENCE.md`
  — the exact, freshly-measured `kettle: expected ...$default(Ljava/lang/Object;...)...` skip message
  Kettle currently produces, and the `skipped=2`-each measurement naming all 6 functions.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` — read in full to confirm this is a
  documented, deliberate duplicate used only for a different (mapper-side collision) purpose, not touched by
  this fix.
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:120-200` — `Scala3TypeParam`,
  `Scala3Param`, `Scala3DefDef`'s own field shapes, confirming no model change is needed.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` (lines 954-1200) and
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt` (lines
  1-260) — read in full to locate the correct test harness for the RED-first fixture and to confirm the
  WRONG harness (`emitBody`-focused) that would NOT exercise this bug.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt`
  (lines 1-220) — the existing real-jar gate test to update on GREEN.
- `docs/FEATURE_PARITY.md` lines 417-430 — the existing disclosure entry naming this exact gap (item 3 of the
  "Still open" list) that will need a wording update once fixed.
- Project skills `.claude/skills/kettle-derivation-model-rules/SKILL.md`,
  `.claude/skills/kettle-test-authoring/SKILL.md`,
  `.claude/skills/kettle-measurement-first-planning/SKILL.md`,
  `.claude/skills/kettle-finding-triage/SKILL.md` — read in full for project-specific test/fixture/erasure
  conventions this research and the eventual plan must follow.

### Secondary (MEDIUM confidence)
None — every substantive claim in this research was verified against primary sources (direct `javap`, direct
source read, or this project's own fresh gate evidence).

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Root cause location and exact fix shape: HIGH — confirmed by direct source read plus a working sibling
  mechanism in the same codebase that already solves the identical sub-problem (bounded type-parameter
  erasure) for a different call site.
- Real-world symptom measurement (both sides of the mismatch): HIGH — both the real compiled descriptor
  (fresh `javap`) and Kettle's own currently-wrong computed descriptor (fresh gate evidence, quoted verbatim)
  were independently measured, not inferred.
- Full blast radius (how many functions beyond the named 6 are affected): MEDIUM — `javap`-confirmed for 7
  additional names sharing the identical signature shape, but not yet re-derived post-fix to confirm all are
  actually clean afterward (Open Question 1).
- Test harness location for RED-first fixture: HIGH — confirmed by reading both the correct
  (`RuntimeBackingSpecTest.kt`) and incorrect (`DefaultForwarderRuntimeBackingTest.kt`) candidate harnesses
  in full and tracing which one actually calls the buggy code path.

**Research date:** 2026-10-24
**Valid until:** No external dependency is involved (purely an internal, already-committed-codebase fix); this
research stays valid until the fix itself lands (at which point it becomes historical record, same as prior
phases' own RESEARCH.md files) or until any of the four touched line numbers shift due to an unrelated,
intervening commit to `RuntimeBackingSpec.kt`.
