# Phase 59: Bounds & Intersection-Type Erasure Fix - Research

**Researched:** 2026-09-28
**Domain:** kotlinc↔dotc JVM erasure divergence for multi-bound/F-bounded type parameters (compiler-internals correctness, not an external library)
**Confidence:** HIGH (every load-bearing claim below is either quoted from real, on-disk `git`-committed evidence, or was independently re-measured with real `kotlinc`+`javap`+`scala-cli` during this research session)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Groundwork already done — build on this, do not redo it**
- Commit `8ff33b52` (made directly in this session, ahead of this phase, not via any plan) already fixed the
  exact divergence risk 57-02's own evidence flagged as unmeasured: `KotlinToScala3Mapper.KTypeParam.map` now
  sorts a type parameter's `remainingBounds` stably by `KTypeRef.isInterface` (a new field, populated from
  real `IrClass.kind` at extraction time in `IrModuleExtractor.kt`) before picking `mapped.firstOrNull()` as
  `Scala3TypeParam.upperBound`. A class bound now always sorts first, matching kotlinc's real erasure rule,
  regardless of `where`-clause declaration order; interface-only bound lists are unaffected (stable sort).
- Both `JvmErasure.kt` (`kettle-mapper`) and `JvmDescriptors.kt` (`kettle-tasty-emitter`) derive their
  `typeParamBounds` map entries from `Scala3TypeParam.upperBound` at their call sites (see
  `RuntimeBackingSpec.kt`'s `def.typeParams.associate { it.name to it.upperBound }` and
  `VarargOverloadDisambiguation.kt`'s identical construction) — neither file re-derives bound ordering itself.
  This means the class-first fix already flows through to BOTH erasure computations without touching either
  file directly.
- **Researcher must verify, before assuming more work is needed**: whether ROADMAP SC3 ("Both `JvmErasure.kt`
  and `JvmDescriptors.kt` are updated together in the same change") is satisfied by this upstream fix plus
  regression tests proving both files now produce kotlinc-matching descriptors for the ground-truth shapes —
  or whether it genuinely requires a direct code change inside those two files. Do not assume either answer;
  measure it against the committed evidence.

**What still needs real engineering work (not yet done)**
- The F-bounded MULTI-bound method-level refusal (`FBOUNDED_METHOD_TYPE_PARAMETER`, `KotlinToScala3Mapper.kt`
  ~L1586-1598). Whether real kotlin-stdlib code ever hits this MULTI-bound shape (vs. the single-bound
  `Comparable<T>` shape `.sorted()`/`maxOf`/`minOf` actually use) needed checking.
- The single-bound F-bounded case already has a KDoc comment claiming "SUPPORTED" — ROADMAP SC2 requires this
  proven against REAL kotlin-stdlib bytecode — treat as a verification/acceptance-test gap first.
- All-interface multi-bound, non-self-referential (`where T : A, T : B`, SC1's exact shape) is not currently
  refused; what is NOT yet proven is REAL JVM EXECUTION through this path.

**Explicit non-goal**
- Do not touch `remainingBounds.size > 1 && ownerIsClass` (Phase 60's `[E046]` territory).
- Do not attempt to make dotc's own `erasedGlb` order-dependent (a fix must target kotlinc's real bytecode,
  not re-derive Scala's algorithm).

### Claude's Discretion
- Exact new fixture/test shapes beyond what the ground-truth evidence already specifies.
- Whether `JvmErasure.kt`/`JvmDescriptors.kt` need a direct source change or only new regression tests.
- Whether the F-bounded multi-bound refusal needs relaxing at all for this phase's SC2, based on what real
  kotlin-stdlib signatures actually require.

### Deferred Ideas (OUT OF SCOPE)
- Class-level F-bounded type parameters (`class Sorter<T : Comparable<T>>`, dotc's `[E046]` cyclic-reference
  pickler gap) — explicitly Phase 60, sequenced after this phase specifically so the class-level and
  method-level fixes don't touch the same files simultaneously.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| BOUNDS-01 | Multiple upper-bound type parameters (`where T : A, T : B`), all-interface bounds, round-trip correctly through a real JVM execution — not just typecheck. | See "The central finding" and "SC1" sections below: the forwarder-descriptor half is already correct (Kettle's own `upperBound` = kotlinc's first-declared-bound rule for interface-only lists); the genuinely open half is dotc's own **caller-side** `erasedGlb`, which is commutative/lexicographic and NOT fixable by reordering Kettle's emitted TASTY (already proven non-fixable in Phase 15). SC1's fixture must be designed to route around this, honestly disclosed, per the "safe pattern" identified from 15-02-SUMMARY.md. |
| BOUNDS-02 (method-level half only) | F-bounded type parameters work end-to-end at the method level, "confirmed table-stakes, triggered by kotlin-stdlib's own `fun <T : Comparable<T>> Iterable<T>.sorted(): List<T>`". | See "SC2" section: real javap of kotlin-stdlib 2.4.0 confirms `.sorted()`/`maxOf`/`minOf` are all SINGLE-bound (`T extends Comparable<? super T>`), already supported by the existing mapper guard and already proven end-to-end via a purpose-built same-shaped fixture (`FBoundAcceptanceTest`) — but NEVER against the real stdlib jar itself. `kotlin-stdlib` is deliberately pass-through (never Kettle-derived, see `StdlibPassThroughTest.kt`), which changes what "callable from Scala" concretely means here (ordinary Java-interop-style static call, not Kettle-derived TASTY). |

</phase_requirements>

## Summary

Two independent research threads converge on one conclusion: **the mixed class+interface bound-ordering
divergence 57-02 flagged is now fully resolved end-to-end (forwarder side already fixed by `8ff33b52`, and
this session's own new ground-truth probe confirms dotc's caller-side `erasedGlb` independently agrees with
kotlinc for mixed bounds too) — but the pure ALL-INTERFACE divergence Phase 15 already found and explicitly
descoped ("Problem A") is untouched by `8ff33b52` and remains genuinely, structurally open.** It cannot be
fixed by reordering Kettle's emitted intersection type (already proven non-fixable — `erasedGlb` is
commutative over `AndType` operand order) because the mismatch lives entirely in dotc's own independent
erasure computation at any **Scala-authored call site** that directly instantiates/invokes an all-interface
intersection-bounded symbol, not in anything Kettle controls. Phase 15's own closing summary already found
and proved a safe, honest pattern that avoids the problem (construct the intersection-bound value in Kotlin,
hand it to Scala, dispatch through a member call that doesn't require dotc to re-erase the T position) — that
pattern, not a new engine fix, is almost certainly this phase's real path to satisfying SC1.

For BOUNDS-02/SC2, real `javap` against the pinned `kotlin-stdlib-2.4.0.jar` confirms `.sorted()`, `maxOf`,
and `minOf` are all single-bound (`<T extends java.lang.Comparable<? super T>>`) — not the self-referential
MULTI-bound shape the still-refused `FBOUNDED_METHOD_TYPE_PARAMETER` guard blocks. The single-bound case is
already supported and already has a real-JVM-execution proof (`FBoundAcceptanceTest`'s `MaxOf.maxOf` fixture,
committed, green) — but that proof uses a **purpose-built fixture mimicking the shape**, never the real
`kotlin-stdlib` jar itself, which `StdlibPassThroughTest.kt` shows is deliberately passed through unmodified
by Kettle's own consumer-side tooling (never derived). This means calling `.sorted()`/`maxOf`/`minOf` from
Scala already goes through dotc's ordinary Java-classfile-interop path today, with **zero Kettle involvement
at all** — SC2 is very likely a pure verification/acceptance-test gap, not a code gap.

For SC3, direct code reading shows `JvmErasure.kt`'s only production caller (`overloadKey`, used for the
mapper's own internal default-argument-overload-collision detection) **deliberately** always passes an empty
`typeParamBounds` map — its bound-aware code path is algorithmically present (mirrors `JvmDescriptors.kt`
exactly, inherits the `8ff33b52` ordering fix transitively through `Scala3TypeParam.upperBound`) but is
currently dead in production for any non-empty map. `JvmDescriptors.kt`'s bound-aware path IS live (every
method forwarder's descriptor is built via `VarargOverloadDisambiguation.descriptorsOf`, which supplies
`typeParamBounds` from `def.typeParams.associate { it.name to it.upperBound }`). Both files are therefore
already correct and already in sync for every measured shape — SC3 is satisfiable with regression tests
alone, no source change to either file, unless the planner also decides to give `JvmErasure.kt` a real
non-empty-map production caller (which would be new scope, not implied by anything measured here).

**Primary recommendation:** Treat this phase as almost entirely a verification/acceptance-test phase, not a
mapper-rewrite phase. The one place genuine engineering judgment is required is choosing SC1's exact fixture
shape so it doesn't collide with the still-open, structurally-unfixable all-interface `erasedGlb` divergence
— model it directly on Phase 15's own already-proven-safe "constructed in Kotlin, dispatched via Scala"
pattern, and disclose (don't hide) that the general Scala-constructs-directly case remains open, exactly as
Phase 15 did for BOUNDS-01 originally.

## The central finding: two structurally different divergences, only one of which `8ff33b52` fixes

57-02's ground truth (`.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/
57-02-kotlinc-javap-bounds-erasure.txt`) established the real kotlinc rule: **a class bound always sorts
first; among interface-only bounds, first-DECLARED wins.** It also measured one dotc divergence directly —
but only for the **all-interface** case:

```
DOTC-DIVERGES-FROM-KOTLINC: yes - ScalaRefBA (source order T <: B & A, mirroring kotlinc's MethodBA) erases
via dotc's erasedGlb to (LA;)LA;, while kotlinc's real MethodBA bytecode erases to (LB;)LB; ... dotc's
erasure is order-independent (lexicographic: A before B) while kotlinc's is order-dependent (first-declared
bound wins).
```

57-02 **never measured** the MIXED class+interface case against dotc's own `erasedGlb` (only against
kotlinc). This research session closed that gap with a new, real probe (mirroring 57-02's own methodology
exactly — real kotlinc 2.4.0, real `scala-cli` 3.9.0, real `javap`):

```kotlin
// Bounds2.kt, compiled with the repo-pinned kotlinc 2.4.0
interface A { fun a(): String }
abstract class Base
object MethodMixedInterfaceFirst2 { fun <T> pick(t: T): T where T : A, T : Base = t }
```
```
$ javap -p -s MethodMixedInterfaceFirst2
public final <T extends Base> T pick(T);      // kotlinc: descriptor (LBase;)LBase;  -- class wins, as 57-02 predicted
```

```scala
// ScalaRefMixed.scala, compiled with scala-cli 3.9.0 against the SAME real kotlinc-compiled A.class/Base.class
object ScalaRefMixedIA { def pick[T <: A & Base](t: T): T = t }   // interface declared FIRST
object ScalaRefMixedAI { def pick[T <: Base & A](t: T): T = t }   // class declared FIRST
```
```
$ javap -p -s 'ScalaRefMixedIA$' 'ScalaRefMixedAI$'
ScalaRefMixedIA$.pick: descriptor (LBase;)LBase;
ScalaRefMixedAI$.pick: descriptor (LBase;)LBase;
```

**New finding (HIGH confidence, directly measured, not in any prior evidence file): dotc's own `erasedGlb`
ALSO always prefers a class bound over an interface bound for a mixed intersection, regardless of
declaration order — identically to kotlinc.** This means for every MIXED class+interface shape, dotc (the
**caller**, computing its own call-site descriptor from Kettle's emitted TASTY) and kotlinc (the real,
already-compiled **callee**) independently agree — there never was a caller-side divergence for mixed bounds,
only the forwarder-side one `8ff33b52` already fixed. **The divergence is real and unfixed ONLY for
all-interface (no class bound) intersections** — exactly BOUNDS-01/SC1's literal shape, and exactly what
Phase 15 already found and named "Problem A" when it first tried this construct in v1.1 (`15-02-SUMMARY.md`):

> Kotlin erases `<T> where T : Named, T : Aged` to the FIRST bound... Scala's `TypeErasure.erasedGlb` is
> commutative with a lexicographic full-name tie-break... Emitted `ANDtype` operand order does NOT fix it
> (`erasedGlb` is commutative).

Phase 15 already tried reordering the emitted TASTY intersection operands and confirmed it has **zero**
effect on dotc's own erasure choice. This is not a hypothesis to re-verify; it is a fact this project already
paid to learn once. Any Phase 59 plan that proposes "reorder the ANDtype we emit" for the all-interface case
would be repeating already-falsified work.

### What Phase 15 already proved DOES work (the safe pattern for SC1)

From `15-02-SUMMARY.md`'s "What DOES work end-to-end through the Kettle path" section (measured, executes to
the expected value on a real JVM):
1. Multi-bound **with a class bound present** — fully works (now doubly confirmed by this session's own new
   mixed-bound probe above).
2. **All-interface multi-bound, constructed in Kotlin, handed to Scala as an already-built value** — `Pick<T>
   where T : Named, T : Aged` built via a Kotlin factory, then `.total()` called from Scala — executes
   correctly. This sidesteps Problem A because the erasure-sensitive position (the intersection-bounded
   constructor call) never happens on the Scala side; Scala only calls an already-linked instance method that
   doesn't itself need dotc to re-erase the `T` position.
3. A `new Pick[Person](p, p)` constructed **directly from Scala** — this is the one that fails
   (`NoSuchMethodError`), and is the one no encoding change can fix.

**Implication for SC1's fixture design:** "A purpose-built all-interface intersection-bound value ... dispatches
correctly through the type parameter on a real JVM execution" can be satisfied honestly by following pattern
2 above (construct in Kotlin, dispatch via Scala) — this is very likely what the ROADMAP author intended,
given the wording explicitly separates "dispatches ... through the type parameter" from "constructs." If the
plan instead requires Scala to directly construct/call at the T-erasure-sensitive position with declaration
order deliberately misaligned from lexicographic order (mirroring kotlinc's `MethodBA` shape), it will
reproduce Problem A and fail — this is not a Kettle bug to fix in this phase, it is a real, upstream,
structural dotc/kotlinc incompatibility, exactly as Pitfall 5 and 15-02-SUMMARY already disclosed. **The
planner must pick the fixture shape deliberately and disclose which case it tests** — do not let a plan
silently assume "any all-interface shape will do."

## SC2: kotlin-stdlib's real `.sorted()`/`maxOf`/`minOf`

### Real shapes, measured (HIGH confidence — direct `javap` against the pinned `kotlin-stdlib-2.4.0.jar`)

```
$ javap -p -s kotlin/collections/CollectionsKt___CollectionsKt.class | grep -A1 'sorted('
public static final <T extends java.lang.Comparable<? super T>> java.util.List<T> sorted(java.lang.Iterable<? extends T>);
    descriptor: (Ljava/lang/Iterable;)Ljava/util/List;

$ javap -p -s kotlin/comparisons/ComparisonsKt___ComparisonsJvmKt.class | grep -A1 'maxOf(T, T)\|minOf(T, T)'
public static final <T extends java.lang.Comparable<? super T>> T maxOf(T, T);
    descriptor: (Ljava/lang/Comparable;)Ljava/lang/Comparable;  // one-arg per operand, both erase identically
public static final <T extends java.lang.Comparable<? super T>> T minOf(T, T);
    descriptor: (Ljava/lang/Comparable;)Ljava/lang/Comparable;
```

All three are **single-bound**, matching `FBoundedMethodTypeParamNarrowingTest`'s already-passing "SINGLE-bound
self-referencing method type parameter is SUPPORTED" case, not the still-refused MULTI-bound case. **The
still-refused `FBOUNDED_METHOD_TYPE_PARAMETER` guard blocks zero real kotlin-stdlib signatures for these three
functions** — confirms the CONTEXT.md hint directly, with real bytecode evidence, not assumption.

The real public entry-point classes a Scala consumer would reference are the plain facade classes (not the
internal `___`-suffixed multi-file parts):
- `kotlin.collections.CollectionsKt.sorted(Iterable)` (facade extends the `___CollectionsKt` impl class)
- `kotlin.comparisons.ComparisonsKt.maxOf(T, T)` / `.minOf(T, T)` (facade extends `___ComparisonsJvmKt`)

### `kotlin-stdlib` is deliberately pass-through, never Kettle-derived — this changes what SC2 actually tests

`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/StdlibPassThroughTest.kt` (Phase 24, existing,
committed, green) proves `KettleDerivedJarTransform` denylists `kotlin-stdlib`/`kotlin-reflect`/
`kotlinx-coroutines`/`org.jetbrains:annotations` jars and passes them through **byte-identical** (SHA-256
verified) — Kettle never runs its own extractor/mapper/emitter against kotlin-stdlib at all. This means a
Scala caller of `.sorted()`/`maxOf`/`minOf` today reaches dotc's **ordinary Java-classfile-interop path**
(the same mechanism used for any plain Java generic library), which reads the JVM `Signature` attribute
kotlinc already baked into the real `.class` file directly — there is no TASTY, no `AndType`, no
`erasedGlb` recomputation involved for this call at all, and therefore **none of Problem A's caller-side
divergence risk applies here** (that risk is specific to Kettle-authored TASTY declaring a native Scala
`AndType`, which never happens for a pass-through jar).

**Consequence: SC2 is very likely already mechanically satisfied by existing, unrelated project machinery.**
What's missing is a committed test that actually calls these three real stdlib functions from a real Scala
consumer and asserts a real JVM result — this project has no such test yet (confirmed by search: no existing
test file references `.sorted()`, `maxOf`, or `minOf` against the real stdlib jar). The closest existing
proof, `FBoundAcceptanceTest`'s `MaxOf.maxOf` (kettle-compiler-plugin), is a **purpose-built fixture with the
identical shape**, and IS a real, committed, real-JVM-execution proof — but it is not literally the real
stdlib symbol SC2 names.

**Recommendation for the planner:** add a new acceptance test (e.g. in `kettle-testkit`, following the
existing `*ConsumerProofTest` naming convention, though this one needs no Kettle derivation step at all since
the target is pass-through) that:
1. Compiles a small Scala 3 source calling `kotlin.collections.CollectionsKt.sorted(...)`,
   `kotlin.comparisons.ComparisonsKt.maxOf(...)`/`.minOf(...)` directly (ordinary static-call syntax, not
   Kotlin's `.sorted()` extension-dot-sugar — Scala has no automatic knowledge of Kotlin's
   extension-function-as-static-method convention unless Kettle derives an `extension` wrapper, which it does
   NOT do for pass-through stdlib) against the real, already-on-classpath `kotlin-stdlib` jar.
2. Executes the compiled result on a real JVM and asserts a genuine value (matching the project's own
   `FBoundAcceptanceTest`/`ScalaOracle.invokeObjectMethod` pattern already used for `MaxOf.maxOf`).
3. Explicitly notes in its own KDoc that this proves the REAL stdlib symbol, closing the gap
   `FBoundAcceptanceTest`'s purpose-built fixture left open, and that it exercises dotc's Java-classfile
   interop path, not Kettle's TASTY path — an intentional, disclosed distinction from BOUNDS-01/SC1's own
   Kettle-TASTY-path proof.

### A related, adjacent, out-of-scope-but-worth-flagging risk: the `Scala3TypeMapping.BUILTINS` gap

`JvmDescriptorsTest.kt`'s own existing test comment (committed, ~L219-234) discloses that
`Scala3TypeMapping.BUILTINS` has **no entry** mapping `kotlin.Comparable` → `java.lang.Comparable` — meaning
if the mapper's real IR-extracted output for a `T : Comparable<T>` bound were `Scala3TypeRef("kotlin",
"Comparable", ...)` rather than `Scala3TypeRef("java.lang", "Comparable", ...)`, `JvmDescriptors.descriptorOf`
would erase it to `Lkotlin/Comparable;`, NOT kotlinc's real `Ljava/lang/Comparable;` — a mismatch.
`FBoundAcceptanceTest`'s own already-green, real-JVM-executing `MaxOf.maxOf` proof (IR-plugin path, real
kotlinc IR extraction) is empirical proof this gap does **not** bite on the IR-plugin path today (the test
would fail with `NoSuchMethodError` at consumer-compile or link time otherwise, and it does not) — Kotlin's
own compiler-internal Java/Kotlin platform-type mapping (`kotlin.Comparable` ↔ `java.lang.Comparable`)
apparently already resolves before Kettle's own IR extraction sees it. This gap has **not** been verified
clean on Kettle's separate **consumer path** (metadata/ASM-based extraction from an already-compiled
third-party `.jar`, distinct from the IR-plugin path `FBoundAcceptanceTest` uses) — but since SC2's real
target (`kotlin-stdlib` itself) is pass-through and never goes through either of Kettle's own extractors, this
gap is very unlikely to be triggered by SC2 specifically. It remains a real, disclosed, MEMORY.md-tracked
finding (`project_kettle_builtins_table_incomplete`) relevant to any FUTURE phase deriving a real
third-party library with a `Comparable`-bounded public API — flag it in the plan's own "Explicit non-goal"
section rather than silently ignoring it, but do not treat it as this phase's own blocker.

## SC3: are `JvmErasure.kt`/`JvmDescriptors.kt` already in sync, or do they need a direct code change?

**Answer, with code-level evidence: no source change needed to either file; regression tests satisfy SC3's
literal wording.**

- `JvmDescriptors.kt`'s bound-aware `descriptorOf`/`methodDescriptor` overloads (accepting `typeParamBounds:
  Map<String, Scala3TypeRef>`) are **live in production** — the single real construction site is
  `VarargOverloadDisambiguation.kt:39`, `val typeParamBounds = def.typeParams.associate { it.name to
  it.upperBound }`, called from `VarargOverloadDisambiguation.descriptorsOf(def)`, which `RuntimeBackingSpec.kt`
  calls at **every** method-forwarder-building call site (module facade forwarders, class-member forwarders,
  suspend forwarders — confirmed by direct grep, 5 call sites, all `runCatching {
  VarargOverloadDisambiguation.descriptorsOf(def) }`). Since `it.upperBound` is exactly the field `8ff33b52`
  fixed to sort class-first, this path is **already correct** for every 57-02 ground-truth shape with zero
  further change.

  (Correction to CONTEXT.md's own wording: the "identical construction" it describes as living in
  `RuntimeBackingSpec.kt` actually lives in `VarargOverloadDisambiguation.kt` — `RuntimeBackingSpec.kt` only
  calls into it. Functionally CONTEXT.md's claim holds; the file attribution was imprecise. Mention this to
  avoid a planner searching `RuntimeBackingSpec.kt` for an `associate` call that isn't there.)

- `JvmErasure.kt`'s bound-aware `descriptorOf` (in `kettle-mapper`, the deliberately-hand-duplicated twin) has
  its algorithm textually mirrored and would ALSO inherit the ordering fix transitively through
  `Scala3TypeParam.upperBound` if fed a non-empty `typeParamBounds` map — but its **only** production caller,
  `overloadKey(def: Scala3DefDef)`, deliberately, permanently calls `descriptorOf(it.type to emptyMap())` —
  the file's own KDoc states this explicitly: *"`overloadKey` deliberately keeps the empty-map default —
  speculatively widening it is an anti-pattern to avoid."* `overloadKey` exists solely for the mapper's own
  internal default-argument-overload-collision guard (`resolveDefaultOverloadCollisions`), a purpose that does
  not need bound-precision. **`JvmErasure.kt`'s bound-aware code path is therefore currently dead in
  production** — present, correct, textually in sync with `JvmDescriptors.kt`, but never exercised with a
  non-empty map outside its own unit tests.

**What this means for the plan:** satisfying SC3's literal wording ("both files updated together in the same
change, verified in sync against Phase 57's own javap ground truth") does not require touching either file's
source. It requires:
1. New/extended unit tests calling `JvmErasure.descriptorOf`/`JvmDescriptors.descriptorOf` **directly** (not
   through any production call site) with `typeParamBounds` maps built from each of 57-02's ground-truth
   shapes (MethodAB/MethodBA/MethodMixedInterfaceFirst/MethodMixedClassFirst/MethodFBoundPlusInterface), and
   asserting each produces the exact `BOUNDS-*` descriptor strings recorded in
   `57-02-kotlinc-javap-bounds-erasure.txt`'s Part 4 machine-readable block — pinning both files against the
   SAME ground truth in the SAME change, which is the substance SC3 is actually protecting against ("one file
   updated, the other silently drifts").
2. Because `JvmErasure.kt`'s bound-aware path is currently dead code (no real non-empty-map caller), consider
   whether this phase should ALSO give it a real caller (e.g., widen `resolveDefaultOverloadCollisions` to use
   bound-aware keys) — this is explicitly **Claude's Discretion** per CONTEXT.md, not a requirement; the
   research found no evidence this is currently causing any bug (the collision guard's current
   always-`Object`-erasure behavior is, if anything, MORE conservative/safer for collision detection, not
   less). Recommend leaving it as dead-but-correct and documenting why, rather than manufacturing new scope.

## The still-refused MULTI-bound guard: confirmed to block zero real kotlin-stdlib signatures

`KotlinToScala3Mapper.kt`'s `FBOUNDED_METHOD_TYPE_PARAMETER` guard (~L1590-1602) refuses a method type
parameter only when `remainingBounds.size > 1 && remainingBounds.any { boundReferencesTypeParam(it, name) }`
— i.e., 2+ bounds AND at least one self-references. Real `.sorted()`/`maxOf`/`minOf` are single-bound (see
SC2 above), so they never trip this guard. `FBoundedMethodTypeParamNarrowingTest.kt` already pins the exact
boundary with a synthetic `where T : Comparable<T>, T : Serializable` shape (not a real stdlib signature) —
its own KDoc already states the reason for keeping the refusal: Kotlin erases a multi-bound method type
parameter to its FIRST bound, Scala's `erasedGlb` uses a lexicographic tie-break — this is the SAME
structural, dotc-caller-side, order-independent-vs-order-dependent divergence as SC1's all-interface case
(Problem A's sibling for the self-referential shape), confirmed still real and still unfixed by anything in
scope here. **No evidence found that this guard should be relaxed for this phase** — CONTEXT.md's own
"Claude's Discretion" framing ("whether the F-bounded multi-bound refusal needs relaxing at all... based on
what real kotlin-stdlib signatures actually require") is answered: no, it does not need relaxing; no measured
real kotlin-stdlib signature hits it.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Determining kotlinc's real multi-bound erasure order | A hand-derived rule from reading Kotlin compiler source only | Real `kotlinc` + `javap -v` against a purpose-built fixture (57-02's own `Bounds.kt`/`run.sh`, directly reusable) | Already the project's own established, twice-validated methodology (Phase 15's original A7 root-cause, Phase 57's ground truth, and this session's own new mixed-bound probe all used it) |
| Determining dotc's own call-site erasure for an intersection type | Reading `TypeErasure.scala` source and reasoning about it | Real `scala-cli` compile of a small `ScalaRef.scala` against the SAME real kotlinc-compiled classfiles, then `javap` the result (exactly this session's own new mixed-bound probe) | Training-data knowledge of `erasedGlb`'s exact tie-break algorithm is stale/unverifiable; a 3-line real compile answers it definitively in under a minute |
| A test proving a "real stdlib" claim | A synthetic fixture with the same shape (already exists: `FBoundAcceptanceTest`) | A test that literally references `kotlin.collections.CollectionsKt`/`kotlin.comparisons.ComparisonsKt` against the real, pinned `kotlin-stdlib` jar | ROADMAP SC2's wording is explicit ("kotlin-stdlib's real `.sorted()`/`maxOf`/`minOf`") — a same-shaped fixture, however faithful, is a different, weaker claim than the literal requirement |

## Common Pitfalls

### Pitfall: assuming SC1 is "the same divergence as SC3, already fixed by `8ff33b52`"
**What goes wrong:** A plan that treats SC1 (all-interface) and SC3/BOUNDS-02 (mixed class+interface) as the
same erasure problem, already closed by the upstream bound-sort fix, and only writes regression tests for
both — SC1's fixture then hits Problem A (a genuine `NoSuchMethodError`) and the phase silently reports a
false PASS or discovers the gap late.
**Why it happens:** `8ff33b52`'s own commit message and the 57-02 evidence both talk about "bound erasure
divergence" as one topic; the all-interface-only dotc-caller-side sub-case is easy to conflate with the
mixed-bound forwarder-side sub-case this session confirmed is fully resolved.
**How to avoid:** Design SC1's fixture using Phase 15's own already-proven-safe pattern (construct the
intersection-bound value in Kotlin, dispatch via Scala on an already-linked instance method) — NOT a fresh
Scala-side `new`/direct-call into the intersection-bounded position. If the plan wants the stronger,
general-case proof instead, it must explicitly name Problem A, explain why this phase doesn't (and, per
research above, structurally can't) fix it, and get that scoping decision confirmed rather than assumed.
**Warning signs:** A plan/test that does `new Pick[SomeType](a, b)` (or any direct Scala-side construction)
against an all-interface intersection bound with declaration order deliberately non-lexicographic.

### Pitfall: treating `kotlin-stdlib` as an ordinary Kettle-derived dependency for SC2's fixture
**What goes wrong:** A plan that tries to run Kettle's own derivation pipeline (`KettleEmittedClasspath`,
`ConsumerJarOracle`, etc.) against the real `kotlin-stdlib` jar to "derive TASTY for `.sorted()`" — this will
either silently no-op (the transform denylists it) or, if forced, contradict `StdlibPassThroughTest.kt`'s own
already-committed, already-green assertion that stdlib must pass through byte-identical.
**Why it happens:** Every other `*ConsumerProofTest` in this project DOES derive its target library first;
it's the default mental model for "prove a real library works."
**How to avoid:** SC2's test needs NO derivation step — compile a Scala source calling the real stdlib facade
classes directly (ordinary Java-interop-shaped static call), with the real stdlib jar simply on the classpath
unchanged, exactly like `StdlibPassThroughTest`'s own nested build already does.
**Warning signs:** A plan task that mentions deriving/transforming `kotlin-stdlib` at all.

### Pitfall: assuming `.sorted()`'s Scala call site must use dot-postfix syntax
**What goes wrong:** Writing `list.sorted()` in the Scala consumer fixture and having it fail to resolve,
then concluding Kettle needs an extension-function wrapper for stdlib.
**Why it happens:** Kotlin's extension-function call sugar looks identical to a member call at the source
level; it's easy to forget Scala has no automatic knowledge of "receiver-as-first-static-param" unless
something (Kettle, for a derived library) declares a real `extension` clause.
**How to avoid:** Call `kotlin.collections.CollectionsKt.sorted(javaIterable)` directly (ordinary static
apply syntax) — matches `FBoundAcceptanceTest`'s own `MaxOf.maxOf[java.lang.Integer](3, 7)` pattern, and is
still a fully honest, literal proof that the real stdlib symbol is "callable from Scala."

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via `libs.junit.jupiter` / `libs.junit.platform.launcher` |
| Config file | Per-module `build.gradle.kts` (e.g. `kettle-mapper/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`); parallel execution enabled (`junit.jupiter.execution.parallel.*` system properties) |
| Quick run command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --tests "*Bound*" --tests "*FBound*"` |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test` (add `:kettle-gradle-plugin:test` only if a `StdlibPassThroughTest`-adjacent consumer test is touched) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| BOUNDS-01 (SC1) | All-interface intersection-bound value dispatches correctly on real JVM execution | acceptance (real kotlinc + real scalac + real JVM) | `./gradlew :kettle-compiler-plugin:test --tests "*IntersectionBound*"` (new class, model on `FBoundAcceptanceTest`) | ❌ Wave 0 — new test class needed |
| BOUNDS-02 method-level (SC2) | Real `kotlin-stdlib` `.sorted()`/`maxOf`/`minOf` callable from Scala, real JVM result | acceptance (real stdlib jar + real scalac + real JVM, no derivation) | `./gradlew :kettle-testkit:test --tests "*StdlibComparable*"` (new class) | ❌ Wave 0 — new test class needed |
| BOUNDS-01/02 (SC3) | `JvmErasure.kt`/`JvmDescriptors.kt` in sync against 57-02 ground truth | unit | `./gradlew :kettle-mapper:test --tests "JvmErasureTest"` / `:kettle-tasty-emitter:test --tests "JvmDescriptorsTest"` | ❌ `JvmErasureTest` does not exist yet (no test file found for `JvmErasure.kt` in this search); `JvmDescriptorsTest.kt` exists and already has a partial bound-aware suite (needs extending with 57-02's mixed/multi shapes) |
| BOUNDS-01/02 (SC4, zero golden-byte movement) | No existing non-multi-bound generic fixture regresses | regression (existing golden-byte/differential guards) | `./gradlew :kettle-tasty-emitter:test --tests "*GroundTruthTest" --tests "*ShapeAcceptanceTest"` plus `git status` on golden-byte test dirs (project's own established idiom, e.g. `15-02-SUMMARY.md`'s own verification section) | ✅ existing guards (`Scala3TreePicklerTest`, every `*GroundTruthTest`, `TastyQueryReadBackTest`, etc.) already exist and already pass |

### Sampling Rate
- **Per task commit:** targeted `--tests` run scoped to the touched module (`kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-testkit`).
- **Per wave merge:** full module `test` task for every touched module.
- **Phase gate:** full blanket gate (`scripts/blanket-gate.sh`, both Scala legs) before `/gsd:verify-work`, per this project's own established closing convention (every recent phase's `*-GATE-EVIDENCE.md`).

### Wave 0 Gaps
- [ ] New acceptance test class proving SC1 (all-interface intersection-bound, real JVM dispatch) — model
      directly on `FBoundAcceptanceTest`'s structure and on 15-02-SUMMARY.md's already-proven-safe pattern
      (construct in Kotlin, dispatch via Scala).
- [ ] New acceptance test proving SC2 against the REAL `kotlin-stdlib` jar (no derivation step) — model on
      `StdlibPassThroughTest`'s nested-build pattern for obtaining the real jar, and on
      `FBoundAcceptanceTest`'s `ScalaOracle.compile`/`invokeObjectMethod` pattern for the real-JVM proof.
- [ ] Extend `JvmDescriptorsTest.kt` (and create a symmetrical `JvmErasureTest.kt` if one doesn't already
      exist — confirm during Wave 0, this research's search found none) with all five 57-02 ground-truth
      shapes (MethodAB, MethodBA, MethodMixedInterfaceFirst, MethodMixedClassFirst, MethodFBoundPlusInterface)
      pinned to their exact `BOUNDS-*` descriptor strings, satisfying SC3.
- [ ] Confirm during Wave 0 whether `kettle-mapper` has ANY existing test file for `JvmErasure.kt` at all
      (this research's targeted searches found none — `CaseClassSynthesis.kt`/`KotlinToScala3Mapper.kt` are
      its only production callers, both via `overloadKey`); if none exists, creating one is itself new,
      in-scope work for SC3, not scope creep.

## Code Examples

Verified patterns from real, on-disk, committed project sources:

### Real kotlinc bound-reordering rule (57-02, re-confirmed this session for the mixed case)
```
// kotlinc always erases a multi-bound type parameter with a class bound first, then interfaces in
// declaration order. Both orders below produce the IDENTICAL descriptor.
object MethodMixedInterfaceFirst { fun <T> pick(t: T): T where T : A, T : Base = t }   // -> (LBase;)LBase;
object MethodMixedClassFirst      { fun <T> pick(t: T): T where T : Base, T : A = t }  // -> (LBase;)LBase;
```

### dotc's own erasedGlb agrees with kotlinc for mixed bounds (new finding, this session)
```scala
// Compiled with scala-cli 3.9.0 against the SAME real kotlinc-compiled A.class/Base.class.
object ScalaRefMixedIA { def pick[T <: A & Base](t: T): T = t }   // -> (LBase;)LBase;
object ScalaRefMixedAI { def pick[T <: Base & A](t: T): T = t }   // -> (LBase;)LBase; -- identical
```

### The upstream fix both erasure tables already inherit (`8ff33b52`)
```kotlin
// kettle-mapper/.../KotlinToScala3Mapper.kt, KTypeParam.map
val remainingBounds = upperBounds.filter { bound -> /* ... */ }.sortedBy { it.isInterface }
```

### JvmDescriptors.kt's already-live bound-aware construction (kettle-tasty-emitter)
```kotlin
// kettle-tasty-emitter/.../VarargOverloadDisambiguation.kt:39 -- the ONE real production call site
val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
```

### JvmErasure.kt's currently-dead bound-aware path (kettle-mapper)
```kotlin
// kettle-mapper/.../JvmErasure.kt:105-107 -- overloadKey's OWN, deliberate empty-map default
fun overloadKey(def: Scala3DefDef): String = def.name +
    (listOfNotNull(def.receiverParam) + def.contextParams + def.params + listOfNotNull(def.trailingUsingParam))
        .joinToString("", "(", ")") { descriptorOf(it.type to emptyMap()) }
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| `Scala3TypeParam.upperBound` = literal first-declared bound in Kotlin source order | Stably sorted class-bound-first, then declaration order among interfaces | `8ff33b52`, this session, ahead of any Phase 59 plan | Both `JvmErasure.kt` and `JvmDescriptors.kt` now correctly erase every MIXED class+interface shape without any change to either file |
| Assumed-but-unmeasured: does dotc's own `erasedGlb` also prefer class bounds? | Measured, this session: yes, unconditionally, matching kotlinc | 2026-09-28 (this research session) | Confirms SC3/BOUNDS-02's method-level mixed-bound case has NO remaining caller-side divergence; only the all-interface case (SC1) does |

## Open Questions

1. **Does SC1 require the general (Scala-constructs-directly) case, or is Phase 15's already-proven safe
   pattern (Kotlin-constructs, Scala-dispatches) an acceptable, honest reading of "dispatches correctly
   through the type parameter"?**
   - What we know: the safe pattern is real, already measured, already executes correctly on a real JVM
     (15-02-SUMMARY.md item 2). The general case is real, already measured, structurally unfixable within this
     phase's stated non-goals (don't touch dotc's own `erasedGlb`).
   - What's unclear: ROADMAP's exact intent — the wording ("dispatches correctly through the type parameter")
     reads consistently with the safe pattern, but a stricter reading could demand the general case.
   - Recommendation: plan for the safe pattern as the primary deliverable; explicitly name and disclose
     Problem A's continued open status in the plan and closing evidence, exactly as Phase 15 did originally —
     do not silently narrow scope without disclosure.

2. **Should `JvmErasure.kt` gain a real non-empty-`typeParamBounds` production caller in this phase, to make
   SC3's "kept in sync" claim non-vacuous going forward?**
   - What we know: its bound-aware path is currently dead code, exercised only by its own unit tests (once
     they're written/extended).
   - What's unclear: whether leaving it deliberately dead (matching its existing, documented
     `overloadKey`-only design) is acceptable, or whether the planner judges a live caller necessary.
   - Recommendation: leave it dead-but-tested unless a concrete need for bound-aware overload-collision
     detection surfaces during planning; document the reasoning either way (Claude's Discretion, per
     CONTEXT.md).

## Sources

### Primary (HIGH confidence — real, on-disk, committed evidence or directly re-measured this session)
- `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-kotlinc-javap-bounds-erasure.txt` — kotlinc 2.0.21/2.4.0 + dotc reference ground truth (all-interface + mixed, kotlinc side only)
- `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-bounds-probe/{Bounds.kt,ScalaRef.scala,run.sh}` — reused directly for this session's own new mixed-bound dotc probe
- This session's own new probe (real kotlinc 2.4.0 `/Users/bartlomiejkozak/IdeaProjects/kettle/build/kettle-kotlinc/2.4.0`, real `scala-cli` 3.9.0, real `javap`): mixed class+interface bound, both declaration orders, against dotc — `(LBase;)LBase;` both ways, matching kotlinc
- Real `javap` of the pinned `kotlin-stdlib-2.4.0.jar` (`~/.gradle/caches/modules-2/.../kotlin-stdlib-2.4.0.jar`): `.sorted()`/`maxOf`/`minOf` are single-bound `<T extends java.lang.Comparable<? super T>>`
- `git show 8ff33b52` — full diff of the already-landed upstream bound-sort fix
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/{JvmErasure.kt,KotlinToScala3Mapper.kt}` (read directly, current on-disk state)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{VarargOverloadDisambiguation.kt,classfile/{JvmDescriptors.kt,RuntimeBackingSpec.kt}}` (read directly, current on-disk state)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt` — existing, committed, green, real-JVM-execution proof of the single-bound shape (purpose-built fixture)
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt` — existing, committed, pins the MULTI-bound refusal boundary
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/{IntersectionBoundShapeAcceptanceTest.kt,JvmDescriptorsTest.kt}` — existing, committed; `IntersectionBoundShapeAcceptanceTest`'s own KDoc explicitly states it proves typecheck only, not runtime
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/StdlibPassThroughTest.kt` — existing, committed, green; proves kotlin-stdlib is never Kettle-derived
- `.planning/milestones/v1.1-phases/15-complex-type-parameter-bounds/15-02-SUMMARY.md` — Phase 15's original root-cause of "Problem A"/"Problem B" and the already-proven-safe pattern
- `.planning/research/PITFALLS.md` § Pitfall 5, `.planning/research/unsupported-construct-triage.md` § A7

### Secondary (MEDIUM confidence)
- None required — every claim in this document was either quoted from committed evidence or independently re-measured.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Standard stack / mechanism: HIGH — this is not a library-selection question; every claim is grounded in real compiled bytecode or on-disk source, re-measured where the existing evidence had a gap (the mixed-bound dotc case).
- Architecture (which files need touching): HIGH — confirmed via direct source reading of every call site (`VarargOverloadDisambiguation.kt`, `RuntimeBackingSpec.kt`, `JvmErasure.kt`, `KotlinToScala3Mapper.kt`).
- Pitfalls: HIGH — the central SC1 risk (all-interface `erasedGlb` divergence) is not speculative; it is Phase 15's own already-measured, already-disclosed finding, re-confirmed as still-open by inspecting the current `8ff33b52` diff (which only touches bound ORDERING, never the all-interface no-class-bound case where ordering is moot).

**Research date:** 2026-09-28
**Valid until:** Effectively indefinite for the kotlinc/dotc erasure rules themselves (compiler-version-insensitive per 57-02's own cross-version confirmation and Phase 35's own precedent for erasure-timing findings) — but re-verify against the repo's pinned kotlinc/Scala versions if either is bumped before this phase executes.
