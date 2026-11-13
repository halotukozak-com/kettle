# Phase 83: Value-Class Position Reach - Research

**Researched:** 2026-10-13
**Domain:** Kotlin `@JvmInline value class` ABI mapping (Kettle's Kotlin-to-Scala3-TASTY mapper/emitter)
**Confidence:** HIGH (every finding below is backed by a real, reverted, on-machine measurement — either `javap`
against real kotlinc 2.4.0 output, or a real `KettleEmittedClasspath` derivation + `scalac` compile +
real-JVM invocation via `ScalaOracle`, not just reasoning about the code)

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| VALCLASS-09 | A `@JvmInline value class` in an `Any`-typed direct function position is consumable instead of refused, and a nullable value-class position is fully *constructible* (not just resolvable) from a real Scala 3 caller. | SC1 and SC2 below. Both are measured, with a verified minimal fix for SC1 and a measured finding that SC2 **already works with zero code changes** (stale premise). |
| VALCLASS-11 | A NESTED value-class chain with an interface-implementing intermediate level is consumable instead of refused. | SC3 below. Measured, root-caused, and a minimal two-site fix verified end-to-end on a real JVM — but the real root cause is **not** what the roadmap/context speculated (dispatch-bridging); see SC3's "Real root cause" subsection. |

</phase_requirements>

## Summary

All three success criteria were measured directly against the real codebase, with source patches applied,
tested on a real JVM via the project's own `KettleEmittedClasspath`/`ScalaOracle` harness, and then
**reverted** (the repository is clean; `git status --short` shows nothing but the pre-existing
`.planning/phases/` directory). This is not speculative research — every claim below that says "measured" or
"verified" was produced by a real compile-and-run, not by reading code and predicting.

Headline findings, each a correction or substantial sharpening of what the roadmap/context assumed:

1. **SC1 (Any-return position) is a ONE-LINE fix, already fully supported by existing machinery.** The
   refusal lives in `KotlinToScala3Mapper.kt` (function-mapping code), **not** in `Scala3TypeMapping.kt`'s
   `unrepresentableConstruct` as the roadmap's SC4 wording states for this shape — that is a real correction
   the planner must make to SC4's phrasing (see "Scope and SC4 corrections" below). Removing only the
   `kotlin.Any` half of the disjunct (keeping the type-parameter-return half refused, since that is a
   separate, harder, unmeasured case) makes `fun asAny(m: Meters): Any = m` derive with **zero** diagnostics,
   **zero** skipped forwarders, and round-trip correctly end-to-end on a real JVM — verified.

2. **SC2 (nullable construction) already works today, with ZERO code changes.** The claim in
   `ValueClassAcceptanceTest.kt`'s own class KDoc and in a `@Test`'s own comment ("resolvable though not yet
   constructible", "measured: NoSuchMethodError today") is **stale** — it predates the companion-`apply`
   construction mechanism that shipped later in the same Phase 62 sequence (`8c11ac71 feat(62-05)`). A
   Scala-constructed `Meters` (via the companion `apply` → `box-impl` path) already round-trips correctly
   through a nullable-typed parameter/return (`boxNullable(m: Meters?): Meters? = m`) on a real JVM — verified
   with a real invocation returning `Success(Meters(v=7.0))`. This phase's VALCLASS-09/SC2 work is
   **documentation + regression-test work, not an engine fix.**

3. **SC3 (nested+interface combo) is genuinely broken today, but for a completely different reason than the
   context's speculation.** It is **not** about dispatch-bridging (Phase 62.1's `VALUE_CLASS_MEMBER_BRIDGE`
   mechanism is irrelevant here). The real root cause: kotlinc **flattens** a nested value class's
   `box-impl`/`constructor-impl`/`unbox-impl` ABI all the way down to the chain's ROOT underlying JVM type
   (verified via `javap`: `Outer(val i: Inner)` compiles `box-impl(int)`, not `box-impl(Inner)` — and this is
   true **regardless of whether the intermediate level implements an interface**). Kettle's companion-`apply`
   construction synthesis and its runtime-backing bytecode generation both use the *immediate declared*
   ctor-param type instead of walking to the flattened root, causing a TASTY-signature/bytecode-descriptor
   mismatch → `NoSuchMethodError` at runtime for **any** nested value-class construction from Scala, with or
   without an interface in the chain. A minimal, two-file, three-site fix was built and verified end-to-end.

4. **A broader, previously-undiscovered latent bug was found as a side effect.** Nested value-class
   *construction* via Scala-side companion `apply` was **never tested at all** before this research — not
   even for the plain, no-interface case (`Outer(val i: Inner)` with no `Comparable`). The existing "standalone
   nested chain already ships" claim (Scope Note, `docs/FEATURE_PARITY.md`) is true only for the
   *direct-position function erasure* path (`wrap`/`unwrap` called with a raw `Int`), never measured for
   *construction*. A generality probe (identical scenario, interface removed) reproduced the **identical**
   `NoSuchMethodError`, confirming this is one shared root cause, not two. Fixing VALCLASS-11's scoped case
   will — as a welcome side effect — also close this silently-broken, unscoped case; the planner should add a
   regression test for it too and correct `docs/FEATURE_PARITY.md`.

**Primary recommendation:** Implement the three verified patches below (Section "Verified Patch Sketches"),
flip the two stale "stays refused" assertions this phase's own fix will break, add the regression fixtures
listed, and correct the two stale KDoc/doc passages this research found. SC2 needs no engine change at all.

## Scope and SC4 corrections (read before planning)

The roadmap's SC4 says: *"The `VALUE_CLASS` refusal in `Scala3TypeMapping.kt`'s `unrepresentableConstruct` is
narrowed..."* and the milestone's own "Grouping rationale" paragraph says VALCLASS-09/11 share *"the same
class-level own-type-parameter guard in `KotlinToScala3Mapper.mapClassDef`"*. Both sentences lump multiple,
only-partially-related mechanisms under one description (exactly the "roadmap success criterion inherited
from an earlier symptom list" trap the `kettle-measurement-first-planning` skill warns about). Measured,
precise picture:

| Shape | Real refusal site | Mechanism |
|-------|--------------------|-----------|
| SC1: `Any`-RETURN position + a value-class-mangled param | `KotlinToScala3Mapper.kt` function-mapping code, ~line 1580 (`valueClassMangledHost && (returnType.dottedName == "kotlin.Any" \|\| returnType.isTypeParameterRef)`) | **Not** `Scala3TypeMapping.kt` at all — a separate, function-level guard |
| SC2: nullable construction | None — already works | N/A |
| SC3: nested chain w/ interface intermediate | `Scala3TypeMapping.kt`'s `tableStakesValueClassUnderlying` (direct-position erasure) **and**, for construction, `KotlinToScala3Mapper.kt`'s `mapValueClassCompanion` + `RuntimeBackingSpec.kt`'s `valueClassConstructionSpec` (neither of which is `unrepresentableConstruct`) | `nestedValueClassChainHasInterfaceLevel`'s per-level `valueClassHasExtraSupertype` check, duplicated in two functions |
| Own-type-parameter generic value class (permanently out of scope, NOT part of this phase) | `KotlinToScala3Mapper.kt`'s `mapClassDef`, ~line 818, **and** `Scala3TypeMapping.kt`'s `unrepresentableConstruct`/`unrepresentableReason` | Unrelated to VALCLASS-09/11; the roadmap's "shared guard" framing conflates this with the nested+interface guard — they are different guards with different fixes |

The planner should correct the plan's own success-criterion wording to reflect this file/mechanism map rather
than carrying the roadmap's imprecise phrasing forward.

## SC1: `Any`-typed direct function position

### What's refused today

`KotlinToScala3Mapper.kt` (~line 1575-1589), inside the function-mapping code (the same function that builds
`Scala3DefDef` for top-level/member functions):

```kotlin
// An `Any`/type-parameter RETURN position stays refused even when a parameter erased.
if (valueClassMangledHost &&
    (returnType.dottedName == "kotlin.Any" || returnType.isTypeParameterRef)
) {
    refuseAndAbort(
        UnsupportedConstruct.VALUE_CLASS, "function", fullName,
        "takes or returns a @JvmInline value class AND returns kotlin.Any / a type parameter; ...",
    )
}
```

`valueClassMangledHost` is `true` whenever **some value PARAMETER or the extension RECEIVER** of the function
erases to a value class's underlying type (table-stakes direct-position erasure) — it is **not** set merely
because the function's declared RETURN type is `Any`. This means:

- A function with **no** value-class-erased parameter that happens to return a value class boxed as `Any`
  (e.g. a property `val anyBox: Any = Meters(3.0)`) is **never reached by this guard at all** — it already
  ships and is already tested (`ValueClassAcceptanceTest.kt`'s `an Any-typed value-class position round-trips
  the correct boxed value on a real JVM`, passing today). This is a *property*, not a function
  parameter/return, so it does not actually satisfy VALCLASS-09's "direct function position" wording, but it
  proves the "Any → Object, boxed instance read back correctly" half of the mechanism already works outside
  this guard's reach.
- The guard **only** fires for a function like `fun asAny(m: Meters): Any = m` — i.e. a function whose own
  declared parameter is directly value-class-typed (which erases, and which name-mangles the real compiled
  host method), **combined with** a declared `Any` (or type-parameter) return.

### Measured real ABI (pre-existing, pinned in `ValueClassIrProbeTest.kt`'s `BOX_VS_ERASE_MATRIX`)

```
asAny -> asAny-WBzxQrk(D)Ljava/lang/Object; [mangled=true; direct param position still ERASEs to D even though the function's OWN return type is Any]
```

The parameter `m: Meters` ERASES to the raw `double` exactly like every other direct-position value-class
parameter (`stretch`, `raw`). The RETURN type compiles to `Ljava/lang/Object;` — which, per `BUILTINS`
(`kotlin.Any -> Object`), is **already exactly** what `Scala3TypeMapping.toScala3()` maps a `kotlin.Any`
return type to, with zero special-casing needed. The "boxed value class" the refusal's own comment worries
about is produced **entirely inside the real compiled host method's own body** (it calls `box-impl` itself,
invisibly to Kettle) — Kettle's forwarder only ever needs to `INVOKESTATIC` the mangled host and return
whatever `Object` it hands back. There is no TASTY-pickling problem and no new runtime-backing mechanism to
build: the existing `tableStakesValueClassUnderlying` (parameter erasure) and `KOTLIN_VALUE_CLASS_MANGLED`
host-name-resolution mechanisms already produce the exact right signature with no changes.

### Verified fix and real-JVM proof

Patch (verified, then reverted):

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt, ~line 1580-1581
if (valueClassMangledHost &&
    returnType.isTypeParameterRef   // kotlin.Any half removed; type-parameter-return half stays refused (unmeasured, harder, out of this phase's scope)
) {
    refuseAndAbort(...)
}
```

With only this change:

- `fun asAny(m: Meters): Any = m` derives with **zero** `kettleWarnings` and **zero**
  `attribution.runtimeBacking.skipped` entries.
- A real Scala 3 consumer compiles under `-Werror`:
  ```scala
  val a: Any = asAny(9.0)      // raw Double in, since m erases — matches the measured host descriptor (D)Ljava/lang/Object;
  a.asInstanceOf[Meters].v     // real boxed Meters instance read back correctly
  ```
- Real-JVM invocation result: `Success(9.0)` — the real `box-impl`'d `Meters` instance round-trips correctly
  through the `Any` return position.

### Zero-regression check (measured)

Ran the full `ValueClassAcceptanceTest` + `ValueClassIrProbeTest` suite with only this one-line change
applied. **Exactly two** pre-existing tests fail — both are stale "must stay refused" assertions that this
phase's own fix is *supposed* to flip, not an unrelated regression:

- `ValueClassIrProbeTest > SINCE 17-02 a direct-position primitive-underlying value-class fun ships, its
  Any-position sibling stays refused` (asserts `asAny` is refused with a `FUTURE-05` diagnostic — must become
  an assertion that it is **not** refused, mirroring the pattern already used for `stretch`/`raw`/`boxNullable`
  elsewhere in the same file)
- `ValueClassIrProbeTest > a non-primitive-underlying value class is now representable -- an Any-position
  value class stays refused` (same pattern, different fixture combination)

No other test in either file — including `the Arrow JvmInline value-class refusal count in the baseline stays
unmoved` — regressed. Arrow's own value-class cohort is entirely `NonEmptyList`/`NonEmptySet` (collection
underlying), structurally unrelated to this guard.

### Out of scope note (confirm with planner)

The `returnType.isTypeParameterRef` half of the original guard was deliberately **not** touched or measured —
a generic function returning a bare type parameter `T` that happens to be bound to a value class at a call
site is a structurally different, harder case (the erasure of `T` itself, not `Any`, decides boxing) with no
measurement backing a safe removal. VALCLASS-09's wording only asks for the `Any`-typed case; recommend the
plan explicitly keep the type-parameter-return disjunct refused and record it as a named, deliberately-deferred
residual (not silently dropped).

## SC2: Nullable value-class construction

### The stale premise

`ValueClassAcceptanceTest.kt`'s own class KDoc states (as of this research):

> a NULLABLE position (`Meters?`, resolvable though not yet constructible -- construction is a later
> capability's own scope)

And the test `a nullable value class is now representable -- typechecks from Scala, invocation is a later
plan's scope`'s own comment says:

> A REAL runtime-backing forwarder for this boxed/mangled position (measured: NoSuchMethodError today) is
> NOT built here

### Measured: this premise is false today

Git history shows this KDoc/comment was written in Phase 62-04 (`fb1a2b41 feat(62-04): derive a value class
as a real Scala3ClassDef instead of a blanket refuse`), **before** Phase 62-05
(`8c11ac71 feat(62-05): synthesize a companion construction path for a derived value class`) shipped the
companion-`apply` construction mechanism the rest of this phase relies on. The "NoSuchMethodError" measurement
is real but stale — it predates construction support entirely and was never re-measured after 62-05/62-06
landed.

A real probe test (added, run, reverted — zero source changes needed) using the existing, unmodified
`NULLABLE_VC_FIXTURE` (`fun boxNullable(m: Meters?): Meters? = m`):

```scala
val m: Meters = Meters(7.0)          // real Scala-side construction via the companion apply -> box-impl
val back: Meters | Null = boxNullable(m)
back.toString
```

Real-JVM invocation result: **`Success(Meters(v=7.0))`** — the Scala-constructed `Meters` instance passes
through the nullable-typed parameter, is returned through the nullable-typed return, and prints correctly.
Zero code changes were needed; this already works because:

- `tableStakesValueClassUnderlying` already correctly declines to erase a nullable, primitive-underlying
  value class (it falls through to ordinary class-derivation representability, boxing it as the real derived
  `Meters` class), and
- the parameter-loop's own `realHostNameMangled = true` / `valueClassMangledHost = true` flags (set for *any*
  nullable value-class parameter, erased or not) correctly route the forwarder through
  `HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED`, which finds the real
  `boxNullable-ZHXpzh4(Lkettle/sample/Meters;)Lkettle/sample/Meters;` host method (pinned in
  `ValueClassIrProbeTest.kt`'s `BOX_VS_ERASE_MATRIX`) by exact descriptor match — and the companion `apply`
  construction path independently produces a real, correctly-typed `Meters` instance to pass in.

### What this phase actually needs for SC2

**No engine change.** The work is:

1. Add a dedicated, GREEN-first regression test (per `kettle-test-authoring`) that does exactly what the probe
   above did — Scala constructs a value class via its companion `apply` and passes/returns it through a
   nullable position, asserting the real round-tripped value, not just that it typechecks. Natural home:
   `ValueClassAcceptanceTest.kt`, alongside the existing `a nullable value class round-trips on a real JVM for
   both the null and non-null case` test (which currently only exercises the Kotlin-side-constructed
   `maybe`/`show` shape, never a Scala-side construction).
2. Correct the two stale passages identified above (`ValueClassAcceptanceTest.kt`'s class KDoc, and the
   `a nullable value class is now representable...` test's own comment) — per the `kettle-measurement-first-planning`
   skill's "Disproved premises" guidance: reframe from "not yet constructible" to "constructible; proven
   end-to-end", do not just delete the stale text silently.
3. Correct `docs/FEATURE_PARITY.md` line 237, which currently states nullable value-class construction is "not
   yet constructible" as a Deferred item — this row needs to move out of the Deferred table (or be narrowed to
   note the `Any`-return case only, once SC1 also ships).

## SC3: Nested value-class chain with an interface-implementing intermediate level

### Real root cause (measured — NOT dispatch-bridging)

`javap -p` against real kotlinc 2.4.0 output for:

```kotlin
@JvmInline value class Inner(val v: Int) : Comparable<Inner> {
    override fun compareTo(other: Inner): Int = v - other.v
}
@JvmInline value class Outer(val i: Inner)
```

```
public final class kettle.sample.Outer {
  private final int i;                              // <-- flattened to the ROOT primitive, NOT "Inner i"
  public final int getI-K09Ub3g();                  // <-- returns int, not Inner
  private kettle.sample.Outer(int);
  public static int constructor-impl(int);
  public static final kettle.sample.Outer box-impl(int);   // <-- takes int, not Inner
  public final int unbox-impl();
  ...
}
```

kotlinc **flattens** a value class's entire underlying ABI (`box-impl`/`constructor-impl`/`unbox-impl`/the
backing field) down to the chain's single ROOT JVM type, for an arbitrarily deep chain. Critically, this is
confirmed to be **true regardless of whether any intermediate level implements an interface** — a second
`javap` measurement against the plain, no-interface `Outer(val i: Inner)` / `Outer2(val o: Outer)` (the
*already-shipped* `NESTED_VC_FIXTURE`) shows the **identical** flattening (`private final int i`,
`box-impl(int)`, etc.). Phase 62.1's `VALUE_CLASS_MEMBER_BRIDGE` dispatch-bridging mechanism (which the
context's research questions pointed at) is unrelated to this — it concerns calling an interface member
*through* an already-constructed instance, not constructing the instance in the first place.

### Where Kettle gets it wrong (measured, two sites, same bug)

1. **`KotlinToScala3Mapper.kt`'s `mapValueClassCompanion`** builds the synthesized companion `apply`'s
   parameter type from `classDef.ctorParams.singleOrNull()` — i.e. the class's *immediate declared* ctor-param
   type (`Inner`, a real class reference), not the flattened root (`Int`). This makes the TASTY-declared
   signature `apply(i: Inner): Outer`, which does not match what kotlinc actually compiled.
2. **`RuntimeBackingSpec.kt`'s `valueClassConstructionSpec`** independently re-derives the same (wrong)
   accessor type from `cd.ctorParams.single()` for the bytecode-patching step, so even after (1) is fixed in
   isolation the *emitted bytecode* would still disagree with the (now-corrected) TASTY signature — a second,
   independent place with the identical mistake, both needing the fix.

Additionally, the **direct-position function-erasure** path (`fun wrapIface(x: Outer): Int = x.i.v`) is
blocked by a *third*, already-correctly-identified site: `Scala3TypeMapping.kt`'s `tableStakesValueClassUnderlying`,
whose nested-chain walk explicitly refuses when any level's `valueClassHasExtraSupertype` is true (the
mechanism the roadmap/context already named correctly for this one sub-case).

### Verified minimal fix (three sites, two files)

All three patches were applied together, tested on a real JVM, then reverted. Full verified diff (56 lines)
is reproduced here for the planner:

**1. `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`** — relax the nested-chain
interface guard inside `tableStakesValueClassUnderlying` (the direct-position erasure path):

```kotlin
// Before:
assume(!level.valueClassHasExtraSupertype || level.dottedName in SANCTIONED_UNSIGNED_PRIMITIVES)
// After: this check is the one the roadmap's SC4 correctly named -- simply remove it (or narrow it to
// whatever residual the planner still wants refused; measurement found no remaining correctness reason to
// keep it for construction OR direct-position erasure).
```

**2. `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`** — `mapValueClassCompanion`:
walk to the flattened root when the ctor param's own declared type is itself a value class:

```kotlin
val selfType = Scala3TypeRef(pkg, decl.simpleName)
val rawCtorParamType = decl.primaryConstructorParams.singleOrNull()?.type
val flattenedType = rawCtorParamType?.takeIf { it.isValueClass }
    ?.let { Scala3TypeMapping.tableStakesValueClassUnderlying(it) }
val underlying = classDef.ctorParams.singleOrNull()?.let { u ->
    if (flattenedType != null) u.copy(type = flattenedType) else u
}
```

(`decl.primaryConstructorParams` is `List<KValueParam>`; use `.type`, not `.second` — `KValueParam` is a data
class with named fields, not a `Pair`.)

**3. `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`** —
`valueClassConstructionSpec`: read the accessor type from the already-corrected synthesized `apply` method's
own param, not independently from `classDef.ctorParams`:

```kotlin
// Before:
?.let { (cd, _) ->
    val underlying = cd.ctorParams.single()
    ...
}
// After:
?.let { (_, constructionMethod) ->
    val underlying = constructionMethod.params.single()
    ...
}
```

### Real-JVM proof

With all three patches applied:

- **Scoped case (VALCLASS-11's own fixture)** — `Inner : Comparable<Inner>`, `Outer(val i: Inner)`:
  ```scala
  val outer: Outer = Outer(5)                          // real Scala-side construction, flattened Int param
  val dispatch = Inner(9).compareTo(Inner(4))           // interface dispatch, single-level, already-proven mechanism
  wrapIface(5) + dispatch                               // direct-position erasure through the chain
  ```
  Real-JVM result: **`Success(10)`** (`wrapIface(5)=5`, `dispatch=5`, sum `10`) — zero diagnostics, zero
  skipped forwarders.

- **Generality probe (plain nested chain, NO interface anywhere)** — reusing the already-shipped
  `NESTED_VC_FIXTURE` unmodified:
  ```scala
  val outer: Outer = Outer(5)
  outer.toString.length
  ```
  Before the fix: **identical** `NoSuchMethodError: 'kettle.sample.Outer kettle.sample.Outer.box-impl(kettle.sample.Inner)'`
  (then, after fixing only sites 2/3 but not yet renaming the call: `Outer.apply(int)` missing, same bug one
  layer up). After the full fix: **`Success(19)`** — zero diagnostics, zero skipped forwarders.

This generality probe is the "compile one more isolated shape of the same construct" check the
`kettle-measurement-first-planning` skill calls for, and it confirms: **one shared root cause, one shared
fix** — not two.

### Zero-regression check (measured)

Ran the full `ValueClassAcceptanceTest` + `ValueClassIrProbeTest` + `ValueClassMemberBridgeAcceptanceTest` +
`ResultValueClassRuntimeRoundTripTest` suite with all three patches applied. **Exactly one** pre-existing test
fails:

- `ValueClassAcceptanceTest > a nested value class with an interface-implementing intermediate level stays
  refused` — the test this phase exists to flip (currently asserts `wrapIface` is refused with a `FUTURE-05`
  diagnostic and absent from TASTY; must become a real-JVM round-trip assertion, mirroring the pattern of
  `an interface-implementing value class now round-trips -- iface-impl guard narrowed` elsewhere in the same
  file).

Nothing else regressed, including:
- `the Arrow JvmInline value-class refusal count in the baseline stays unmoved` (Arrow's value classes are
  collection-underlying, structurally unrelated)
- Every `ValueClassMemberBridgeAcceptanceTest` test, including the one that **already composes** the
  (single-level) companion-`apply` path with a member bridge (`a value class member bridge composes with the
  companion apply on the same class and executes`) — confirms the `RuntimeBackingSpec.kt` change is additive,
  not a behavior change for the already-shipped single-level case.
- Every `ResultValueClassRuntimeRoundTripTest` test (`kotlin.Result`'s own dedicated box/unbox bridge is a
  completely separate mechanism, untouched by any of these three sites).

### A second mapper-level unit test exists for this exact refusal

Beyond the compiler-plugin acceptance test named above, there is a **second**, lower-level unit test asserting
the same stale "stays refused" boundary, in a completely different test module:
`kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt`'s
`a nested value class with an interface-implementing intermediate level stays refused` (constructs the
`KTypeRef` chain directly, no real kotlinc compile). This must also be flipped. The same file's companion-apply
tests (`a public-constructor value class gets a synthesized companion apply`, etc.) only ever exercise a
**single-level** value class (`UserId(value: String)`) — confirming the nested-construction gap was never
unit-tested at this level either, consistent with the "never reached" finding above.

## Zero-regression test inventory (every file touched by this phase's mechanisms)

| Test file | Module | Relationship to this phase |
|-----------|--------|------------------------------|
| `ValueClassAcceptanceTest.kt` | `kettle-compiler-plugin` (full real-JVM acceptance) | Primary target — contains both stale assertions (Any-position via `ValueClassIrProbeTest` instead; nested+interface here) needing flips, plus the home for new SC1/SC2/SC3 regression tests |
| `ValueClassIrProbeTest.kt` | `kettle-compiler-plugin` | Contains the two SC1 stale "stays refused" assertions; contains the pinned `BOX_VS_ERASE_MATRIX`/`BUMP_MEMBER` ground-truth measurements this research relied on — do not edit these without re-measuring |
| `ValueClassMappingTest.kt` | `kettle-mapper` (unit-level, no real kotlinc compile) | Contains the mapper-unit-level SC3 stale assertion (line ~200) and the nested-direct-position tests (`a two-/three-level nested value class at a direct position round-trips...`, unaffected) and the companion-apply tests (single-level only, unaffected but the natural place to add a nested-construction unit test) |
| `ValueClassMemberBridgeAcceptanceTest.kt` | `kettle-compiler-plugin` | Exercises the SAME `mapValueClassCompanion`/`RuntimeBackingSpec` code paths for a single-level interface-implementing value class composed with a member bridge; confirmed zero regression, but re-run as part of this phase's gate since it shares code with the SC3 fix |
| `ResultValueClassRuntimeRoundTripTest.kt` | `kettle-compiler-plugin` | `kotlin.Result`'s dedicated, name-exempted bridge; structurally unrelated, confirmed zero regression, include in the full gate for completeness |
| `docs/FEATURE_PARITY.md` (not a test, but must stay current per project convention) | — | Lines 237-239 need updating: SC1/SC2's row (237) moves out of Deferred or narrows to the remaining type-parameter-return residual; SC3's row (238) moves out of Deferred entirely |

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Flattening a nested value-class chain to its root underlying type | A new, bespoke "nested unwrap" helper | `Scala3TypeMapping.tableStakesValueClassUnderlying` — it already walks the full chain correctly (`generateSequence(ref) { it.valueClassUnderlying?.takeIf { u -> u.isValueClass } }`) and is already proven for the direct-position erasure case; reuse it for the construction-site fix too (as the verified patch does) rather than writing a second chain-walker |
| Verifying a forwarder's bytecode descriptor against the real host | A new verification step | `ModuleFacadeRuntimeBacking`'s existing `hostClassBytes`-driven shape check is the pattern to imitate if the planner wants `ValueClassRuntimeBacking.apply` to fail loud-and-skip instead of emitting invalid bytecode blindly (today it does **not** verify against the real root class bytes at all — a possible hardening task worth flagging to the planner, since the bug this research found was only caught by a real-JVM run, never by the derivation step itself) |

## Common Pitfalls

### Pitfall 1: Trusting `classDef.ctorParams`'s type for ANYTHING construction-related on a value class
**What goes wrong:** `classDef.ctorParams` correctly reflects the class's own *declared* field/constructor
shape (needed for ordinary class derivation), but for a nested value class this is **not** the same as the
real compiled JVM ABI, which flattens to the chain's root type.
**Why it happens:** Every other value-class mechanism in this codebase (direct-position erasure) already
walks to the root via `tableStakesValueClassUnderlying`; only the companion-`apply` construction path (added
later, Phase 62-05) was never updated to do the same walk.
**How to avoid:** Any new code that needs "the real type kotlinc's box-impl/constructor-impl/unbox-impl ABI
uses" for a value class must call `tableStakesValueClassUnderlying`, never read the ctor param's declared type
directly.
**Warning signs:** A `NoSuchMethodError` naming `box-impl`/`constructor-impl`/`unbox-impl` with a value-class
reference type in the descriptor instead of a JVM primitive/the true root type.

### Pitfall 2: Assuming "standalone X already ships" from a direct-position-only measurement
**What goes wrong:** The Scope Note and `docs/FEATURE_PARITY.md` state "standalone nested" value classes
already ship, which is true for the *direct-position function erasure* path but was never verified for
*construction* — a different code path entirely (`mapValueClassCompanion` vs. the `vp.type`/`returnType`
erasure in function mapping).
**Why it happens:** The same KTypeRef/underlying-type concept is read by at least two independent pieces of
mapper code with no shared verification between them.
**How to avoid:** When a roadmap or FEATURE_PARITY.md row says "X already ships," check **which code path**
measured it (construction vs. direct-position-use vs. generic-argument vs. nullable) before assuming the
whole surface for that shape is covered.
**Warning signs:** A claim backed only by a function-call test (`wrap`/`unwrap` with raw primitives), never by
a companion-`apply`/constructor-call test.

## Code Examples

### Verified full diff (apply exactly as a starting point; re-verify after rebasing since this research's
patches were reverted before this document was written)

```diff
--- a/kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
+++ b/kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
@@
-                assume(!level.valueClassHasExtraSupertype || level.dottedName in SANCTIONED_UNSIGNED_PRIMITIVES)
+                assume(true) // PROBE: narrow/remove per this phase's real scope decision

--- a/kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
+++ b/kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
@@ mapValueClassCompanion
             val selfType = Scala3TypeRef(pkg, decl.simpleName)
-            val underlying = classDef.ctorParams.singleOrNull()
+            val rawCtorParamType = decl.primaryConstructorParams.singleOrNull()?.type
+            val flattenedType = rawCtorParamType?.takeIf { it.isValueClass }
+                ?.let { Scala3TypeMapping.tableStakesValueClassUnderlying(it) }
+            val underlying = classDef.ctorParams.singleOrNull()?.let { u ->
+                if (flattenedType != null) u.copy(type = flattenedType) else u
+            }

--- a/kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
+++ b/kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
@@ valueClassConstructionSpec
-                ?.let { (cd, _) ->
-                    val underlying = cd.ctorParams.single()
+                ?.let { (_, constructionMethod) ->
+                    val underlying = constructionMethod.params.single()
                     RuntimeBackingSpec(

--- a/kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
+++ b/kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
@@ (function-mapping, ~line 1580)
-                if (valueClassMangledHost &&
-                    (returnType.dottedName == "kotlin.Any" || returnType.isTypeParameterRef)
-                ) {
+                if (valueClassMangledHost &&
+                    returnType.isTypeParameterRef // kotlin.Any half removed per SC1
+                ) {
```

### Measured kotlinc ABI for the nested+interface fixture (ground truth, pin in a new test)

```
public final class kettle.sample.Outer {
  private final int i;
  public final int getI-K09Ub3g();
  public static java.lang.String toString-impl(int);
  public java.lang.String toString();
  public static int hashCode-impl(int);
  public int hashCode();
  public static boolean equals-impl(int, java.lang.Object);
  public boolean equals(java.lang.Object);
  private kettle.sample.Outer(int);
  public static int constructor-impl(int);
  public static final kettle.sample.Outer box-impl(int);
  public final int unbox-impl();
  public static final boolean equals-impl0(int, int);
}
```
(Identical shape, `Outer2(val o: Outer)` → `private final int o`, confirming the flattening walks an
arbitrary chain depth, matching `tableStakesValueClassUnderlying`'s existing `generateSequence` walk.)

## State of the Art

| Old Approach (pre-this-research belief) | Current Approach (measured) | When Changed | Impact |
|---|---|---|---|
| "Nullable value-class construction is deferred, a later capability's own scope" | Already works; the comment predates Phase 62-05's companion-apply mechanism | Phase 62-05 (`8c11ac71`), never re-measured after | VALCLASS-09/SC2 is a docs+test task, not an engine fix |
| "The nested+interface refusal is about dispatch-bridging" | It is about companion-apply construction using the wrong (non-flattened) type; dispatch (via `Comparable`) already works fine standalone | This research (2026-10-13) | Changes the whole engineering approach for VALCLASS-11 |
| "Standalone nested value classes already ship, no residual risk" | True only for direct-position function erasure; construction was never tested and is broken for ANY nested chain, interfaces or not | This research (2026-10-13) | A latent, unscoped bug found; recommend fixing + testing it alongside VALCLASS-11 since the fix is shared |

## Open Questions

1. **Should the `returnType.isTypeParameterRef` half of SC1's guard be addressed in this phase too?**
   - What we know: it is a separate, harder case (a generic function returning a bare type parameter bound to
     a value class) with the identical refusal code but no measurement behind a safe removal.
   - What's unclear: whether any real-world consumer (Arrow or otherwise) needs this shape within v0.14's
     remaining scope.
   - Recommendation: leave it refused, record it as a deliberately-kept residual with a comment update (not a
     silent carry-forward), consistent with VALCLASS-09's own wording ("Any-typed" only).

2. **Should `ValueClassRuntimeBacking.apply` start verifying the real `box-impl` descriptor against the host
   class bytes before emitting (fail loud, skip) rather than blindly writing an `INVOKESTATIC`?**
   - What we know: today it has zero verification (unlike `ModuleFacadeRuntimeBacking`, which does); this
     research's bug was only caught by a real-JVM run, never by the derivation step itself producing a
     diagnostic.
   - What's unclear: whether this hardening belongs in this phase (risk of scope creep) or as a separately
     tracked tech-debt item.
   - Recommendation: flag to the user/planner as a candidate follow-up, not mandatory for VALCLASS-09/11's own
     success criteria (which are about these three shapes working, not about every related call site's
     failure mode).

3. **Does the un-scoped "plain nested construction" fix need its own named requirement, or does it ride along
   silently under VALCLASS-11's fix?**
   - What we know: the exact same three-site patch fixes both; `docs/FEATURE_PARITY.md`'s Deferred table
     entry for "nested interface combination" never separately called out plain-nested construction as broken
     (it was simply never tested).
   - Recommendation: the plan should explicitly test and document both, and update
     `docs/FEATURE_PARITY.md` to remove any implication that plain-nested construction was already safe.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5, via Gradle (`kettle-compiler-plugin` and `kettle-mapper` modules each have their own `test` task) |
| Config file | Root `build.gradle.kts` (per-module `build.gradle.kts` for test task wiring); `-PscalaTestVersion=<version>` selects the Scala leg (default from `gradle.properties`'s `kettleScalaLatestVersion`, alt leg measured in this session as `3.3.8`) |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --tests "*ValueClassIrProbeTest*" --rerun` (and, for the mapper-unit-level test, `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun`) |
| Full suite command | `./gradlew build --continue -PscalaTestVersion=3.3.8`, then repeat with the other Scala leg (per `kettle-test-authoring`: "Run the RED set on both Scala legs ... one after the other") |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| VALCLASS-09 (SC1: Any-return) | `fun asAny(m: Meters): Any = m` derives, round-trips on real JVM | acceptance (real kotlinc+scalac+JVM) | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*Any*" --rerun` | ❌ Wave 0 — new test, pattern already proven live in this research |
| VALCLASS-09 (SC1: Any-return) | the guard's `FUTURE-05` diagnostic no longer fires for `asAny` | unit (mapper) | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun` (flip the Any-position assertion, if one exists at this level — confirm during planning; this research found it only at the `ValueClassIrProbeTest` layer) | ❌ Wave 0 |
| VALCLASS-09 (SC1) | `ValueClassIrProbeTest`'s two stale "stays refused" assertions are flipped | regression (GREEN-first after flip) | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassIrProbeTest*" --rerun` | ✅ exists, needs editing, not creating |
| VALCLASS-09 (SC2: nullable construction) | Scala constructs a value class via companion `apply` and round-trips it through a nullable param/return on a real JVM | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*nullable*" --rerun` | ❌ Wave 0 — new test (probe pattern proven in this research) |
| VALCLASS-11 (SC3: nested+interface) | `Outer(5)` constructs, `wrapIface` erases, `Inner.compareTo` dispatches, all on a real JVM | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*nested*" --rerun` | ✅ exists (`a nested value class with an interface-implementing intermediate level stays refused`), needs flipping to a positive round-trip assertion |
| VALCLASS-11 (SC3) | Same shape, mapper-unit level | unit | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun` | ✅ exists (line ~200), needs flipping |
| VALCLASS-11 (side-effect: plain nested construction) | `Outer(5)` constructs with NO interface anywhere in the chain | acceptance + unit | same commands as above, new test case using unmodified `NESTED_VC_FIXTURE`/equivalent `KTypeRef`s | ❌ Wave 0 — new test, not named in VALCLASS-11's own wording but proven broken and fixed by the same patch |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-compiler-plugin:test --tests "*ValueClass*" --rerun` (and the
  `:kettle-mapper:test` equivalent for mapper-unit-level edits) — fast enough for per-task use (measured: ~30-60s
  per focused run in this research session).
- **Per wave merge:** `./gradlew build --continue -PscalaTestVersion=<leg>` for both Scala legs.
- **Phase gate:** Full suite green on both legs before `/gsd:verify-work`, per `kettle-test-authoring`'s
  "Blanket gates that stop early" note — run direct `./gradlew` on `:kettle-compiler-plugin:test` and
  `:kettle-mapper:test` separately if the root `build` gate halts at an unrelated pre-existing failure.

### Wave 0 Gaps
- [ ] New acceptance test(s) in `ValueClassAcceptanceTest.kt` for SC1 (`asAny`-shaped fixture) and SC2
      (Scala-side construction through a nullable position) — both patterns fully proven live in this
      research, ready to transcribe.
- [ ] New acceptance + unit test(s) for SC3's plain-nested-construction side effect (not named in VALCLASS-11
      but proven broken/fixed by the same patch).
- [ ] Flip (not delete) the three existing stale "stays refused" assertions:
      `ValueClassIrProbeTest.kt` ×2 (SC1), `ValueClassAcceptanceTest.kt` ×1 + `ValueClassMappingTest.kt` ×1 (SC3).
- No new test framework/config needed — the existing `KettleEmittedClasspath`/`ScalaOracle` harness already
  covers every shape this phase needs.

## Sources

### Primary (HIGH confidence — real measurement performed this session)
- `javap -p` against real kotlinc 2.4.0 output for `Outer(val i: Inner)` (interface-implementing intermediate)
  and `Outer(val i: Inner)`/`Outer2(val o: Outer)` (plain, no interface) — both show identical flattening to
  the chain's root JVM primitive.
- Real `KettleEmittedClasspath` derivation + `scalac -Werror` compile + real-JVM `ScalaOracle.invokeObjectMethod`
  round trips for all three success criteria, each added as a temporary probe test, run, and reverted (repo is
  clean; `git status --short` shows only the pre-existing `.planning/phases/` directory).
- Full regression runs of `ValueClassAcceptanceTest` + `ValueClassIrProbeTest` (SC1 patch) and
  `ValueClassAcceptanceTest` + `ValueClassIrProbeTest` + `ValueClassMemberBridgeAcceptanceTest` +
  `ResultValueClassRuntimeRoundTripTest` (SC3 patches), confirming the exact, minimal regression surface
  (the stale assertions each fix is meant to flip, nothing else).
- `git log --oneline`/`git log -p` on `ValueClassAcceptanceTest.kt` and `KotlinToScala3Mapper.kt`, establishing
  that the SC2 "not yet constructible" comment predates the companion-apply construction mechanism.

### Secondary (MEDIUM confidence)
- `docs/FEATURE_PARITY.md` lines 112, 237-239 — read for current documented boundary, cross-checked against
  (and found stale relative to) the primary measurements above.

### Tertiary (LOW confidence)
- None — every claim in this document is backed by a primary-source measurement from this session.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — this is an internal-engine fidelity phase, no external library choices
- Architecture (the three verified patch sites): HIGH — each compiled, ran, and was observed on a real JVM
- Pitfalls: HIGH — both named pitfalls were directly triggered and resolved during this research's probes

**Research date:** 2026-10-13
**Valid until:** Until the next kotlinc/Scala 3 version bump touched by this codebase's own version matrix
(v0.11's Phases 74-77); the flattening ABI measured here is kotlinc-version-specific and should be re-verified
if `kettle-mapper`'s pinned kotlinc version changes before this phase is implemented.
