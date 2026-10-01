# Phase 63: Unsigned Arithmetic Semantics - Research

**Researched:** 2026-09-29
**Domain:** Kotlin `@JvmInline value class` unsigned-primitive ABI (`UInt`/`ULong`/`UByte`/`UShort`)
interacting with Kettle's existing direct-position erase-and-mangled-name-forwarder mechanism, and (a new
finding this session) Phase 62's external-stdlib-class boxed-representability mechanism.
**Confidence:** HIGH (every claim below is backed by a real kotlinc-2.4.0-compiled, `javap`-verified, and
real-JVM-executed artifact under `evidence/`, produced through the project's own existing
`KettleEmittedClasspath`/`ScalaOracle` end-to-end test harness — the SAME real pipeline
`ValueClassAcceptanceTest` already uses for VALCLASS-03/04)

<user_constraints>
## User Constraints (from 63-CONTEXT.md)

(63-CONTEXT.md does not use plain `## Decisions`/`## Claude's Discretion`/`## Deferred Ideas` headers —
it uses `<domain>`/`<decisions>`/`<canonical_refs>`/`<code_context>`/`<specifics>`/`<deferred>` XML-tag
sections. Reproduced verbatim/paraphrased below from the actual file, which every downstream agent MUST
still read in full.)

### Phase Boundary (from `<domain>`)
Correct `UInt`/`ULong`/`UByte`/`UShort` `+`/`-`/comparison/division semantics end-to-end. Per
`.planning/research/PITFALLS.md` § Pitfall 9, `+`/`-` are representation-invariant under naive signed
pass-through (already correct, by coincidence) but comparison (`<`, `compareTo`) and division/remainder are
NOT. **Requirements**: UNSIGNED-01.

### The locked, central open question (from `<decisions>`)
Does ROADMAP's UNSIGNED-01 require shape 1 (a comparison/division inside a derived Kotlin function's own
body, forwarder-mediated) only, or also shape 2 (a comparison/division written directly in NEW Scala
consumer code against two separately-obtained, erased-to-primitive UInt values)? CONTEXT.md's own
pre-research static analysis found shape 2 has, by construction, no interception point under the
then-current understanding of the mechanism — this research's job was to test BOTH shapes against real,
`javap`-measured, real-JVM-executed evidence, not assume either reading, and to determine whether Phase
62's now-real value-class representation mechanism changes shape 2's answer at all.

### Claude's Discretion (from `<decisions>`)
- Exact new fixture/test shapes, following ground-truth-first methodology (real kotlinc-compiled, `javap`
  verified, boundary values straddling `Int.MAX_VALUE`/`Long.MAX_VALUE` read as unsigned).
- Whether this phase's real scope turns out to be narrow (shape 1 only) or must expand to shape 2 — flag
  honestly if research finds ROADMAP's wording implies shape 2 and Phase 62 hasn't built what that would
  need yet.

### Deferred Ideas (from `<deferred>`)
None new.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| UNSIGNED-01 | Unsigned arithmetic (`+`, `-`, comparison) on `UInt`/`ULong`/`UByte`/`UShort` is semantically correct (not just raw pass-through) — including boundary-value cases where an operand's signed representation is negative but its unsigned value is not. | This document's "The Real Answer: Shape 1 Is Already Correct, Shape 2 Splits in Two" section gives the full, measured shape of what UNSIGNED-01 actually requires (shape 1, already correct, verification-only) and what is honestly out of scope / already incidentally solved (shape 2's two sub-cases) — see `evidence/63-01` through `63-04`. |
</phase_requirements>

## Summary

This session's real measurements **confirm CONTEXT.md's own central hypothesis for shape 1, and
substantially refine its framing of shape 2.** Shape 1 (a comparison/division/remainder written INSIDE a
derived Kotlin function's own body — `fun clampedDiff(a: UInt, b: UInt): UInt = ...`) is **already
completely correct today, with zero production-code change**, for all four `SANCTIONED_UNSIGNED_PRIMITIVES`
types, at the exact sign-bit/high-bit boundary ROADMAP's SC1/SC2 name. Real `javap` of the kotlinc-compiled
host class shows the mangled forwarder target is literally `Integer.compareUnsigned`/`divideUnsigned`/
`remainderUnsigned` (or their `Long` equivalents, or a zero-extend-then-signed-compare sequence for the
sub-`Int`-width `UByte`/`UShort`) — Kettle's own forwarder mechanism (the same `SANCTIONED_UNSIGNED_
PRIMITIVES` + `tableStakesValueClassUnderlying` + `valueClassMangledHost` machinery already shipped) already
resolves and dispatches into that real, correct, kotlinc-compiled bytecode. Eleven boundary-value fixtures
(comparison, division, remainder for `UInt`/`ULong`; comparison for `UByte`/`UShort`; `+`/`-` regression)
were compiled through the REAL Kettle pipeline and executed on a real JVM — every one matches the correct
unsigned answer, not the naive-signed-backwards one.

Shape 2 (a Scala consumer's own newly-written code comparing two separately-obtained, previously-erased
`UInt` values) **splits into two structurally different sub-cases that CONTEXT.md's own pre-research
analysis did not distinguish**: at a DIRECT (non-nullable, non-generic) position, `UInt` is deliberately,
by-design erased to a bare `scala.Int` with zero surviving identity — this sub-case is measured, real,
genuinely broken (Scala's own native `<` gives the naive-signed-backwards answer) and **not fixable within
this phase's scope** without reversing the `SANCTIONED_UNSIGNED_PRIMITIVES` exemption entirely (a
structurally different, much larger, explicitly out-of-scope change). But at a NULLABLE/generic/`Any`
position, `UInt` is **not** erased — it falls through to Phase 62's own already-shipped
external-stdlib-class boxed-representability mechanism (the exact one that already handles
`kotlin.time.Duration`), and a Scala consumer calling `.compareTo(...)` on two such boxed values already
gets the CORRECT unsigned answer TODAY, with zero new engineering — a genuinely new finding this session
measured that CONTEXT.md did not anticipate.

**Primary recommendation:** ROADMAP's own Phase 63 Goal/Success-Criteria text describes ONLY shape 1
("verifying the mangled-name forwarder routes to Kotlin's own real compiled operator method") — shape 1 is
measured correct, so this phase is almost entirely a **verification-and-regression-proof task**, matching
Pitfall 9's own optimistic prediction and Phase 61's VALCLASS-06 precedent ("found half already fixed").
Add a permanent boundary-value regression fixture (the eleven cases in `evidence/63-01`, ported into the
project's own `ValueClassAcceptanceTest`-style test class) as this phase's only real deliverable. Disclose
shape 2's two sub-cases honestly in the closing gate evidence — the direct-position sub-case as a
permanent, structural, unfixable-without-a-design-reversal residual; the nullable/generic/Any sub-case as
an ALREADY-WORKING capability worth its own small regression fixture (proving it, not building it) — rather
than silently dropping either.

## The Real Answer: Shape 1 Is Already Correct, Shape 2 Splits in Two

### Shape 1 — forwarder-mediated, INSIDE a derived Kotlin function body (`evidence/63-01`)

Real fixture, real pipeline (kotlinc 2.4.0 → `KettlePluginRegistrar`'s `IrGenerationExtension` → Kettle
mapper → Kettle tasty-emitter → `TastyAttributionPass` → real scalac → real JVM), using the project's own
`KettleEmittedClasspath`/`ScalaOracle` harness:

```kotlin
fun uintLess(a: UInt, b: UInt): Boolean = a < b
fun uintCompare(a: UInt, b: UInt): Int = a.compareTo(b)
fun uintDiv(a: UInt, b: UInt): UInt = a / b
fun uintRem(a: UInt, b: UInt): UInt = a % b
fun uintPlus(a: UInt, b: UInt): UInt = a + b
fun uintMinus(a: UInt, b: UInt): UInt = a - b
fun ulongLess(a: ULong, b: ULong): Boolean = a < b
fun ulongCompare(a: ULong, b: ULong): Int = a.compareTo(b)
fun ulongDiv(a: ULong, b: ULong): ULong = a / b
fun ubyteLess(a: UByte, b: UByte): Boolean = a < b
fun ushortLess(a: UShort, b: UShort): Boolean = a < b
```

`kettleWarnings=[]`, `runtimeBackingSkipped=[]` — zero refusals, zero silent forwarder skips. Real `javap`
of the kotlinc-compiled host class (`kettle/sample/VCKt.class`) shows the exact mangled method the
forwarder dispatches into:

```
public static final boolean uintLess-feOb9K0(int, int):
  iload_0; iload_1; invokestatic java/lang/Integer.compareUnsigned:(II)I; ifge/...
public static final int uintDiv-feOb9K0(int, int):
  iload_0; iload_1; invokestatic java/lang/Integer.divideUnsigned:(II)I; ireturn
public static final int uintRem-feOb9K0(int, int):
  iload_0; iload_1; invokestatic java/lang/Integer.remainderUnsigned:(II)I; ireturn
public static final boolean ulongLess-PWzV0Is(long, long):
  lload_0; lload_2; invokestatic java/lang/Long.compareUnsigned:(JJ)I; ifge/...
public static final boolean ubyteLess-YVftJsw(byte, byte):
  iload_0; sipush 255; iand; iload_1; sipush 255; iand;
  invokestatic kotlin/jvm/internal/Intrinsics.compare:(II)I; ifge/...
```

Real-JVM-executed, at the exact sign-bit boundary (`a = 0x80000000` / `Int.MinValue` bit pattern, unsigned
value `2147483648u`; the `ULong`/`UByte`/`UShort` analogues at their own high-bit boundary):

| Call | Result | Verdict |
|---|---|---|
| `uintLess(Int.MinValue, 1)` | `false` | CORRECT (naive signed would be `true`) |
| `uintCompare(Int.MinValue, 1)` | `1` | CORRECT (positive) |
| `uintDiv(Int.MinValue, 2)` | `1073741824` | CORRECT (naive signed would be `-1073741824`) |
| `uintRem(-2147483647, 10)` | `9` | CORRECT (naive signed would be `-7`) |
| `uintPlus(Int.MaxValue, 1)` | `-2147483648` | regression-only, bit-identical either interpretation |
| `uintMinus(0, 1)` | `-1` | regression-only, bit-identical either interpretation |
| `ulongLess(Long.MinValue, 1L)` | `false` | CORRECT |
| `ulongDiv(Long.MinValue, 2L)` | `4611686018427387904` | CORRECT (naive signed would be negative) |
| `ubyteLess(-128.toByte, 1.toByte)` | `false` | CORRECT (naive signed would be `true`) |
| `ushortLess(-32768.toShort, 1.toShort)` | `false` | CORRECT (naive signed would be `true`) |

Every one of the eleven boundary-value results is correct. **Shape 1 needs zero production-code change** —
the already-shipped `SANCTIONED_UNSIGNED_PRIMITIVES` + `tableStakesValueClassUnderlying` +
`valueClassMangledHost` mechanism already routes every direct-position unsigned operator call to kotlinc's
own real, correct, compiled bytecode.

### Shape 2, sub-case (a) — direct position, genuinely broken (`evidence/63-02`)

```kotlin
fun bigUInt(): UInt = 0x80000000u
fun smallUInt(): UInt = 1u
```
```scala
def directLess: Boolean =
  val x = kettle.sample.bigUInt()   // raw Int, -2147483648 (bit pattern)
  val y = kettle.sample.smallUInt() // raw Int, 1
  x < y                             // Scala's OWN native Int `<` -- zero Kettle involvement
```

Measured: `rawBig=-2147483648`, `rawSmall=1`, `directLess=true` (the naive-signed-backwards answer;
correct unsigned answer is `false`). There is no Kettle-emitted call anywhere in this expression to
intercept — `x`/`y`'s TASTY-declared type is plain `scala.Int`, so scalac emits an ordinary `if_icmpge`.
This sub-case is real, measured, and **not fixable without reversing `SANCTIONED_UNSIGNED_PRIMITIVES`'s
own by-design direct-position erase exemption** — a structurally different, much larger, explicitly
out-of-scope change that would also have to preserve shape 1's own now-measured-correct forwarder path.

### Shape 2, sub-case (b) — NULLABLE/generic/Any position, already correct via Phase 62 (`evidence/63-03`, `63-04`) — new finding

`tableStakesValueClassUnderlying`'s own nullable guard only erases a nullable value class at the fast path
when its root underlying is a JVM REFERENCE type; `UInt`'s underlying (`Int`) is PRIMITIVE, so `UInt?`
(unlike bare `UInt`) falls through to Phase 62's ordinary class-derivation/boxed-representability path
instead of erasing — exactly the same fork `Meters?` (`MAYBE_SHOW_FIXTURE`) and `kotlin.time.Duration`
(`DURATION_FIXTURE`) already exercise.

```kotlin
fun bigUIntN(): UInt? = 0x80000000u
fun smallUIntN(): UInt? = 1u
```
```scala
def dispatchedCompare: Int =
  val x = kettle.sample.bigUIntN()
  val y = kettle.sample.smallUIntN()
  x.compareTo(y)   // REAL Comparable[UInt] dispatch, NOT Scala's native `<`
```

`kettleWarnings=[]`, `runtimeBackingSkipped=[]`. Critically, `out.files` shows **no new
`kettle/sample/UInt.class` is emitted** — Kettle does not derive a NEW synthetic UInt class here; it
pickles a reference to the REAL, already-compiled `kotlin.UInt` from `kotlin-stdlib-2.4.0.jar`, the exact
same mechanism Phase 62's own `DURATION_FIXTURE` used for `kotlin.time.Duration`. Real `javap` of the
project-pinned stdlib jar's own `kotlin/UInt.class` confirms it carries a public `compareTo(Object)`
bridge:

```
public int compareTo(java.lang.Object);
  aload_0; astore_2; aload_1; checkcast kotlin/UInt;
  invokevirtual "unbox-impl":()I; istore_3; aload_2;
  invokevirtual "unbox-impl":()I; iload_3;
  invokestatic kotlin/UnsignedKt.uintCompare:(II)I; ireturn
```

Measured real-JVM results: `rawBigToString = "2147483648"` (the REAL unsigned decimal string — a bare
erased `Int` would have printed `"-2147483648"`, proving `x` is a genuine boxed `kotlin.UInt` instance) and
`dispatchedCompare = 1` (correct positive result, dispatched through the real bridge above). **This
sub-case is already correct today, with zero new engineering**, because `kotlin.UInt` satisfies every
precondition Phase 62's mechanism requires (no own type parameter, implements `Comparable<UInt>`, no
nested-interface-chain issue) — the exact VALCLASS-04 SC1 shape CONTEXT.md itself named as the relevant
precedent, confirmed to already apply.

### Why this doesn't contradict sub-case (a)

The direct position and the nullable/generic/Any position are two disjoint, independently-answered code
paths (`SANCTIONED_UNSIGNED_PRIMITIVES`'s exemption fires ONLY at the direct position; the nullable guard
explicitly excludes a primitive-underlying value class from that same fast path). Phase 62's
class-derivation mechanism does not — and structurally cannot, without redesigning the direct-position
erase itself — reach a direct-position `UInt`. Both verdicts are simultaneously true.

## Architecture Patterns

### The forwarder mechanism (shape 1) — nothing to build, only to prove
`SANCTIONED_UNSIGNED_PRIMITIVES` (`Scala3TypeMapping.kt` ~L389) + `tableStakesValueClassUnderlying`
(~L428) erase `UInt`/`ULong`/`UByte`/`UShort` to their signed underlying at direct parameter/return/receiver
positions; `KotlinToScala3Mapper.kt`'s `valueClassMangledHost`/`realHostNameMangled` (~L1389-1408) then
signal the owning function needs its real, kotlinc-mangled host name resolved by the runtime-backing
forwarder. This machinery is unchanged since before this phase and is now measured, not merely assumed, to
route correctly for all four unsigned types across comparison, division, and remainder.

### The boxed-external-class mechanism (shape 2b) — also nothing to build
Phase 62's `mapClassDef`/extraction machinery treats any value class with no own type parameter and no
nested-interface-chain issue as representable at a non-direct position, deriving/pickling a real,
already-compiled external class reference and riding its own real interface bridge
(`classParentApply`-declared `Comparable[UInt]`) for dispatch — proven for `kotlin.time.Duration` in Phase
62, now confirmed to apply identically, automatically, to `kotlin.UInt` (and by the same reasoning,
`ULong`/`UByte`/`UShort`) with zero UInt-specific code.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Unsigned comparison/division/remainder semantics | A Kettle-side reimplementation of unsigned comparison/division (e.g. sign-flip tricks in the mapper/emitter) | The already-shipped mangled-name forwarder, which already dispatches to kotlinc's own real `Integer.compareUnsigned`/`divideUnsigned`/`remainderUnsigned` (measured, `evidence/63-01`) | Reimplementing would duplicate logic the real, correct, already-compiled bytecode already provides — exactly Pitfall 9's own named risk. |
| A Scala-visible `UInt`/`ULong`/`UByte`/`UShort` real-identity mechanism at the DIRECT position, to fix shape 2 sub-case (a) | A reversal of `SANCTIONED_UNSIGNED_PRIMITIVES`'s own direct-position erase exemption | Nothing — this sub-case is out of this phase's locked scope per ROADMAP's own literal Goal/SC text (shape 1 only) | Would be a structurally different, much larger change with no ROADMAP mandate, and would risk regressing shape 1's own now-measured-correct forwarder path. |
| Boxed-`UInt`-at-a-nullable-position dispatch (shape 2b) | Any new mapper/emitter code | Nothing — Phase 62's existing class-derivation/external-stdlib-class mechanism already handles it, measured (`evidence/63-04`) | Zero new engineering needed; the precondition set Phase 62 already built for is already satisfied by `kotlin.UInt`'s own real shape. |

**Key insight:** this phase needs no new machinery in either direction — shape 1 is already correct via
the pre-existing forwarder, and shape 2b is already correct via Phase 62's pre-existing class-derivation
mechanism. The only real engineering-adjacent output is a permanent regression fixture proving both, plus
an honest disclosure of shape 2 sub-case (a)'s permanent, structural residual.

## Common Pitfalls

### Pitfall 1: assuming shape 1's correctness generalizes to shape 2 without measuring the position split
**What goes wrong:** Declaring UNSIGNED-01 "fully done" (including any Scala-authored direct comparison)
because shape 1 measured correct, without checking whether the values being compared were obtained at a
direct or non-direct position.
**Why it happens:** The distinction between "erased at a direct position" and "boxed at a nullable/generic/
Any position" is a subtle, position-scoped fork inside `tableStakesValueClassUnderlying` that is easy to
miss unless the exact KDoc/nullable-guard is read closely.
**How to avoid:** Always specify which position a UNSIGNED-01 acceptance fixture exercises; use
`evidence/63-01`/`63-02`/`63-04`'s own three fixtures as the reference shapes.
**Warning signs:** A closing-gate claim of "UNSIGNED-01 fully correct" with no distinction between shape 1,
shape 2 direct, and shape 2 nullable/generic/Any.

### Pitfall 2: treating the direct-position gap (shape 2 sub-case a) as a bug to silently fix or silently drop
**What goes wrong:** Either quietly declaring it out of scope with no disclosure, or attempting a narrow
patch that cannot actually work (there is no interception point at that expression).
**Why it happens:** ROADMAP's own text never explicitly names this sub-case, so it is easy to either miss
entirely or treat as a to-be-scheduled residual without recording why it cannot be a small fix.
**How to avoid:** Disclose it explicitly in the closing gate evidence as a permanent, structural,
by-design residual (matching this project's own Pitfall 6/8 discipline), citing `evidence/63-02`.
**Warning signs:** A closing plan with no "Structurally open" section naming this sub-case.

### Pitfall 3: assuming Phase 62's class-derivation mechanism needed new code to reach `UInt`
**What goes wrong:** Budgeting new mapper/emitter work for shape 2b under the assumption that
`SANCTIONED_UNSIGNED_PRIMITIVES` blanket-excludes `UInt` from ALL representability paths, not just the
direct-position one.
**Why it happens:** `SANCTIONED_UNSIGNED_PRIMITIVES`'s own KDoc is scoped to the direct-position erase
function; it is easy to over-read its exemption as applying everywhere `UInt` appears.
**How to avoid:** `evidence/63-04` measures zero new class emission and zero new mapper diagnostics for
the nullable-position fixture — the existing mechanism already covers it.
**Warning signs:** A plan proposing new `RuntimeBackingKind`/derivation code specifically for
`UInt`/`ULong`/`UByte`/`UShort` at a boxed position.

## Code Examples

### The real, measured mangled forwarder targets (`evidence/63-01`)
```
// Source: real kotlinc-2.4.0-compiled kettle/sample/VCKt.class, javap -p -c
public static final boolean uintLess-feOb9K0(int, int):
  iload_0; iload_1; invokestatic java/lang/Integer.compareUnsigned:(II)I; ifge/iconst_0/iconst_1
public static final int uintDiv-feOb9K0(int, int):
  iload_0; iload_1; invokestatic java/lang/Integer.divideUnsigned:(II)I; ireturn
```

### The real, measured `kotlin.UInt.compareTo(Object)` bridge (`evidence/63-03`)
```
// Source: real, project-pinned kotlin-stdlib-2.4.0.jar's own kotlin/UInt.class, javap -p -c
public int compareTo(java.lang.Object);
  aload_0; astore_2; aload_1; checkcast kotlin/UInt;
  invokevirtual "unbox-impl":()I; istore_3; aload_2;
  invokevirtual "unbox-impl":()I; iload_3;
  invokestatic kotlin/UnsignedKt.uintCompare:(II)I; ireturn
```

## State of the Art

| Old Approach (63-CONTEXT.md's pre-research analysis) | Current, measured Approach | When Changed | Impact |
|---|---|---|---|
| "Shape 2 cannot be fixed by verifying the forwarder... it would need UInt to carry a real Scala-side identity instead... a structurally different and much larger fix" | True for the DIRECT position (sub-case a). FALSE for a NULLABLE/generic/Any position (sub-case b) — Phase 62 already built exactly this "real Scala-side identity," and `kotlin.UInt` already satisfies every precondition it needs, with zero new code. | This session, via a real `UInt?`-position fixture CONTEXT.md's own text did not separately name. | Shape 2's engineering surface splits into "permanently out of scope, disclosed" (direct position) and "already solved, needs only a regression fixture" (nullable/generic/Any position) — not a single undifferentiated "much larger fix." |

**Deprecated/outdated:** 63-CONTEXT.md's own undifferentiated framing of "shape 2" as a single, uniformly
unfixable case — superseded by the position-split finding above.

## Open Questions

1. **Does the nullable/generic/Any-position `.compareTo` dispatch generalize to `ULong`/`UByte`/`UShort`
   identically to `UInt`?**
   - What we know: `UInt`'s own shape (no own type parameter, `Comparable<UInt>`, no nested-interface-chain
     issue) is measured to satisfy Phase 62's mechanism; `ULong`/`UByte`/`UShort` are structurally identical
     stdlib types (same `SANCTIONED_UNSIGNED_PRIMITIVES` membership, same `Comparable<T>` implementation
     shape).
   - What's unclear: this session only directly measured `UInt`'s nullable-position case; the other three
     were not independently re-measured at that position (only at the direct position, where all four are
     measured).
   - Recommendation: not blocking — the mechanism is structurally position-based, not type-based, so the
     same fork applies; add all four to the regression fixture for completeness rather than assuming from
     `UInt`'s result alone.

2. **Should this phase's regression fixture live in `ValueClassAcceptanceTest` (alongside the existing
   `IFACE_VC_FIXTURE`/`DURATION_FIXTURE` shapes it structurally mirrors) or a new dedicated test class?**
   - What we know: the fixtures in `evidence/63-00-Spike.kt` were built and run against the exact same
     `KettleEmittedClasspath`/`ScalaOracle` harness `ValueClassAcceptanceTest` already uses, with the same
     conventions (companion-object fixture constants, `-Werror` consumer compiles, real-JVM
     `invokeObjectMethod` calls).
   - What's unclear: whether the project prefers a dedicated `UnsignedArithmeticAcceptanceTest` (this
     phase's own concern, not value-class-shaped per se) or folding into the existing class.
   - Recommendation: left as an explicit implementation decision for the planner — either choice reuses
     the identical harness and fixture shapes already proven in `evidence/63-00-Spike.kt`.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), Kotlin test sources (`kettle-compiler-plugin/src/test/kotlin`), reusing `KettleEmittedClasspath`/`ScalaOracle` (a real kotlinc→Kettle→scalac→JVM pipeline harness) |
| Config file | `kettle-compiler-plugin/build.gradle.kts` (root test task config; no separate JUnit config file) |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "*UnsignedArithmetic*"` |
| Full suite command | `./gradlew :kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| UNSIGNED-01 | Shape 1: boundary-value comparison/division/remainder INSIDE a derived Kotlin function body (all four types) | acceptance (real kotlinc→Kettle→scalac→JVM) | `./gradlew :kettle-compiler-plugin:test --tests "*UnsignedArithmetic*"` | ❌ Wave 0 — port `evidence/63-00-Spike.kt`'s shape-1 fixture into a permanent test class |
| UNSIGNED-01 | `+`/`-` regression (already representation-invariant) | acceptance, same class | same command | ❌ Wave 0 — same fixture covers this |
| UNSIGNED-01 (disclosed residual, not required by ROADMAP text) | Shape 2 sub-case (a): direct-position Scala-native comparison stays broken by design | regression/documentation | N/A — disclose in closing gate evidence, do not attempt a fix | N/A |
| UNSIGNED-01 (disclosed already-working capability) | Shape 2 sub-case (b): nullable/generic/Any-position `.compareTo` dispatch already correct | acceptance, same class | same command | ❌ Wave 0 — small additional regression fixture, proving not building |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-compiler-plugin:test --tests "*UnsignedArithmetic*"`
- **Per wave merge:** `./gradlew :kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test`
- **Phase gate:** Full both-legs blanket gate (matching Phase 62's own `62-GATE-EVIDENCE.md` precedent)
  green before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] A new (or extended) acceptance-test class porting `evidence/63-00-Spike.kt`'s three fixtures
  (shape 1's eleven boundary-value cases, shape 2's direct-position broken case as a DOCUMENTED/disclosed
  expectation rather than a passing assertion of correctness, shape 2b's nullable-position correct-dispatch
  case) into the project's permanent test tree — the standalone spike itself was deleted after evidence
  capture per this research's own "research only, zero production/test-tree footprint" discipline.
- [ ] No new production code identified as needed for either shape 1 or shape 2b — Wave 0 is therefore
  test-only for this phase, a genuine "verification, not implementation" phase, matching Phase 61's own
  VALCLASS-06 precedent of finding a capability already half-shipped.

*(No `kettle-runtime`/`kettle-mapper`/`kettle-tasty-emitter` production-code gaps identified by this
research — see Summary.)*

## Sources

### Primary (HIGH confidence — real, this-session, `kotlinc-2.4.0`-compiled/`javap`-verified/real-JVM-executed)
- `evidence/63-00-Spike.kt` — the real fixture/test spike (run through `kettle-compiler-plugin`'s own real
  test harness, then deleted per this research's zero-footprint discipline; preserved here for
  reproducibility).
- `evidence/63-00-raw-measured-output.txt` — the full, unabridged raw measured output for all three shapes.
- `evidence/63-01-shape1-forwarder-boundary-values.txt` — real `javap` of the kotlinc-compiled host class +
  real-JVM-executed boundary-value results for all eleven shape-1 fixtures.
- `evidence/63-02-shape2-direct-position-broken.txt` — real-JVM-executed measurement confirming shape 2's
  direct-position sub-case is genuinely broken, with analysis of why it cannot be fixed within this phase's
  scope.
- `evidence/63-03-real-kotlin-UInt-stdlib-javap.txt` — full real `javap` dump of the project-pinned
  `kotlin-stdlib-2.4.0.jar`'s own `kotlin/UInt.class`, confirming its real `compareTo(Object)` bridge.
- `evidence/63-04-shape2b-nullable-position-already-correct.txt` — real-JVM-executed measurement confirming
  shape 2's nullable-position sub-case is already correct via Phase 62's own mechanism.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (`SANCTIONED_UNSIGNED_PRIMITIVES`,
  `tableStakesValueClassUnderlying`, `unrepresentableConstruct`/`unrepresentableReason`) — read in full,
  this session, post-Phase-62 state.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (`valueClassMangledHost`,
  `realHostNameMangled`) — read in full (relevant sections), this session, post-Phase-62 state.
- `.planning/phases/62-value-class-deep-cut/62-GATE-EVIDENCE.md`, `62-07-SUMMARY.md` — read in full;
  confirms the real, shipped class-derivation mechanism (`mapClassDef`, `classParentApply`,
  companion-`apply`-via-`box-impl`) this document's shape-2b finding rides on.

### Secondary (MEDIUM confidence)
- `.planning/phases/62.2-kotlin-result-suspend-continuation/62.2-RESEARCH.md` — read in full; its own
  "direct-position vs. nullable/generic-position kotlinc-boxes-it-itself" distinction for `kotlin.Result`
  is the same shape of position-split this document independently measured for `UInt`, though the two
  investigations are otherwise unrelated (`kotlin.Result`'s own gap is a DIFFERENT ABI concern, VALCLASS-05,
  not UNSIGNED-01).
- `.planning/research/PITFALLS.md` § Pitfall 9 — read in full; its own optimistic prediction for shape 1 is
  now confirmed, not merely plausible.

### Tertiary (LOW confidence)
- None — every substantive claim in this document is backed by a Primary-tier artifact.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — internal engine work only, no external dependency changes.
- Architecture (shape 1 correct; shape 2 splits direct-broken/nullable-correct): HIGH — every claim
  directly measured this session via real kotlinc-2.4.0 compilation, `javap`, and real-JVM execution
  through the project's own existing end-to-end test harness.
- Pitfalls: HIGH — each pitfall is a direct restatement of a measured, session-specific finding.

**Research date:** 2026-09-29
**Valid until:** Tied to the project's pinned `kotlinc`/`kotlin-stdlib` version (2.4.0) and to
`Scala3TypeMapping.kt`/`KotlinToScala3Mapper.kt`'s current (post-Phase-62) state — re-verify if either pin
or that mapper region changes; otherwise stable (ABI-level facts about shipped stdlib classes and an
already-shipped mechanism, not a fast-moving surface).
