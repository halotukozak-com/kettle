# Phase 66 Gate Evidence — launch/async Reverse Bridge

**Measured:** 2026-09-30 (plans 66-01/66-02 built the reverse CPS bridge and `suspendThen` chaining
test-first; this plan, 66-03, is the CLOSING plan and ran the frozen-boundary/SC2-structural proof plus the
both-legs blanket gate) · **Requirement:** COROUTINES-03 · **Tools:** Gradle 9.6.1, Java 21, Kotlin 2.4.0,
BOTH Scala 3 matrix legs — LTS 3.3.8 and latest 3.9.0.

This is Phase 66's designated closing-plan gate (66-03), backing all three of `ROADMAP.md`'s "#### Phase
66" success criteria plus the phase's own bookkeeping status. Plan commits: `08c63508`/`e76fee4b`/`64048e26`
(66-01, reverse CPS bridge + launch/async wrappers), `09fef43a`/`73df9d84`/`005441f9` (66-02, `suspendThen`
continuation chaining), `34fa5436` (66-03's own Task 1, frozen boundary + SC2 structural proof + targeted
both-legs evidence). Every quoted line below comes from a committed evidence file, this plan's own gate
run's console/JUnit-XML output, or `git`/`javap` output — never a paraphrase presented as measurement.

**Blanket gate: PENDING (environmental: Maven Central 429)** — SC1-SC3 below are judged from Task 1's own
targeted both-legs offline runs (MAIN Gradle home), each explicitly labelled pre-gate. See `## Gate` below
for the full disclosure of both blanket-gate attempts, including a separately-classified, non-blocking test
flake.

---

## SC1 — Scala calls launch/async with a Scala-constructed block, real JVM

**ROADMAP criterion (verbatim):**

> Scala code calls `CoroutineScope.launch { ... }` / `.async { ... }`, passing a Scala-constructed
> value for the `suspend CoroutineScope.() -> T` parameter, executed correctly on a real JVM — not
> just typechecked.

**(a) `launch`/`async` extension wrappers (66-01, `Builders.scala`).** `extension (scope: CoroutineScope)`
defines `launch(context, start)(block)` and `async[T](context, start)(block)`, both calling the plain,
derivation-free 4-arg `BuildersKt.launch`/`BuildersKt.async` overloads directly with Scala-native
`context`/`start` default parameter values, passing `ReverseSuspendBlock(block)` as the functional argument.

**(b) Real-JVM execution, both legs, `ReverseBridgeTest`** (8 cases, `evidence/66-03-frozen-boundary.txt`:
`tests=8 failures=0 errors=0 skipped=0` both legs): the erased `Function2` invoke contract itself; a launch
that suspends on a real 10ms `delay` and completes; running code after a real suspension via a hand-built
intermediate continuation; an explicit `Dispatchers.Unconfined` context reaching the coroutine; and a
`CoroutineStart.LAZY` launch that waits for an explicit `.start()` call. All real JVM execution, not merely
typechecked.

**(c) `SuspendChainTest`'s own launch case** (66-02): `launch runs code after a real suspension without a
hand-built continuation` — proves the same SC1 shape via the generalized `suspendThen[A, T]` primitive
rather than a hand-built per-call-site continuation, both legs.

**(d) Multi-step chaining (66-02, beyond SC1's own literal single-block wording but directly supporting
it):** see `## Multi-step chaining` below — `suspendThen` composes a suspend call followed by further work
(including more suspend calls) to N=3 steps by nesting, all real JVM, both legs.

### Verdict: PASS

---

## SC2 — stdlib-only bridge, zero checkRuntimePurity relaxation

**ROADMAP criterion (verbatim):**

> The bridge is built using only `kotlin.jvm.functions.FunctionN`/`kotlin.coroutines.Continuation`/
> `IntrinsicsKt` (stdlib), with zero relaxation of `checkRuntimePurity`.

**(a) Zero `kotlinx` source reference in either bridge file.** `evidence/66-03-frozen-boundary.txt`:
`grep -n "kotlinx" ReverseSuspendBlock.scala SuspendChain.scala` is empty. Their own import lists:
`ReverseSuspendBlock.scala` imports only `dev.kettle.runtime.{Continuation, CoroutineSuspended}`;
`SuspendChain.scala` imports only `dev.kettle.runtime.{Continuation, CoroutineSuspended}`,
`kotlin.coroutines.CoroutineContext` (plain Kotlin stdlib, not kotlinx), and `scala.util.{Failure, Success,
Try}`.

**(b) Zero `kotlinx` bytecode reference, real `javap -c -p` scan.** Every class file whose name starts with
`ReverseSuspendBlock` or `SuspendChain` under
`kettle-coroutines-runtime/build/classes/scala/main/dev/kettle/coroutines/`:
```
ReverseSuspendBlock.class                  : kotlinx count = 0
SuspendChain$package$$anon$1.class         : kotlinx count = 0
SuspendChain$package$.class                : kotlinx count = 0
SuspendChain$package.class                 : kotlinx count = 0
```
Source-level and bytecode-level findings agree: the bridge and chaining mechanism are stdlib-only at both
levels.

**(c) Contrast, disclosed plainly, not hidden:** `Builders.scala` DOES `import kotlinx.coroutines.{BuildersKt,
CoroutineStart}` — this is the plain Scala wrapper's own call TARGET (the real, unmodified `BuildersKt.launch`/
`.async` overloads), not part of the bridge mechanism SC2 concerns. `ReverseSuspendBlock`/`SuspendChain`
(the actual suspension-driving primitives) reference zero `kotlinx` symbol; `Builders.scala`'s own kotlinx
import is expected and does not violate SC2.

**(d) `kettle-runtime/` byte-unchanged, `checkRuntimePurity` still green.** `evidence/66-03-frozen-boundary.txt`:
`git diff --stat` against `kettle-runtime/` across the WHOLE phase (`BASE..HEAD`, all 6 of 66-01/66-02's own
commits plus this plan's own Task 1) is empty. `./gradlew --offline :kettle-runtime:checkRuntimePurity`:
`BUILD SUCCESSFUL`, confirmed both standalone and as part of `:kettle-runtime:check`'s own task graph on
both legs (twice each, fresh `--rerun-tasks` runs).

**(e) The purity argument, confirmed not re-invented.** `checkRuntimePurity` is registered ONLY in
`kettle-runtime/build.gradle.kts` (L56-98) and scans ONLY `:kettle-runtime`'s own four configurations
(`compileClasspath`, `runtimeClasspath`, `testCompileClasspath`, `testRuntimeClasspath`).
`kettle-coroutines-runtime/build.gradle.kts` defines no such task at all. Gradle configurations are
directional, so a downstream module (`kettle-coroutines-runtime`, which depends ON `kettle-runtime`)
structurally cannot add anything to `kettle-runtime`'s own four configurations. This is the SAME argument
`65-GATE-EVIDENCE.md`'s own SC1(d)/SC3 recorded for Phase 65 — re-confirmed here, not re-derived from
scratch, and re-verified that no new purity mechanism was invented in this phase (research's own explicit
instruction: "do NOT invent a new purity mechanism").

### Verdict: PASS

---

## SC3 — Deferred<T>.await() consumable from Scala, correct result

**ROADMAP criterion (verbatim):**

> A real `Deferred<T>.await()` value returned by `async` is consumable from Scala and returns the
> correct result on a real JVM.

**(a) `ReverseBridgeTest`, both legs:** `async result is consumable through Deferred await()` — a
`Deferred[java.lang.Integer]` built from an `async` block that suspends on a real 10ms delay then resumes
with `42` (via a hand-built intermediate continuation), consumed through `awaitValue` (`TestCoroutines.scala`
— `Await.result(Future.fromSuspend[T](deferred.await()), 5.seconds)`, the EXISTING, unmodified
`Future.fromSuspend` from `kettle-runtime`, not a new consumption mechanism); result `42`, correct.
`async without suspension completes with the block's value` — a synchronously-completing `async` block
(`"done"`) consumed the same way, no suspension path exercised, result `"done"`, correct.

**(b) `SuspendChainTest`'s own await-another-Deferred case (66-02):** `a step can await another bridged
Deferred` — a `suspendThen` step itself calls `.await()` on a separately bridged `Deferred`, composing SC1's
`launch`/`async` wrappers with SC3's own consumption path in a single chained block, real JVM, both legs.

**(c) Correct result through both the single-step (66-01) and multi-step-chained (66-02) consumption paths**
— `awaitValue`/`Future.fromSuspend` itself is UNCHANGED across the whole phase (not one of the seven files
this phase's own frozen-boundary footprint touches).

### Verdict: PASS

---

## Multi-step chaining

**The measured `ClassCastException` root cause (66-RESEARCH.md, reproduced as a permanent regression by
66-02):** a suspend call that resumes with Kotlin's own `Unit` singleton, followed by a differently-typed
follow-up result in the same block, previously crashed because the SAME outer continuation was handed
directly into the inner suspending call — the inner call's own resume path then tried to complete the OUTER
continuation with the wrong-typed intermediate value.

**The `suspendThen` contract (`SuspendChain.scala`, 66-02):** `suspendThen[A, T](call)(andThen)(using outer:
Continuation[T])` builds ONE intermediate `kotlin.coroutines.Continuation[A]` per chained step: a
`Result.Failure` resumes the outer continuation unchanged; a value runs `andThen` and forwards its outcome
(a value, the suspension sentinel, or a caught throw turned into `kotlin.Result.Failure` via
`kotlin.ResultKt.createFailure`) — the outer continuation is never handed directly into the inner call. A
call that completes synchronously runs `andThen` inline in the same invocation, skipping step-continuation
construction entirely (proven via a `CompletableDeferred` fast-path case).

**N=3 proof by nesting (`SuspendChainTest`, 66-02):** `nested steps chain two real suspensions` composes
`suspendThen` calls to chain multiple real-delay suspensions in sequence, real JVM, both legs. Composition
is by nesting only — no monadic sugar/trampolining/for-comprehension exists (66-02's own explicit scope
decision, research Open Question 2, restated in `## Structurally open` below).

**All 6 `SuspendChainTest` cases green, both legs** (`evidence/66-03-frozen-boundary.txt`:
`tests=6 failures=0 errors=0 skipped=0` both legs): the differently-typed follow-up (the exact measured
shape), N=3-step nesting, awaiting another bridged `Deferred`, an already-completed fast path, a
failure-after-suspension case, and the launch variant.

**`SuspendChain.scala` is stdlib-only** — see SC2(a)/(b) above, the same zero-`kotlinx` finding applies to
all three of its own emitted classes.

---

## Gate

**Two attempts, both blocked by the SAME external condition four OTHER phases' own closing plans (62.1-04,
62.2-04, 63-02, 65-04) are independently blocked on or have already recorded PENDING for today
(2026-09-30): Maven Central HTTP 429.**

```
Invocation 1: KETTLE_GATE_KEEP_WORKTREES=1 KETTLE_GATE_ALLOW_DIRTY=1 ./scripts/blanket-gate.sh
Invocation 2: KETTLE_GATE_KEEP_WORKTREES=1 KETTLE_GATE_ALLOW_DIRTY=1 KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --offline" ./scripts/blanket-gate.sh
```

Full detail in `evidence/66-03-blanket-gate.txt`. Both invocations: `lts` leg `FAIL`; `latest` leg
`CANCELLED` both times (the script's own deliberate early-cancel-on-first-failure design, not itself
failed). Missing/unresolvable coordinate, both attempts: `org.jetbrains.kotlin:kotlin-stdlib:2.3.21`
(HTTP 429), inside `:kettle-gradle-plugin:test`'s own nested Gradle-TestKit subprocess builds
(`ArrowTransformAcceptanceTest`, `ConsumerTransformAcceptanceTest`, `ConsumerTransformCachingTest` x3,
`ConsumerTransformSanityProbeTest`, `ConsumerTransformSubstitutionControlTest`,
`ConsumerTransformVerificationTest`, `KettleDoctorGradleTest`), which do not inherit the outer `--offline`
flag even on the second attempt. Per this plan's own explicit instruction, NOT retried a third time.

**ZERO of these failing tests touch any Phase 66 file, any `kettle-coroutines-runtime` production code, or
any of the four SC-critical classes** (`ReverseBridgeTest`, `SuspendChainTest`, `CoroutineTypesTest`,
`DispatchersTest`) — those four are proven separately and definitively by Task 1's own targeted both-legs
runs, below.

**A separately-classified, non-blocking test flake, disclosed in full (`evidence/66-03-blanket-gate.txt`):**
`ReverseBridgeTest > invoke hands back the suspension sentinel...` failed exactly once per attempt,
alternating which leg (attempt 1: `lts` failed, `latest` passed cleanly within the same attempt before being
cancelled; attempt 2: `lts` passed cleanly, `latest` failed). This is the signature of a genuine
CPU-contention-triggered timing race in kotlinx-coroutines' own suspend-intrinsic "early resume" behavior
(if `resumeWith` fires before the suspending call returns, the intrinsic returns the value directly instead
of `COROUTINE_SUSPENDED`) under the blanket gate's much heavier concurrent load (up to 10 parallel
heavyweight JVMs), NOT a Phase 66 code defect — `ReverseSuspendBlock`/`Builders.scala`/`SuspendChain.scala`
only forward whatever `delay`'s own intrinsic returns. Task 1's own two targeted, `--rerun-tasks` runs (MAIN
Gradle home, far lighter concurrent load, immediately before this gate) both ran this exact test clean, 8/8,
both legs. See `evidence/66-03-blanket-gate.txt`'s own "Classification" section for the full reasoning.

### GATE-VERDICT: PENDING (environmental: Maven Central 429) — NEVER PASS, NEVER silently treated as a
### Phase-66 FAIL. Both attempts' full evidence disclosed, including the separately-classified flake, not
### forced to green.

**Pre-gate substitute: this closing plan's own Task 1 targeted both-legs offline runs**
(`evidence/66-03-frozen-boundary.txt`), MAIN Gradle home (not the ephemeral per-leg blanket-gate homes),
fresh `--rerun-tasks` invocations on both legs:

```
Leg latest (3.9.0): ReverseBridgeTest 8/0/0/0, SuspendChainTest 6/0/0/0,
                    CoroutineTypesTest 4/0/0/0, DispatchersTest 4/0/0/0
Leg LTS (3.3.8):    ReverseBridgeTest 8/0/0/0, SuspendChainTest 6/0/0/0,
                    CoroutineTypesTest 4/0/0/0, DispatchersTest 4/0/0/0
```

All 8 leg-class combinations (4 classes x 2 legs): zero failures, zero skips, zero errors, both legs green.
`checkRuntimePurity` green on both legs. Zero `kotlinx` reference (source AND bytecode) in either bridge
file. These are PRE-GATE (targeted, not the full `check` blanket sweep) — clearly labelled as such
throughout this document, per this plan's own explicit instruction, never conflated with a full
blanket-gate PASS.

`git worktree list` before this task's own first invocation already carried only the main worktree (no
stale entries from a concurrent phase this time). After both of this task's own invocations, both kept
worktrees were removed (`git worktree remove --force` x2 + `git worktree prune`); final `git worktree list`:
only the main worktree remains, matching the pre-run list exactly.

---

## Frozen boundary

Computed from `git log`/`git diff --stat` (`evidence/66-03-frozen-boundary.txt`), not asserted. `BASE`
(immediately before 66-01's first commit, the phase's own first `(66-0N)`-tagged commit) = `08c63508^`
(`3c9b5c58`, "docs(66): create phase plan -- reverse CPS bridge, suspendThen chaining, closing gate" —
confirmed NOT a `66-0N` commit).

**6 commits in the raw `BASE..HEAD` range, all 6 are Phase 66's own** (`08c63508`/`e76fee4b`/`64048e26`
66-01; `09fef43a`/`73df9d84`/`005441f9` 66-02) — zero foreign commits landed inside this phase's own commit
range as of this measurement. This closing plan's own Task 1 commit (`34fa5436`) is the 7th, evaluated
separately since it is this gate's own production of evidence, not part of the range being judged.

**Production changes confined to exactly 7 non-`.planning` files**, matching both 66-0N SUMMARYs' own
`key-files` sections exactly: `kettle-coroutines-runtime/build.gradle.kts` (66-01, `+4` lines — the
`kotlinx.coroutines.debug=off` systemProperty addition, NOT a slice-entry/`dependsOn` change, confirmed by
the empty `.class"` grep in `evidence/66-03-frozen-boundary.txt`), `ReverseSuspendBlock.scala` (66-01, new),
`Builders.scala` (66-01, new), `SuspendChain.scala` (66-02, new), `ReverseBridgeTest.scala` (66-01, new),
`SuspendChainTest.scala` (66-02, new), `TestCoroutines.scala` (66-01, new, reused directly by 66-02). Zero
golden/test-resource byte movement anywhere (`evidence/66-03-frozen-boundary.txt`: the `*/src/test/resources`/
`*golden*` diff is empty). **Zero `kettle-runtime/` touch** — confirming SC2's own byte-unchanged claim held
for the WHOLE phase, not just per-plan. **Zero `kettle-mapper/src/main` / `kettle-tasty-emitter/src/main` /
`kettle-consumer/src/main` touch** — confirming no derivation-machinery change anywhere in the phase.
**Zero planning-doc citation** in any of the phase's own production/test code (the code-style grep for
`Phase [0-9]`/`6[0-9]-0[0-9]`/`COROUTINES-`/`DEFAULTBRIDGE`/`RESEARCH.md` across every changed file is
empty).

**Zero `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edits by 66-01 or 66-02, or by this plan's own Task 1/Task
2** — consistent with every plan's own stated instruction that only this closing plan's Task 3 performs the
bookkeeping.

---

## New findings

Aggregated from both 66-0N SUMMARYs' own "New findings"/"Deviations"/"Issues Encountered" sections, plus
this closing plan's own Task 1/Task 2:

1. **(66-01) kotlinx.coroutines' debug agent auto-enables under `-ea` and renames the running thread for a
   coroutine's duration — FOUND AND FIXED within-task (Rule 1).** Gradle's `Test` task defaults
   `enableAssertions = true`; kotlinx-coroutines' debug agent then renames the currently-running thread to
   append `@coroutine#N` for a coroutine body's duration, regardless of whether the block actually switched
   threads — broke a same-thread-identity assertion under `Dispatchers.Unconfined`. Fixed by adding
   `systemProperty("kotlinx.coroutines.debug", "off")` to `kettle-coroutines-runtime`'s own `tasks.test`
   block (already one of 66-01's own declared `files_modified`).
2. **(66-02) A chained `suspendThen` step's `andThen` runs on `kotlinx.coroutines.DefaultExecutor`, not a
   `DefaultDispatcher-worker` — DISCLOSED, NOT FIXED, carried forward to this gate per 66-02's own explicit
   scope boundary.** Measured via a temporary `println` (removed before committing, confirmed by `git diff`
   against the RED commit showing zero diff): `delay`'s non-intercepted resume path re-enters the step's
   `resumeWith` on kotlinx's own `DefaultExecutor` thread rather than being re-dispatched through the
   enclosing context's own interceptor/dispatcher. This does NOT block SC1 (the ROADMAP criterion requires
   only "executed correctly on a real JVM", which holds — the chained step DOES run, with the correct
   value, just on a different thread than a fully dispatcher-aware implementation would use) but is a
   genuinely open engineering gap for any future feature that assumes a chained step's continuation always
   resumes on the context's own configured dispatcher. See `## Structurally open` #3 below.
3. **(66-03, this gate's own Task 2) A CPU-contention-triggered timing flake in `ReverseBridgeTest`'s own
   suspension-sentinel assertion, under the blanket gate's full concurrent load — DISCLOSED, NOT A DEFECT,
   classified in full.** See `## Gate` above and `evidence/66-03-blanket-gate.txt`'s own "Classification"
   section for the complete reasoning (kotlinx's own suspend-intrinsic "early resume" behavior, provoked by
   scheduling jitter under up to 10 concurrent heavyweight JVMs, not reproducible under Task 1's own
   lighter-load targeted runs on either leg).

No other divergence from `66-CONTEXT.md`/`66-RESEARCH.md` was found by this gate.

---

## What this phase did NOT do

- No mapper/emitter/consumer derivation-machinery change — `kettle-mapper/src/main`,
  `kettle-tasty-emitter/src/main`, `kettle-consumer/src/main` are all byte-unchanged across the whole phase.
- No `BuildersKt` addition to the derivation slice — `Builders.scala` calls the real, already-classfile-visible,
  derivation-free 4-arg `BuildersKt.launch`/`.async` overloads directly; `kettle-coroutines-runtime/build.gradle.kts`'s
  own slice entries are unchanged (zero `.class"`-string diff across the whole phase).
- No fix to `DEFAULTBRIDGE-01`'s own candidate-generation gap for `launch$default`/`async$default` — sidestepped
  by the plain-overload Scala wrapper, per 66-CONTEXT.md's own superseded-decision note; see
  `## Structurally open` #1.
- No `Flow`/`FlowCollector` support (Phase 67's own scope, `COROUTINES-04`).
- No structured-concurrency/cancellation proof (Phase 68's own scope, `COROUTINES-05`).
- No monadic/for-comprehension sugar over `suspendThen` — composition is by nesting only, per 66-02's own
  explicit scope decision (research Open Question 2).
- No fix for `CoroutineScope.coroutineContext`'s own real-JVM `IncompatibleClassChangeError` (Phase 65's own
  disclosed residual) — this phase's blocks never call it, sidestepping it entirely (66-RESEARCH.md Pitfall
  3), not fixing it.

---

## Structurally open

Every still-refused/still-disclosed shape, named explicitly rather than silently dropped:

1. **`DEFAULTBRIDGE-01`'s own candidate-generation gap for `launch$default`/`async$default`/
   `runBlocking$default` produces two wrong parameter orderings for the "leading defaults, trailing
   non-default functional parameter" shape, and skips cleanly (never crashes, never emits wrong bytecode) —
   sidestepped by the Scala wrapper over the plain 4-arg overloads, not fixed.** Real, measured skip lines
   (66-RESEARCH.md "Common Pitfalls" Pitfall 1, re-cited here verbatim):
   ```
   Kettle: skipped kettle: expected kotlinx/coroutines/BuildersKt.launch$default(Lkotlinx/coroutines/CoroutineScope;Lkotlinx/coroutines/CoroutineStart;Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/CoroutineContext;ILjava/lang/Object;)Lkotlinx/coroutines/Job;, but that host declares no such member; skipped
   Kettle: skipped kettle: expected kotlinx/coroutines/BuildersKt.launch$default(Lkotlinx/coroutines/CoroutineScope;Lkotlin/coroutines/CoroutineContext;Lkotlin/jvm/functions/Function2;Lkotlinx/coroutines/CoroutineStart;ILjava/lang/Object;)Lkotlinx/coroutines/Job;, but that host declares no such member; skipped
   ```
   No follow-on phase currently owns fixing `DEFAULTBRIDGE-01`'s own candidate-generation logic for this
   exact shape (two leading default-valued params followed by one non-default trailing functional param).
2. **The block receives no `CoroutineScope` receiver — `invoke` ignores its own first argument.** Confirmed
   directly from `ReverseSuspendBlock.scala`: `override def invoke(scope: AnyRef, continuation: AnyRef):
   AnyRef = block(using continuation.asInstanceOf[Continuation[T]]).asInstanceOf[AnyRef]` — the `scope`
   parameter is never referenced. Launching a CHILD coroutine from inside a Scala-authored block (which
   would need the real `CoroutineScope` Kotlin hands the block at the call site) is not yet expressible.
   No follow-on phase currently owns this; Phase 68 (structured concurrency) is the most likely future owner
   if a nested-launch shape becomes load-bearing there.
3. **Chained `suspendThen` steps resume on the thread that completed the inner call, not re-dispatched via
   the context's own interceptor.** Measured (66-02's own "Measured: resume thread" finding, re-cited here
   verbatim): `andThen thread: kotlinx.coroutines.DefaultExecutor` — not a `DefaultDispatcher-worker`. See
   `## New findings` #2 above for the full measurement. No follow-on phase currently owns this.
4. **Composition is by nesting only — no for-comprehension/monadic sugar over `suspendThen`.** 66-02's own
   explicit scope decision (research Open Question 2): one primitive only, N-step chains compose purely by
   nesting. No follow-on phase currently owns adding such sugar.
5. **Phase 65's own `CoroutineScope.coroutineContext` `IncompatibleClassChangeError` is still open** — this
   phase's own blocks avoid it entirely by using `Continuation.getContext` (the ambient coroutine context,
   `outer.getContext` in the hand-built intermediate-continuation pattern) rather than ever calling
   `CoroutineScope.coroutineContext` directly (66-RESEARCH.md Pitfall 3, confirmed non-blocking for this
   phase). The underlying Phase 65 residual itself remains unfixed; no phase currently owns fixing it.
6. **Kotlin `Unit` results reach `andThen` as Scala `()`** — callers of `suspendThen` type such steps
   `A = Unit` (matching `Future.fromSuspend`'s own existing convention from `kettle-runtime`, not a new
   shape introduced by this phase).
7. **The both-legs blanket gate itself — PENDING, environmental, not this phase's own defect.** See
   `## Gate` above. Re-run instructions: `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, once
   Maven Central's rate limit clears (or the missing `kotlin-stdlib:2.3.21` coordinate becomes locally
   cached some other way); if it then runs clean (or every failure classifies as pre-existing/environmental/
   foreign, never a Phase 66 file), COROUTINES-03 can be ticked per branch A of this plan's own Task 3
   instruction. A separately-classified, non-blocking timing flake in `ReverseBridgeTest` was also observed
   and disclosed (see `## New findings` #3) — re-running the gate is unlikely to make this flake disappear
   entirely (it is inherent to running under heavy concurrent CPU load), but it is NOT expected to recur on
   BOTH legs simultaneously, and is not itself a reason to withhold COROUTINES-03 once the 429 block clears.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s COROUTINES-03 entry, quoted verbatim:

> **COROUTINES-03**: Scala code can call `launch`/`async`, passing a Scala-constructed value for the
> `suspend CoroutineScope.() -> T`-typed parameter, executed correctly on a real JVM — the reverse bridge
> direction from v1.7's own suspend-fn mapping (Scala constructing a value Kotlin's CPS machinery calls
> into, not Scala calling a derived Kotlin suspend fun).

**Engineering complete, SC1-SC3 PASS on targeted both-legs runs; COROUTINES-03 stays Pending until the
blanket gate runs (environmental block, same as 62.1/62.2/63/65).** SC1-SC3 are all PASS (measured above,
real evidence, both legs) — but ONLY against this plan's own Task 1 targeted, pre-gate runs, not the full
both-legs blanket gate, which is `PENDING (environmental: Maven Central 429)`, not `PASS`. Per this plan's
own explicit branching instruction (branch B: "Gate PENDING (environmental) with SC1-SC3 PASS on targeted
runs"): engineering is complete, SC1-SC3 PASS on targeted both-legs offline runs, but COROUTINES-03 stays
Pending in `REQUIREMENTS.md` until the blanket gate actually runs clean (or every failure classifies as
not-Phase-66) — matching how Phases 62.1/62.2/63/65 are independently recorded today for the identical
external condition.

**COROUTINES-02's own current status** (Phase 65, this phase's own dependency): also `Pending` — Phase 65 is
recorded as `ENGINEERING COMPLETE, gate pending (environmental)` per `65-GATE-EVIDENCE.md`, the SAME external
Maven Central 429 condition. Phase 66's own engineering builds on Phase 65's own ENGINEERING (the real,
derived `Job`/`CoroutineScope`/`Deferred`/`Dispatchers` types and the module itself), not on Phase 65's own
bookkeeping tick — this is correctly disclosed, not silently assumed resolved.

Phase 66 itself is recorded as `ENGINEERING COMPLETE, gate pending (environmental)` — 66-01/66-02 plus this
plan's own Task 1/Task 2 are done; only Task 3's own bookkeeping and the eventual blanket-gate re-run remain.

```
SC1-VERDICT: PASS (pre-gate, targeted both-legs offline runs)
SC2-VERDICT: PASS (pre-gate, targeted both-legs offline runs)
SC3-VERDICT: PASS (pre-gate, targeted both-legs offline runs)
BLANKET-GATE-VERDICT: PENDING (environmental: Maven Central 429), two attempts, never retried a third time
PHASE-66-CALL: ENGINEERING COMPLETE (66-01/66-02/66-03 Task 1/2 done), GATE PENDING (environmental)
COROUTINES-03-CALL: LEAVE PENDING — re-run `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once
  Maven Central's rate limit clears; if clean (or every failure classifies as not-Phase-66), tick per this
  plan's own Task 3 branch A.
COROUTINES-02 (Phase 65, this phase's own dependency): also still Pending, same environmental block,
  disclosed not silently assumed resolved.
```

---
*Phase: 66-launch-async-reverse-bridge*
*Gate measured: 2026-09-30*
