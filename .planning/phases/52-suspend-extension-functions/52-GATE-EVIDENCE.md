# Phase 52 Gate Evidence — Suspend Extension Functions (SUSPEND-03)

**Measured:** 2026-09-24 (plans 52-01 and 52-02, closed by this plan 52-02) · **Requirements:** SUSPEND-03 ·
**Tools:** Gradle 9.6.1, Java 21, Kotlin 2.4.0, Scala 3 default (LTS) leg 3.3.8 (per `52-VALIDATION.md`'s own
"Blanket gate scope note" — the repo-wide both-legs blanket gate is NOT required for this phase, reserved for
Phase 55).

This is Phase 52's designated closing-plan gate (52-02), backing both of `ROADMAP.md`'s "#### Phase 52"
success criteria. Every quoted line below comes from this plan's own committed test runs (task commits
`9b5b9c92`/`f17d9abc`/`37bb8143` from 52-01, `6a372199` from this plan) or the closing gate re-run — never a
paraphrase presented as measurement.

---

## SC1 — receiver leading, Continuation trailing, matching the real compiled descriptor

> A derived Scala 3 facade for a Kotlin `suspend` extension function places the receiver as the leading
> parameter (per EXT-01/02) and the `Continuation` as the trailing `using` parameter, matching the real
> compiled descriptor.

## Verdict: PASS

52-01's `SuspendExtensionRuntimeRoundTripTest` (`kettle-compiler-plugin`) test `SC1 -- the Kettle facade
forwarder descriptor equals kotlinc's own host descriptor, receiver leading, continuation trailing` reads back
every compiled `.class` with ASM and asserts the Kettle facade module class
(`kettle/sample/SuspendExtension$package$`) carries the EXACT SAME method descriptors as kotlinc's own host
class (`kettle/sample/SuspendExtensionKt`) for all 5 suspend extension functions, re-run clean in this plan's
own closing gate:

```
doubledSuspend (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
greetSuspend (Ljava/lang/String;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
shoutSuspend (Lkettle/sample/Logger;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
doubledLater (ILkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
echoLater (Ljava/lang/String;Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
```

Receiver leading, own parameters next, `Continuation` trailing — measured identically on both kotlinc's real
host class and Kettle's derived facade, covering arity-0 (`doubledSuspend`), receiver + own params
(`greetSuspend`), the three-way composition of a leading `context` parameter + receiver + trailing
continuation on one function (`shoutSuspend`), and both a primitive- and reference-returning
genuinely-suspending shape (`doubledLater`, `echoLater`).

52-01's mapper-unit level (`SuspendMappingTest`, `kettle-mapper`, 8 → 10 tests, two new) independently confirms
`KFunctionDecl.map` itself composes a real `isSuspend = true` + `extensionReceiver` input into
`receiverParam`+`trailingUsingParam` on the SAME `Scala3DefDef` with zero diagnostics, both alone and alongside
a leading context parameter — re-run clean in this plan's own closing gate:

```
SuspendMappingTest: 10 tests, all green (kettle-mapper full-module run, see gate summary below)
```

---

## SC2 — real JVM execution, both did-not-suspend and did-suspend-and-resumed

> The composition is proven via real JVM execution — both the did-not-suspend and did-suspend-and-resumed
> paths — not assumed to "just work" from the standalone extension-function and standalone suspend-function
> cases each already passing in isolation.

## Verdict: PASS

Five real-JVM-executed tests in `SuspendExtensionRuntimeRoundTripTest`, re-run clean in this plan's own
closing gate, each with its own real, quoted result:

**Did-not-suspend (3 shapes, `Future` already complete on return):**
- `SC2 did-not-suspend -- arity-0 suspend extension returns 42 and the Future is already complete`:
  `21.doubledSuspend()` → `"true:42"`
- `SC2 did-not-suspend -- suspend extension with own params composes receiver and ordinary clause`:
  `"bob".greetSuspend("hello")` → `"true:hello, bob"`
- `SC2 did-not-suspend -- context param, receiver and trailing continuation all on one function`:
  `"bob".shoutSuspend()` (with a `given Logger` supplied by the consumer) → `"true:BOB!"`

**Did-suspend-and-resumed (2 shapes, `Future` incomplete on return, resumed on a background thread):**
- `SC2 did-suspend-and-resumed -- a primitive-returning suspend extension genuinely suspends and resumes on
  another thread`: `21.doubledLater(gate)` → `"false:42"`
- `SC2 did-suspend-and-resumed -- a reference-returning suspend extension with own params resumes with the
  real value`: `"hi".echoLater(gate, "!")` → `"false:hi!@kettle-resumer"`

The `false:` prefix proves the sentinel (genuine-suspension) path was taken, not the `true:` fast path: each
test's own consumer reads `f.isCompleted` BEFORE opening the `Gate` (backed by a real `CountDownLatch`), so
the background resumer thread cannot possibly finish first — `isCompleted` is observed `false` at that point,
and the `Future` only resolves once the gate is opened and the resumer thread (named `kettle-resumer`, its
name captured in `echoLater`'s own result string) completes `cont.resume(...)`.

---

## Value-class receiver measurement

Per this plan's own mandate, the one receiver-side compounding edge the mapper source reveals — a
`@JvmInline` value class as the RECEIVER of a suspend extension function, which bypasses
`valueClassMangledHost` and therefore bypasses `SUSPEND_VALUE_CLASS_COMPOUNDING` — was MEASURED on a real
fixture against its non-suspend twin, not reasoned about.

**Fixture** (`VALUE_CLASS_RECEIVER_FIXTURE_SOURCE`, a separate constant, never merged into 52-01's clean
`FIXTURE_SOURCE`):

```kotlin
package kettle.sample

@JvmInline
value class Meters(val value: Double)

fun Meters.plusOne(): Double = value + 1.0

suspend fun Meters.plusOneSuspend(): Double = value + 1.0

fun sanity(x: Int): Int = x
```

**Outcome C — the non-suspend twin fails the SAME way.** Both `plusOne` and `plusOneSuspend` are refused
IDENTICALLY, before either function reaches emission. Real, quoted warnings from this fixture:

```
w: Kettle: extension function SuspendExtension.plusOne: kettle.sample.Meters is a @JvmInline value class;
its real compiled ABI (a private/synthetic constructor, parameter-position name mangling) is not
representable [at SuspendExtension.kt:6] [@JvmInline value class; tracked as FUTURE-05]
w: Kettle: extension function SuspendExtension.plusOneSuspend: kettle.sample.Meters is a @JvmInline value
class; its real compiled ABI (a private/synthetic constructor, parameter-position name mangling) is not
representable [at SuspendExtension.kt:8] [@JvmInline value class; tracked as FUTURE-05]
```

Both are tracked as **FUTURE-05** — a pre-existing, already-named value-class-receiver gap — never
SUSPEND-02/03. `out.attribution.runtimeBacking.skipped` is empty for both (never a runtime-backing skip;
refused up front at the mapper level, before either the `isSuspend && valueClassMangledHost` check or emission
ever runs). Real ASM readback confirms kotlinc's own host class (`SuspendExtensionKt`) compiles BOTH real,
name-mangled host methods fine —

```
plusOne-WBzxQrk (D)D
plusOneSuspend-t0GqYWM (DLkotlin/coroutines/Continuation;)Ljava/lang/Object;
```

— while the Kettle facade (`SuspendExtension$package$`) omits both entirely (only `sanity`/`equals`/`<init>`/
`<clinit>` are present). A real Scala consumer's `import kettle.sample.{plusOne, plusOneSuspend}` genuinely
fails to resolve (`compiled.success == false`).

**Root cause, confirmed by reading `KotlinToScala3Mapper.kt`'s own source:** the `receiverParam` block (lines
1205-1227) calls `Scala3TypeMapping.unrepresentableReason(receiver.type)` directly on the receiver's type, and
`unrepresentableReason`'s own `ref.isValueClass -> "..."` branch refuses EVERY value-class receiver
unconditionally — this check runs and aborts BEFORE `isSuspend`, `valueClassMangledHost`, or
`SUSPEND_VALUE_CLASS_COMPOUNDING` are ever reached. There is no suspend-specific branch to widen: the
non-suspend twin is refused by the exact same code path, for the exact same reason, with an identical message
differing only by function name and line — this is a PRE-EXISTING extension+value-class limit (already
tracked as FUTURE-05, predating this phase and this milestone entirely), not a SUSPEND-03 regression. No
`src/main` change was made in this phase; per the plan's own outcome-C instructions, this is not fixed here.

A new `@Test` (`value-class receiver -- both the non-suspend and suspend twin are refused identically, a
pre-existing FUTURE-05 limit, not SUSPEND-03`) pins exactly this: both located warnings, both tracked as
FUTURE-05, zero runtime-backing skips, absence from the derived facade, and a failing consumer import — never
asserting broken behavior, only the located, non-crashing refusal.

**Flagged as a candidate follow-up:** value-class-receiver support on extension functions (suspend or not) is
outside SUSPEND-03's own scope — it is a receiver-erasure gap in the ordinary (non-suspend) extension-function
mechanism, already named FUTURE-05, and stays exactly where it already was before this phase.

---

## Frozen boundary

Computed from `git log`/`git diff --stat`, not asserted — attribution-filtered to this phase's own
plan-execution commit range (`BASE=21d32914`, the phase's own plan-creation commit, through `HEAD=6a372199`).

```
SCOPE-PHASE-COMMIT-COUNT: 5 (21d32914 plan creation, 9b5b9c92/f17d9abc/37bb8143 52-01 task commits,
  be89d745 52-01 closing docs commit, 6a372199 this plan's Task 1 commit)
SCOPE-PHASE-CODE-COMMITS: 4 (9b5b9c92, f17d9abc, 37bb8143 -- 52-01; 6a372199 -- 52-02 Task 1)
SCOPE-ENGINE-FILES-TOUCHED: kettle-mapper (1: SuspendMappingTest.kt), kettle-compiler-plugin
  (1: SuspendExtensionRuntimeRoundTripTest.kt)
SCOPE-OUTSIDE-ALLOWED-FILES: 0
SCOPE-REQUIREMENTS-EDITS-BY-52-01: 0 (grep confirms no 52-01 commit touched .planning/REQUIREMENTS.md)
SCOPE-ROADMAP-STATE-EDITS-BY-52-01: 0 (52-01 touched only its own 52-01-SUMMARY.md under .planning/)
```

```
$ git diff --stat 21d32914..HEAD -- ':!.planning'
 .../plugin/SuspendExtensionRuntimeRoundTripTest.kt | 428 +++++++++++++++++++++
 .../kotlin/dev/kettle/mapper/SuspendMappingTest.kt |  47 +++
 2 files changed, 475 insertions(+)
```

Every file this phase's own plan-execution commits touched sits under exactly two paths:
`kettle-mapper/src/test/` and `kettle-compiler-plugin/src/test/` — zero `src/main` edits anywhere in the
phase, confirming both 52-01's own "zero `src/main` changes" finding and this plan's own outcome-C conclusion.
Zero `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edits by 52-01 — no earlier plan ticked SUSPEND-03 prematurely.

---

## New findings

1. **The value-class-receiver edge is a PRE-EXISTING, already-named gap (FUTURE-05), not a SUSPEND-03-specific
   one.** `52-RESEARCH.md` and this plan's own `<context>` block flagged `receiverParam`'s missing
   `valueClassMangledHost` wiring as the one real compounding risk this phase's own mapper-source reading
   surfaced. Measurement showed the risk is moot for SUSPEND-03's own scope: `unrepresentableReason` refuses
   every value-class receiver, suspend or not, before the suspend-specific check is ever reached — so there is
   no live SUSPEND-03 gap to widen a refusal for, and no `src/main` change was needed.
2. **Suspend + extension-receiver composes with zero special-casing**, confirmed both at the mapper-unit level
   (52-01's two new `SuspendMappingTest` cases) and end-to-end on a real JVM (52-01's five
   `SuspendExtensionRuntimeRoundTripTest` executions) — `receiverParam` and `trailingUsingParam` are
   independent sibling arguments into the same `Scala3DefDef`, exactly as `52-RESEARCH.md` predicted from
   reading the mapper source, with no code path branching on both together.

---

## What this phase did NOT do

- Class/interface members (SUSPEND-04) — Phase 53.
- Overloaded suspend/non-suspend pairs (SUSPEND-05) — Phase 54.
- The full milestone-level end-to-end proof (SUSPEND-08, a purpose-built fixture exercising BOTH the
  did-not-suspend and genuinely-suspends-and-resumes-later paths via `kotlin.coroutines.suspendCoroutine`
  across a full milestone-acceptance fixture) — Phase 55.
- The repo-wide both-legs blanket gate — deliberately out of this phase's own scope per `52-VALIDATION.md`'s
  own "Blanket gate scope note," reserved for Phase 55's milestone-closing acceptance run.
- Fixing the pre-existing FUTURE-05 value-class-receiver gap on extension functions (suspend or not) — outside
  SUSPEND-03's own scope, named as a candidate follow-up above, left exactly where it already was.
- This closes the PHASE, not the milestone. v1.7 has seven phases (49-55); three remain unstarted after this
  plan (53, 54, 55 — Phase 53 is next). No milestone-completion tooling was run, and v1.7 is not declared
  shipped anywhere in this document or in the bookkeeping this plan performs.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s SUSPEND-03 entry, quoted verbatim:

> **SUSPEND-03**: A derived Scala 3 facade for a Kotlin `suspend` extension function correctly composes the
> existing receiver-as-leading-parameter mechanism (EXT-01/02) with the new trailing `Continuation` `using`
> parameter (SUSPEND-02) — proven under composition, not assumed by analogy

**SUSPEND-03 is backed by SC1 + SC2, both PASS.** SC1 (the derived facade places the receiver leading and the
`Continuation` trailing, matching the real compiled descriptor, both at the mapper-unit level and via ASM
readback against kotlinc's own host class) and SC2 (the composition is proven by real JVM execution, both the
did-not-suspend and did-suspend-and-resumed paths, across five independently measured shapes including the
three-way context+receiver+continuation composition) together measure exactly what SUSPEND-03's own wording
requires: composition under real proof, not assumed by analogy from the two mechanisms working independently.
The one compounding edge planning flagged as a real risk (a value-class RECEIVER) was measured, not reasoned
about, and resolved as outcome C — a pre-existing, already-named, non-suspend-specific limit, honestly recorded
above rather than silently left unmeasured or force-fit into this requirement's scope.

The gate's own re-run, genuinely clean (`--rerun-tasks`, 28/28 tasks executed, not cache-reused):

```
kettle-model:test           139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test           264 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test    522 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test  485 tests, 0 failures, 0 errors, 0 skipped
BUILD SUCCESSFUL in 8m 53s -- 28 actionable tasks: 28 executed (genuinely clean, not cache-reused)
```

The repo-wide both-legs blanket gate is deliberately NOT run for this phase — reserved for Phase 55, per
`52-VALIDATION.md`'s own "Blanket gate scope note." That is a disclosed scope limit, not an oversight.

**The call: SUSPEND-03 is ticked `[x]`/Validated.**

Both backing success criteria (SC1, SC2) measured `PASS`, each proven by this phase's own real, named tests
plus a genuinely clean four-module gate re-run. No blocking condition was found: the composition itself
(receiver-as-leading-parameter + trailing suspend continuation) is proven correct at both the mapper-unit and
real-JVM-execution level across every shape this phase measured, and the one compounding edge that could have
blocked the call (a value-class receiver) was measured honestly and resolved as an out-of-scope, pre-existing
limit rather than silently assumed away.

```
SC1-VERDICT: PASS
SC2-VERDICT: PASS
VALUE-CLASS-RECEIVER-OUTCOME: C (pre-existing FUTURE-05 limit, not SUSPEND-03; zero src/main change)
SUSPEND-03-CALL: TICK
```
