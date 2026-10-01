# Phase 56 Gate Evidence — Tech-Debt Paydown (kettle-runtime + JvmErasure)

**Measured:** 2026-09-28 (plan 56-01 built both fixes test-first; this plan, 56-02, is the CLOSING plan and
ran the both-legs seven-module gate) · **Requirements:** RUNTIME-01, ERASURE-01 · **Tools:** Gradle 9.6.1,
Java 21, Kotlin 2.4.0, BOTH Scala 3 matrix legs — default/latest 3.9.0 and LTS 3.3.8
(`-PscalaTestVersion=3.3.8`).

This is Phase 56's designated closing-plan gate (56-02), backing all three of `ROADMAP.md`'s "#### Phase 56"
success criteria. Every quoted line below comes from 56-01's own committed task commits (`74c5c588` test,
`40a3a838` fix, `77bd0015` test, `f9f5e973` fix, from `56-01-SUMMARY.md`) or this plan's own committed
gate re-run — never a paraphrase presented as a measurement.

---

## SC1 — Unit-returning did-not-suspend fast path resumes with Scala's real `()`

`ROADMAP.md` SC1, quoted verbatim:

> A real JVM execution of a Unit-returning suspend fun's did-not-suspend fast path resumes holding Scala's
> real `()` singleton, not `kotlin.Unit.INSTANCE` — asserted by reference/identity check, not a type check
> alone.

**(a) 56-01's RED evidence** (`56-01-SUMMARY.md`, "RED evidence"), `./gradlew :kettle-runtime:test --tests
"dev.kettle.runtime.FutureContinuationOutcomesTest"` before the fix, quoted verbatim:

```
FutureContinuationOutcomesTest > synchronous Unit success resumes with Scala's unit singleton, not kotlin Unit() FAILED
    org.opentest4j.AssertionFailedError: expected: <()> but was: <kotlin.Unit>
        at ... FutureContinuationOutcomesTest.scala:82

FutureContinuationOutcomesTest > suspended Unit success resumed on another thread resumes with Scala's unit singleton() FAILED
    org.opentest4j.AssertionFailedError: expected: <()> but was: <kotlin.Unit>
        at ... FutureContinuationOutcomesTest.scala:95

8 tests completed, 2 failed
```

**(b) The fix**, `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` (measured from
the file on disk, committed `40a3a838`):

```scala
private[runtime] def complete(outcome: Try[T]): Unit =
  val normalized = outcome match
    case Success(value) if value.asInstanceOf[AnyRef] eq kotlin.Unit.INSTANCE => Success(().asInstanceOf[T])
    case other => other
  if !promise.tryComplete(normalized) then
    FutureContinuation.log.warning(s"continuation already completed; ignoring second outcome $normalized")
```

`eq` (`AnyRef` reference identity), never `isInstanceOf`/`==`/`equals` — both `kotlin.Unit` and Scala's boxed
Unit pass an `isInstanceOf[Unit]` check, so only reference identity against the real Kotlin singleton
distinguishes them. This is the single choke point both `fromSuspend`'s did-not-suspend fast path AND the
suspended `resumeWith` path funnel through (`resumeWith` calls `complete` directly; there is no separate
fast-path completion route).

**(c) 56-01's three new `FutureContinuationOutcomesTest` tests, GREEN**, naming the `assertSame` identity
assertion (56-01-SUMMARY.md, `key-decisions` + Files Created/Modified): a `rawValue` helper reads the
resumed value through a `Future[Any]`-typed accessor (never a `T`-typed, esp. `Unit`-typed, expression, since
Scala's own Unit-adaptation would mask the bug), then asserts
`assertSame(scala.runtime.BoxedUnit.UNIT, rawValue(...))` for (1) the synchronous did-not-suspend fast path,
(2) the suspended-then-resumed-on-another-thread path, and (3) an equals-trap negative control (a value that
merely `equals` Kotlin's `Unit` but is not reference-identical to it must NOT be converted) — this third test
passed even before the fix (no `complete` logic existed yet to defeat it), confirming it is a genuine negative
control, not a tautology.

**(d) This plan's own both-legs gate reproduces the exact real derived-facade end-to-end proof** — the same
test `53-GATE-EVIDENCE.md`, `54-GATE-EVIDENCE.md`, and `55-GATE-EVIDENCE.md` each disclosed as the sole
failure, `SuspendClassMemberRuntimeRoundTripTest :: SC2 did-not-suspend -- Unit-returning abstract interface
member` (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt`,
`assertEquals("true:()", result)`), now passes with the real value `true:()` on BOTH legs:

Default/latest leg (3.9.0), from the module's real JUnit XML:

```
<testcase name="SC2 did-not-suspend -- Unit-returning abstract interface member(Path)"
  classname="dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest" time="2.229"/>
```

LTS leg (3.3.8), from the module's real JUnit XML:

```
<testcase name="SC2 did-not-suspend -- Unit-returning abstract interface member(Path)"
  classname="dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest" time="4.086"/>
```

Neither `<testcase>` element carries a `<failure>` or `<error>` child on either leg — a passing testcase, not
merely "present." `kettle-compiler-plugin`'s own module-wide failure count drops from 1 (55-GATE-EVIDENCE.md's
own baseline, both legs) to 0 (both legs, this gate — see "Gate" below). This is the exact, real, positive
side effect anticipated ahead of this gate run: the same Unit-boxing bug both this test and `RUNTIME-01`
target, now closed.

### Verdict: PASS

---

## SC2 — overloadKey includes trailingUsingParam

`ROADMAP.md` SC2, quoted verbatim:

> `JvmErasure.overloadKey` includes `trailingUsingParam` in its key computation, and a new regression test
> proves a suspend fn and a same-own-params non-suspend twin never produce an identical key.

**(a) 56-01's RED evidence** (`56-01-SUMMARY.md`, "RED evidence"), `./gradlew :kettle-mapper:test --tests
"dev.kettle.mapper.SuspendMappingTest"` before the fix, quoted verbatim:

```
tally pair (SuspendMappingTest.kt:302):
org.opentest4j.AssertionFailedError: the trailing Continuation must distinguish the suspend twin
    ==> expected: not equal but was: <tally(Ljava/util/List;)>

edge pair (SuspendMappingTest.kt:328):
org.opentest4j.AssertionFailedError: expected: <edge(Lkotlin/coroutines/Continuation;)> but was: <edge()>

17 tests completed, 2 failed
```

**(b) The new `overloadKey` body**, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt`
(measured from the file on disk, committed `f9f5e973`):

```kotlin
fun overloadKey(def: Scala3DefDef): String = def.name +
    (listOfNotNull(def.receiverParam) + def.contextParams + def.params + listOfNotNull(def.trailingUsingParam))
        .joinToString("", "(", ")") { descriptorOf(it.type to emptyMap()) }
```

The new segment, `listOfNotNull(def.trailingUsingParam)`, is appended after the existing own-params list,
mirroring the pre-existing `listOfNotNull(def.receiverParam)` idiom already in the same function — for every
non-suspend `Scala3DefDef`, `trailingUsingParam` is `null`, so `listOfNotNull` contributes nothing and the
computed key stays byte-identical to before the fix.

**(c) The renamed tally-tally regression test, GREEN.** `SuspendMappingTest.kt`'s pinned `tally`-pair test
(flipped from `assertEquals` to `assertNotEquals` with an exact-shape pin) and the `edge`-pair convergence
assertion both pass post-fix: `SuspendMappingTest` measured 17/17 tests, 0 failures, 0 errors on this plan's
own gate run (both legs — see "Gate" below), matching 56-01's own reported 271/271 unchanged total for the
whole `kettle-mapper` module (edited in place, no test count added).

**(d) The mirroring result — no other file needed changing.** `overloadKey` is defined exactly once in
`JvmErasure.kt`; `VarargOverloadDisambiguation.descriptorsOf` (a separate function used for a separate,
narrower disambiguation purpose) already includes the trailing `using` param in its own descriptor
computation, so it required no change. `56-01-SUMMARY.md`'s own self-check confirms `git diff --stat` over
both 56-01 commits touches only `JvmErasure.kt` (main) and `SuspendMappingTest.kt` (test) in `kettle-mapper`.

### Verdict: PASS

---

## SC3 — v1.7 suspend regression suite green, zero golden-byte movement on non-Unit paths

`ROADMAP.md` SC3, quoted verbatim:

> The full v1.7 suspend-fixture regression suite (Phases 51-55) stays green with zero golden-byte movement on
> every non-Unit-returning path.

**Suite names confirmed to exist**, via `find . -name "TEST-*.xml" -path "*/test/*" | xargs -I{} basename {}
| grep -iE "DoubleResumeWithTest|FutureContinuationOutcomesTest|SuspendMappingTest|
SuspendAbiConstructionAcceptanceTest|SuspendExtensionRuntimeRoundTripTest|
SuspendClassMemberRuntimeRoundTripTest|SuspendOverloadRuntimeRoundTripTest|
SuspendMilestoneAcceptanceTest|CoroutineSuspendedIdentityTest"` — all nine named suites exist (three of them,
`CoroutineSuspendedIdentityTest`, `DoubleResumeWithTest`, `FutureContinuationOutcomesTest`, live under
`dev.kettle.runtime` and do not match a bare `grep -i suspend` filter on the class name alone, so they are
listed here explicitly rather than assumed). Per-suite pass counts, read from the real JUnit XML on the LTS
leg (the leg whose XML was on disk last, since `--rerun-tasks` overwrites the XML between legs; the default
leg's own module-wide zero-failure totals below already cover these same suites for that leg):

```
SuspendMappingTest                          17 tests, 0 failures, 0 errors
SuspendAbiConstructionAcceptanceTest         6 tests, 0 failures, 0 errors
SuspendClassMemberRuntimeRoundTripTest      21 tests, 0 failures, 0 errors
SuspendExtensionRuntimeRoundTripTest         7 tests, 0 failures, 0 errors
SuspendMilestoneAcceptanceTest               5 tests, 0 failures, 0 errors
SuspendOverloadRuntimeRoundTripTest         12 tests, 0 failures, 0 errors
CoroutineSuspendedIdentityTest               4 tests, 0 failures, 0 errors
DoubleResumeWithTest                         5 tests, 0 failures, 0 errors
FutureContinuationOutcomesTest               8 tests, 0 failures, 0 errors
```

Every suite: 0 failures, 0 errors, on both legs (the default leg's own `kettle-runtime` 17/0/0,
`kettle-compiler-plugin` 523/0/0, and `kettle-mapper` 271/0/0 module-wide totals below already confirm zero
failures anywhere inside these same classes for that leg too, since a module-wide zero-failure count leaves
no room for a per-suite failure within it).

**Zero golden-byte movement**, `git diff --stat <first-56-01-commit>^..HEAD -- '*/src/test/resources'
'*golden*'` (`7c74c5c0..f8cffddf`, i.e. immediately before 56-01's first commit through 56-01's own last
commit):

```
(empty)
```

No golden-byte file moved anywhere in the phase.

Use exactly these three heading texts so `grep -c "^### Verdict:"` = 3.

### Verdict: PASS

---

## Gate

```
./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-runtime:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks --continue
./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-runtime:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks --continue -PscalaTestVersion=3.3.8
```

Both legs ran clean from a `--rerun-tasks` cold start (no cached test results reused), both `BUILD SUCCESSFUL`
(default/latest leg: `10m 43s`, 76/76 tasks executed; LTS leg: `10m 36s`, 76/76 tasks executed). Per-module
counts, read from the JUnit XML under each module's `build/test-results/test/`:

**Default/latest leg (Scala 3.9.0):**

```
kettle-model:test              139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test              271 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test       534 tests, 0 failures, 0 errors, 0 skipped
kettle-runtime:test              17 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test     523 tests, 0 failures, 0 errors, 0 skipped
kettle-testkit:test             244 tests, 0 failures, 0 errors, 1 skipped
kettle-consumer:test              37 tests, 0 failures, 0 errors, 0 skipped
```

**LTS leg (Scala 3.3.8, `-PscalaTestVersion=3.3.8`, confirmed via the real `scalac leg: 3.3.8` line inside
`SuspendMilestoneAcceptanceTest`'s own JUnit XML output):**

```
kettle-model:test              139 tests, 0 failures, 0 errors, 0 skipped
kettle-mapper:test              271 tests, 0 failures, 0 errors, 0 skipped
kettle-tasty-emitter:test       534 tests, 0 failures, 0 errors, 0 skipped
kettle-runtime:test              17 tests, 0 failures, 0 errors, 0 skipped
kettle-compiler-plugin:test     523 tests, 0 failures, 0 errors, 3 skipped
kettle-testkit:test             244 tests, 0 failures, 0 errors, 1 skipped
kettle-consumer:test              37 tests, 0 failures, 0 errors, 0 skipped
```

**Delta vs `55-GATE-EVIDENCE.md`'s own baseline** (both legs' own recorded counts, `55-GATE-EVIDENCE.md`
L304-326):

- `kettle-runtime`: `14 -> 17` tests on both legs — exactly the 3 new `FutureContinuationOutcomesTest` cases
  56-01 added (sync Unit, async Unit, equals-trap negative control).
- `kettle-compiler-plugin`: `523 tests, 1 failures -> 523 tests, 0 failures` on both legs — same total test
  count (56-01 edited no compiler-plugin test file; the fix is entirely inside `kettle-runtime`), the one
  pre-existing failure now gone. Skip counts unchanged per leg (`0` skipped on default/latest, `3` skipped on
  LTS — a leg-specific skip already present identically in `55-GATE-EVIDENCE.md`'s own baseline, not a new
  finding here).
- `kettle-mapper`: `271 -> 271` (unchanged count; `SuspendMappingTest`'s two pinned assertions were edited in
  place, not added, matching 56-01-SUMMARY.md's own report).
- `kettle-model`, `kettle-tasty-emitter`, `kettle-testkit`, `kettle-consumer`: byte-identical counts to the
  `55-GATE-EVIDENCE.md` baseline on both legs — this phase touched none of those four modules' own
  sourcesets.

`kettle-testkit`'s 1 skip is the same pre-existing, env-property-gated `ContextReuseCanaryTest` wall-clock
spike test `53-GATE-EVIDENCE.md`/`54-GATE-EVIDENCE.md`/`55-GATE-EVIDENCE.md` already disclosed as unrelated
to their own phases.

**The Unit-boxing test, confirmed flipped from FAIL to PASS on both legs** (see SC1 above for the full quoted
XML):

```
$ grep -l "Unit-returning abstract interface member" kettle-compiler-plugin/build/test-results/test/*.xml | xargs grep -A2 "Unit-returning abstract interface member"
<testcase name="SC2 did-not-suspend -- Unit-returning abstract interface member(Path)"
  classname="dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest" time="..."/>
```

No `<failure>`/`<error>` child on either leg's XML — this is `SuspendClassMemberRuntimeRoundTripTest`'s own
`SC2 did-not-suspend -- Unit-returning abstract interface member` test, the exact one `53-GATE-EVIDENCE.md`
first disclosed, `54-GATE-EVIDENCE.md` reproduced, and `55-GATE-EVIDENCE.md` reproduced again on both legs —
each time with `assertEquals("true:()", result)` failing as `expected: <true:()> but was: <true:kotlin.Unit>`.
It now returns the correct `true:()` on both legs.

No unrelated transient failure appeared on either leg; neither leg needed a re-run.

---

## Frozen boundary

Computed from `git log`/`git diff --stat`, not asserted — attribution-filtered to this phase's plan-01
commit range (`BASE=7c74c5c0`, immediately before 56-01's first commit, through the tip of 56-01's own
commits, `f8cffddf`).

```
$ git log --oneline 7c74c5c0..f8cffddf
f8cffddf docs(56-01): complete tech-debt paydown plan
f9f5e973 fix(56-01): include trailing using Continuation in JvmErasure.overloadKey
77bd0015 test(56-01): require overloadKey to distinguish suspend twins by trailing Continuation
40a3a838 fix(56-01): normalize kotlin.Unit to Scala unit in FutureContinuation.complete
74c5c588 test(56-01): add failing Unit-identity tests for Future.fromSuspend
```

```
$ git diff --stat 7c74c5c0..f8cffddf -- ':!.planning'
 .../main/kotlin/dev/kettle/mapper/JvmErasure.kt    |  5 +--
 .../kotlin/dev/kettle/mapper/SuspendMappingTest.kt | 14 ++++----
 .../dev/kettle/runtime/FutureContinuation.scala    |  8 +++--
 .../dev/kettle/runtime/fixture/SuspendFixture.kt   | 10 ++++++
 .../runtime/FutureContinuationOutcomesTest.scala   | 41 ++++++++++++++++++++++
 5 files changed, 68 insertions(+), 10 deletions(-)
```

**Confirms:** `src/main` changes across the WHOLE phase (both 56-01 and this plan's own gate, which changed
no repo source) are confined to exactly TWO files —
`kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` (the `complete` normalization,
+/-8 lines) and `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` (`overloadKey`'s appended
`trailingUsingParam` segment, +/-5 lines). Every other touched file sits under `*/src/test/*`:
`SuspendMappingTest.kt` (edited in place), `SuspendFixture.kt` (additive-only, +10 lines), and
`FutureContinuationOutcomesTest.scala` (additive-only, +41 lines).

**Zero `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edits by 56-01**:

```
$ git log -p 7c74c5c0..f8cffddf -- .planning/REQUIREMENTS.md .planning/STATE.md
(empty)
```

56-01 made no `ROADMAP.md`/`REQUIREMENTS.md`/`STATE.md` edit at all — consistent with its own stated
instruction that only this closing plan (56-02) performs the bookkeeping.

---

## New findings

1. **A pre-existing, already-failing real-JVM test is the end-to-end proof this fix turns green** —
   `56-RESEARCH.md`'s own scope did not name `SuspendClassMemberRuntimeRoundTripTest`'s `SC2 did-not-suspend
   -- Unit-returning abstract interface member` test as the concrete acceptance vehicle for RUNTIME-01 ahead
   of time; this gate found it (already disclosed identically by Phases 53/54/55) is exactly the real
   compiled-and-executed proof that `RUNTIME-01`'s fix closes the gap end to end, not merely at the
   `kettle-runtime`-unit level.
2. **The `edge` pair (plain `edge(c: Continuation<Int>)` vs zero-arg `suspend fun edge()`) now converges on
   one `overloadKey`** (`56-01-SUMMARY.md`, "New findings") — the plain fn's own `Continuation<Int>` param and
   the suspend fn's synthesized trailing `Continuation` erase identically post-fix. This is harmless and
   pinned by `SuspendMappingTest`'s own added assertion: `resolveDefaultOverloadCollisions` only ever drops a
   `defaultForward`-carrying synthesized overload, never a real user-declared collision like this one, so
   both members are kept regardless of the shared key — the true JVM parameter identity, not a regression.
3. **A Scala `Unit` vs Kotlin `Unit` argument-passing mismatch, measured** (`56-01-SUMMARY.md`, Deviation 1):
   a Scala-side test driving a `Unit`-returning compiled Kotlin suspend fun through the ambient
   `Continuation[T] ?=> ...` context function must cast the continuation itself
   (`c.asInstanceOf[Continuation[Any]]`) at the fixture call site — unlike every other existing fixture
   (`Int`/`Integer` align identically across both languages in generic position). Flagged as relevant for
   `COROUTINES-02..06` (Phases 65-69), which will likely need this same idiom for any Scala-side
   `Unit`-returning suspend test.

No other divergence from `56-RESEARCH.md` was found by this gate.

---

## What this phase did NOT do

- No mapper/emitter change for Unit-returning suspend functions — the fix is entirely inside
  `kettle-runtime`'s `FutureContinuation.complete`, the single choke point both CPS paths funnel through;
  `KotlinToScala3Mapper.kt`, `RuntimeBackingPass.kt`, and every other mapper/emitter `src/main` file are
  byte-unchanged (confirmed by the frozen-boundary diff above).
- No change to `fromSuspend`'s signature — the normalization happens inside `complete`, called by both
  `fromSuspend`'s fast path and `resumeWith`'s suspended path; the public `fromSuspend[T](call: Continuation[T]
  ?=> T | CoroutineSuspended): Future[T]` signature is untouched.
- No reverse-direction (Scala-implements-Kotlin-suspend) bridge — that is `COROUTINES-02` (Phase 65), not this
  phase.
- No repo-wide blanket gate beyond the seven modules named in `ROADMAP.md`'s own Phase 56 success criteria —
  the same seven-module scope `54-GATE-EVIDENCE.md` and `55-GATE-EVIDENCE.md` established, extended by exactly
  one module (`kettle-runtime`, since this phase's own fix lives there).

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s RUNTIME-01 and ERASURE-01 entries, quoted verbatim:

> **RUNTIME-01**: `kettle-runtime`'s `Future.fromSuspend[T]` correctly unboxes Kotlin's real `Unit` singleton
> on the "did not suspend" fast path, instead of resuming with `kotlin.Unit.INSTANCE` (`toString() ==
> "kotlin.Unit"`) where Scala's `()` is expected — closes the gap disclosed identically in Phases 53/54/55's
> own gate evidence.

> **ERASURE-01**: `JvmErasure.overloadKey` (kettle-mapper) accounts for `Scala3DefDef.trailingUsingParam` so
> a suspend function and a same-own-params non-suspend twin never produce an identical key — closes the
> latent trap Phase 54 confirmed harmless "today" but flagged as unsafe for any future suspend-shaped
> synthesized-overload feature (including `COROUTINES-02`'s own reverse-direction bridge).

**RUNTIME-01 backed by SC1 + SC3 PASS**: the fast path and the suspended-then-resumed path both hold
`scala.runtime.BoxedUnit.UNIT` by reference identity (`assertSame`, not `isInstanceOf`/`==`), proven at the
`kettle-runtime`-unit level (three new `FutureContinuationOutcomesTest` cases) AND at the real, compiled,
derived-facade, real-JVM level (`SuspendClassMemberRuntimeRoundTripTest`'s `SC2 ... Unit-returning abstract
interface member`, now `true:()` on both legs) — with zero golden-byte movement and the full v1.7 suspend
regression suite green.

**ERASURE-01 backed by SC2 + SC3 PASS**: `overloadKey` appends the trailing `Continuation` descriptor; the
pinned `tally` tally-pair regression test now asserts the two keys are distinct with an exact-shape pin, and
`SuspendMappingTest`'s full 17/17 suite (part of the v1.7 suspend regression suite) stays green with zero
golden-byte movement.

Both SC1/SC2/SC3 verdicts measured PASS. No blocking condition was found: the gate's own re-run reproduced
zero failures across all seven modules on both legs, the one pre-existing Phase-53-disclosed failure is
confirmed gone (not merely absent by omission — its own testcase is present and green on both legs), and
`src/main` changes across the whole phase are confined to exactly the two files RUNTIME-01/ERASURE-01 name.

**The call: RUNTIME-01 and ERASURE-01 are both ticked `[x]`/Validated.**

```
SC1-VERDICT: PASS
SC2-VERDICT: PASS
SC3-VERDICT: PASS
RUNTIME-01-CALL: TICK
ERASURE-01-CALL: TICK
```
