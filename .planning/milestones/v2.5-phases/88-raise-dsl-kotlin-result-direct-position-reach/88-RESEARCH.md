# Phase 88: Raise DSL & kotlin.Result Direct-Position Reach - Research

> **Planner refinement, 2026-10-17 (source read plus skip-text arithmetic, not yet measured; the 88-0N PLAN
> objectives, not this file, are what executors follow).** `RuntimeBackingSpec.buildDirectBoxBridge` builds
> both bridge descriptors from `def.params` alone. It never includes `def.contextParams`, `def.receiverParam`
> or `def.trailingUsingParam`, even though `DirectBoxBridgeRuntimeBacking.emitBody`'s comment says the receiver
> is "already covered by def.params". This explains two skip entries exactly: `ResultKt.flatMap(Function1)Object`
> and the zero-argument `RaiseKt.toResult()Object` are the receiver-dropped bridges of
> `Result<A>.flatMap(transform)` and `EagerEffect<Throwable, A>.toResult()`. It also predicts a silent miswire:
> the 2-argument `EagerEffect.toResult(recover)` bridge drops its receiver to `(Function1)Object`, which is
> the real host of the 1-argument overload, so it is "backed" against the wrong method. So Open Question 2 is
> most likely the same root cause, not a third bug. `emitBody` already unboxes any descriptor index in
> `paramBridgedIndices`, so the fix belongs in `buildDirectBoxBridge` plus a new mapper receiver marker, not in
> `emitBody`. The remaining `flatMap`/`result`/`toResult`/`bind` entries carrying `Lkotlin/Result;` on the host
> side are the always-failing duplicate ordinary-`Forwarder` attempts that every bridged def also gets. 88-02
> suppresses them when a bridge is built, so VALCLASS-12's "removed from the skip list" holds literally.
> `ResultRaise.bind` is a final class member extension with the same receiver shape, so it is reached through
> the class-member bridge path. 88-03 measures it.

**Researched:** 2026-10-17
**Domain:** Arrow's `Raise` DSL ergonomics and `kotlin.Result` direct-position reach against real published
Arrow -- `kettle-mapper`'s `KotlinToScala3Mapper.kt` (`isOutOfScope`/`CONTEXT_RECEIVER_OR_RAISE` gate,
`directBridgeReturn`/`directBridgeParamIndices`) and `kettle-tasty-emitter`'s `DirectBoxBridgeRuntimeBacking.kt`
**Confidence:** HIGH on the headline scoping finding (both SC1/SC2's blocking mechanism and most of
VALCLASS-12's root cause), MEDIUM on the full extent of the `toResult`/`bind` residual (measured the
receiver-erasure root cause by source read + one structurally identical real-jar analogy, not independently
re-derived for every one of the 4 `toResult` overloads or the full 22-overload `bind` collision set)

No `CONTEXT.md` exists for this phase
(`.planning/phases/88-raise-dsl-kotlin-result-direct-position-reach/` was empty before this research ran) --
no locked user decisions or discretion areas to copy verbatim, so the `<user_constraints>` section is
omitted (nothing to put in it).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| RAISE-01 | Arrow's `Raise` DSL (`raise`, `ensure`, `recover`, context-parameter-based error handling) is usable end-to-end from a real Scala 3 caller against real published Arrow. | **Measured this session, end-to-end, real JVM execution, zero engine changes needed.** The `CONTEXT_RECEIVER_OR_RAISE` refusal this requirement's own ROADMAP wording names as the blocker is DEAD CODE on every real derivation path (confirmed by source read of `KFunctionDecl.skippedParameterKinds`'s own KDoc plus a live, zero-`CONTEXT_RECEIVER_OR_RAISE`-diagnostic measurement against the real `arrow-core-jvm:2.2.3` jar). The REAL, previously-unmeasured blocker was a Scala-3-call-site SAM-conversion pitfall (see Summary); once avoided, `either`/`ensure`/`recover` all execute correctly through Kettle's own derived facade. |
| VALCLASS-12 | Arrow's `Raise`-DSL `kotlin.Result`-direct-position call sites (`RaiseKt.result`/`toResult`) are re-diagnosed against the real Arrow jar and removed from the derivation skip list -- the mapper-level representability gap is already closed (v2.0 Phase 62.2), so this is root-cause re-diagnosis, not a representability fix. | **Split finding, measured this session.** `RaiseKt.result`/`RaiseContextualKt.result` (no extension receiver, a plain generic `Function1 -> Result<A>` return) are ALREADY WORKING end-to-end through Kettle's own derived facade today -- the skip-list entry naming them is the SAME kind of harmless, EXPECTED duplicate-forwarder skip the already-shipped `ordinaryResultOk` fixture has (confirmed: `arrow.core.raise.result[Int](...)` and `arrow.core.raise.context.result[Int](...)` both returned a genuine, correctly `box-impl`'d `kotlin.Result` instance on a real JVM). `ResultKt.flatMap` and (very likely, by the same mechanism) `toResult`/`bind` are a GENUINELY DIFFERENT, still-open root cause: the direct-position box/unbox bridge never checks a function's own EXTENSION RECEIVER for `kotlin.Result`-ness, only its ordinary value parameters and return type (`KotlinToScala3Mapper.kt` line 1478's `erasedReceiver` computation never calls the Result-aware path `directBridgeReturn`/`directBridgeParamIndices` use). |

</phase_requirements>

## Summary

This phase's two requirements turned out to have almost entirely different, and largely ALREADY-SATISFIED,
root causes than the ROADMAP's own framing assumed -- both corrected by real, reverted, end-to-end
measurement in this session (never by reading code alone), in the same spirit as Phase 87's own
mid-research scope correction.

**RAISE-01's actual blocker was never `CONTEXT_RECEIVER_OR_RAISE` -- that refusal is dead code on every
real derivation path today.** Direct source read of `kettle-model`'s `KFunctionDecl.skippedParameterKinds`
(its own KDoc, verbatim): *"the extractor currently populates it for no kind, so `isOutOfScope` is reachable
only from a hand-built declaration."* Confirmed independently for BOTH real front ends this project ships:
`IrModuleExtractor.kt`'s own KDoc states the identical fact for the compile-from-source path (context
parameters are represented via `KFunctionDecl.contextParameters`, never routed into
`skippedParameterKinds`), and `MetadataMemberExtractor.kt` (the jar-only front end `ArrowConsumerProofTest`
itself uses to derive the real, already-published `arrow-core-jvm:2.2.3` jar) hard-codes
`skippedParameterKinds = emptyList()` unconditionally. A live, in-session re-run of
`ArrowConsumerProofTest`'s own front-end-health test, inspected via its full `mapperUnsupported` dump,
confirms this empirically: **zero** `CONTEXT_RECEIVER_OR_RAISE`/"unrepresentable context/Raise construct"
diagnostics anywhere in the real, current derivation of the whole `arrow-core-jvm` jar -- the 51-entry
`frontEndDiagnostics` list and the separate `mapperUnsupported` list contain only unrelated, already-known
causes (vararg-not-last, reified type parameters, generic value classes, annotation classes, delegation
members). `docs/FEATURE_PARITY.md`'s own "The `Raise` DSL surface... is unaddressed" Known-gap row, and the
ROADMAP's own "touches `KotlinToScala3Mapper.kt`'s `CONTEXT_RECEIVER_OR_RAISE`/`isOutOfScope`... gate" framing,
are both now measured STALE -- there is nothing left for either requirement to "narrow" at that gate; it
simply never fires.

**The REAL, previously-unmeasured blocker for RAISE-01's own SC1/SC2 was a Scala-3-call-site pitfall, not an
engine gap, and once avoided every measured shape executes correctly end-to-end.** Arrow's `ensure`,
`ensureNotNull`, and `withError` are genuine Kotlin EXTENSION functions on `Raise<Error>` (confirmed against
Arrow's own real source, `Raise.kt`: `public inline fun <Error> Raise<Error>.ensure(...)`-- no `context(...)`
clause at all, despite the ROADMAP's own phrase "context-parameter-based error handling"). `either`/`recover`
take a plain `kotlin.jvm.functions.Function1<Raise<Error>, A>` callback. Because `Raise<Error>` is declared
`interface Raise<in Error>` and `Function1` is declared `interface Function1<in P1, out R>`, kotlinc's real,
measured generic signature for `either`/`recover`/etc. is `Function1<? super Raise<? super Error>, ? extends
A>` -- a DOUBLY-NESTED contravariant/covariant wildcard, confirmed via `javap -v`'s own `Signature` attribute
on the real `arrow-core-jvm:2.2.3` jar (`<Error:Object;A:Object;>(Lkotlin/jvm/functions/Function1<-Larrow/core/raise/Raise<-TError;>;+TA;>;)...`).
Kettle's mapper faithfully reproduces this exact, real, measured descriptor -- this is NOT a Kettle bug. The
actual pitfall is purely on the SCALA CALLER's side: writing an explicitly-typed Scala lambda
(`(raise: Raise[String]) => ...`) and assigning/passing it where this doubly-wildcarded Java SAM type is
expected fails to SAM-convert in Scala 3.9.0 (`Found: Raise[String] => Int, Required:
Function1[? >: Raise[? >: String], ? <: Int]`); an UN-annotated lambda literal passed directly (letting
Scala's expected-type-driven SAM conversion do the work, exactly like any ordinary Java functional-interface
call) succeeds. This is a measured Scala-3-ergonomics rough edge worth documenting for a consumer, not an
engine defect to fix.

**Measured, this session, reverted after capture -- all via the real, unmodified
`arrow-core-jvm:2.2.3` jar, Kettle's own real derived facade (never the real Arrow jar's own classes
directly -- see the dedicated pitfall below), and a real JVM:**
```scala
// SC1 -- either/ensure, real JVM execution, zero engine changes
import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.ensure

def positive(n: Int): Either[String, Int] =
  arrow.core.raise.either(raise => {            // NO explicit param type -- see pitfall below
    raise.ensure(n >= 0, () => "negative: " + n) // dot-call: ensure is a real Scala 3 extension method
    n
  })
// positive(5).toString + "|" + positive(-5).toString == "Either.Right(5)|Either.Left(negative: -5)"
```
```scala
// SC2 -- recover, real JVM execution, zero engine changes
import arrow.core.raise.ensure
val recovered: Int = arrow.core.raise.recover[String, Int](   // explicit type args -- overload resolution needs the help
  raise => { raise.ensure(false, () => "boom"); 1 },
  e => -1,
)
// recovered == -1
```
```scala
// VALCLASS-12 (the ALREADY-WORKING half) -- RaiseKt.result / RaiseContextualKt.result
import arrow.core.raise.ResultRaise
val r  = arrow.core.raise.result[Int]((raise: ResultRaise) => 42)
val r2 = arrow.core.raise.context.result[Int]((raise: ResultRaise) => 99)
// r.getClass.getName  == "kotlin.Result", r.toString  == "Success(42)"
// r2.getClass.getName == "kotlin.Result", r2.toString == "Success(99)"
```

**Critical measurement-methodology pitfall this session hit and corrected mid-stream (load-bearing for any
future re-measurement of this surface):** Kettle's derived jar contains BOTH the real, original, unmodified
`arrow/core/raise/RaiseKt.class` (the genuine kotlinc-compiled multifile-class facade, byte-identical to the
one Maven Central publishes) AND Kettle's own NEW, separate TASTY-backed facade object
(`arrow/core/raise/RaiseKt$package$.class`, Scala's own synthetic name for a package's top-level `def`s). A
Scala 3 consumer that writes `import arrow.core.raise.RaiseKt` then `RaiseKt.result(...)` resolves to the
REAL class (ordinary Java/Kotlin static-member interop -- any class with public static methods is directly
usable this way from Scala, with zero TASTY involvement), NOT Kettle's facade -- calling the REAL,
un-Result-boxed host method DIRECTLY, bypassing Kettle's own derivation entirely. This was measured directly
in this session: `RaiseKt.result[Int]((raise: ResultRaise) => 42)` returned a raw, un-boxed
`java.lang.Integer:42` (proving the REAL class's method, not Kettle's bridge, executed), while the
UNQUALIFIED package-member form `arrow.core.raise.result[Int](...)` (exactly mirroring the pre-existing
`ArrowConsumerProofTest`'s own `context-parameter raise` test's calling convention) returned a genuine,
correctly-boxed `kotlin.Result` instance. **Any acceptance fixture or manual re-measurement for this phase
MUST use the unqualified package-member call form (or an explicit import of the specific function, never an
import of a bare `XxxKt` class name) to actually exercise Kettle's own derivation** -- the qualified
`XxxKt.member(...)` form is a false positive that proves nothing about Kettle and this session's own first
two attempts at the `either`/`recover` probes fell into exactly this trap before being caught and corrected
(confirmed because `either`/`ensure`/`recover` have no Result-boxing distinction to reveal the mistake by
value, only `result` does -- re-running the `either`/`recover` probes with the corrected unqualified form
confirmed identical, still-correct results, so this methodology fix does not change the SC1/SC2 verdict, only
the VALCLASS-12 one).

**VALCLASS-12's real residual: an extension-RECEIVER-position gap in the direct-position box/unbox bridge,
confirmed by source read, genuinely distinct from `RaiseKt.result`'s (already-working) shape.**
`KotlinToScala3Mapper.kt` line 1583's `directBridgeReturn`/line 1584's `directBridgeParamIndices` (the whole
mechanism VALCLASS-05/62.2 shipped) check ONLY `returnType` and `valueParameters` for `kotlin.Result`-ness --
never `extensionReceiver` (line 1478's `erasedReceiver` computation calls only
`Scala3TypeMapping.tableStakesValueClassUnderlying`, which the file's own comment says is "always... null"
for `Result`, and the fallback `Scala3TypeMapping.unrepresentableReason` check does not catch it either, so
the receiver passes through un-erased as `Result[A]`). Real `arrow-core-jvm:2.2.3`'s `ResultKt.flatMap`
(`fun <A, B> Result<A>.flatMap(transform: (A) -> Result<B>): Result<B>`) is exactly this shape -- a
`Result<A>` EXTENSION RECEIVER, confirmed via `javap` to erase its receiver (and return) to bare `Object` on
the real host (`flatMap(Ljava/lang/Object;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;`), while
Kettle's own expected descriptor (from the measured skip entry) still carries `Lkotlin/Result;` at the
receiver position -- a mismatch this session traced to the missing receiver check, not merely re-observed
from the skip-list text. `RaiseContextualKt.bind` (`ResultRaise`'s own `fun <A> Result<A>.bind(): A` member,
re-exposed as a package-level, context-parameter-shaped sibling in `arrow.core.raise.context`) has the
IDENTICAL `Result<A>`-as-receiver shape, and its own measured skip entry's 22-overload "declares under
'bind'" dump is consistent with the SAME root cause (none of those 22 real overloads has
`Lkotlin/Result;` anywhere in their parameter list -- `bind(ResultRaise, Object): Object` is the real shape
Kettle should be matching against, not `bind(ResultRaise, Result): Object`) -- MEDIUM confidence this is the
whole story for `bind` (not independently re-derived byte-for-byte against all 22 overloads this session;
the ROADMAP's own "overload-set ambiguity" framing may be a secondary symptom on top of the same primary
cause, needing one more measurement pass once the receiver fix is prototyped). `toResult`'s four overloads
(all declared with an `Effect<Error,A>`/`EagerEffect<Error,A>` extension receiver -- themselves Arrow type
aliases wrapping a Kotlin suspend/eager functional shape, per real Arrow source read) are LOWER confidence
still: plausibly the same receiver-erasure root cause, but TWO of the four are `suspend`, and one of the
measured skip entries ("`RaiseKt.toResult()Ljava/lang/Object;, but that host declares no such member`")
shows a ZERO-ARGUMENT expected descriptor that does not obviously follow from the receiver-erasure
hypothesis alone -- this needs its OWN fresh measurement during planning, not an assumption that fixing the
receiver check alone resolves it.

**Primary recommendation:** (1) For RAISE-01: ship ZERO engine changes. Add a real, end-to-end acceptance
test (mirroring this session's `either`/`ensure`/`recover` probes, using the unqualified package-call form)
proving SC1/SC2 on a real JVM; correct `docs/FEATURE_PARITY.md`'s stale "Raise DSL surface... unaddressed"
row and the ROADMAP's own "touches... `CONTEXT_RECEIVER_OR_RAISE`" framing; SC3's "no longer fires" success
criterion is already true today and should be pinned by a regression test (e.g. asserting
`mapperUnsupported`/`skippedParameterKinds` never contains this construct for any Raise-DSL-shaped fixture),
not "fixed." (2) For VALCLASS-12: narrow the mapper's receiver-Result check to mirror the existing
return/parameter one (extend `directBridgeParamIndices`-equivalent coverage to `extensionReceiver`, and
extend `DirectBoxBridgeRuntimeBacking`'s body-emission to `unbox-impl` the receiver slot when it is
Result-bridged, the SAME way it already does for an ordinary bridged parameter) -- this is the genuinely
open, real engine fix this phase needs, scoped to `ResultKt.flatMap`-shaped extension functions, with
`bind`/`toResult` re-measured against the SAME fix before assuming it resolves them too. Remove `RaiseKt
.result`/`RaiseContextualKt.result` from the "still broken" framing entirely (already fixed, zero new code).

## Standard Stack

Not applicable in the usual sense -- an internal engine fix plus Scala-call-site ergonomics documentation,
not new third-party dependency selection.

**Version verification (pinned, already in `gradle.properties`, re-confirmed this session):**
- `kettleKotlinVersion=2.4.20` -- real kotlinc used for all ground-truth measurement.
- `kettleScalaLtsVersion=kettleScalaLatestVersion=3.9.0` -- single Scala leg. Do not reintroduce
  `-PscalaTestVersion` anywhere in plans or gates.
- `io.arrow-kt:arrow-core:2.2.3` (resolves to `arrow-core-jvm:2.2.3`) -- already wired into
  `ArrowConsumerProofTest`/`kettle-testkit`'s `arrowCoreProbe`/`arrowGlueFixtureImplementation`
  configurations. No new dependency needed.

## Architecture Patterns

### The three things this phase's own ROADMAP conflated, now measured apart

```
CONTEXT_RECEIVER_OR_RAISE / isOutOfScope gate      <- DEAD CODE on every real path (measured, confirmed by
  (KotlinToScala3Mapper.kt line 1426)                  source read of BOTH front ends + a live zero-hit
                                                        derivation of the whole real arrow-core-jvm jar)
         |
         v  NOTHING flows through here for Raise-DSL functions -- skippedParameterKinds is always emptyList()

Raise-DSL callable surface (either/ensure/recover/ <- ALREADY WORKS end-to-end (measured, real JVM), modulo
  withError/ensureNotNull/...)                         a Scala-3-call-site SAM-conversion pitfall this
                                                        session documents (not an engine defect)

kotlin.Result DIRECT-POSITION bridge               <- SPLIT: works for a plain Function1-param/Result-return
  (directBridgeReturn/directBridgeParamIndices,         shape (RaiseKt.result/RaiseContextualKt.result,
   KotlinToScala3Mapper.kt lines 1583-1591)             measured working); missing EXTENSION-RECEIVER
                                                        coverage (ResultKt.flatMap, confirmed by source read;
                                                        RaiseContextualKt.bind/toResult, same shape by
                                                        analogy, not yet independently re-measured)
```

### Pattern: Scala 3's SAM conversion needs an un-annotated lambda literal for a doubly-wildcarded Java/Kotlin functional-interface parameter

**What:** Kotlin's declaration-site variance (`interface Function1<in P1, out R>`, `interface Raise<in
Error>`) makes kotlinc insert JVM-generic-signature wildcards at EVERY use site (`Function1<? super
Raise<? super Error>, ? extends A>`), real and measured, not Kettle-specific. Scala 3.9.0's SAM-conversion
machinery resolves a bare, un-annotated lambda literal against such a type correctly, but FAILS to convert
an explicitly-parameter-typed lambda (`(raise: Raise[String]) => ...`) the same way -- the latter is first
assigned Scala's OWN native `Function1` type, then rejected as a type mismatch against the Java SAM type.
**When to use:** any Scala 3 call site invoking a Kotlin function whose parameter is itself a generic,
declaration-site-variant functional type (common across Arrow's whole `Raise`-builder family:
`either`/`option`/`ior`/`nullable`/`recover`/`catch`/...).
**Example (measured, this session):**
```scala
// FAILS to compile (E007 Type Mismatch): explicit param type forces native Scala Function1 first
RaiseKt.either((raise: Raise[String]) => { raise.ensure(n >= 0, () => "x"); n })

// COMPILES AND EXECUTES CORRECTLY: un-annotated lambda, SAM conversion driven by the expected type
arrow.core.raise.either(raise => { raise.ensure(n >= 0, () => "x"); n })
```
**Recommendation:** document this as consumer-facing guidance (a `docs/` note or `USAGE.md` callout), not an
engine change -- Kettle's own derived descriptor is a byte-for-byte faithful reproduction of kotlinc's real,
measured generic signature.

### Pattern: overload resolution across a multi-arity Kotlin function family sometimes needs an explicit type argument from Scala

**What:** `recover`'s real Arrow surface has at least 7 overloads across `RaiseKt__RaiseKt`/
`RaiseKt__ErrorHandlersKt` (sync 2-arg, sync 3-arg with a `Throwable` handler, suspend variants, a
`Function1`-returning curried variant...). Without an explicit `[Error, A]` type argument, Scala 3's
overload resolution picked an unintended candidate in this session's own second probe attempt, producing a
confusing "`Error` resolved to `Object`" cascading failure on the SECOND lambda argument.
**When to use:** any Arrow `Raise`-builder call from Scala where the function name is overloaded across
sync/suspend/curried variants.
**Recommendation:** supply explicit type arguments (`RaiseKt.recover[String, Int](...)` /
`arrow.core.raise.recover[String, Int](...)`) as a matter of course for this whole function family, both in
any shipped acceptance fixture and in consumer-facing documentation.

### Anti-Patterns to Avoid

- **Importing a bare `XxxKt` class name and calling `XxxKt.member(...)` to "test Kettle's derivation."** This
  silently resolves to the REAL, ORIGINAL Kotlin-compiled class (ordinary Java/Kotlin static-member interop),
  bypassing Kettle's own derived facade entirely -- a false-positive measurement trap this session fell into
  and corrected (see Summary). Always use the unqualified package-member form
  (`arrow.core.raise.either(...)`) or an explicit `import arrow.core.raise.{either, ensure, ...}`, mirroring
  the ALREADY-SHIPPED `ArrowConsumerProofTest`'s own context-parameter `raise` test's calling convention
  exactly.
- **Assuming `CONTEXT_RECEIVER_OR_RAISE` needs narrowing, splitting, or any code change at all.** It is
  provably unreachable from either real front end today; a plan task that proposes editing the gate itself,
  or its `isOutOfScope`/`skippedParameterKinds` wiring, is solving a problem that does not exist in the
  current tree. The ROADMAP's own "touches... this gate" framing was written before this measurement and
  should be corrected, not implemented.
- **Assuming VALCLASS-12 is one bug.** `RaiseKt.result`/`RaiseContextualKt.result` need NOTHING; conflating
  them with `flatMap`/`toResult`/`bind` into a single "fix the Result skip list" task risks either (a)
  wasting effort "fixing" something already working, or (b) a fix narrowly scoped to the `result` shape that
  never touches the genuinely broken receiver-position shape at all.
- **Treating the full 8-entry skip-list marker set in `ArrowConsumerProofTest.kt`'s own
  `UNRELATED_RAISE_DSL_SKIP_MARKERS` as one problem needing one test change.** `ResultKt.flatMap` (2
  entries), `RaiseKt.result`/`toResult` (4 entries), `RaiseContextualKt.result` (1 entry), and
  `RaiseContextualKt.bind` (1 entry) are at minimum TWO, and plausibly THREE, distinct root causes -- update
  this list entry-by-entry as each is actually re-measured fixed, not as a single block.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Proving a real Scala 3 consumer can call Arrow's Raise DSL end-to-end | A new test harness | `ArrowConsumerProofTest.kt`'s existing `derived(tmp)` helper (+ `kettleRuntimeJar` extra classpath entry, already wired for the sibling `raise` test) | Already derives both the real Arrow jar and the glue fixture, already proven to surface exactly this surface's skip/diagnostic set; this session reused it directly for every probe |
| Verifying the real, measured JVM generic signature for a Kotlin declaration-site-variant generic function | Reasoning from Kotlin source alone | `javap -v`'s `Signature` attribute on the real, already-resolved `arrow-core-jvm:2.2.3` jar in `~/.gradle/caches` | Kotlin's declaration-site variance (`in`/`out`) is invisible from a bare `javap -p` descriptor dump -- only the `Signature` attribute shows the real wildcard-bearing generic signature a Scala caller's type-checker actually sees |
| Determining whether a Kotlin function is a context parameter or an extension-receiver function | Guessing from bytecode (both erase identically to a leading parameter) | Arrow's own real Kotlin source (`raw.githubusercontent.com/arrow-kt/arrow/2.2.3/...`) | Bytecode genuinely cannot distinguish the two; this session's initial assumption (that `ensure`/`either` used context parameters, per the ROADMAP's own wording) was WRONG and only caught by reading the real source directly |

**Key insight:** this phase needs dramatically less new runtime-backing machinery than its own ROADMAP
wording implied. RAISE-01 needs zero engine code. VALCLASS-12 needs one narrowly-scoped mapper extension
(receiver-position Result-erasure check) plus the matching bridge-body unbox-impl step for the receiver slot
-- both small, bounded additions to ALREADY-EXISTING mechanisms (`directBridgeParamIndices`,
`DirectBoxBridgeRuntimeBacking.emitBody`'s parameter-loading loop), not new mechanisms.

## Common Pitfalls

### Pitfall 1: Trusting the ROADMAP's own "touches `CONTEXT_RECEIVER_OR_RAISE`" framing as ground truth
**What goes wrong:** Planning a fix to a refusal gate that cannot fire on any real input today.
**Why it happens:** The gate's own enum constant name (`CONTEXT_RECEIVER_OR_RAISE`) and its KDoc ("the
`Raise` DSL surface") sound exactly like what RAISE-01 describes, and `docs/FEATURE_PARITY.md` repeats the
same framing -- but `KFunctionDecl.skippedParameterKinds`'s own KDoc, read one file over, already says
plainly that nothing populates it.
**How to avoid:** Treat every inherited claim (ROADMAP wording, `FEATURE_PARITY.md` prose) as a hypothesis to
re-verify against the CURRENT tree and a real measurement, exactly as `kettle-finding-triage` prescribes --
this session did, and found the hypothesis false.
**Warning signs:** A plan task that edits `KotlinToScala3Mapper.kt`'s `isOutOfScope` branch, or
`IrModuleExtractor.kt`/`MetadataMemberExtractor.kt`'s `skippedParameterKinds` population, for this
requirement.

### Pitfall 2: Measuring "does Kettle's derivation work" by calling a bare `XxxKt.member(...)` from Scala
**What goes wrong:** Silently exercises the REAL, unmodified Kotlin class via ordinary Java/Kotlin interop,
never Kettle's own derived TASTY facade -- a false positive (or, for `RaiseKt.result`, a false NEGATIVE: the
real class's raw method returns an un-boxed value, which looks like a bug in Kettle when it is simply the
wrong method being called).
**Why it happens:** Kettle's derived jar deliberately keeps the original, real classes alongside its new
synthetic facade (needed for every OTHER real member on that class the facade doesn't touch) -- both are
on the classpath simultaneously and Scala's own Java-interop static-member resolution finds the real class
first when given a bare class-name import.
**How to avoid:** Always call through the unqualified package-member form, mirroring the ALREADY-SHIPPED
`context-parameter raise` test's own calling convention (`arrow.core.raise.context.raise(using r)(...)`), or
a specific named import of the function itself, never a bare `import arrow.core.raise.RaiseKt`.
**Warning signs:** Any new acceptance fixture or manual probe for this phase that imports a name ending in
`Kt` and calls a member on it with dot-syntax.

### Pitfall 3: Assuming a function is Kotlin-context-parameter-based because the ROADMAP calls the surface "context-parameter-based error handling"
**What goes wrong:** Assuming `ensure`/`either`/`recover` need Kettle's `contextParameters` mechanism, or
that their Scala call shape is `fn(using raise)(...)` like the SEPARATE, ALREADY-WORKING
`arrow.core.raise.context.raise` test.
**Why it happens:** Arrow's OWN package naming (`arrow.core.raise.context`) and the ROADMAP's prose both use
"context" language, but `ensure`/`ensureNotNull`/`withError` are real, plain Kotlin EXTENSION functions on
`Raise<Error>` (confirmed against Arrow's real source) -- dot-call syntax, not a `using` clause.
**How to avoid:** Read the real Arrow source for the SPECIFIC function in question before assuming its
Scala call shape; do not generalize from the one, already-shipped, GENUINELY-context-parameter-based `raise`
test to the rest of the DSL.
**Warning signs:** A probe or fixture that tries `raise.ensure(...)` written as `ensure(using raise)(...)`.

### Pitfall 4: Assuming `toResult`/`bind`'s fix is "the same one-line change as `flatMap`" without re-measuring
**What goes wrong:** Shipping a receiver-Result-erasure fix scoped only to the simple, non-suspend,
non-overloaded shape `flatMap` demonstrates, then discovering `toResult`'s suspend variants or `bind`'s
22-overload collision need something more.
**Why it happens:** The shapes LOOK structurally identical (`Result<A>` as an extension receiver) from the
skip-list text alone, but this session did not independently re-derive `toResult`'s own real generic
signature or `bind`'s full real overload-resolution behavior against a prototyped fix.
**How to avoid:** Treat `flatMap` as the one HIGH-confidence, fully-measured target for this phase's mapper
fix; re-measure `toResult`/`bind` against the real jar fresh, with the fix applied, before claiming they are
also closed.
**Warning signs:** A plan or summary that lists `toResult`/`bind` as "fixed" without its own dedicated
real-jar re-measurement.

## Code Examples

### Where RAISE-01's named blocker is proven unreachable (current tree, direct read)
```kotlin
// kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt, line ~167 (KFunctionDecl KDoc)
// "... [skippedParameterKinds] is the general escape hatch for any parameter kind Kettle cannot yet
// represent; the extractor currently populates it for no kind, so [isOutOfScope] is reachable only from a
// hand-built declaration."

// kettle-compiler-plugin/.../IrModuleExtractor.kt, line ~89 (class KDoc)
// "... As a result `skippedParameterKinds` is populated for no kind the extractor actually produces -- it
// remains a general escape hatch, reachable in practice only from a hand-built KFunctionDecl."

// kettle-metadata-frontend/.../MetadataMemberExtractor.kt, line 116 (the real jar-only front end)
skippedParameterKinds = emptyList(),
```

### The measured, real generic signature Kettle faithfully reproduces (javap -v on the real jar, this session)
```
public static final <Error, A> A recover(kotlin.jvm.functions.Function1<? super arrow.core.raise.Raise<? super Error>, ? extends A>, kotlin.jvm.functions.Function1<? super Error, ? extends A>);
  Signature: <Error:Ljava/lang/Object;A:Ljava/lang/Object;>(Lkotlin/jvm/functions/Function1<-Larrow/core/raise/Raise<-TError;>;+TA;>;Lkotlin/jvm/functions/Function1<-TError;+TA;>;)TA;
```

### The real `Raise<Error>` extension functions (real Arrow 2.2.3 source, `Raise.kt`)
```kotlin
public inline fun <Error> Raise<Error>.ensure(condition: Boolean, raise: () -> Error) { ... }
public inline fun <Error, B : Any> Raise<Error>.ensureNotNull(value: B?, raise: () -> Error): B { ... }
public inline fun <Error, OtherError, A> Raise<Error>.withError(
    transform: (OtherError) -> Error,
    block: Raise<OtherError>.() -> A,
): A { ... }
```

### The mapper's missing receiver-position check (current tree, the real gap this phase needs to close)
```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt, lines 1576-1591
// A DIRECT, non-nullable kotlin.Result<T> reference ... Scoped to concrete members only
val directBridgeReturn = !isAbstract && returnType.dottedName == "kotlin.Result" && !returnType.isNullable
val directBridgeParamIndices = if (isAbstract) {
    emptySet()
} else {
    valueParameters.withIndex()
        .filter { (_, vp) -> vp.type.dottedName == "kotlin.Result" && !vp.type.isNullable }
        .map { it.index }
        .toSet()
}
// extensionReceiver is NEVER consulted here -- confirmed by direct read of line 1478's erasedReceiver,
// which only calls Scala3TypeMapping.tableStakesValueClassUnderlying (always null for kotlin.Result per
// this file's own comment at line 1580-1581).
```

### Real `ResultKt.flatMap`'s measured host shape -- the receiver IS erased by kotlinc, just not by Kettle
```
// javap -p, real arrow-core-jvm:2.2.3 jar, this session
public static final <A, B> java.lang.Object flatMap(java.lang.Object, kotlin.jvm.functions.Function1<? super A, ? extends kotlin.Result<? extends B>>);
```
(Kettle's own expected descriptor, from the measured skip entry, keeps `Lkotlin/Result;` at parameter
position 0 -- the receiver -- instead of the real host's `Ljava/lang/Object;`.)

### Measured, passing probes (this session, reverted after capture -- see Summary for full context)
```scala
// SC1/SC2 -- see Summary for the full fixtures and results.
// VALCLASS-12 (already-working half) -- see Summary.
```

## State of the Art

| Old Belief (ROADMAP/docs, pre-this-session) | Measured Reality (this session) | Impact |
|--------------|------------------|--------|
| RAISE-01 blocked by `CONTEXT_RECEIVER_OR_RAISE`/`isOutOfScope` | That gate never fires on any real input; the real (now-closed) gap was a Scala-3 SAM-conversion call-site pitfall, already avoidable with zero engine changes | SC1/SC2 need only a new acceptance test + corrected docs, not an engine fix |
| VALCLASS-12 is "the `kotlin.Result`-direct-position skip," one thing | At least two distinct root causes: an already-fixed-in-effect shape (`result`, no receiver) and a genuinely open extension-receiver-erasure gap (`flatMap`, likely `bind`/`toResult`) | Scope the mapper fix to the receiver-erasure shape only; stop describing `result` as broken |
| `ensure`/`either`/`recover` use Kotlin context parameters ("context-parameter-based error handling") | `ensure`/`ensureNotNull`/`withError` are real Kotlin extension functions on `Raise<Error>`; `either`/`recover`/etc. take a plain `Function1<Raise<Error>, A>` callback -- no context parameter anywhere in this specific function family | Scala call shape is dot-syntax / plain application, not a `using` clause; documentation/fixtures should reflect this |

**Deprecated/outdated:** `docs/FEATURE_PARITY.md`'s "The `Raise` DSL surface... `Raise`'s own DSL usage... is
unaddressed" row (references `CONTEXT_RECEIVER_OR_RAISE`, now measured dead); the adjacent "Arrow's
`Raise`-DSL `kotlin.Result`-direct-position call sites... still in the derivation skip list" row needs
splitting into "already working" (`result`) and "genuinely open" (`flatMap`/`bind`/`toResult`) halves rather
than being removed or kept wholesale.

## Open Questions

1. **Does the receiver-erasure fix (scoped to `flatMap`'s shape) also resolve `RaiseContextualKt.bind`'s
   22-overload collision, or does `bind` need a SECOND fix on top?**
   - What we know: `bind`'s shape (`Result<A>` extension receiver) is structurally identical to `flatMap`'s;
     none of the 22 real overloads Kettle's own skip entry shows has `Lkotlin/Result;` anywhere, consistent
     with the SAME root cause.
   - What's unclear: whether, once the receiver IS correctly erased, Kettle's own overload-matching logic
     picks the right ONE of several real `bind`/`bindAll*`-family overloads unambiguously, or whether a
     SEPARATE disambiguation fix (distinct from the erasure fix) is also needed.
   - Recommendation: prototype the receiver-erasure fix for `flatMap` first (narrowest, most confident
     target), then re-measure `bind` against the SAME fix fresh before scoping any additional work.

2. **What exactly causes `toResult`'s zero-argument "no such member" skip entry
   (`RaiseKt.toResult()Ljava/lang/Object;, but that host declares no such member`)?**
   - What we know: `toResult` has 4 real overloads, all with an `Effect<Error,A>`/`EagerEffect<Error,A>`
     extension receiver (themselves Arrow type aliases over a Kotlin functional/suspend shape); two of the
     four are `suspend`. A ZERO-ARG expected descriptor does not obviously follow from "the receiver alone
     needs erasing" -- something about how Kettle computes `toResult`'s OWN arity for this shape is
     independently wrong.
   - What's unclear: whether this is the SAME receiver-erasure root cause compounded with a suspend-arity
     interaction, or a third, independent bug.
   - Recommendation: dedicate explicit measurement time during planning to `toResult` specifically -- do not
     fold it into the `flatMap` fix's own acceptance criteria without a fresh, independent real-jar
     re-measurement.

3. **Should this phase add a standing consumer-facing documentation note about the SAM-conversion pitfall
   (Pattern 1 above), and if so, where?**
   - What we know: this is a genuine Scala-3-ergonomics rough edge a real consumer of ANY Kotlin
     declaration-site-variant generic function (not just Arrow's `Raise` family) will hit; it is not fixable
     inside Kettle itself (the descriptor Kettle emits is the correct, real one).
   - What's unclear: whether `docs/FEATURE_PARITY.md`, `USAGE.md`, or a dedicated new doc section is the
     right home, and whether this is in scope for THIS phase or a documentation-only follow-up.
   - Recommendation: at minimum, capture it in the acceptance fixture's own KDoc (mirroring how
     `ArrowConsumerProofTest.kt`'s existing tests document their own call-shape reasoning); let the planner
     decide whether a `docs/` change is warranted.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle's `test` task per module |
| Config file | none per-module beyond Gradle's own JUnit Platform wiring |
| Quick run command | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.*Result*" --tests "dev.kettle.mapper.ContextParameterMappingTest"` (mapper-level, sub-second) |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |

### Phase Requirements -> Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| RAISE-01 (SC1) | A real Scala 3 consumer calls Arrow's `either`/`ensure` against real published Arrow and executes correctly on a real JVM | acceptance (real kotlinc -> real Kettle -> real scalac -> real JVM) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ harness exists; ❌ Wave 0 needs a new, PERMANENT test method (this session's probe was reverted) using the unqualified package-call form, mirroring the measured fixture in Summary |
| RAISE-01 (SC2) | A real Scala 3 consumer calls `recover` and observes the correct recovered value on a real JVM | acceptance | same file/class | ❌ Wave 0 -- same as above, new permanent test method |
| RAISE-01 (SC3) | `CONTEXT_RECEIVER_OR_RAISE` no longer fires for the targeted parameter kinds | regression | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` (re-run the existing front-end-health test, assert `mapperUnsupported`/diagnostics contain zero `CONTEXT_RECEIVER_OR_RAISE`/"unrepresentable context/Raise" entries) | ✅ harness exists; ❌ Wave 0 needs an explicit assertion added (today the test prints but does not assert on this specific absence) |
| VALCLASS-12 (already-working half) | `RaiseKt.result`/`RaiseContextualKt.result` execute correctly, returning a genuine boxed `kotlin.Result`, through Kettle's own derived facade | acceptance | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ❌ Wave 0 -- new permanent test method(s), using the unqualified package-call form; also update `UNRELATED_RAISE_DSL_SKIP_MARKERS`/the "unrelated Raise DSL skips" test to drop these as unrelated-but-expected (mirroring `ordinaryResultOk`'s own `assertOnlyExpectedSkips` pattern) rather than silently leaving them in the "still broken" framing |
| VALCLASS-12 (open half -- `flatMap`) | `KotlinToScala3Mapper`'s direct-position bridge erases a `kotlin.Result` EXTENSION RECEIVER, not just a value parameter/return | unit | New test in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` (name TBD during planning; mirror the existing return/parameter cases for this mechanism) | ❌ Wave 0 -- new mapper-level unit test needed, no existing test exercises receiver-position Result erasure |
| VALCLASS-12 (open half -- `flatMap`, real-jar) | Real `arrow-core-jvm:2.2.3`'s `ResultKt.flatMap` is re-measured no longer in the derivation skip list, with a real Scala 3 consumer call executing correctly | acceptance | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ❌ Wave 0 -- new permanent test method |
| VALCLASS-12 (`bind`/`toResult`) | Root cause confirmed/fixed or explicitly deferred with a recorded reason | TBD -- depends on Open Questions 1-2's resolution during planning | TBD | ❌ Wave 0 -- needs its own fresh measurement pass before a test can be written |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.*Result*"` (fast unit tier)
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --continue`
- **Phase gate:** `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` plus the full single-leg build (`./gradlew build --continue`), reproduced fresh in a disposable worktree against this phase's own pre-phase base commit, per `kettle-gsd-phase-workflow`'s closing-gate discipline.

### Wave 0 Gaps
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` -- new permanent
  test methods for SC1 (`either`/`ensure`), SC2 (`recover`), and VALCLASS-12's already-working half
  (`RaiseKt.result`/`RaiseContextualKt.result`), all using the unqualified package-call form (Pitfall 2) and
  the un-annotated-lambda-literal call shape (Pattern 1); `kettleRuntimeJar` must be added to
  `extraRuntimeJars` for every one of these (needed to resolve the shared multifile-facade suspend sibling,
  exactly as the existing context-parameter `raise` test already does).
- [ ] An explicit assertion (not just a `println`) in the front-end-health test that zero
  `CONTEXT_RECEIVER_OR_RAISE`/"unrepresentable context/Raise" diagnostics appear anywhere in
  `mapperUnsupported`/`frontEndDiagnostics` for the real `arrow-core-jvm` derivation (SC3).
- [ ] `UNRELATED_RAISE_DSL_SKIP_MARKERS`/the "unrelated Raise DSL skips are still present" test needs
  splitting: drop `RaiseKt.result`/`RaiseContextualKt.result`'s two markers (now fixed in effect, zero new
  code) into the ALREADY-EXPECTED-skip category (mirroring `ResultValueClassRuntimeRoundTripTest`'s own
  `assertOnlyExpectedSkips` pattern), keep `flatMap`/`toResult`/`bind`'s markers as genuinely still-open
  until their own fix lands.
- [ ] A new mapper-level unit test pinning the receiver-position Result-erasure gap (`flatMap`'s shape) --
  no existing test in `kettle-mapper/src/test` exercises this; confirm exact file/class name during planning.
- [ ] A new mapper-level fix extending `directBridgeParamIndices`-equivalent coverage to `extensionReceiver`,
  plus the matching `DirectBoxBridgeRuntimeBacking.emitBody` change to `unbox-impl` the receiver slot when
  bridged (mirroring the existing ordinary-parameter unbox step exactly).
- [ ] A dedicated, fresh real-jar measurement of `toResult` and `RaiseContextualKt.bind` AFTER the receiver
  fix is prototyped (Open Questions 1-2) -- do not assume either is resolved without re-measuring.
- [ ] `docs/FEATURE_PARITY.md`'s "Raise DSL surface... unaddressed" row and the adjacent `kotlin.Result`
  direct-position row both need correcting/splitting once this phase's fixes land and are re-measured.

## Sources

### Primary (HIGH confidence -- direct measurement/source-read this session)
- Direct read of `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`
  (`KFunctionDecl.skippedParameterKinds`/`isOutOfScope` KDoc), `kettle-compiler-plugin/src/main/kotlin/
  dev/kettle/plugin/ir/IrModuleExtractor.kt` (class KDoc, lines 86-94), `kettle-metadata-frontend/
  src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` (line 116) -- confirming
  `CONTEXT_RECEIVER_OR_RAISE`/`isOutOfScope` is unreachable from either real front end.
- Direct read of `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (`isOutOfScope`
  refusal, lines 1420-1432; `directBridgeReturn`/`directBridgeParamIndices`, lines 1576-1591;
  `erasedReceiver`/`receiverParam`, lines 1472-1503) and `kettle-tasty-emitter/src/main/kotlin/
  dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (`buildDirectBoxBridge`, lines 1726-1767;
  `directBoxBridges` builder, lines 1472-1502) and `DirectBoxBridgeRuntimeBacking.kt` (`emitBody`,
  lines 210-298) -- the exact mechanism and its missing-receiver gap.
- Live, in-session measurement via `./gradlew :kettle-testkit:test --tests
  "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` (both the existing, unmodified suite AND temporary,
  reverted probe test methods added to the same file) -- captured from
  `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.ArrowConsumerProofTest.xml`'s
  `system-out`/`failure` content across multiple runs: (a) the real, current 8-entry skip list and the
  51-entry front-end-diagnostics/`mapperUnsupported` list (zero `CONTEXT_RECEIVER_OR_RAISE` hits); (b)
  `arrow.core.raise.either`/`ensure` executing correctly (`Either.Right(5)|Either.Left(negative: -5)`); (c)
  `arrow.core.raise.recover[String, Int]` executing correctly (`-1`); (d) the `RaiseKt.result(...)` vs
  `arrow.core.raise.result(...)` qualified-vs-unqualified divergence (`java.lang.Integer:42` vs
  `kotlin.Result:Success(42)`); (e) `arrow.core.raise.context.result[Int](...)` executing correctly
  (`kotlin.Result:Success(99)`); (f) a direct `javap -p -c -s` dump of the real, derived
  `arrow/core/raise/RaiseKt$package$.class` confirming its `result`/`toResult` methods' own `box-impl`
  bytecode shape.
- Direct `javap -v`/`javap -p -s` inspection of the real, pinned `arrow-core-jvm-2.2.3.jar`
  (`~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/arrow-core-jvm/2.2.3/...`) this session --
  `Raise.class`, `RaiseKt.class`, `RaiseKt__RaiseKt.class`, `RaiseKt__BuildersKt.class`,
  `RaiseKt__ErrorHandlersKt.class`, `RaiseKt__FoldKt.class`, `RaiseKt__EffectKt.class`,
  `RaiseContextualKt*.class`, `ResultKt.class` -- every real descriptor and generic `Signature` cited in
  this document.
- A dedicated, isolated-fixture measurement via `KettleCompilation.compile(...)` (this project's own
  kctfork-based real-kotlinc harness), confirming real kotlinc 2.4.20 erases a GENERIC `Result<A>` return
  (`fun <A> genericResult(block: () -> A): Result<A>`) to bare `java.lang.Object`, same as the concrete case
  -- ruling out "generic vs. concrete" as VALCLASS-12's root cause before the receiver-position hypothesis
  was found and confirmed (scratch test file `ScratchGenericResultProbeTest.kt`, created and deleted this
  session).
- Arrow's own real source, `raw.githubusercontent.com/arrow-kt/arrow` at tag `2.2.3`
  (`arrow-libs/core/arrow-core/src/commonMain/kotlin/arrow/core/raise/{Raise,Builders,Mappers}.kt`) --
  the exact extension-function/context-parameter shape of `ensure`/`ensureNotNull`/`withError`/`merge`,
  `result`, `toResult` (all 4 overloads), and `ResultRaise.bind`.
- `.planning/phases/86-nothing-to-void-erasure/86-RESEARCH.md` and `87-RESEARCH.md` (read in full) --
  precedent for this document's structure, and confirmation that Phase 86's own shipped fix (the
  `KOTLINC_HOST_ALIASES`/`REFERENCE_ALIASES` split, re-read directly in the current
  `JvmDescriptors.kt`/`JvmErasure.kt`) is unrelated to and does not overlap with this phase's own findings.
- `.planning/ROADMAP.md` (Phase 88 section, including the Phase-86 load-bearing note),
  `.planning/REQUIREMENTS.md` (RAISE-01/VALCLASS-12 entries), `docs/FEATURE_PARITY.md` (the Raise-DSL and
  `kotlin.Result` Known-gap rows) -- read in full for the ROADMAP's own framing, now measured partly stale.

### Secondary (MEDIUM confidence)
- `RaiseContextualKt.bind`'s 22-overload collision being the SAME root cause as `flatMap`'s receiver-erasure
  gap -- inferred from the measured skip entry's own overload dump (none of the 22 real overloads carries
  `Lkotlin/Result;`) plus Arrow's real source confirming `ResultRaise.bind`'s identical `Result<A>`-receiver
  shape, but not independently re-derived against a prototyped fix this session.
- `toResult`'s 4 overloads sharing the same root cause -- inferred by structural analogy to `flatMap`
  (`Effect`/`EagerEffect` extension receiver), not independently re-measured; the zero-argument "no such
  member" skip entry is explicitly flagged as not-yet-explained (Open Question 2).

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- RAISE-01 root-cause/scoping (dead gate, real SC1/SC2 blocker, resolution): HIGH -- every claim backed by a
  real, reverted, end-to-end measurement this session, not inferred from reading code alone.
- VALCLASS-12 `result`/`RaiseContextualKt.result` (already-working half): HIGH -- directly measured
  end-to-end on a real JVM, twice (two structurally identical real functions).
- VALCLASS-12 `flatMap` root cause (receiver-erasure gap): HIGH -- confirmed by direct source read of the
  exact missing check, cross-verified against the real jar's own measured host descriptor.
- VALCLASS-12 `bind`/`toResult` (same-root-cause hypothesis): MEDIUM -- plausible, structurally consistent,
  but not independently re-derived against a prototyped fix; explicitly flagged as needing its own
  measurement pass (Open Questions 1-2).

**Research date:** 2026-10-17
**Valid until:** 7 days (pinned to the current `kettle-mapper`/`kettle-tasty-emitter` source and the real,
currently-resolved `arrow-core-jvm:2.2.3` jar; re-verify the skip-list composition fresh if any other phase
lands first and could shift it, same discipline Phase 86/87's own research applied).
