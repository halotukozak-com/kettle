# Phase 55 Gate Evidence — Milestone Acceptance: Real End-to-End Proof (SUSPEND-08)

**Measured:** 2026-09-25 (plan 55-01 built the fixture; this plan, 55-02, is the CLOSING plan and ran the
milestone-end gate) · **Requirements:** SUSPEND-08 · **Tools:** Gradle 9.6.1, Java 21, Kotlin 2.4.0, BOTH
Scala 3 matrix legs — LTS 3.3.8 and default/latest 3.9.0.

This is Phase 55's designated closing-plan gate (55-02), backing all four of `ROADMAP.md`'s "#### Phase 55"
success criteria and, with them, the entire v1.7 milestone's own stated, falsifiable acceptance bar. Every
quoted line below comes from 55-01's own committed task commits (`4011ade7`/`9967a915`), 55-01's own committed
evidence files, or this plan's own committed blanket-gate evidence (`9ca41ab3`) — never a paraphrase presented
as a measurement.

---

## The fixture

`55-01-SUMMARY.md` and `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt`
(committed `4011ade7`), `FIXTURE_SOURCE` quoted in full:

```kotlin
package kettle.sample.warehouse

import java.util.concurrent.CountDownLatch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class LoadingDock {
    private val arrived = CountDownLatch(1)
    fun signalArrival() { arrived.countDown() }
    fun awaitArrival() { arrived.await() }
}

suspend fun binLabel(sku: String, bin: Int): String = sku + "/bin-" + bin

class StockLedger(val onHand: Int) {
    suspend fun unitsOnHand(sku: String): Int = onHand

    suspend fun restock(sku: String, units: Int, dock: LoadingDock): String = suspendCoroutine { cont ->
        Thread({
            dock.awaitArrival()
            cont.resume(sku + ":" + (onHand + units) + "@" + Thread.currentThread().name)
        }, "kettle-dock-worker").start()
    }

    suspend fun rejectShipment(sku: String, dock: LoadingDock): String = suspendCoroutine { cont ->
        Thread({
            dock.awaitArrival()
            cont.resumeWith(Result.failure(IllegalStateException("shipment rejected for " + sku + "@" + Thread.currentThread().name)))
        }, "kettle-dock-worker").start()
    }
}
```

**Honestly labeled, not a real library:** the test file's own doc comment marks it "Purpose-built acceptance
fixture, not a real library: a toy warehouse stock ledger." It is a toy warehouse stock ledger
(`kettle.sample.warehouse`: `LoadingDock`, `binLabel`, `StockLedger`), not one of the four existing
`examples/consumer-showcase` libraries (Arrow, http4k, kotlinx-datetime, OkHttp) — none of which exercise
`suspend fun`, per `ROADMAP.md`'s own SC1 wording. It imports only `java.util.concurrent.CountDownLatch`,
`kotlin.coroutines.resume`, and `kotlin.coroutines.suspendCoroutine` — stdlib-only, no `kotlinx-coroutines`
anywhere in the source text.

**Derived file list**, from `55-01-SUMMARY.md`'s own "fixture derives cleanly through the real Kettle
pipeline" test: `kettle/sample/warehouse/StockLedger.tasty`, `kettle/sample/warehouse/LoadingDock.tasty`, and
exactly one top-level `kettle/sample/warehouse/*$package.tasty` facade file (`assertEquals(1,
facadeFiles.size, ...)` in the test source). Zero-warnings and zero-skips: `out.kettleWarnings.isEmpty()` and
`out.attribution.runtimeBacking.skipped.isEmpty()` are both asserted `true` in every one of the five test
methods, and both assertions passed on every run, on both legs (55-01's own scoped evidence files, and this
plan's own `SuspendMilestoneAcceptanceTest:` lines quoted below — all five tests green, so neither assertion
ever failed).

---

## SC1 — compiled, derived, consumed from real Scala 3, both matrix legs

`ROADMAP.md` SC1, quoted verbatim:

> A purpose-built, honestly-labeled Kotlin fixture exercising `suspend fun` (not one of the four existing
> `examples/consumer-showcase` libraries, none of which exercise it) is compiled, derived, and consumed from
> real Scala 3 code, real-`scalac`-compiled, on both Scala 3 matrix legs.

**55-01's own scoped, per-leg runs** (`55-01-leg-latest.txt` / `55-01-leg-lts.txt`, both committed in
`9967a915`):

```
55-01-leg-latest.txt: JUnit summary attributes: tests="5" skipped="0" failures="0" errors="0"
  Distinct scalac leg lines: scalac leg: 3.9.0
55-01-leg-lts.txt:    JUnit summary attributes: tests="5" skipped="0" failures="0" errors="0"
  Distinct scalac leg lines: scalac leg: 3.3.8
```

**This plan's own blanket-gate run reproduces the identical 5/5-green result inside the full repo-wide gate**,
on both legs (`evidence/55-02-blanket-gate-lts.txt` / `evidence/55-02-blanket-gate-latest.txt`, committed
`9ca41ab3`):

```
lts:    SuspendMilestoneAcceptanceTest: (... tests="5" skipped="0" failures="0" errors="0" ...) ['scalac leg: 3.3.8']
latest: SuspendMilestoneAcceptanceTest: (... tests="5" skipped="0" failures="0" errors="0" ...) ['scalac leg: 3.9.0']
```

Every consumer in the test class is compiled with `options = listOf("-Werror")` (`compileConsumer`'s own
default `werror = true`, `SuspendMilestoneAcceptanceTest.kt` L82-96) — `-Werror` on every consumer, on both
legs, with zero compile failures anywhere. The fixture is compiled through the real
`KettleEmittedClasspath.from` pipeline (kotlinc -> Kettle plugin -> `TastyAttributionPass`), the consumer is
compiled by real `-Werror` scalac (`ScalaOracle.compile`), and execution runs through
`ScalaOracle.invokeObjectMethod` on a real JVM — no mock, no in-process interpreter.

### Verdict: PASS

---

## SC2 — did-not-suspend fast path

`ROADMAP.md` SC2, quoted verbatim:

> The "did not suspend" fast path is exercised on a real JVM and returns the correct real value.

The `FastPath` consumer (`SuspendMilestoneAcceptanceTest.kt` L163-184) calls `Future.fromSuspend(binLabel(...))`
and `Future.fromSuspend(ledger.unitsOnHand(...))`, reading `isCompleted` immediately (before any suspension
could occur) and asserting both the boolean and the real returned value:

```scala
object FastPath:
  def run: String =
    val ledger = new StockLedger(12)
    val label = Future.fromSuspend(binLabel("WIDGET-7", 3))
    val count = Future.fromSuspend(ledger.unitsOnHand("WIDGET-7"))
    s"${label.isCompleted}:${Await.result(label, 10.seconds)}|${count.isCompleted}:${Await.result(count, 10.seconds) + 1}"
```

Real, measured result, asserted by `assertEquals("true:WIDGET-7/bin-3|true:13", result)`:

```
true:WIDGET-7/bin-3|true:13
```

`true` on both halves is `Future.isCompleted` read immediately on return, proving the fast (did-not-suspend)
path was taken for both calls. `12 + 1 = 13` proves `count` is a real `Int` returned through the generic
adapter, not a placeholder. Executed on a real JVM via `ScalaOracle.invokeObjectMethod`, on both legs (this
test is one of the 5/5-green `SuspendMilestoneAcceptanceTest` tests quoted under SC1, both in 55-01's own
scoped runs and this plan's blanket-gate run).

### Verdict: PASS

---

## SC3 — genuinely suspends and resumes later, stdlib-only

`ROADMAP.md` SC3, quoted verbatim:

> The "genuinely suspends and resumes later" path — via `kotlin.coroutines.suspendCoroutine`, stdlib-only, no
> `kotlinx-coroutines` dependency pulled in — is exercised on a real JVM.

The `SuspendResume` consumer (`SuspendMilestoneAcceptanceTest.kt` L186-210) calls
`Future.fromSuspend(ledger.restock(...))`, reads `f.isCompleted` BEFORE signaling the dock's `CountDownLatch`
(so the suspend-worker thread cannot have resumed yet), then signals and awaits the real result:

```scala
object SuspendResume:
  def run: String =
    val ledger = new StockLedger(12)
    val dock = new LoadingDock()
    val f = Future.fromSuspend(ledger.restock("WIDGET-7", 30, dock))
    val completedOnReturn = f.isCompleted
    dock.signalArrival()
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
```

`StockLedger.restock` is implemented with real `kotlin.coroutines.suspendCoroutine`, resuming from a real
background `Thread` named `"kettle-dock-worker"` (`SuspendMilestoneAcceptanceTest.kt` L63-68, `FIXTURE_SOURCE`
quoted in full above). Real, measured result, asserted by `assertEquals("false:WIDGET-7:42@kettle-dock-worker",
result)`:

```
false:WIDGET-7:42@kettle-dock-worker
```

`false` on `completedOnReturn` proves the genuine-suspension path was taken (the `Future` was NOT complete the
moment `fromSuspend` returned, before the dock signal was even sent) — not the `true:` fast path. `42 =
12 + 30` and the `@kettle-dock-worker` thread-name suffix prove the real resumption happened on the real
background thread the fixture spawns.

**No-`kotlinx-coroutines` proof** (`the fixture and its consumer run without kotlinx-coroutines`, one of the
5/5-green tests): `assertThrows<ClassNotFoundException> { Class.forName("kotlinx.coroutines.CoroutineScope",
false, loader) }` on a `URLClassLoader` built from exactly the fixture's own run classpath, with a positive
control `Class.forName("kotlin.coroutines.Continuation", false, loader)` (loads fine, proving the classloader
setup itself is correct and the negative result isn't an artifact of a broken loader). `FIXTURE_SOURCE` itself
is asserted to never contain the substring `"kotlinx"` (`assertTrue(!FIXTURE_SOURCE.contains("kotlinx"), ...)`).

### Verdict: PASS

---

## SC4 — cross-thread resumeWith failure surfaces as Future.failed

`ROADMAP.md` SC4, quoted verbatim:

> A cross-thread asynchronous-failure case (`resumeWith(Result.failure(...))` called from a different thread
> than the original call) surfaces correctly as `Future.failed` through `kettle-runtime`'s adapter.

The `CrossThreadFailure` consumer (`SuspendMilestoneAcceptanceTest.kt` L212-240) calls
`Future.fromSuspend(ledger.rejectShipment(...))`, whose fixture implementation
(`StockLedger.rejectShipment`, `FIXTURE_SOURCE` L70-75) resumes with
`cont.resumeWith(Result.failure(IllegalStateException(...)))` from the same real
`"kettle-dock-worker"` background thread used by SC3:

```scala
object CrossThreadFailure:
  def run: String =
    val ledger = new StockLedger(12)
    val dock = new LoadingDock()
    val f = Future.fromSuspend(ledger.rejectShipment("WIDGET-7", dock))
    val completedOnReturn = f.isCompleted
    dock.signalArrival()
    val e = Await.result(f.failed, 10.seconds)
    val caller = Thread.currentThread().getName
    val failed = f.value.exists(_.isFailure)
    val crossThread = !e.getMessage.endsWith("@" + caller)
    s"$completedOnReturn:$failed:${e.getClass.getName}:${e.getMessage}|cause=${e.getCause}|crossThread=$crossThread"
```

Real, measured, full asserted string:

```
false:true:java.lang.IllegalStateException:shipment rejected for WIDGET-7@kettle-dock-worker|cause=null|crossThread=true
```

`false` proves genuine suspension (not the fast path); `true` (`f.value.exists(_.isFailure)`) proves the
`Future` really failed, not merely that `.failed` synthesized a `NoSuchElementException`; the full exception
class name and message prove the real `IllegalStateException` and its real message crossed the adapter intact;
`crossThread=true` (computed by comparing the exception message's thread-name suffix against the *calling*
thread's own name) proves the resuming thread (`kettle-dock-worker`) really differs from the thread that
awaited the result.

**Why this, and not `FutureContinuationOutcomesTest`'s raw-fixture test, is the proof:** the failing
`suspend fun rejectShipment` here is compiled through the real kotlinc -> Kettle plugin ->
`TastyAttributionPass` pipeline (`KettleEmittedClasspath.from`, the same call every other test in this class
uses) and called through the DERIVED `StockLedger` TASTY facade the pipeline emits — not a raw, hand-written
`*Kt` classfile reference or a `kettle-runtime`-internal unit test fixture. This proves the cross-thread
failure path end to end through Kettle's own derivation, the exact gap `FutureContinuationOutcomesTest`
(a `kettle-runtime`-only test, no derivation involved) cannot close on its own.

### Verdict: PASS

---

## Blanket gate

Commands (this plan's own Task 1, evidence committed `9ca41ab3`):

```
Run 1:  KETTLE_GATE_ALLOW_DIRTY=1 KETTLE_GATE_KEEP_WORKTREES=1 \
        KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --continue" ./scripts/blanket-gate.sh
Run 2:  KETTLE_GATE_ALLOW_DIRTY=1 KETTLE_GATE_KEEP_WORKTREES=1 \
        KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --continue" \
        KETTLE_GATE_TASKS_LTS=help KETTLE_GATE_TASKS_LATEST=check ./scripts/blanket-gate.sh
Run 3:  KETTLE_GATE_ALLOW_DIRTY=1 KETTLE_GATE_GRADLE_ARGS="--rerun-tasks" \
        KETTLE_GATE_TASKS_LTS=:kettle-gradle-plugin:test KETTLE_GATE_TASKS_LATEST=help ./scripts/blanket-gate.sh
```

**`KETTLE_GATE_ALLOW_DIRTY=1` rationale:** all three runs tested `head=d23fdb560f4835d6ecba1cf8f262175dd0cc57e8`
(the tip of 55-01's own commits, confirmed printed by `blanket-gate.sh` itself in every run's summary block).
`blanket-gate.sh` builds worktrees from `git rev-parse HEAD`, so uncommitted changes are never tested,
regardless of `KETTLE_GATE_ALLOW_DIRTY`. The dirty files at the time of this run were exclusively the user's
own unrelated, uncommitted edits (a scalafmt reformat across `examples/*`, `kettle-mill-plugin/*`,
`kettle-sbt-plugin/*`, and `kettle-runtime/*`, none of which are in this phase's scope) plus untracked planning
directories (`38-*`/`39-*`/`40-*`/`40.1-*`) and `.scalafmt.conf` — never `kettle-compiler-plugin/`, which was
confirmed clean by this plan's own pre-flight (`git status --porcelain kettle-compiler-plugin/` empty) before
launching Run 1.

**Run 1** (both legs, `--continue`, worktrees kept): `lts` ran to completion (FAIL, 01:00:51); `latest` was
CANCELLED by the fail-fast supervisor once `lts` failed first (per `blanket-gate.sh`'s own deliberate
divergence from CI's `fail-fast: false`). Verbatim summary (`evidence/55-02-blanket-gate-summary.txt`):

```
==================== BLANKET GATE SUMMARY ====================
head=d23fdb560f4835d6ecba1cf8f262175dd0cc57e8
args=check --rerun-tasks --continue --max-workers=5
leg=lts     scala=3.3.8     verdict=FAIL duration=01:00:51 start=2026-09-25T05:33:52Z end=2026-09-25T06:34:43Z
leg=latest  scala=3.9.0  verdict=CANCELLED duration=01:01:05 start=2026-09-25T05:33:52Z end=2026-09-25T06:34:57Z
wall-clock-both-legs=01:01:05
OVERALL: FAIL
==============================================================
```

**Run 2** (re-run of the cancelled `latest` leg alone, `lts` reduced to no-op `help`): `latest` ran to
completion (FAIL, 00:43:54), giving BOTH legs a complete, uncancelled `check` result across the two runs.
Verbatim summary:

```
==================== BLANKET GATE SUMMARY ====================
head=d23fdb560f4835d6ecba1cf8f262175dd0cc57e8
args=lts=help latest=check --rerun-tasks --continue --max-workers=5
leg=lts     scala=3.3.8     verdict=PASS duration=00:00:05 (no-op help, not a real check)
leg=latest  scala=3.9.0  verdict=FAIL duration=00:43:54 start=2026-09-25T06:36:08Z end=2026-09-25T07:20:02Z
wall-clock-both-legs=00:43:54
OVERALL: FAIL
==============================================================
```

**Per-leg per-module counts** (from real JUnit XML, `evidence/55-02-blanket-gate-lts.txt` Run 1 /
`evidence/55-02-blanket-gate-latest.txt` Run 2):

```
lts (3.3.8, Run 1, complete):
  kettle-compiler-plugin:test    523 tests, 1 failures, 0 errors, 3 skipped
  kettle-consumer-support:test    19 tests, 0 failures, 0 errors, 0 skipped
  kettle-consumer:test            37 tests, 0 failures, 0 errors, 0 skipped
  kettle-gradle-plugin:test       63 tests, 1 failures, 0 errors, 0 skipped
  kettle-mapper:test             271 tests, 0 failures, 0 errors, 0 skipped
  kettle-metadata-frontend:test   88 tests, 0 failures, 0 errors, 0 skipped
  kettle-model:test              139 tests, 0 failures, 0 errors, 0 skipped
  kettle-runtime:test             14 tests, 0 failures, 0 errors, 0 skipped
  kettle-tasty-emitter:test      534 tests, 0 failures, 0 errors, 0 skipped
  kettle-testkit:test            244 tests, 0 failures, 0 errors, 1 skipped

latest (3.9.0, Run 2, complete):
  kettle-compiler-plugin:test    523 tests, 1 failures, 0 errors, 0 skipped
  kettle-consumer-support:test    19 tests, 0 failures, 0 errors, 0 skipped
  kettle-consumer:test            37 tests, 0 failures, 0 errors, 0 skipped
  kettle-gradle-plugin:test       63 tests, 0 failures, 0 errors, 0 skipped
  kettle-mapper:test             271 tests, 0 failures, 0 errors, 0 skipped
  kettle-metadata-frontend:test   88 tests, 0 failures, 0 errors, 0 skipped
  kettle-model:test              139 tests, 0 failures, 0 errors, 0 skipped
  kettle-runtime:test             14 tests, 0 failures, 0 errors, 0 skipped
  kettle-tasty-emitter:test      534 tests, 0 failures, 0 errors, 0 skipped
  kettle-testkit:test            244 tests, 0 failures, 0 errors, 1 skipped
```

**Run 3** (flake re-run, per Task 1 step 5(b), single authorized attempt): `KETTLE_GATE_TASKS_LTS=
:kettle-gradle-plugin:test`, `KETTLE_GATE_TASKS_LATEST=help`. Result: FAIL, WORSE than Run 1 (36/63 failures,
up from 1/63) — every failure traces to real external-network unreachability (HTTP 429 from Maven Central/the
Gradle Plugin Portal, DNS/resolution failures, sbt/mill launcher downloads) at the moment of this narrower run,
not to any code defect. Full detail and every individual testcase in `evidence/55-02-blanket-gate-lts.txt`'s
own "Run 3" section.

**Failure classification** (every failing testcase on both legs, across all three runs):

| Testcase | Leg(s) | Class | Disposition |
| --- | --- | --- | --- |
| `SuspendClassMemberRuntimeRoundTripTest :: SC2 did-not-suspend -- Unit-returning abstract interface member` | lts + latest | (a) pre-existing, disclosed | `kettle-runtime`'s `FutureContinuation.callSuspend[T]` Unit-boxing gap, first disclosed `53-GATE-EVIDENCE.md`, reproduced identically `54-GATE-EVIDENCE.md`, reproduced identically here. Out of this proof-only phase's `src/main` scope entirely. |
| 1 `kettle-gradle-plugin` testcase (Run 1: `ConsumerTransformCachingTest`) + 36 `kettle-gradle-plugin` testcases (Run 3 re-run) | lts only | (c) new finding, real-network-outage class | Every failure traces to external-repository unreachability (HTTP 429, DNS resolution, sbt/mill launcher downloads) at the moment of these runs — the exact "HTTP 429 rate-limiting from Maven Central/the Gradle Plugin Portal in kettle-gradle-plugin's sbt/mill/scala-cli fixture probes" flake CLASS this plan's own `<interfaces>` names as pre-existing STATE.md history (Phases 40/44), wider this time because the single authorized re-run hit worse real-time network conditions. 55-01's own commits are test-only inside `kettle-compiler-plugin/src/test`; they structurally cannot cause a `kettle-gradle-plugin` module failure. This module (Gradle/sbt/mill/scala-cli plugin fixture probes) sits entirely outside the suspend-function pipeline (mapper/tasty-emitter/compiler-plugin/kettle-runtime) SUSPEND-08 and this milestone are about, and it never touched `SuspendMilestoneAcceptanceTest` (5/5 green on both legs, every run). |

**Not all-green.** Overall: `GREEN-EXCEPT-DISCLOSED-PRE-EXISTING` if judged against the suspend pipeline
alone (the only failure inside the suspend/coroutine pipeline is the one already-disclosed, pre-existing
`kettle-runtime` Unit-boxing finding, on both legs); the `kettle-gradle-plugin` network-outage finding is a
real, additional, out-of-suspend-pipeline gate failure this run measured and is disclosed here in full, not
hidden. `SuspendMilestoneAcceptanceTest` itself: 5/5 green on both legs, every run, zero exceptions.

---

## Frozen boundary

Computed from `git log`/`git diff --stat`, not asserted — attribution-filtered to 55-01's own plan-execution
commit range (`4011ade7^..9967a915`, immediately before 55-01's first commit through the tip of 55-01's own
commits; this closing plan's own commits, including the evidence-recording commit `9ca41ab3`, are excluded
from the phase-authorship diff below since they are this plan's own docs/evidence work, not 55-01's).

```
$ git log --oneline 4011ade7^..9967a915
9967a915 test(55-01): prove cross-thread resumeWith failure end to end, both Scala legs
4011ade7 test(55-01): prove purpose-built suspend fixture end to end on fast and suspend paths
```

```
$ git diff --stat 4011ade7^..9967a915 -- ':!.planning'
 .../plugin/SuspendMilestoneAcceptanceTest.kt       | 241 +++++++++++++++++++++++
 1 file changed, 241 insertions(+)
```

**Confirms:** the only non-planning file touched anywhere in 55-01's own commit range is
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt` — a brand-new
test file. Zero `src/main` changes anywhere in the whole phase (55-01 or this closing plan 55-02):
neither commit range touches any `*/src/main/*` file.

**Zero `REQUIREMENTS.md`/`STATE.md` edits by 55-01:**

```
$ git log -p 4011ade7^..9967a915 -- .planning/REQUIREMENTS.md .planning/STATE.md
(empty)
```

**`ROADMAP.md` was touched by 55-01 only in its own subsequent housekeeping commit** (`d23fdb56`, outside the
`4011ade7^..9967a915` range measured above, and itself outside this range because it is 55-01's own SUMMARY +
ROADMAP hand-edit, not a code-authoring commit) — `55-01-SUMMARY.md`'s own "Files Created/Modified" section
records it as: `55-01-PLAN.md` checkbox ticked with completion date; Phase 55 progress row updated `0/2
Planned` -> `1/2 In Progress`. No premature SUSPEND-08 tick, no premature Phase 55 completion mark — matching
the same disclosed, narrow precedent every prior phase this milestone established (51-04/52-02/53-03/54-03).

---

## New findings

1. **The `kettle-gradle-plugin` network-outage-class flake reproduced at gate scale, not just single-test
   scale.** Prior disclosures (STATE.md history, Phases 40/44) named the class ("HTTP 429 rate-limiting from
   Maven Central/the Gradle Plugin Portal in kettle-gradle-plugin's sbt/mill/scala-cli fixture probes") but
   this run measured it hitting 36/63 tests in a single module on a single re-run — wider than any prior
   single-test flake report. Judged, with full disclosure, as the same known CLASS rather than a
   suspend-pipeline regression (see "Blanket gate" classification table above); does not touch
   `SuspendMilestoneAcceptanceTest` or any suspend-function code path.
2. No other divergence from `55-RESEARCH.md` or `55-01-PLAN.md`'s predicted strings was found — every
   asserted string (`true:WIDGET-7/bin-3|true:13`, `false:WIDGET-7:42@kettle-dock-worker`,
   `false:true:java.lang.IllegalStateException:shipment rejected for WIDGET-7@kettle-dock-worker|cause=null|
   crossThread=true`) matched exactly on both legs, in 55-01's own scoped runs AND this plan's blanket-gate
   run, with zero re-measurement drift.

---

## What this phase did NOT do

- Fix the pre-existing `kettle-runtime` `FutureContinuation.callSuspend[T]` Unit-boxing gap — `kettle-runtime
  src/main` is out of this proof-only phase's scope ("proves the pipeline, doesn't extend it"); the gap is
  still open and handed to the milestone audit as the one carried-forward open item.
- A `kotlinx-coroutines` integration — deferred, out of v1.7 Level-1 scope (confirmed by this phase's own
  no-kotlinx test, SC3 above).
- A Scala-side implementation of a Kotlin `suspend fun` interface — the milestone's own scope is "called, not
  implemented," consistent with SUSPEND-04/05's own established boundary.
- A new `examples/` project built from this fixture — explicitly not required; the fixture is deliberately a
  toy, not a showcase library.
- The milestone audit/complete/cleanup lifecycle (`/gsd:audit-milestone` -> `/gsd:complete-milestone` ->
  cleanup) — out of scope for this plan, which only leaves STATE.md pointing at it.
- Investigating or fixing the `kettle-gradle-plugin` network-outage-class flake — it is unrelated
  infrastructure (Gradle/sbt/mill/scala-cli plugin fixture probes), not suspend-function code, and not this
  phase's own module.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s SUSPEND-08 entry, quoted verbatim:

> **SUSPEND-08**: A real, end-to-end proof — a purpose-built, honestly-labeled Kotlin fixture (not one of the
> four existing `examples/consumer-showcase` libraries, none of which exercise `suspend fun`) is compiled,
> derived, and called from real Scala 3 code, executed on a real JVM, exercising BOTH the "did not suspend"
> fast path and the "genuinely suspends and resumes later" path (via `kotlin.coroutines.suspendCoroutine`,
> stdlib-only, no `kotlinx-coroutines` dependency pulled in)

**Backed by SC1 + SC2 + SC3 + SC4, all PASS.** A purpose-built, honestly-labeled toy warehouse-ledger fixture
was compiled, derived, and consumed by real `-Werror` scalac on both Scala 3 matrix legs (SC1); the
did-not-suspend fast path returned the correct real value on a real JVM (SC2); the genuinely-suspends-and-
resumes-later path, via stdlib-only `kotlin.coroutines.suspendCoroutine` with a proven absence of
`kotlinx-coroutines` on the run classpath, was exercised on a real JVM (SC3); and a cross-thread
`resumeWith(Result.failure(...))` surfaced correctly as a failed `Future` through `kettle-runtime`'s adapter,
proven through the real DERIVED facade rather than a raw fixture reference (SC4). Every one of the five
`SuspendMilestoneAcceptanceTest` tests measured green on both legs, in both 55-01's own scoped runs and this
plan's own full repo-wide blanket-gate run — the acceptance class itself never failed, anywhere, on any run.

**The class-(a) gate failure does not block the tick** — the same precedent as Phase 53/54: pre-existing (it
predates this phase's own first commit), already disclosed (`53-GATE-EVIDENCE.md`, reproduced identically in
`54-GATE-EVIDENCE.md`), a different module's adapter layer (`kettle-runtime`'s `FutureContinuation`, Phase
50's module, not anything `SuspendMilestoneAcceptanceTest` or this phase's own `src/main` scope touches), and
not exercised by this phase's own fixture (the fixture never calls a `Unit`-returning suspend member; every
one of its suspend members returns `String` or `Int`).

**The class-(c) `kettle-gradle-plugin` network-outage finding also does not block the tick** — it sits
entirely outside the suspend-function pipeline this milestone built (mapper, tasty-emitter, compiler-plugin,
kettle-runtime), it never touched `SuspendMilestoneAcceptanceTest` or any suspend-related test class on either
leg, and 55-01's own commits (test-only, confined to `kettle-compiler-plugin/src/test`) are structurally
incapable of causing a `kettle-gradle-plugin` module failure. It is a genuinely new MEASUREMENT (wider than
any prior single-test report of the same class) but not a new suspend-pipeline REGRESSION, and SUSPEND-08's
own wording is scoped to the suspend/coroutine proof, not to the Gradle/sbt/mill/scala-cli plugin-distribution
infrastructure this failure lives in.

```
SC1-VERDICT: PASS
SC2-VERDICT: PASS
SC3-VERDICT: PASS
SC4-VERDICT: PASS
BLANKET-GATE: GREEN-EXCEPT-DISCLOSED-PRE-EXISTING (suspend pipeline) — plus one out-of-pipeline,
  out-of-scope kettle-gradle-plugin network-outage-class finding, fully disclosed above, not blocking
SUSPEND-08-CALL: TICK
```
