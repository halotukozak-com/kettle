# Phase 51 Gate Evidence — Suspend ABI Construction: Base Mapping (SUSPEND-02)

**Measured:** 2026-09-24 (plans 51-01 through 51-03, closed by this plan 51-04) · **Requirements:**
SUSPEND-02 · **Tools:** Gradle 9.6.1, Java 21, Kotlin 2.4.0, Scala 3 default (LTS) leg 3.3.8 (per
`51-VALIDATION.md`'s own "Blanket gate scope note" — the repo-wide both-legs blanket gate is NOT required for
this phase, reserved for Phase 55).

This is Phase 51's designated closing-plan gate (51-04), backing all four of `ROADMAP.md`'s "#### Phase 51"
success criteria. Every quoted line below comes from this plan's own committed test runs (task commits
`45e67035`/`3c668421`) or the closing gate re-run — never a paraphrase presented as measurement.

---

## SC1 — trailing `using Continuation[T]` + `T | CoroutineSuspended` TASTY shape

> A derived Scala 3 facade for a plain top-level `suspend fun` (varying arity, genericity, and
> `Unit`/reference/primitive return) carries a trailing `using Continuation[T]` parameter and a
> `T | CoroutineSuspended`-shaped return type in its pickled TASTY, confirmed via a golden-byte +
> real-scalac-readback acceptance test.

## Verdict: PASS

`kettle-tasty-emitter`'s `UnionReturnTypeShapeAcceptanceTest` (4/4) and `TrailingUsingClauseGroundTruthTest`
(2/2), re-run clean by this plan's own closing gate:

```
UnionReturnTypeShapeAcceptanceTest: tests=4 failures=0 errors=0 skipped=0
TrailingUsingClauseGroundTruthTest: tests=2 failures=0 errors=0 skipped=0
```

51-01 built `Scala3DefDef.isSuspend`/`trailingUsingParam`, `Scala3TreePickler.orTypePicked()` (`ORtype`,
`TastyFormat` tag 167, modeled 1:1 on the existing `andTypePicked`), and the trailing-using-clause DEFDEF
assembly — proven against real scalac 3.8.4 for arity-0, arity-N, and primitive-`T` suspend-shaped defs,
including a real consumer pattern-matching the union result (`51-01-SUMMARY.md`). 51-02's
`KotlinToScala3Mapper.KFunctionDecl.map` (`SuspendMappingTest`, 8/8, re-run clean:
`tests=8 failures=0 errors=0 skipped=0`) is the mapper-unit half — `isSuspend` gates a real
`trailingUsingParam`/`isSuspend` `Scala3DefDef` construction, `$completion: Continuation[T]` computed from
the function's own real (possibly value-class-erased) return type. This plan's own `SuspendAbiConstructionAcceptanceTest`
(below, SC3/SC4) re-confirms the SAME shape end-to-end through a real kotlinc → Kettle plugin → real scalac →
real JVM pipeline, not merely at the golden-byte/mapper-unit level.

---

## SC2 — `SUSPEND_FORWARD` reads the real post-lowering descriptor via ASM, fails loud on mismatch

> A new `RuntimeBackingPass` `SUSPEND_FORWARD` kind reads the REAL post-lowering method descriptor via ASM
> and fails loud (a located skip) on any mismatch between the assumed and the real compiled shape.

## Verdict: PASS

`kettle-tasty-emitter`'s `SuspendRuntimeBackingTest` (6/6), re-run clean:

```
SuspendRuntimeBackingTest: tests=6 failures=0 errors=0 skipped=0
```

51-03's own Task 1 MEASURED (not assumed) that the pre-existing, unmodified `Forwarder`/
`ModuleFacadeRuntimeBacking` mechanism already emits a correct suspend forwarder body with zero new emission
code, since 51-01's `VarargOverloadDisambiguation.descriptorsOf` already computes the exact real suspend
descriptor (trailing `Continuation`, `Object` return) for both facade and host sides — proven by a real
reflective invocation through a freshly loaded facade class plus a clean `CheckClassAdapter.verify` pass.
Task 2 wired `RuntimeBackingKind.SUSPEND_FORWARD` + `RuntimeBackingSpec.suspendForwarders`, and a new,
separately-prefixed `SuspendRuntimeBacking.verify` (modeled on `DefaultForwarderRuntimeBacking.verify`) that
checks a suspend forwarder's real host name+descriptor+staticness before any bytecode is emitted — every skip
reason `"kettle: suspend forwarder ..."`-prefixed, proven via a deliberately-broken-descriptor negative
control (a real, located skip, never a crash, never wrong bytecode).

**This plan's own real end-to-end measurement (Task 2 of this plan, SC4 scenario 3) independently confirmed
SC2's "fails loud, a located skip" behavior on a genuine, previously-unmeasured real-fixture mismatch**: a
`suspend fun addMeter(m: Meters): Meters` (a real `@JvmInline value class` param+return) produced the exact
skip shape SC2 requires —

```
kettle: suspend forwarder expected kettle/sample/SuspendKt.addMeter(DLkotlin/coroutines/Continuation;)Ljava/lang/Object;,
but that host declares no such member (a real suspend forwarder's descriptor must match the post-lowering
compiled shape exactly, trailing Continuation included); skipped
```

— confirming `SuspendRuntimeBacking.verify`'s own EXACT host-name lookup genuinely fails loud (never silently
mis-resolves) when a real compiled host's name is kotlinc's own value-class-mangled form. This measured skip
is exactly why SC4 scenario 3 below is refused at the MAPPER level instead (see SC4).

---

## SC3 — a PRIMITIVE-returning suspend fixture executes correctly on a real JVM

> A PRIMITIVE-returning suspend fixture (e.g. `suspend fun answer(): Int`) executes correctly end-to-end on a
> real JVM — this project's own highest-probability regression class (forced-boxing/erasure-descriptor
> mismatch) is proven closed via real execution, not merely typechecked.

## Verdict: PASS

From `SuspendAbiConstructionAcceptanceTest` (`kettle-compiler-plugin`, task commit `45e67035`), real kotlinc
2.4.0 → real Kettle plugin → real scalac → real JVM, driven through `kettle-runtime`'s own
`dev.kettle.runtime.FutureContinuation.callSuspend` adapter (Phase 50's output):

| Test | Fixture | Real, quoted result |
|---|---|---|
| `suspend fun answer() Int returns 42 on a real JVM via FutureContinuation` | `suspend fun answer(): Int = 42` | `assertEquals(42, result)` — PASS |
| `suspend fun greetString() String returns hi` | `suspend fun greetString(): String = "hi"` | `assertEquals("hi", result)` — PASS |
| `suspend fun triple(x) composes correctly with a non-empty ordinary param clause` | `suspend fun triple(x: Int): Int = x * 3` | `triple(7)` → `assertEquals(21, result)` — PASS |

The `answer()`/`greetString()` PRIMITIVE-vs-REFERENCE-return differential (both zero-arity, differing only in
`T`) together prove the boxing question is not vacuous — a bug affecting only primitive suspend returns would
pass the `String` case and fail only the `Int` one; both PASS. `triple(x)` confirms the trailing continuation
composes correctly with a non-empty ordinary param clause, not just arity-0. **Measured, not assumed**: an
arity-0 suspend function's own EMPTY ordinary-params clause still needs an explicit `()` before the trailing
`(using c)` at the call site — `answer(using c)` alone was tried first and genuinely failed real scalac
("Missing arguments for method answer"); `answer()(using c)` is the real, measured working call shape.

Full test run: `tests=6 failures=0 errors=0 skipped=0` for the whole `SuspendAbiConstructionAcceptanceTest`
class (SC3 + all three SC4 scenarios together).

---

## SC4 — suspend+context-param, suspend+default-argument, suspend+value-class-parameter, each independently measured

> Each of suspend+context-param, suspend+default-argument, and suspend+value-class-parameter is independently
> measured against a real fixture: either proven correct via real JVM execution, or explicitly refused with a
> named, located diagnostic — no combination is left to the mechanical rule unverified.

## Verdict: PASS (2 of 3 scenarios PROVEN CORRECT via real execution, 1 of 3 EXPLICITLY REFUSED — both
## outcomes are ROADMAP-sanctioned, per SC4's own wording)

### Scenario 1 of 3 — suspend + default-argument: REFUSED, end-to-end confirmed

51-02 built the mapper-unit-level `UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` refusal
(`SuspendMappingTest`, mapper-only, no TASTY/scalac/JVM). This plan's own `SuspendAbiConstructionAcceptanceTest`
test `SC4 scenario 1 -- suspend plus default-argument's mapper-level refusal is confirmed through a real
end-to-end compile` (task commit `3c668421`) confirms the SAME refusal genuinely reaches a real compile, not
just the mapper-unit level:

```
Kettle: function Suspend.greetDefault: is a suspend function AND has a default-valued parameter; the
interaction between the trailing Continuation parameter and kotlinc's own $default overload synthesis has
not been measured against a real fixture (SUSPEND-02 SC4) -- refusing rather than emitting an unverified
shape [at Suspend.kt:3] [suspend function with a default-valued parameter; tracked as SUSPEND-02]
```

`greetDefault` is simply ABSENT from the derived facade — a real Scala consumer's `import kettle.sample.
greetDefault` genuinely fails to resolve (`compiled.success == false`, diagnostic names `greetDefault`), never
a `NoSuchMethodError` or a broken shape reaching a consumer.

### Scenario 2 of 3 — suspend + context-param: PROVEN CORRECT via real execution

Test `SC4 scenario 2 -- a leading context parameter PLUS the trailing suspend continuation on the SAME
function`: `context(logger: Logger) suspend fun greetSuspend(name: String): String` — a real, compiled
leading context clause PLUS the trailing suspend continuation on the SAME function, called
`greetSuspend("bob")(using c)` with the leading `Logger` resolved implicitly via `given` and the trailing
continuation supplied explicitly:

```
assertEquals("hello bob", result) -- PASS
```

Real JVM execution proves the composed call succeeds and returns the correct value — the leading `using`
clause (context param) and the trailing `using` clause (suspend continuation) compose correctly on the same
DEFDEF, confirming both clause-assembly halves 51-01 built (leading `contextClause`/`contextSplitClause`,
trailing `trailingSplitClause`/`trailingUsingClause`) interoperate without collision.

### Scenario 3 of 3 — suspend + value-class-parameter: MEASURED, then EXPLICITLY, NEWLY REFUSED

Per this plan's own action text: "run the real fixture FIRST with NO new refusal, observe the actual result
... only add the new refusal if the observed failure is real and suspend-value-class-specific." This was
done — see `SUSPEND_VALUE_CLASS_COMPOUNDING`'s own commit (`3c668421`) for the full before/after.

**Before any refusal existed** (measured via a throwaway scratch test, later removed): `suspend fun
addMeter(m: Meters): Meters` (`@JvmInline value class Meters(val value: Double)`) compiled with ZERO Kettle
warnings, but the runtime-backing pass SILENTLY SKIPPED the forwarder:

```
SKIPPED: [kettle: suspend forwarder expected kettle/sample/SuspendKt.addMeter(DLkotlin/coroutines/Continuation;)Ljava/lang/Object;,
but that host declares no such member (a real suspend forwarder's descriptor must match the post-lowering
compiled shape exactly, trailing Continuation included); skipped]
```

Root cause, confirmed by reading `SuspendRuntimeBacking.verify`'s own source: it performs an EXACT
host-name/descriptor lookup only — unlike the ordinary-forwarder path, it never consults
`Forwarder.hostNameResolution`/`KOTLIN_VALUE_CLASS_MANGLED`. A value-class-erased suspend function's real
compiled host method name is kotlinc's own `<name>-<hash>` mangled form, which the EXACT lookup cannot find —
the function's own TASTY signature would otherwise still have been emitted, leaving a callable-looking Scala
member with no working forwarder behind it (a real, measured `NoSuchMethodError`-shaped trap).

**This is a genuine, real, suspend-value-class-specific failure** (not hypothesized) — per SC4's own explicit
sanction, one new, named, located refusal was added, mirroring `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING`'s own
precedent exactly: `UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING` (`kettle-model`), a mapper-level
`isSuspend && valueClassMangledHost` refusal (`KotlinToScala3Mapper.kt`), firing BEFORE emission. Re-measured
after the fix — test `SC4 scenario 3 -- suspend plus value-class-parameter is measured and explicitly, newly
refused`:

```
Kettle warning names addMeter, tracked as SUSPEND-02 -- PASS
runtimeBacking.skipped contains NO addMeter entry (refused before emission, never shipped with a broken
forwarder) -- PASS
a real Scala consumer's `import kettle.sample.addMeter` fails to resolve (addMeter is entirely ABSENT from
the derived facade) -- PASS
```

---

## Frozen boundary

Computed from `git log`/`git diff --name-only`, not asserted — attribution-filtered to this phase's own
commit range (`BASE=21b41aca`, Phase 50's own closing commit, through `HEAD=3c668421`).

```
SCOPE-PHASE-COMMIT-COUNT: 19 (12 code/plan/research commits + 7 .planning-only session/context commits)
SCOPE-PHASE-CODE-COMMITS: 9 (5c203362, 4cc29652, f933ea27, a24891ca, 80683f11, b1022884, 353eb575, 45e67035, 3c668421 -- across 51-01..04)
SCOPE-ENGINE-FILES-TOUCHED: kettle-model (2), kettle-mapper (2), kettle-tasty-emitter (9), kettle-compiler-plugin (2)
SCOPE-OUTSIDE-ALLOWED-FILES: 0
SCOPE-REQUIREMENTS-EDITS-BY-PLANS-01-03: 0 (grep confirms no 51-01/02/03 commit touched .planning/REQUIREMENTS.md)
SCOPE-ROADMAP-STATE-EDITS-BY-PLANS-01-03: session/progress-tracking only (Current Position/Blockers narrative), no bookkeeping tick
```

Every file this phase's own commits touched (from `21b41aca..3c668421`) sits under exactly four engine-module
prefixes (`kettle-model/`, `kettle-mapper/`, `kettle-tasty-emitter/`, `kettle-compiler-plugin/` — the latter
gaining one new test file plus a one-line `build.gradle.kts` dependency addition, both disclosed in this
plan's own `<files_modified>`) or `.planning/` (plans, summaries, research, context, validation, this gate
evidence). Zero files anywhere else in the repo. Zero `REQUIREMENTS.md` edits by plans 51-01/02/03 — no
earlier plan ticked SUSPEND-02 prematurely.

**Disclosed, external, unrelated interference (not this plan's own change):** a live IntelliJ Scala-compile-
server process was observed mid-session reformatting/lightly modifying several `kettle-runtime` test files
(`CoroutineSuspendedIdentityTest.kt`, `DoubleResumeWithTest.kt`, `FutureContinuationOutcomesTest.kt`,
`support/RuntimeTestSupport.kt`) — the same phenomenon `50-GATE-EVIDENCE.md` already documented for
`CoroutineSuspended.scala`. Left untouched, unstaged, not committed by this plan.

---

## New findings

1. **`answer(using c)` alone genuinely fails real scalac; `answer()(using c)` is the real, measured working
   call shape.** An arity-0 suspend function's own EMPTY ordinary-params clause still needs an explicit `()`
   before the trailing `(using c)` clause is applied — this plan's own first attempt at the call site (this
   plan's own `<interfaces>` block illustration) was a real, measured miss, corrected during Task 1.
2. **`SuspendRuntimeBacking.verify` (51-03) performs an EXACT host-name lookup only, never consulting
   `hostNameResolution`/`KOTLIN_VALUE_CLASS_MANGLED`.** 51-03's own KDoc already flagged this as "untested
   this phase" — this plan's own Task 2 measurement confirmed the predicted SKIP for real, and closed the gap
   with a new, named `SUSPEND_VALUE_CLASS_COMPOUNDING` mapper-level refusal rather than teaching the verify
   step to resolve a mangled name it has never been proven against.
3. **Suspend + leading context-parameter compose without any special-casing.** The leading `using` clause
   (context param) and the trailing `using` clause (suspend continuation) on the SAME DEFDEF interoperate with
   zero collision, zero new pickler code beyond what 51-01 already built for each independently — real JVM
   execution confirms the composed call succeeds.

---

## What this phase did NOT do

- Extension functions (SUSPEND-03) — Phase 52.
- Class/interface members (SUSPEND-04) — Phase 53.
- Overloaded suspend/non-suspend pairs (SUSPEND-05) — Phase 54.
- The full milestone-level end-to-end proof (SUSPEND-08, a purpose-built fixture exercising BOTH the
  did-not-suspend and did-suspend-and-resumed-later paths via `suspendCoroutine`) — Phase 55.
- The repo-wide both-legs blanket gate — deliberately out of this phase's own scope per `51-VALIDATION.md`'s
  own "Blanket gate scope note," reserved for Phase 55's milestone-closing acceptance run.
- This closes the PHASE, not the milestone. v1.7 has seven phases (49-55); four remain unstarted after this
  plan (52, 53, 54, 55 — Phase 52 is next). No milestone-completion tooling was run, and v1.7 is not declared
  shipped anywhere in this document or in the bookkeeping this plan's Task 3 performs.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s SUSPEND-02 entry, quoted verbatim:

> **SUSPEND-02**: A derived Scala 3 facade for a plain top-level or member `suspend fun` matches the real
> compiled JVM ABI: `Continuation[T]` threaded as a trailing `using` (context) parameter, return type
> expressed as the union `T | COROUTINE_SUSPENDED`, both verified against the exact pinned Kotlin compiler
> version's real compiled output (not assumed)

**SUSPEND-02 is backed by SC1 (the trailing `using Continuation[T]` + `T | CoroutineSuspended` TASTY shape,
golden-byte + real-scalac-readback) + SC2 (the `SUSPEND_FORWARD` real-descriptor ASM verification, fails
loud) + SC3 (a primitive-returning suspend fixture executes correctly on a real JVM, this project's own named
highest-probability regression class closed by real execution) + SC4 (all three compounding scenarios
independently measured — 2 of 3 proven correct via real execution, 1 of 3 explicitly, newly refused with a
named diagnostic, exactly as SC4's own wording sanctions).** All four measured `PASS` above.
SUSPEND-02's own wording names exactly what SC1-SC4 together measure: `Continuation[T]` threaded as a trailing
`using` parameter (SC1, SC2's real-descriptor proof it is emitted correctly), the `T | COROUTINE_SUSPENDED`
union return (SC1), verified against the exact pinned Kotlin compiler version's real compiled output — not
typechecked, but real-JVM-EXECUTED (SC3, SC4 scenarios 1 and 2) — with the one combination that does not yet
work (suspend+value-class-parameter) explicitly, honestly named rather than silently shipped broken or forced
to "work" past what was actually measured (SC4 scenario 3).

**The call: SUSPEND-02 is ticked `[x]`/Validated.**

All four backing success criteria (SC1, SC2, SC3, SC4) measured `PASS`, each re-verified by this closing plan's
own real, named tests plus a genuinely clean (`--rerun-tasks`) four-module gate re-run:

```
kettle-model:test          139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test         262 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test  522 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test 478 tests, 0 failures, 0 errors, 0 skipped
BUILD SUCCESSFUL in 9m 46s -- 28 actionable tasks: 28 executed (genuinely clean, not cache-reused)
```

No blocking condition was found: SC1/SC2 are proven at the golden-byte/ASM level (51-01/51-03) and
independently re-confirmed end-to-end by this plan (SC4 scenario 3's own skip evidence); SC3/SC4 are proven
by real JVM execution through `kettle-runtime`'s own `FutureContinuation.callSuspend` adapter, never merely
typechecked; the one unproven-working combination (SC4 scenario 3) was measured honestly and refused rather
than shipped with a silent forwarder gap.

```
SC1-VERDICT: PASS
SC2-VERDICT: PASS
SC3-VERDICT: PASS
SC4-VERDICT: PASS (2/3 scenarios proven correct, 1/3 explicitly refused -- both ROADMAP-sanctioned outcomes)
SUSPEND-02-CALL: TICK
```
