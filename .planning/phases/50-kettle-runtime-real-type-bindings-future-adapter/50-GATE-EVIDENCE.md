# Phase 50 Gate Evidence — kettle-runtime: Real Type Bindings & Future Adapter (SUSPEND-06/07)

**Measured:** 2026-09-24 (plans 50-01 through 50-03, closed by this plan 50-04) · **Requirements:**
SUSPEND-06, SUSPEND-07 · **Tools:** Gradle 9.6.1, Java 21, Kotlin 2.4.0, Scala 3 matrix: LTS leg 3.3.8 +
latest leg 3.9.0 (all four read from `gradle.properties`).

This is Phase 50's designated closing-plan gate (50-04), backing all four of `ROADMAP.md`'s "#### Phase
50" success criteria. Every quoted line below comes from a committed file under
`.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/`, named per quote —
never a paraphrase presented as measurement.

---

## SC1 — the module exists, builds cleanly, and stays pure

> A new `kettle-runtime` module (hand-written Scala 3, compiled by real `scalac`, depending only on
> `kotlin-stdlib` + the Scala 3 standard library — zero `kotlinx-coroutines-core` anywhere) exists and
> builds cleanly as part of the repo's own build.

## Verdict: PASS

From `evidence/50-04-gate-and-scope.txt`'s `## Machine-readable` block, verbatim:

```
BUILD-LTS: PASS
BUILD-LATEST: PASS
WHOLE-BUILD-CHECK-DRYRUN: PASS
DRYRUN-INCLUDES-RUNTIME-PURITY: yes
PURITY: PASS
COROUTINES-HITS-TOTAL: 0
RUNTIME-PROJECT-DEPS: 0
SCOPE-ENGINE-FILES: 0
```

`:kettle-runtime:clean :kettle-runtime:build --rerun-tasks` reached `BUILD SUCCESSFUL` from a genuinely
clean tree on both the latest leg (`-PscalaTestVersion=3.9.0`, 13s) and the LTS default leg (17s), each
running `checkRuntimePurity` as part of `check`. `./gradlew check --dry-run` configures every project in
the repo, including the newly-included `kettle-runtime`, with `:kettle-runtime:checkRuntimePurity`
appearing exactly once in that whole-build task graph (`grep -c` = 1) — the module is not merely
buildable in isolation, it configures cleanly as part of the repo's own full build. A direct dependency
scan of all four of the module's own classpaths (`compileClasspath`, `runtimeClasspath`,
`testCompileClasspath`, `testRuntimeClasspath`) found zero `kotlinx-coroutines` hits
(`COROUTINES-HITS-TOTAL: 0`), and `kettle-runtime/build.gradle.kts` declares zero `project(...)`
dependencies (`RUNTIME-PROJECT-DEPS: 0`) — this is not merely a currently-clean dependency tree, it is
the `checkRuntimePurity` guard's own falsified-then-reverted assertion from 50-01 (two real violations,
each proven to fail the build, then cleanly reverted). `SCOPE-ENGINE-FILES: 0` (re-verified below under
`## Frozen boundary`) confirms zero `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` files were
touched anywhere in this phase's own commits — the module really is independent of the mapper/pickler
chain, exactly as this phase's own goal states.

---

## SC2 — `Continuation[T]` / `COROUTINE_SUSPENDED` bound to the real types

> `Continuation[T]` and the `COROUTINE_SUSPENDED` sentinel are bound to the REAL
> `kotlin.coroutines.Continuation` interface and the real singleton via its real accessor — a
> reference-identity (`eq`) regression test against `IntrinsicsKt.getCOROUTINE_SUSPENDED()` passes.

## Verdict: PASS

From `evidence/50-04-gate-and-scope.txt`'s `## Machine-readable` block, verbatim:

```
IDENTITY-TESTS-LTS: 5/5
IDENTITY-TESTS-LATEST: 5/5
SENTINEL-VIA-INTRINSICSKT-ACCESSOR: yes
SENTINEL-UNAPPLY-USES-IF_ACMP: yes
NO-REIMPLEMENTED-CONTINUATION: yes
```

`Continuation[T]` is `type Continuation[T] = kotlin.coroutines.Continuation[T]` (50-02's own source) — a
pure alias, confirmed by this closing plan's own re-run of `ls
kettle-runtime/build/classes/scala/main/dev/kettle/runtime`: no `Continuation.class` file exists at all,
only the containing package object's own classes. `CoroutineSuspended.instance` is reached via
`MethodHandles.publicLookup().findStatic(classOf[IntrinsicsKt], "getCOROUTINE_SUSPENDED", ...)`, confirmed
by this plan's own fresh `javap -c -p -constants` decompilation of the compiled `.class` file:

```
      13: ldc           #36                 // class kotlin/coroutines/intrinsics/IntrinsicsKt
      15: ldc           #38                 // String getCOROUTINE_SUSPENDED
      22: invokevirtual #48                 // Method java/lang/invoke/MethodHandles$Lookup.findStatic:(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/MethodHandle;
```

— exactly the public accessor 49-GATE-EVIDENCE.md's own SC2 named for Phase 50 to consume
(`kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()`, a normal `invokestatic`-reachable
public facade, never `setAccessible`). `unapply` compiles to `if_acmpne` (`5: if_acmpne 12`), the JVM
reference-comparison opcode, not `invokevirtual ...equals` — `matching uses reference identity, not
equals()` is a real bytecode fact, not just a passing test name. `CoroutineSuspendedIdentityTest` (5
cases: identity with the real accessor, read-stability, a genuinely-suspending compiled function, a
synchronously-completing function, and rejection of an `equals()`-always-true object/string/`null`) is
5/5 on both Scala legs, re-measured from clean by this closing plan, not merely cited from 50-02.

---

## SC3 — the Future adapter resolves all three real CPS outcomes

> The `Future`-based adapter correctly resolves all three real CPS outcomes — synchronous success,
> synchronous throw, and asynchronous failure delivered later via `resumeWith(Result.failure(...))` on a
> different thread — each proven by its own dedicated test, not just the happy path.

## Verdict: PASS

From `evidence/50-04-gate-and-scope.txt`'s `## Machine-readable` block, verbatim:

```
OUTCOMES-TESTS-LTS: 5/5
OUTCOMES-TESTS-LATEST: 5/5
OUTCOME-SYNC-SUCCESS: PASS
OUTCOME-SYNC-THROW: PASS
OUTCOME-ASYNC-FAILURE: PASS
```

`FutureContinuationOutcomesTest` is 5/5 on both Scala legs, with each of the three named outcomes
carrying its own dedicated, separately-passing test case (JUnit XML, no `<failure>`/`<error>` child on
either leg):

| Criterion clause | Test case | Both legs |
|---|---|---|
| synchronous success | `synchronous success completes before callSuspend returns()` | PASS/PASS |
| synchronous throw | `synchronous throw fails the future with the original exception()` | PASS/PASS |
| asynchronous failure delivered later | `suspension then failure on another thread()` | PASS/PASS |

A fourth test (`suspension then success on another thread()`) and a fifth
(`implements the real kotlin Continuation interface()`) are present too but are not required by this
criterion's own three named outcomes; they are additional coverage, not padding used to inflate the
5/5 count — the three REQUIRED outcomes each have their own separately-identifiable, separately-passing
case, satisfying "each proven by its own dedicated test, not just the happy path" on its own terms.
`FutureContinuation` genuinely `implements kotlin.coroutines.Continuation<T>` (this plan's own fresh
`javap -p` decompilation, `## SC2` bytecode block of `evidence/50-04-gate-and-scope.txt`) and drives a
`scala.concurrent.Promise[T]` via `Promise.tryComplete`, so "resolves" means a real `Future` completion,
not merely "returns without throwing."

---

## SC4 — the double-`resumeWith` policy is deliberate and tested

> A deliberate double-`resumeWith` test exercises the adapter's chosen, explicitly documented policy
> (swallow-and-log or propagate) rather than crashing an unhandled background thread by accident of
> whichever `Promise` method happens to throw.

## Verdict: PASS

From `evidence/50-04-gate-and-scope.txt`'s `## Machine-readable` block, verbatim:

```
DOUBLE-RESUME-TESTS-LTS: 5/5
DOUBLE-RESUME-TESTS-LATEST: 5/5
```

The policy, quoted verbatim from `FutureContinuation.scala`'s own comment on the private
`complete(outcome: Try[T])` method both `resumeWith` and `callSuspend`'s synchronous path share:

> Kotlin does not enforce single resumption. The first outcome wins; any later one is logged as a warning
> and dropped, never thrown back into whichever thread delivered it.

This is the chosen "swallow-and-log" branch of the criterion's own named alternative
(swallow-and-log vs. propagate), stated in the source, not inferred from test behavior after the fact.
`DoubleResumeWithTest` (5 cases: a compiled callee that genuinely resumes twice via the real
`resumesTwice` fixture, a raw `FutureContinuation` resumed twice from a background thread in both
orderings — success-then-failure and failure-then-success — a callee that both resumes AND returns a
value, and a single-resume control that logs nothing) is 5/5 on both Scala legs, re-measured from clean
by this closing plan. The implementation route is `promise.tryComplete(outcome)` — `Promise.tryComplete`
never throws on an already-completed promise, it returns `false` — so "rather than crashing ... by
accident of whichever `Promise` method happens to throw" is satisfied by construction: the adapter never
calls the throwing `Promise.complete`/`Promise.success`/`Promise.failure` variants at all, only the
non-throwing `tryComplete`, with the discarded-`false` branch explicitly logging instead of ignoring
silently.

---

## Frozen boundary

Computed from `evidence/50-04-gate-and-scope.txt`'s scope proof, not asserted — attribution-filtered to
this phase's own commits (`BASE=fceda99c80b21afa3215f688e1374682f894b15b`).

```
SCOPE-PHASE-COMMIT-COUNT: 15
SCOPE-PHASE-FILES: 26
SCOPE-RUNTIME-MODULE-FILES: 12
SCOPE-ENGINE-FILES: 0
SCOPE-OTHER-MODULE-FILES: 0
SCOPE-OUTSIDE-ALLOWED-FILES: 0
SCOPE-REQUIREMENTS-EDITS-BY-PLANS-01-03: 0
SCOPE-ROADMAP-STATE-EDITS-BY-PLANS-01-03: 1
SCOPE-FOREIGN-COMMITS: 0
```

Every file this phase's own 15 attributed commits touched (26 total, listed in full in
`evidence/50-04-gate-and-scope.txt`'s `## Scope proof`) is under exactly three prefixes:
`kettle-runtime/` (12 files — the module's own build file, three main-source files, and its test tree),
`.planning/` (13 files — this phase's own plans/summaries/evidence), and the single top-level
`settings.gradle.kts` include line. Zero files anywhere else in the repo
(`SCOPE-OUTSIDE-ALLOWED-FILES: 0`), zero `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` files
(`SCOPE-ENGINE-FILES: 0`), zero foreign commits sharing this range (`SCOPE-FOREIGN-COMMITS: 0`), and zero
`REQUIREMENTS.md` edits by plans 50-01/02/03 (`SCOPE-REQUIREMENTS-EDITS-BY-PLANS-01-03: 0`) — no earlier
plan ticked SUSPEND-06/07 prematurely; each closing `docs(50-0N): complete ... plan` commit hand-edited
only `STATE.md` (`SCOPE-ROADMAP-STATE-EDITS-BY-PLANS-01-03: 1`, disclosed, not a violation — this phase's
own `important_context` explicitly permits the execute-plan workflow's own STATE.md progress updates).

---

## New findings

1. **`scalac` does not expose a static member a Java class inherits from a package-private superclass.**
   `IntrinsicsKt.getCOROUTINE_SUSPENDED()` does not compile from Scala. 50-02's own re-measurement,
   quoted from `evidence/50-02-sentinel-binding.txt`'s key-decisions: *"The direct call form
   (`IntrinsicsKt.getCOROUTINE_SUSPENDED()`) was re-measured in this plan's own execution and confirmed
   NOT to compile ('value getCOROUTINE_SUSPENDED is not a member of object
   kotlin.coroutines.intrinsics.IntrinsicsKt') — scalac does not expose static members inherited from a
   package-private Java superclass."* The binding instead reaches the same accessor through
   `MethodHandles.publicLookup().findStatic(...)`, the same route 49-GATE-EVIDENCE.md's own SC2 measured
   working without `setAccessible`.
2. **RESEARCH Pattern 1's `scalaVersion = scalaVersion` is a circular evaluation.** 50-01's own
   `key-decisions`/`tech-stack.patterns` record the working shape as *"`scala { scalaVersion = <local val
   NOT named scalaVersion> }` co-applied with `id("org.jetbrains.kotlin.jvm")` ... the local val must not
   shadow the extension property name or Gradle reports circular evaluation"* — naming the local val the
   same as the Gradle `scala` extension's own `scalaVersion` property self-references rather than reading
   the intended value.
3. **kctfork/kotlin-compiler would have put `kotlinx-coroutines` on `testRuntimeClasspath`.** 50-01's own
   `key-decisions`: *"No kctfork / kotlin-compiler dependency in kettle-runtime: both pull
   kotlinx-coroutines-core-jvm onto testRuntimeClasspath transitively, which would violate SC1's purity
   constraint."* The five Kotlin suspend fixtures 50-02 built (`syncSuccess`, `syncThrow`, `asyncSuccess`,
   `asyncFailure`, `resumesTwice`) are therefore ordinary compiled test sources, not `kctfork`-driven
   in-process compiles — the exact same COROUTINES-HITS-TOTAL: 0 purity constraint this closing plan
   re-measured PASS.
4. **A top-level opaque type's companion compiles to `CoroutineSuspended$package$CoroutineSuspended$`.**
   Confirmed by this plan's own `ls kettle-runtime/build/classes/scala/main/dev/kettle/runtime`:
   `CoroutineSuspended$package$CoroutineSuspended$.class` is the real, mangled class name a Kotlin caller
   must reference (with backticks around any Scala-illegal token) to reach the companion object directly
   from Kotlin source rather than through the Scala-side `MethodHandle`-based test support 50-02/50-03
   built. This is relevant to Phase 51's future emitter naming decisions, not a defect in this phase —
   `CoroutineSuspendedIdentityTest`'s own compiled Kotlin test code already demonstrates a working call
   shape through `ScalaSentinel` in `RuntimeTestSupport.kt`.

---

## What this phase did NOT do

- No `kettle-mapper` or `kettle-tasty-emitter` file was touched (`SCOPE-ENGINE-FILES: 0`) — nothing here
  derives a Scala facade for any Kotlin declaration.
- No derived facade anywhere in the repo references `kettle-runtime` yet — the module exists and is
  proven correct in isolation, exactly as this phase's own goal states, but nothing calls it from
  generated code.
- `kettle-runtime` is not published to `kettleTestRepo` or any other repository by this phase's own
  commits; it is built and tested in-place only.
- No `ExecutionContext`/`Future`-wrapper generation exists — those are the deferred `SUSPENDCTX-01` /
  `SUSPENDFUTURE-01` P2/P3 ergonomics requirements (`.planning/REQUIREMENTS.md`'s own "Ergonomics"
  section), explicitly out of this phase's scope.
- This closes the PHASE, not the milestone. v1.7 has seven phases (49-55); five remain unstarted after
  this plan (51-55). No milestone-completion tooling was run, and v1.7 is not declared shipped anywhere
  in this document or in the bookkeeping this plan's Task 3 performs.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s SUSPEND-06 and SUSPEND-07 entries, quoted verbatim:

> **SUSPEND-06**: A new `kettle-runtime` module provides `Continuation[T]` bound to the real
> `kotlin.coroutines.Continuation` interface and `COROUTINE_SUSPENDED` bound to the real
> `kotlin.coroutines.intrinsics` sentinel — real, callable JVM types, not reimplementations

> **SUSPEND-07**: `kettle-runtime` provides a `Future`-based adapter that drives a raw CPS call to
> completion: correctly distinguishes the "did not suspend" (real value, including boxed-primitive
> unboxing) and "did suspend, resumed later" (`COROUTINE_SUSPENDED` sentinel, reference-identity check)
> paths, and correctly propagates failure on BOTH the synchronous-throw path and the
> `resumeWith(Result.failure(...))`-after-suspension path

**SUSPEND-06 is backed by SC1 (module exists, builds cleanly, stays pure) + SC2 (real
`Continuation`/`COROUTINE_SUSPENDED` bindings, reference-identity tested).** Both measured `PASS` above.
SUSPEND-06's own wording names exactly the two things SC1/SC2 measure: a module exists
(`kettle-runtime`), `Continuation[T]` is bound to the real interface (confirmed: no `.class` file, a pure
alias to `kotlin.coroutines.Continuation[T]`), and `COROUTINE_SUSPENDED` is bound to the real intrinsic
sentinel via its real accessor (confirmed: `findStatic` against `IntrinsicsKt`, `getCOROUTINE_SUSPENDED`,
reference-identity `unapply` compiling to `if_acmpne`) — "real, callable JVM types, not reimplementations"
is exactly what "no `Continuation.class`" and "`implements kotlin.coroutines.Continuation<T>`" (the
adapter, SC2/SC3) both demonstrate.

**SUSPEND-07 is backed by SC3 (all three real CPS outcomes resolved) + SC4 (double-`resumeWith` policy
tested).** Both measured `PASS` above. SUSPEND-07's own wording names two distinguishing paths ("did not
suspend" vs. "did suspend, resumed later") and two failure-propagation paths (synchronous throw,
`resumeWith(Result.failure(...))`) — SC3's three dedicated outcome tests (`synchronous success`,
`synchronous throw`, `suspension then failure on another thread`) are exactly SUSPEND-07's four named
cases minus the fourth (suspend-then-resume-success), which SC3's own additional
`suspension then success on another thread()` test case (also 5/5, both legs) covers even though it is
not one of SC3's three REQUIRED clauses. The reference-identity check on `COROUTINE_SUSPENDED` SUSPEND-07
requires is SC2's own already-PASS finding, reused here rather than re-argued.

**The call: SUSPEND-06 is ticked `[x]`/Validated. SUSPEND-07 is ticked `[x]`/Validated.**

All four backing success criteria (SC1, SC2, SC3, SC4) measured `PASS`, each re-verified from clean by
this closing plan rather than merely cited from the construction plans. No blocking condition was found:
the module builds cleanly on both legs, purity is proven (not merely observed) by 50-01's own two
falsified-and-reverted violations, both bindings reach the real JVM types confirmed by fresh bytecode
inspection, and both requirements' own named clauses are demonstrated by dedicated, separately-passing
tests rather than incidental coverage.

```
SC1-VERDICT: PASS
SC2-VERDICT: PASS
SC3-VERDICT: PASS
SC4-VERDICT: PASS
SUSPEND-06-CALL: TICK
SUSPEND-07-CALL: TICK
```
