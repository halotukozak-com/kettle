# Phase 67 Gate Evidence — Flow/FlowCollector Support

**Measured:** 2026-09-30 (plans 67-01/67-02 built the FlowCollector consumption bridge and the onEach/
reified-negative-control operator support test-first; this plan, 67-03, is the CLOSING plan and ran the
frozen-boundary/SC3-structural proof plus the both-legs blanket gate) · **Requirement:** COROUTINES-04 ·
**Tools:** Gradle 9.6.1, Java 21, Kotlin 2.4.0, BOTH Scala 3 matrix legs — LTS 3.3.8 and latest 3.9.0.

This is Phase 67's designated closing-plan gate (67-03), backing all three of `ROADMAP.md`'s "#### Phase
67" success criteria plus the phase's own bookkeeping status. Plan commits: `7ea0362a`/`8cdc6a20` (67-01,
`ScalaFlowCollector`/`Flow.collectFlow`), `5f8e050f`/`7dce74af` (67-02, `FlowOperatorBlock`/`onEach` +
`filterIsInstance` reified negative control), `9bede565` (67-03's own Task 1, frozen boundary + SC3
structural proof + targeted both-legs evidence). Every quoted line below comes from a committed evidence
file, this plan's own gate run's console/JUnit-XML output, or `git`/`grep` output — never a paraphrase
presented as measurement.

**Blanket gate: PENDING (environmental: Maven Central 429)** — SC1-SC3 below are judged from Task 1's own
targeted both-legs offline runs (MAIN Gradle home), each explicitly labelled pre-gate. See `## Gate` below
for the full disclosure of both blanket-gate attempts.

**Phase 66's own current status, named explicitly, never silently assumed resolved:** `COROUTINES-03` is
STILL `Pending` in `REQUIREMENTS.md` — Phase 66 is recorded `ENGINEERING COMPLETE, gate PENDING
(environmental: Maven Central 429)` per `66-GATE-EVIDENCE.md`, the SAME external condition this plan's own
gate hit today. Phase 67's engineering builds on Phase 66's own ENGINEERING (`suspendThen`, reused
unmodified for `FlowCollector.emit`'s suspending body), not on Phase 66's own bookkeeping tick.

---

## SC1 — Scala implements FlowCollector<T> and collects a real Flow<T>, real JVM

**ROADMAP criterion (verbatim):**

> Scala code implements `FlowCollector<T>` and collects a real Kotlin `Flow<T>` end-to-end on a real
> JVM.

**(a) `ScalaFlowCollector[T]` (67-01, `FlowCollector.scala`).** Directly `extends` the real, undereived
`kotlinx.coroutines.flow.FlowCollector[T]` interface — no `Function2`/erased-invoke bridge needed
(confirming `FlowCollector.emit` is an ordinary suspend interface method, not a `launch`/`async`-shaped
block parameter). `emit` composes with Phase 66's own `suspendThen`, unmodified.

**(b) `Flow[T].collectFlow` (67-01, `Flow.scala`).** Drives the real, undereived
`Flow.collect(FlowCollector, Continuation)` call with an explicit `Continuation`, exactly like
`TestCoroutines.delay`'s own call into `DelayKt.delay`. Named `collectFlow`, not `collect` — a real,
measured finding: `Flow.collect` is a genuine abstract interface member, so an identically-named Scala
extension is permanently unreachable by ordinary dot syntax once that real member exists on the receiver,
regardless of arity fit (see `## New findings` #1 below).

**(c) Real-JVM execution, both legs, `FlowCollectorTest`** (4 cases, `evidence/67-03-frozen-boundary.txt`:
`tests=4 skipped=0 failures=0 errors=0` both legs): `flowOf(1,2,3)` collected end-to-end in order;
`emptyFlow()` completes with zero emissions; a suspending `emit` body (reusing Phase 66's `suspendThen`
unmodified) collects every value in order — closing 67-CONTEXT.md's own Open Question 1; a failure inside a
suspending `emit` body propagates as the exact same exception through the EXISTING, unmodified
`Future.fromSuspend`.

### Verdict: PASS

---

## SC2 — a non-reified operator (onEach) works; a reified operator (filterIsInstance) is confirmed unreachable two ways

**ROADMAP criterion (verbatim):**

> At least one non-`reified`-generic `Flow` operator (e.g. `onEach`/`filter`) is exercised end-to-end,
> verified distinct from a `reified`-generic operator confirmed uncallable from outside Kotlin source.

**(a) `FlowOperatorBlock[T, R]` (67-02, `FlowOperatorBlock.scala`).** A NEW value-threading `Function2`
sibling to Phase 66's `ReverseSuspendBlock` — threads the emitted value to the block (unlike
`ReverseSuspendBlock`, which ignores its first `invoke` argument). Backs `onEach`/`filter`/`map`-shaped
operators alike; only `onEach` (`R = Unit`) is wired by this phase.

**(b) `Flow[T].onEach` (67-02, `FlowOperators.scala`).** Calls the real, undereived `FlowKt.onEach` end-to-
end. `FlowOperatorTest`'s own `onEach` case (real JVM, both legs, `evidence/67-03-frozen-boundary.txt`:
`tests=2 skipped=0 failures=0 errors=0`): every emitted value is observed through the new bridge BEFORE the
value reaches the downstream `collectFlow` consumer, in order.

**(c) `filterIsInstance`'s `reified` overload confirmed unreachable from Scala, TWO independent ways**
(67-02): (i) compile-time — `FlowReifiedNegativeControlTest`'s own case, a real, isolated Scala 3 compiler
invocation via `kettle-testkit`'s reused `ScalaOracle`, fails to compile a minimal source-level
`FlowKt.filterIsInstance(flow)` call (`tests=1 skipped=0 failures=0 errors=0` both legs); (ii)
runtime — `FlowOperatorTest`'s own reflection-forced case, a direct invocation of the real 0-arg synthetic
overload throws `UnsupportedOperationException` naming "reified".

**(d) Zero Reactive-Streams-shaped vocabulary in the operator bridge** — see SC3 below; `FlowOperatorBlock`/
`FlowOperators` are among the five facade files re-verified.

### Verdict: PASS

---

## SC3 — no Reactive-Streams vocabulary anywhere in the facade

**ROADMAP criterion (verbatim):**

> No new Reactive-Streams-shaped vocabulary (`Subscription`/`request(n)`) is introduced anywhere in
> the facade.

**(a) Zero hit, real grep, all five facade files, re-verified independently by this closing plan (not just
citing 67-02's own claim).** `evidence/67-03-frozen-boundary.txt`:
`grep -rnE "Subscription|Subscriber|Publisher|request\(" types.scala FlowCollector.scala Flow.scala FlowOperatorBlock.scala FlowOperators.scala`
is empty.

**(b) Import lists, all five files, confirmed no JDK `java.util.concurrent.Flow` or `org.reactivestreams.*`
collision.** `types.scala` imports only `scala.annotation.unchecked.uncheckedVariance`;
`FlowCollector.scala`/`Flow.scala`/`FlowOperatorBlock.scala` import only
`dev.kettle.runtime.{Continuation, CoroutineSuspended}`; `FlowOperators.scala` additionally imports
`kotlinx.coroutines.flow.FlowKt` (the real call target, not a Reactive-Streams symbol).
`grep -rn "java.util.concurrent.Flow|org.reactivestreams" <all five files>` is empty — confirmed no
namesake collision with the JDK's own, unrelated `java.util.concurrent.Flow` interface.

### Verdict: PASS

---

## Mechanism summary

**Pattern 1 — direct interface implementation** (`ScalaFlowCollector[T]`, SC1): `FlowCollector.emit` is an
ordinary suspend interface method on a real, undereived Kotlin interface; a Scala class simply `extends` it
directly. No `Function2`/erased-invoke bridge needed at all — simpler than Phase 66's reverse CPS bridge for
`launch`/`async`, not a variant of it. `emit`'s suspending body composes with `suspendThen` (Phase 66,
unmodified) exactly like any other `Continuation[Unit]`-typed suspend point.

**Pattern 2 — the new value-threading `FlowOperatorBlock`** (SC2): a NEW `Function2` sibling to
`ReverseSuspendBlock`, distinct because it threads its first `invoke` argument (the emitted value) to the
block rather than discarding it. Backs `onEach`/`filter`/`map`-shaped operators; only `onEach` wired this
phase.

**Pattern 3 — collection via the existing forward bridge** (`Flow[T].collectFlow`, SC1): drives the real
`Flow.collect(FlowCollector, Continuation)` call with an explicit `Continuation`, exactly like
`TestCoroutines.delay`'s own established call pattern into `DelayKt.delay` — no new consumption mechanism
invented.

**Zero Kettle derivation needed anywhere in this phase** — `deriveCoroutinesSlice`/`build.gradle.kts`'s own
slice entries carry zero diff across the whole phase (confirmed by `evidence/67-03-frozen-boundary.txt`'s
own empty `.class"`-string grep); every type this phase touches (`Flow`, `FlowCollector`, `FlowKt`) is
plain raw classfile interop, same as Phase 66's `BuildersKt`.

---

## Gate

**Two attempts, both blocked by the SAME external condition independently blocking Phases
62.1-04/62.2-04/63-02/65-04/66-03's own closing gates: Maven Central HTTP 429.**

```
Attempt 1: KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh
Attempt 2: KETTLE_GATE_KEEP_WORKTREES=1 KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --offline" ./scripts/blanket-gate.sh
```

Full detail in `evidence/67-03-blanket-gate.txt`. Both invocations: `lts` leg `FAIL`; `latest` leg
`CANCELLED` both times (the script's own deliberate early-cancel-on-first-failure design, not itself
failed). Missing/unresolvable coordinates: `org.jetbrains.kotlin:kotlin-stdlib:2.3.21` (both attempts,
HTTP 429), plus (attempt 2 only, same underlying condition) `org.scala-sbt:sbt:1.10.7` and
`com.lihaoyi:mill-dist:1.0.6` (also HTTP 429) — all inside `:kettle-gradle-plugin:test`'s own nested
Gradle-TestKit/sbt/Mill/scala-cli subprocess builds, which do NOT inherit the outer `--offline` flag even
on the second attempt (confirmed: attempt 2 added `--offline` and still hit live-network 429s, the same
finding `66-GATE-EVIDENCE.md`/`65-GATE-EVIDENCE.md` already recorded). Per this plan's own explicit
instruction, NOT retried a third time.

**ZERO of these failing tests touch any Phase 67 file, any `kettle-coroutines-runtime` production code, or
any of the seven SC-critical test classes** (`FlowCollectorTest`, `FlowOperatorTest`,
`FlowReifiedNegativeControlTest`, `ReverseBridgeTest`, `SuspendChainTest`, `CoroutineTypesTest`,
`DispatchersTest`) — all seven are proven separately and definitively by Task 1's own targeted both-legs
runs below, AND independently re-confirmed clean inside both blanket-gate attempts themselves (21/21 tests,
zero failures, both legs, both attempts, before each attempt's own unrelated `kettle-gradle-plugin` failure
and cancellation) — unlike Phase 66's own gate, no test flake was observed in either attempt.

### GATE-VERDICT: PENDING (environmental: Maven Central 429) — NEVER PASS, NEVER silently treated as a
### Phase-67 FAIL. Both attempts' full evidence disclosed, not forced to green.

**Pre-gate substitute: this closing plan's own Task 1 targeted both-legs offline runs**
(`evidence/67-03-frozen-boundary.txt`), MAIN Gradle home (not the ephemeral per-leg blanket-gate homes),
fresh `--rerun-tasks` invocations on both legs:

```
Leg latest (3.9.0): FlowCollectorTest 4/0/0/0, FlowOperatorTest 2/0/0/0,
                    FlowReifiedNegativeControlTest 1/0/0/0, ReverseBridgeTest 8/0/0/0,
                    SuspendChainTest 6/0/0/0, CoroutineTypesTest 4/0/0/0, DispatchersTest 4/0/0/0
Leg LTS (3.3.8):    FlowCollectorTest 4/0/0/0, FlowOperatorTest 2/0/0/0,
                    FlowReifiedNegativeControlTest 1/0/0/0, ReverseBridgeTest 8/0/0/0,
                    SuspendChainTest 6/0/0/0, CoroutineTypesTest 4/0/0/0, DispatchersTest 4/0/0/0
```

All 14 leg-class combinations (7 classes x 2 legs): zero failures, zero skips, zero errors, both legs
green (29/29 total). `checkRuntimePurity` green on both legs. Zero Reactive-Streams vocabulary (source,
re-verified independently) across all five facade files. These are PRE-GATE (targeted, not the full
blanket sweep) — clearly labelled as such throughout this document, never conflated with a full
blanket-gate PASS.

`git worktree list` before this task's own first invocation carried only the main worktree. After both
invocations, both kept worktrees were removed (`git worktree remove --force` x2 + `git worktree prune`);
final `git worktree list`: only the main worktree remains, matching the pre-run list exactly.

---

## Frozen boundary

Computed from `git log`/`git diff --stat` (`evidence/67-03-frozen-boundary.txt`), not asserted. `BASE`
(immediately before 67-01's first commit, the phase's own first `(67-0N)`-tagged commit) = `7ea0362a^`
(`92f0843e`, "docs(67): create phase plan" — confirmed NOT a `67-0N` commit).

**6 commits in the raw `BASE..HEAD` range, all 6 are Phase 67's own** (`7ea0362a`/`8cdc6a20`/`cded4c97`
67-01; `5f8e050f`/`7dce74af`/`3596307e` 67-02) — zero foreign commits landed inside this phase's own commit
range as of this measurement. This closing plan's own Task 1 commit (`9bede565`) is the 7th, evaluated
separately since it is this gate's own production of evidence, not part of the range being judged.

**Production changes confined to exactly 9 non-`.planning` files**, matching both 67-0N SUMMARYs' own
`key-files` sections exactly: `kettle-coroutines-runtime/build.gradle.kts` (67-02, `+34` lines — the
`scalaOracle` configuration + `testImplementation(project(":kettle-testkit"))` + a second
`jvmArgumentProviders.add`, zero `.class"`-string/slice-entry diff), `Flow.scala`/`FlowCollector.scala`
(67-01, new), `FlowOperatorBlock.scala`/`FlowOperators.scala` (67-02, new), `types.scala` (67-01, `+6`
lines — `Flow[+T]`/`FlowCollector[-T]` aliases), `FlowCollectorTest.scala` (67-01, new),
`FlowOperatorTest.scala`/`FlowReifiedNegativeControlTest.scala` (67-02, new). Zero golden/test-resource
byte movement anywhere (`evidence/67-03-frozen-boundary.txt`: the `*/src/test/resources`/`*golden*` diff is
empty). **Zero `kettle-runtime/` touch** — confirming SC3's own byte-unchanged `checkRuntimePurity` claim
held for the WHOLE phase. **Zero `kettle-mapper/src/main` / `kettle-tasty-emitter/src/main` /
`kettle-consumer/src/main` touch** — confirming no derivation-machinery change anywhere in the phase.
**Zero planning-doc citation** in any of the phase's own production/test code (the code-style grep for
`Phase [0-9]`/`6[0-9]-0[0-9]`/`COROUTINES-`/`RESEARCH.md`/`Pattern [0-9]`/`Open Question` across every
changed file is empty).

**The one new dependency EDGE this phase added, disclosed explicitly, not hidden inside a generic "files
changed" list:** `kettle-coroutines-runtime/build.gradle.kts` gained a new
`testImplementation(project(":kettle-testkit"))` line (67-02), reusing `kettle-testkit`'s own `ScalaOracle`
directly for the `filterIsInstance` compile-time negative control. `git diff --stat "$BASE"..HEAD --
kettle-testkit/` is empty — this phase DEPENDS ON `kettle-testkit` via this new test-only edge, but never
MODIFIES `kettle-testkit` itself. The edge is TEST-scoped only (`testImplementation`, not `implementation`)
and has zero effect on `kettle-runtime`'s own resolved configurations (Gradle configurations are
directional — see SC3's own purity-argument paragraph in `evidence/67-03-frozen-boundary.txt`).

**Zero `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edits by 67-01 or 67-02, or by this plan's own Task 1/Task
2** — consistent with every plan's own stated instruction that only this closing plan's Task 3 performs the
bookkeeping.

---

## New findings

Aggregated from both 67-0N SUMMARYs' own "New findings"/"Deviations"/"Issues Encountered" sections:

1. **(67-01) A Scala extension identically named to a REAL Kotlin interface member is permanently
   unreachable by ordinary dot syntax — FOUND AND FIXED within-task (Rule 1 — Bug).** The plan's own
   discretion-call text asserted arity-based overload resolution lets an identically-named extension
   coexist with a real member of differing arity; measured directly that this is FALSE for a genuine
   interface member: Scala 3's extension-method resolution is strictly name-based — once the receiver's
   static type has ANY member of the requested name, that member is used for overload/type checking and
   extensions of the same name are never consulted, independent of whether the actual argument list fits
   that member's arity. `flow.collect(v => ...)` failed with `Wrong number of parameters, expected: 2`
   (the real 2-arg `Flow.collect(FlowCollector, Continuation)` member) even after the identically-named
   `collect` extension existed. Fixed by renaming to `collectFlow`. General, reusable finding for any
   future Kettle-facing Scala extension intended to mirror a REAL (not extension-shaped) Kotlin interface
   method by name.
2. **(67-02) `FlowKt.onEach`'s second argument needs an explicit wildcard-matching cast on the ARGUMENT,
   not a return-side cast — FOUND AND FIXED within-task (Rule 1 — Bug).** An extension method's own
   abstract type parameter `T` does not unify against `FlowKt.onEach`'s Java wildcard-heavy generic
   signature the way the research spike's concrete `Integer` leg did; fixed with
   `.asInstanceOf[kotlin.jvm.functions.Function2[? >: T, ? >: kotlin.coroutines.Continuation[? >: kotlin.Unit], ?]]`
   on the `FlowOperatorBlock` argument itself.
3. **(67-02) Kotlin `object` member access from Scala requires explicit `.INSTANCE` — FOUND AND FIXED
   within-task (Rule 1 — Bug), general Kotlin-interop finding.** `ScalaOracle.compile(...)` (a Kotlin
   `object`'s ordinary, non-`@JvmStatic` instance method) is not callable from Scala as a bare
   `ScalaOracle.compile(...)` — Kotlin's own compiler-inserted `.INSTANCE` access does not carry over to
   Scala source; confirmed via `javap` (an `INSTANCE` field + instance method, no static forwarder). Fixed:
   `ScalaOracle.INSTANCE.compile(...)`.
4. **(67-02) A plain (non-Kettle-derived) Kotlin data class's properties are only Scala-visible via their
   real JVM getters — FOUND AND FIXED within-task (Rule 1 — Bug), general Kotlin-interop finding.**
   `ScalaCompileResult.success`/`.output` are not Scala-visible bare-name fields (private fields, public
   getters only, confirmed via `javap`, since `kettle-testkit` deliberately has not gone through Kettle's
   own TASTY derivation). Fixed: `.getSuccess`/`.getOutput`.
5. **(67-02) Reusing a shared test-compiler oracle's own isolated classpath can silently combine two
   different compiler/library versions — FOUND AND FIXED within-task (Rule 1 — Bug).** Sourcing
   `kettle.coroutines.testClasspath` from the TEST runtime classpath (as originally planned) transitively
   dragged `kettle-testkit`'s own `tasty-query` dependency's `scala3-library 3.8.3` onto the classpath,
   colliding with `ScalaOracle`'s own isolated `scala3-library_3:3.3.8` jar on the LTS leg — a real `dotc`
   crash (`package scala contains object and package with same name: caps`). Fixed by sourcing that
   property from the MAIN source set's runtime classpath instead (which never depends on `kettle-testkit`).

No other divergence from `67-CONTEXT.md`/`67-RESEARCH.md` was found by this gate. This closing plan's own
Task 1/Task 2 found zero NEW findings beyond re-confirming 67-01/67-02's own claims independently.

---

## What this phase did NOT do

- No mapper/emitter/consumer derivation-machinery change — `kettle-mapper/src/main`,
  `kettle-tasty-emitter/src/main`, `kettle-consumer/src/main` are all byte-unchanged across the whole
  phase.
- No `Flow`/`FlowCollector`/`FlowKt` addition to the `deriveCoroutinesSlice` derivation slice —
  `kettle-coroutines-runtime/build.gradle.kts`'s own slice entries are unchanged (zero `.class"`-string
  diff across the whole phase); every Flow-related type this phase touches is plain raw classfile interop.
- No `filter`/`map`/`transform` wiring — only `onEach` (`R = Unit`) is wired, per 67-02's own explicit
  scope decision (research's own judgment that `onEach` alone satisfies SC2's single-non-reified-operator
  requirement). `transform`'s own `Function3` shape was read via `javap` by research but never exercised;
  see `## Structurally open` #1.
- No structured-concurrency/cancellation proof (Phase 68's own scope, `COROUTINES-05`).
- No milestone-acceptance proof (Phase 69's own scope, `COROUTINES-06`).

---

## Structurally open

Every still-refused/still-disclosed shape, named explicitly rather than silently dropped:

1. **`filter`/`map`/`transform`-shaped operators are NOT wired — only `onEach`.** `transform`'s own
   `Function3` shape (a lambda receiving a `FlowCollector<R>` AND a value AND a `Continuation`) was read
   via `javap` by `67-RESEARCH.md` but never exercised — this research judged `onEach` sufficient to
   satisfy SC2's own single-non-reified-operator requirement and did not attempt the more complex
   `Function3` generalization (`67-RESEARCH.md` Open Question 2). A real, disclosed follow-on
   generalization question, not attempted, if a future phase/consumer needs `transform`/`filter`/`map`
   specifically. No follow-on phase currently owns this.
2. **`FlowCollector`'s own declared variance (`in T`, contravariant) is not independently bytecode-verified
   for this phase's own `types.scala` alias — only Kotlin-ecosystem common knowledge (MEDIUM confidence).**
   `67-RESEARCH.md` Open Question 3: real `javap` directly proves `Flow<out T>`'s own covariance (via the
   `? super T` use-site wildcard inside `Flow.collect`'s signature), but `FlowCollector`'s OWN declared
   variance is not independently, fully bytecode-proven. Low risk, not exercised by any variance-sensitive
   fixture in this phase (this phase's own fixtures only ever instantiate concrete, non-generic
   `FlowCollector[Integer]`-shaped values, where variance is moot). No follow-on phase currently owns this.
3. **This phase added a new test-only dependency EDGE** (`kettle-coroutines-runtime` ->
   `kettle-testkit`, via `testImplementation(project(":kettle-testkit"))`) **not present before Phase 67,**
   for the `filterIsInstance` compile-time negative control, reusing `kettle-testkit`'s own `ScalaOracle`
   directly (zero duplication of its ~150 lines of `dotty.tools.dotc.Driver` reflection choreography).
   Disclosed explicitly here and in `## Frozen boundary` above — an ADDED edge, not a MODIFICATION to
   `kettle-testkit` itself (`kettle-testkit/`'s own diff across the whole phase is empty), and test-scoped
   only (zero effect on `kettle-runtime`'s own purity-guarded configurations, which are directional).
4. **The both-legs blanket gate itself — PENDING, environmental, not this phase's own defect.** See
   `## Gate` above. Re-run instructions: `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, once
   Maven Central's rate limit clears (or the missing coordinates become locally cached some other way); if
   it then runs clean (or every failure classifies as pre-existing/environmental/foreign, never a Phase 67
   file), COROUTINES-04 can be ticked per branch A of this plan's own Task 3 instruction.
5. **Phase 66's own `COROUTINES-03` is STILL Pending** (same environmental Maven Central 429 block, per
   `66-GATE-EVIDENCE.md`) — Phase 67's own engineering builds on Phase 66's own ENGINEERING (`suspendThen`,
   reused unmodified), not on Phase 66's own bookkeeping tick; this dependency's own still-open status is
   disclosed here, not silently assumed resolved. Phases 62.1-04/62.2-04/63-02/65-04 remain separately
   open on the identical external condition, not this phase's concern.
6. **A cast fallback for `onEach`'s Function2 argument was needed** (see `## New findings` #2) — disclosed,
   not itself a residual capability gap, just a real generics-interop finding this phase measured and
   fixed.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s COROUTINES-04 entry, quoted verbatim:

> **COROUTINES-04**: Scala code can collect a real Kotlin `Flow<T>` by implementing `FlowCollector<T>`
> correctly, including at least one non-`reified`-generic `Flow` operator exercised end-to-end (verified
> distinct from any `reified`-generic operator, which cannot be called from outside Kotlin source at all).

**Engineering complete, SC1-SC3 PASS on targeted both-legs runs; COROUTINES-04 stays Pending until the
blanket gate runs (environmental block, same as 62.1/62.2/63/65/66).** SC1-SC3 are all PASS (measured
above, real evidence, both legs) — but ONLY against this plan's own Task 1 targeted, pre-gate runs, not the
full both-legs blanket gate, which is `PENDING (environmental: Maven Central 429)`, not `PASS`. Per this
plan's own explicit branching instruction (branch B: "Gate PENDING (environmental) with SC1-SC3 PASS on
targeted runs"): engineering is complete, SC1-SC3 PASS on targeted both-legs offline runs, but
COROUTINES-04 stays Pending in `REQUIREMENTS.md` until the blanket gate actually runs clean (or every
failure classifies as not-Phase-67) — matching how Phases 62.1/62.2/63/65/66 are independently recorded
today for the identical external condition.

**COROUTINES-03's own current status** (Phase 66, this phase's own dependency): also `Pending` — Phase 66 is
recorded as `ENGINEERING COMPLETE, gate pending (environmental)` per `66-GATE-EVIDENCE.md`, the SAME
external Maven Central 429 condition. Phase 67's own engineering builds on Phase 66's own ENGINEERING (the
real, stdlib-only reverse CPS bridge and `suspendThen`, reused unmodified for `FlowCollector.emit`'s
suspending body), not on Phase 66's own bookkeeping tick — this is correctly disclosed, not silently
assumed resolved.

Phase 67 itself is recorded as `ENGINEERING COMPLETE, gate pending (environmental)` — 67-01/67-02 plus this
plan's own Task 1/Task 2 are done; only Task 3's own bookkeeping and the eventual blanket-gate re-run
remain.

```
SC1-VERDICT: PASS (pre-gate, targeted both-legs offline runs)
SC2-VERDICT: PASS (pre-gate, targeted both-legs offline runs)
SC3-VERDICT: PASS (pre-gate, targeted both-legs offline runs, independently re-verified by this closing plan)
BLANKET-GATE-VERDICT: PENDING (environmental: Maven Central 429), two attempts, never retried a third time
PHASE-67-CALL: ENGINEERING COMPLETE (67-01/67-02/67-03 Task 1/2 done), GATE PENDING (environmental)
COROUTINES-04-CALL: LEAVE PENDING — re-run `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once
  Maven Central's rate limit clears; if clean (or every failure classifies as not-Phase-67), tick per this
  plan's own Task 3 branch A.
COROUTINES-03 (Phase 66, this phase's own dependency): also still Pending, same environmental block,
  disclosed not silently assumed resolved.
```

---
*Phase: 67-flow-flowcollector-support*
*Gate measured: 2026-09-30*
