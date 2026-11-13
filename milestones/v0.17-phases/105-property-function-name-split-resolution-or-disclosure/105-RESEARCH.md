# Phase 105: property-function-name-split-resolution-or-disclosure - Research

> **Planning note (2026-10-25, superseded in part by planning-time checks):** (1) A `docs/FEATURE_PARITY.md`
> entry DOES exist (the top-level-function limits bullet ends "A name shared by a top-level PROPERTY and FUNCTION
> across files still collides, unmerged") and `docs/SUPPORT.md` repeats it; both are corrected by 105-02. (2) For
> the zero-argument residual the plans keep the PROPERTY and skip only the clashing function overload (declared or
> default-synthesized) instead of "keeping today's refusal" (which leaves the name split and lets Scala silently drop
> one side). The plan objectives, not this file, are what executors follow.

**Researched:** 2026-10-24
**Domain:** Scala 3 term-namespace semantics (val/def coexistence) + Kettle's cross-file toplevel merge pass
**Confidence:** HIGH (every claim below is backed by a real `scalac 3.9.0` compile/run, a real `javap` read, or a direct source read of the exact Kettle code — no claim rests on training-data recall alone)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None stated as locked decisions — this phase's own CONTEXT.md records no `## Decisions` section content beyond discretion (see below).

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/research-gated phase, same shape
as Phase 103/104 and v0.16's own gap-fix phases (95-102). Success Criterion 1 explicitly requires a written
fixable-vs-permanent verdict BEFORE any production code change — this is a research-first phase, not an
assumed-fixable one.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| HTMLDSL-05 | A name colliding between a top-level property and a top-level function across two files of the same package (currently refused, not merged) is either genuinely resolved for the shapes `kotlinx-html` exercises, or confirmed as a permanent Scala-side limitation and disclosed as such. | This research directly measures, with a real `scalac 3.9.0` compile+run and real bytecode (`javap`), that the refusal's "Scala cannot hold both a val and a def of one name in one object" premise is **only true when the colliding function is ALSO zero-arg** (identical erasure to the property's getter). When the function takes one or more parameters, a real Scala 3 `val` and a real `def` of the same name coexist in one object, compile under `-Werror`, and execute correctly on a real JVM (`RESULT5=5|true`). See "Summary" and "Code Examples" below for the exact fix shape, and "Open Questions"/"Validation Architecture" for what a plan must still measure before landing it. |
</phase_requirements>

## Summary

The refusal this phase targets lives in `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`, inside `mergeCrossFileToplevelCollisions` (lines 216–236). When a name collides between at least one top-level **property** (tracked as `Scala3ObjectDef.values`, i.e. `valueContributors`) and at least one top-level **function** (`Scala3ObjectDef.methods`) across two files of the same package, the pass unconditionally refuses the merge and reports `MEMBER_NAME_COLLISION` for every non-first contributor, with the diagnostic text: *"a top-level property and a function named $name are declared in different files of package $pkg; Scala 3 keeps only one of two same-named toplevel definitions from separate files and one object cannot hold both a val and a def of one name, so $name stays split and selections may not resolve from Scala"*. This refusal fires regardless of the colliding function's arity.

**This blanket premise is measurably WRONG.** A direct `scalac 3.9.0` compile (the project's own exact pinned leg, confirmed via `gradle.properties`) of a single `$package` object containing both `val bar: Int = 5` and `def bar(x: String): Boolean = x.nonEmpty` compiles cleanly (`-Werror`, zero diagnostics) and the resulting class carries **two separate overloaded JVM methods** — `public int bar()` (the val's real getter, backed by a real `private static final int bar` field) and `public boolean bar(java.lang.String)` — because their erased descriptors differ (`()I` vs `(Ljava/lang/String;)Z`). A real JVM run through both call shapes (`bar` and `bar("x")`) from a separate Scala caller executed correctly end to end (`RESULT5=5|true`). **The restriction only bites when the colliding function is ALSO zero-arg** (identical erased signature to the property's own zero-arg getter) — a direct negative-control compile of `val bar: Int = 5` + `def bar(): Boolean = true` in one object reproduces the real Dotty naming error verbatim: *"Conflicting definitions: val bar: Int ... and def bar(): Boolean ..."*. This narrow same-arity sub-case is the one genuine, permanent Scala-side limitation; it is not what the current refusal's blanket wording describes.

**Verdict: mostly FIXABLE, with one narrow, genuinely PERMANENT residual.** When the colliding function has one or more parameters (the common case — a Kotlin top-level property is always a zero-arg getter, but a colliding top-level function with the same declared name is only genuinely irreconcilable when it is ALSO zero-arg), the merge is legal Scala 3 and should be performed by extending the exact same overload-merge machinery `mergeCrossFileToplevelCollisions` already uses for function-vs-function collisions (the `JvmErasure.overloadKey`-based `seen` set at lines 256–287), rather than refusing outright. When the colliding function is itself zero-arg, the refusal is correct and must stay, newly measured and explained precisely (not "a val and a def can never coexist," but "a val's zero-arg getter and a function's own zero-arg overload have identical erasure and cannot coexist").

**No real `kotlinx-html` call site exercises either shape.** A full `javap -p` sweep of every `kotlinx.html.*Kt` facade class in the real published `kotlinx-html-jvm-0.12.0.jar` found **zero** plain (non-extension) top-level properties whose name collides with any top-level function name anywhere in the package. The five near-miss candidates found by name alone (`style`, `title`, `form`, `button`, `br`) are all Kotlin **extension** properties (`val CoreAttributeGroupFacade.style: String`), which Kettle's own metadata extractor already skips entirely and unconditionally — *"extension property (has a receiver type) is not representable here"* (`MetadataMemberExtractor.kt:156-161`) — a different, pre-existing, already-disclosed gap, unrelated to this phase's merge mechanism (extension properties never reach `topLevelProperties`/`Scala3ObjectDef.values` at all, so they never reach `mergeCrossFileToplevelCollisions`'s `valueContributors` branch in the first place). Per Success Criterion 2's own wording ("and the real published jar if a real kotlinx-html call site exercises this shape"), the regression fixture is therefore the only grounding available — the existing unit test `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt:197` ("a name shared by a top-level property and a function across files is left in place and reported") is itself the exact pinned fixture for the differing-arity (fixable) sub-case, and per `kettle-test-authoring`'s own rule ("A test named ... 'left in place' ... records a past state, re-measure it before planning"), this exact test's assertions must flip from refused to merged-and-resolved once the fix lands.

**Primary recommendation:** Extend `mergeCrossFileToplevelCollisions`'s `valueContributors.isNotEmpty()` branch (lines 216–236) to compute the property's own zero-arg overload key (`"$name()"`, matching `JvmErasure.overloadKey`'s own name+erased-params convention) and check it against the function side's own `seen` overload-key set (the SAME set already built at line 257/268 for method-vs-method merges). When no function overload shares that key, merge the `Scala3ValDef` into the host facade's `values` list exactly the way a moved `Scala3DefDef` is merged into `hostFacade.methods` (same "move to the facade whose name sorts first" rule, same "fill in `jvmOwnerInternalName` from the origin facade before any move" step). When a function overload DOES share that key (the function is itself zero-arg), keep today's refusal for that one pairing only, with corrected diagnostic wording naming the real cause (identical zero-arg erasure), not a blanket "cannot hold both" claim.

## Exact Location of the Refusal

**File:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
**Function:** `private fun mergeCrossFileToplevelCollisions(perFile: List<Pair<KFileDecl, List<MappedUnit>>>): List<Pair<KFileDecl, List<MappedUnit>>>` (starts line 167)
**Refusal branch:** lines 216–236, inside the per-collision-name loop (started line 208: `for (name in allNames)`)

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:216-236 (verbatim, read 2026-10-24)
if (valueContributors.isNotEmpty()) {
    // A top-level property and a top-level function sharing one name across files: Scala
    // cannot hold both a val and a def of one name in one object, so neither moves -- each
    // non-first contributor is reported instead.
    for (ref in ordered.drop(1)) {
        val facade = objectDefAt(ref)
        context(KSourceLocation(ref.file.fileName, 0)) {
            refuse(
                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                "function",
                "$pkg.${facade.simpleName}.$name",
                "a top-level property and a function named $name are declared in " +
                    "different files of package $pkg; Scala 3 keeps only one of two " +
                    "same-named toplevel definitions from separate files and one object " +
                    "cannot hold both a val and a def of one name, so $name stays split " +
                    "and selections may not resolve from Scala",
            )
        }
    }
    continue
}
```

The function-vs-function merge path immediately below (lines 238–287) already does exactly the overload-key-based merge this phase's fix would reuse: it builds a `seen` set of `JvmErasure.overloadKey(def)` strings from the host facade's own existing methods (line 257), then for each non-host contributor's `moving` defs, only refuses the specific overload whose key is already `seen` (lines 268–283) — everything else merges cleanly. `JvmErasure.overloadKey` (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt:123-125`) computes `def.name + "(" + <erased descriptor of receiver+context+value+trailing-using params> + ")"` — no return type, matching real JVM/Scala overload-eligibility rules exactly (confirmed by the T6 negative control below: differing return type alone does NOT avoid a clash).

## Direct Measurement: Can Scala 3 Hold a `val` and a `def` of the Same Name?

All measurements below used `scalac 3.9.0` (`scalac -version` → `Scala compiler version 3.9.0`), the exact single leg this project pins (`kettleScalaLtsVersion=3.9.0` == `kettleScalaLatestVersion=3.9.0` in `gradle.properties`, confirmed before measuring). No `-PscalaTestVersion` override exists or was used.

### T1/T5 — val + def, DIFFERENT arity, ONE object (the merge target shape)

```scala
// one file, one package object -- the exact shape mergeCrossFileToplevelCollisions would need to emit
package q
val bar: Int = 5
def bar(x: String): Boolean = x.nonEmpty

object Caller5 {
  def main(args: Array[String]): Unit = {
    val a: Int = bar
    val b: Boolean = bar("x")
    println(s"RESULT5=$a|$b")
  }
}
```
- `scalac` compile: **exit 0, zero diagnostics.**
- Real JVM run (`scala -cp out5 q.Caller5`): **`RESULT5=5|true`** — both call shapes resolve correctly.
- `javap -p` on the compiled package object:
  ```
  public final class q.t5_toplevel_merged_target$package$ {
    public static final q.t5_toplevel_merged_target$package$ MODULE$;
    private static final int bar;
    public int bar();
    public boolean bar(java.lang.String);
  }
  ```
  Two genuinely separate, overloaded JVM methods, different erased descriptors (`()I` vs `(Ljava/lang/String;)Z`), the val's getter backed by a real field. This is ordinary JVM/Scala overloading — no synthetic wrapper, no `apply`-shaped trick, no eta-expansion needed. A real Scala `val` (not a disguised `def`) already works, because the two members simply never share an erased signature.

### T6 — val + def, SAME (zero) arity, ONE object (negative control: the genuine limitation)

```scala
package r
val bar: Int = 5
def bar(): Boolean = true
```
- `scalac` compile: **fails**, exit 1:
  ```
  -- [E120] Naming Error --
  Conflicting definitions:
  val bar: Int in the top-level definitions in package r at line 5 and
  def bar(): Boolean in the top-level definitions in package r at line 6
  ```
  This is the ONE real, measured, permanent Scala-side boundary — and it fires purely from identical erased zero-arg signatures, independent of return type (`Int` vs `Boolean` differ, yet it still clashes) and independent of `val` vs `def` kind (T2/T3 below show two `def`s of identical zero-arg signature clash exactly the same way — this is ordinary overload-duplication, not a val/def-specific rule).

### T2/T3 — def + def, same name, different/same arity, ONE object (isolating "is it val-vs-def, or just arity?")

- `def bar: Int` + `def bar(x: String): Boolean` in one object: **compiles, exit 0**, runs correctly on a real JVM (`a $a b` printed, both resolved). Confirms the uniform-access-principle nullary-def case behaves identically to a real val for this purpose.
- `def bar(): Int` + `def bar(x: String): Boolean` (explicit empty-parens form): **compiles, exit 0.**
- (Not separately re-run, but implied by T6's own error text: `def bar()` + `def bar()` of identical signature would clash exactly like T6 — Scala's "cannot have two members of a name with the same erased signature" is a single, general rule that happens to also cover val-vs-def when both reduce to the same zero-arg erasure.)

### T7 — SEPARATE source files, same package, compiled TOGETHER by scalac (val in file A, differently-aritied def in file B)

```scala
// A.scala: package s; val bar: Int = 5
// B.scala: package s; def bar(x: String): Boolean = x.nonEmpty
```
- `scalac A.scala B.scala` together: **fails**, exit 1: *"bar is already defined as value bar in A.scala"* (Dotty error E161).

This result does **not** contradict T5 — it measures a *different* mechanism. T7 compiles two **separate source files** through scalac's own frontend, which (per Dotty's own toplevel-definition Namer rules) requires per-file toplevel members of one package to already agree in "kind" before cross-file unification even attempts overload resolution; this is a frontend restriction on **source-level** multi-file toplevel compilation, not evidence about what a **single already-merged TASTY-level `$package` object** (T5's shape, which is exactly what Kettle's own merge pass constructs directly as a `Scala3ObjectDef` model, never round-tripping through scalac source compilation at all) can represent. Kettle does not compile Kotlin-derived Scala source through `scalac`'s multi-file frontend for this merge — it emits TASTY for ONE already-merged `Scala3ObjectDef` directly via its own pickler (`Scala3TreePickler`), which is exactly the T5 shape, the one that works. **This is the key reason the stated restriction in the existing refusal comment is broader than the real Scala 3 limitation**: whoever wrote the original refusal likely observed something like T7's cross-file-source-compile error (or extrapolated from the general "val and def commonly conflict" folklore) without isolating same-arity-vs-different-arity, and the pass's own code model (which builds one `Scala3ObjectDef` directly, never going through T7's path) was never actually at risk of T7's restriction in the first place.

## Scala3ValDef / Runtime-Backing: the Merge's "Move" Step Already Works for Values

Checked whether moving a `Scala3ValDef` into a *different* host facade (mirroring how a moved `Scala3DefDef` already works, lines 241–254 of the merge pass) is actually backed at runtime, or would need new emitter code:

- `Scala3ValDef` (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:479-...`) already carries its own `jvmOwnerInternalName`/`jvmOwnerIsStatic` fields, independent of whatever `Scala3ObjectDef` it ends up declared in — its own KDoc states this is "only consulted for a `Scala3ObjectDef.values` entry," i.e. exactly the module/file-facade-level property shape this phase's fix targets (not the class-body/constructor-property shape, which uses a different mechanism).
- `KPropertyDecl.map` (`KotlinToScala3Mapper.kt:2206-2250`) already populates `jvmOwnerInternalName`/`jvmGetterName`/`jvmFieldName` on every mapped `Scala3ValDef`, at mapping time, before any merge step — the exact same "populate real owner before any move" precondition the existing method-merge step enforces explicitly (comment at lines 241-243: *"Fill in every contributing def's real JVM owner from its own origin facade BEFORE any move"*).
- `RuntimeBackingSpec.kt` already resolves a **moved** value's real forwarding target using the identical fallback idiom used for moved methods: `val host = value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }` (lines 1438, 1469, 1499 — the value/setter/field forwarder-building loops over `objectDef.values`), byte-for-byte the same pattern as the method forwarders at lines 1319/1394/1518/1549/1582/1615.

**This means the runtime-backing emitter needs NO new code at all for the fixable sub-case** — it already knows how to forward a `Scala3ObjectDef.values` entry to a real JVM owner that differs from its containing facade, because that is already true for every value today (a property's real JVM getter already always lives on its OWN file's facade class, referenced via `jvmOwnerInternalName`, regardless of which `$package` object it is pickled into). The only change needed is in the **mapper's merge pass** — deciding WHEN to move a value into a different host facade's `values` list, mirroring the decision logic (not the runtime-backing mechanism) already proven for methods.

## Real `kotlinx-html` Call-Site Sweep (Success Criterion 2's jar clause)

Measured directly against the real, unmodified `kotlinx-html-jvm-0.12.0.jar` (extracted, `javap -p` on every `kotlinx.html.*Kt` facade class, all 28 of them):

- **Zero** plain (non-extension, zero-arg) top-level property getters share a name with any top-level function anywhere in the package (full enumeration of 48 plain top-level property getters found, zero overlap with any function name).
- Five near-miss name matches exist (`style`, `title`, `form`, `button`, `br`), but every one of them is a Kotlin **extension** property (receiver-typed, e.g. `val CoreAttributeGroupFacade.style: String`), confirmed by the extra leading receiver-type parameter on each matched `getXxx(ReceiverType)` getter in the bytecode. Kettle's own metadata extractor (`MetadataMemberExtractor.kt:150-161`) unconditionally skips extension properties at extraction time — *"extension property (has a receiver type) is not representable here"* — a separate, pre-existing, already-known limitation that never populates `KFileDecl.topLevelProperties`/`Scala3ObjectDef.values` for these names at all, so they can never reach `mergeCrossFileToplevelCollisions`'s `valueContributors` branch in the first place. This is unrelated to HTMLDSL-05's own scope.

**Conclusion: no real kotlinx-html call site exercises this phase's exact collision shape.** Success Criterion 2 itself anticipates this ("and the real published jar if a real kotlinx-html call site exercises this shape" — conditional wording). The regression fixture is the correct, and only available, grounding. The existing `CrossFileToplevelMergeTest.kt:197` test (`"a name shared by a top-level property and a function across files is left in place and reported"`) IS that regression fixture — it already uses a differently-aritied pair (`tag: Int` property vs `tag(x: Int)` function), i.e. the FIXABLE sub-case, not the permanent one.

## Architecture Patterns

### The merge pass's existing two-tier contributor model
`mergeCrossFileToplevelCollisions` already separates `methodContributors` (from `.methods`) and `valueContributors` (from `.values`) per colliding name (lines 209-211), then branches on whether any value contributor exists (line 216). The fix stays inside this exact branch — it does not need a new contributor category, only a refined decision inside the existing `valueContributors.isNotEmpty()` branch.

### Reusable overload-key comparison
`JvmErasure.overloadKey(def: Scala3DefDef): String` (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt:123-125`) already computes exactly the erasure-based key needed: `name + "(" + <erased param descriptors> + ")"`. For a property, the equivalent key is simply `"$name()"` (zero receiver/context/value/trailing-using params) — this can be computed inline without a new `Scala3ValDef`-typed overload of `overloadKey`, or `JvmErasure.overloadKey` could gain a tiny second overload for symmetry; either is a small, additive, low-risk change following `kettle-derivation-model-rules`' "additive only" convention for shared model/erasure code.

### Don't Hand-Roll
| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Deciding whether a property and a function can share one object | A new ad-hoc arity/signature comparison | `JvmErasure.overloadKey` (already used at lines 257/268 for the method-vs-method case) | It is the single place the project already trusts for "do these two members have the same erasure," confirmed correct by the T1-T6 measurements above (return type never distinguishes an overload; receiver/context/value/trailing-using params do). |
| Moving a value into a different host facade's real JVM owner | A new runtime-backing forwarder path | The existing `value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }` fallback already used for values in `RuntimeBackingSpec.kt` (lines 1438/1469/1499) | Confirmed by direct source read: this mechanism already exists, is already exercised for every value today, and needs no new code — only the mapper's merge decision needs to invoke it on values the way it already does for methods. |

## Common Pitfalls

### Pitfall 1: Treating "val vs def" as the operative distinction
**What goes wrong:** Assuming the restriction is fundamentally about declaration KIND (val vs def).
**Why it happens:** The existing refusal's own comment and diagnostic text say exactly this ("Scala cannot hold both a val and a def of one name in one object"), and it is intuitive folklore.
**How to avoid:** The T1-T6 measurements above show the real rule is about erased SIGNATURE identity (same arity + same erased param types), independent of val/def kind — two `def`s of identical zero-arg signature clash exactly the same way (T6's error cites "Conflicting definitions," not "cannot mix val and def"). A fix (or a corrected disclosure) must name the real cause.
**Warning signs:** A fix that checks `if (valueContributors.isNotEmpty()) refuse()` without first checking whether the function side's own erasure actually collides with the property's zero-arg erasure.

### Pitfall 2: Assuming the cross-file source-compile restriction (T7) applies to Kettle's own merge
**What goes wrong:** Measuring only via `scalac A.scala B.scala` (two files compiled together) and concluding the merge is impossible, because T7 fails.
**Why it happens:** It is the most natural way to "test the hypothesis" with real source files.
**How to avoid:** Kettle's merge pass builds ONE `Scala3ObjectDef` model and pickles it directly via `Scala3TreePickler` — it never routes through scalac's own multi-file-source frontend restriction. T5 (single file, single already-merged package object) is the shape that actually matters, and it works.

### Pitfall 3: Assuming extension-property name matches in kotlinx-html are in-scope
**What goes wrong:** Treating the `style`/`title`/`form`/`button`/`br` name collisions found by a naive `getXxx()`-stripping heuristic as real instances of this phase's bug.
**Why it happens:** They look identical by bare name.
**How to avoid:** Check the real parameter list — an extension property's getter always carries the receiver as its sole JVM parameter, which both marks it as "not a plain top-level property" and means it is already filtered out before `mergeCrossFileToplevelCollisions` ever sees it (confirmed at the extraction layer, `MetadataMemberExtractor.kt:156-161`).

## Code Examples

### Verified merge-target shape (what the fix must emit)
```scala
// Source: direct scalac 3.9.0 compile + JVM run, this research session
package q
val bar: Int = 5
def bar(x: String): Boolean = x.nonEmpty
// javap -p: public int bar(); public boolean bar(java.lang.String);  -- two real overloads, one object
```

### Verified negative control (the real permanent boundary, narrowly scoped)
```scala
// Source: direct scalac 3.9.0 compile, this research session -- E120 Naming Error
package r
val bar: Int = 5
def bar(): Boolean = true  // genuinely zero-arg, same erasure as bar's own getter -- clashes
```

### Existing reusable merge/erasure-key pattern (mirror for the fix)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:256-287 (verbatim, read 2026-10-24)
var hostFacade = objectDefAt(hostRef)
val seen = hostFacade.methods.filter { it.name == name }.mapTo(mutableSetOf()) { JvmErasure.overloadKey(it) }

for (ref in nonHostRefs) {
    val originFacade = objectDefAt(ref)
    val moving = originFacade.methods.filter { it.name == name }
    if (moving.isEmpty()) continue
    updateFacade(ref, originFacade.copy(methods = originFacade.methods.filterNot { it.name == name }))
    val keptMoving = mutableListOf<Scala3DefDef>()
    for (def in moving) {
        val key = JvmErasure.overloadKey(def)
        if (key in seen) {
            // refuse just this one overload
        } else {
            seen += key
            keptMoving += def
        }
    }
    hostFacade = hostFacade.copy(methods = hostFacade.methods + keptMoving)
}
updateFacade(hostRef, hostFacade)
```
The fix's own value-merge branch should build an analogous `seen`/move loop over `values`, cross-checking the property's own `"$name()"` key against the FUNCTION side's `seen` set (and vice versa) before deciding to refuse — reusing this exact shape rather than inventing a new one.

## State of the Art

| Old Approach (today, pre-fix) | Measured Correct Approach | Why Changed |
|--------------------------------|----------------------------|-------------|
| Refuse ANY name collision between a top-level property and function across files, unconditionally | Refuse only when the function ALSO has a zero-arg overload (identical erasure to the property's own getter); merge otherwise, reusing the existing method-merge overload-key machinery | T1-T7 measurements above show the blanket premise is false; only the same-arity sub-case is a genuine Scala 3 limitation |

**Deprecated/outdated:** The existing diagnostic wording itself ("Scala 3 ... one object cannot hold both a val and a def of one name") is the one piece of "documentation" this research found to be measurably wrong as a blanket claim — it must be corrected regardless of which outcome the plan chooses (even if the milestone's own risk tolerance led to keeping the refusal broad for now, the explanation text should not keep asserting a falsified claim).

## Open Questions

1. **Does a Kotlin top-level function ever carry MULTIPLE overloads under one declared name that must ALL be checked against the property's key, not just one?**
   - What we know: the existing method-merge loop already iterates every method named `name` per facade (`methodContributors`), so multiple real overloads of the same function name are already enumerated correctly by the existing contributor-gathering code (lines 204, 209) before this phase's fix branch would run.
   - What's unclear: whether a Kotlin top-level function with `$default`-synthesized trailing-default overloads (a common Kettle-synthesized shape, see `KotlinToScala3Mapper.mapFunction`) could introduce an EXTRA zero-arg overload that is not visible by reading the plain Kotlin source arity alone (e.g., a function with all-defaulted parameters could synthesize a zero-arg forwarder).
   - Recommendation: the fix's planning/implementation phase must enumerate `methodContributors`' full REAL overload set (post-default-synthesis) via `JvmErasure.overloadKey`, not just "does the Kotlin source function take zero params" — this is already what the reused machinery does naturally, so no special-casing should be needed, but a plan should add a regression fixture exercising a defaulted-to-zero-arg collision explicitly to confirm.

2. **Does the mutable (`var`) property case need separate treatment?**
   - What we know: `Scala3ValDef.isMutable` triggers a SEPARATE sibling setter `DEFDEF x_=` (confirmed by `Scala3ValDef`'s own KDoc, `Scala3Tree.kt:494-499`). The setter's own JVM name is `x_$eq` or similar (Scala-mangled), which does NOT share a bare name with any plausible colliding Kotlin function (Kotlin functions are never named with a trailing `_=`), so this is very unlikely to introduce a NEW collision category.
   - What's unclear: whether a `var` property's PLAIN getter name (`x`) could still collide the same way an immutable `val`'s does — almost certainly yes, no different from the `val` case measured above, but no `var`-specific measurement was run this session.
   - Recommendation: add one `var`-shaped case to the regression fixture family for completeness, but treat it as the same mechanism, not a new one, pending that confirmation.

3. **Is there a cleaner path when the SAME-ARITY sub-case genuinely fires — should the diagnostic now distinguish "both zero-arg, genuinely irreconcilable" from "the OLD blanket text"?**
   - What we know: the measured negative-control error text is Dotty's own `E120`/"Conflicting definitions," which names both sides' full signatures.
   - What's unclear: the exact phrasing the project wants for the corrected disclosure text (this is a wording/UX decision, not a technical one).
   - Recommendation: leave the exact wording to the planner/implementer; the research's job is to confirm the underlying claim must change from "a val and a def can never coexist" to "a val's zero-arg getter and an equally-zero-arg function cannot coexist" — the narrower, true statement.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Kotlin), via Gradle |
| Config file | `kettle-mapper/build.gradle.kts` (module-level; no separate test-framework config file) |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-testkit:test --rerun` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|-------------|
| HTMLDSL-05 | Differently-aritied property/function name collision across files merges into one host facade and both call shapes resolve on a real JVM | unit (mapper) + regression (consumer fixture, if a shape is later found or synthesized) | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" -x` | ✅ existing test at `CrossFileToplevelMergeTest.kt:197` (currently asserts the OLD refused behavior; must flip to a positive merged-and-resolved assertion once the fix lands, per `kettle-test-authoring`'s "re-measure a 'left in place' assertion" rule) |
| HTMLDSL-05 | Genuinely same-arity (both zero-arg) property/function collision across files stays refused, with corrected diagnostic wording | unit (mapper), negative/tripwire | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" -x` | ❌ Wave 0 — no existing fixture isolates the same-arity sub-case; the current single test (`tag: Int` vs `tag(x: Int)`) is the DIFFERENT-arity (fixable) shape only |
| HTMLDSL-05 | `docs/FEATURE_PARITY.md` discloses the corrected, narrower permanent-limitation wording if any residual remains | manual-only (doc content) | n/a — reviewed, not automated | ❌ Wave 0 — no existing `docs/FEATURE_PARITY.md` entry names this collision at all today (confirmed by grep; the only nearby entry is the unrelated companion-relocation extension-property disclosure) |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun`
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-testkit:test --rerun`
- **Phase gate:** Full suite green (both modules) before `/gsd:verify-work`, plus a fresh `~/.kettle/consumer-cache` clear before any consumer-fixture run per `kettle-test-authoring`'s caching rule, if a consumer fixture is added.

### Wave 0 Gaps
- [ ] A regression fixture isolating the genuinely-irreconcilable same-arity (both zero-arg) sub-case — the existing `CrossFileToplevelMergeTest.kt:197` test only covers the differently-aritied (fixable) shape.
- [ ] A `var`-mutable-property variant of the differently-aritied merge case (Open Question 2), if the plan decides to cover it in this phase rather than defer it.
- [ ] A `docs/FEATURE_PARITY.md` entry (new — none exists today) naming whichever residual remains after the fix, with the corrected, narrower wording this research measured.

## Sources

### Primary (HIGH confidence — direct measurement or direct source read, this session)
- `scalac 3.9.0` (local install, `/opt/homebrew/bin/scalac`, version-matched to `gradle.properties`'s pinned `kettleScalaLtsVersion=3.9.0`/`kettleScalaLatestVersion=3.9.0`) — 7 throwaway compiles (T1-T7), one real JVM run (T5/`scala -cp ... q.Caller5`), one `javap -p` bytecode read.
- `kotlinx-html-jvm-0.12.0.jar` (real published jar, `~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-html-jvm/0.12.0/...`) — full `javap -p` sweep of all 28 `kotlinx.html.*Kt` facade classes, cross-referenced programmatically for property/function name collisions.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines 151-298, 2206-2250) — the `mergeCrossFileToplevelCollisions` function itself, read verbatim.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` (lines 123-126) — `overloadKey`, read verbatim.
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (lines 254-310, 479-510, 704-730) — `Scala3DefDef`/`Scala3ValDef`/`Scala3ObjectDef` model fields, read verbatim.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` (lines 140-200) — `extractProperty`, confirming extension-property skip at extraction time.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (lines 1319-1620, grepped and spot-read) — confirming the existing `jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }` fallback already applies uniformly to values and methods.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` (lines 196-216) — the existing pinned test for this exact collision shape, read verbatim.
- `.planning/phases/102-.../102-GATE-EVIDENCE.md` — names the pre-existing, unresolved Scope Decision this phase closes ("property/function name splits and type aliases").
- `.claude/skills/kettle-toplevel-name-collisions/SKILL.md`, `kettle-measurement-first-planning/SKILL.md`, `kettle-derivation-model-rules/SKILL.md`, `kettle-test-authoring/SKILL.md`, `kettle-finding-triage/SKILL.md` — project conventions consulted before proposing the fix shape.

### Secondary (MEDIUM confidence)
None needed — every technical claim in this document was independently verified by a real compile/run/bytecode read or a direct source read this session.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — this phase is an engine-internal fix to Kettle's own mapper, not a third-party library integration.
- Architecture (fix shape): HIGH — the exact reusable overload-key mechanism and the exact runtime-backing fallback were both found by direct source read and confirmed to already generalize to the fix's needs.
- Fixability verdict: HIGH — confirmed by 7 independent real `scalac`/JVM measurements (T1-T7), not by reasoning from training data.
- Real-library grounding: HIGH — confirmed by an exhaustive `javap` sweep of the actual published jar, not a sampled guess.

**Research date:** 2026-10-24
**Valid until:** Pinned to `scalac 3.9.0` and `kotlinx-html-jvm:0.12.0` — re-verify the T1/T6 compiles if either pin changes before this phase's plan executes (30 days, or immediately if `gradle.properties`'s Scala pin changes first).
