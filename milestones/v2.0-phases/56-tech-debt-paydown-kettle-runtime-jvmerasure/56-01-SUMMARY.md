---
phase: 56-tech-debt-paydown-kettle-runtime-jvmerasure
plan: 01
subsystem: compiler-internals
tags: [kotlin, scala3, tasty, coroutines, jvm-erasure, kettle-runtime, kettle-mapper]

# Dependency graph
requires:
  - phase: 53-suspend-class-interface-members
    provides: original disclosure of the Unit-boxing gap (SC2 finding)
  - phase: 54-overloaded-suspend-non-suspend-pairs
    provides: the pinned tally-pair overloadKey regression test, harmless-today reasoning
provides:
  - "FutureContinuation.complete normalizes kotlin.Unit.INSTANCE to Scala's real () via eq-based identity check"
  - "JvmErasure.overloadKey includes trailingUsingParam, so suspend/non-suspend twins never collide on the erased-signature key"
affects: [65-coroutines-02, 66-coroutines-03, 67-coroutines-04, 68-coroutines-05, 69-coroutines-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "eq-based reference-identity singleton normalization at the single choke-point (complete), not at every call site"
    - "listOfNotNull(...) append idiom keeps a computed key byte-identical when the new input is null"

key-files:
  created: []
  modified:
    - kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala
    - kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt
    - kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt

key-decisions:
  - "Fixed RUNTIME-01 inside complete (not resumeWith alone), since fromSuspend's did-not-suspend fast path calls complete directly and never invokes resumeWith"
  - "Used eq (AnyRef reference identity) exclusively for the Unit-singleton check, never isInstanceOf/==/equals, since both kotlin.Unit and Scala's boxed Unit pass an isInstanceOf[Unit] check"
  - "Cast the ambient Continuation `c` to Continuation[Any] at both Unit-fixture call sites (a measured, not-in-plan-text adjustment) because Scala's Unit type doesn't satisfy Kotlin's Continuation<? super kotlin.Unit> bound the way boxed Integer/Int already do for the existing non-Unit fixtures"

patterns-established:
  - "Reading a resumed value's true runtime identity through a Future[Any]-typed helper, never through a T-typed (esp. Unit-typed) expression, to avoid Scala's own Unit-adaptation masking a bug"

requirements-completed: []  # Deliberately NOT ticked here - RUNTIME-01/ERASURE-01 are ticked in 56-02, the phase's closing plan, per this plan's own explicit instruction.

# Metrics
duration: 30min
completed: 2026-09-28
---

# Phase 56 Plan 01: Tech-Debt Paydown (kettle-runtime + JvmErasure) Summary

**Fixed two root-caused v1.7 carryover bugs test-first: `FutureContinuation.complete` now converts Kotlin's real `Unit` singleton to Scala's `()` via `eq`-based identity, and `JvmErasure.overloadKey` now includes the trailing `using Continuation` parameter so suspend/non-suspend twins never collide on their erased-signature key.**

## Performance

- **Duration:** ~30 min (first RED commit 10:53:41+02:00 to last GREEN commit 11:23:07+02:00)
- **Tasks:** 2 completed
- **Files modified:** 5

## Accomplishments
- `Future.fromSuspend[Unit]`'s did-not-suspend fast path and its suspended-then-resumed path both now resolve holding `scala.runtime.BoxedUnit.UNIT`, not `kotlin.Unit.INSTANCE`, proven by reference-identity assertions read through a `Future[Any]`-typed helper (immune to Scala's own Unit-adaptation).
- `JvmErasure.overloadKey` now distinguishes a suspend fn from a same-own-params non-suspend twin by the trailing `Continuation` descriptor, closing the collision gap before `COROUTINES-02..06` builds new suspend-shaped synthesized forwarders on top of it.
- Every pre-existing test in both modules stays green: 17/17 in `kettle-runtime` (14 pre-existing + 3 new), 271/271 in `kettle-mapper` (edited in place, none added), on both the default and `-PscalaTestVersion=3.3.8` legs.

## Task Commits

Each task was committed atomically (TDD: RED test commit, then GREEN fix commit):

1. **Task 1: RUNTIME-01 — Unit fixtures, failing identity tests, then the `complete()` fix**
   - `74c5c588` (test) - failing Unit-identity tests for `Future.fromSuspend`
   - `40a3a838` (fix) - normalize `kotlin.Unit` to Scala unit in `FutureContinuation.complete`
2. **Task 2: ERASURE-01 — flip the pinned `tally` test RED, then include `trailingUsingParam` in `overloadKey`**
   - `77bd0015` (test) - require `overloadKey` to distinguish suspend twins by trailing `Continuation`
   - `f9f5e973` (fix) - include trailing `using Continuation` in `JvmErasure.overloadKey`

_Note: both tasks were `tdd="true"`, so each has a RED test commit followed by a GREEN fix commit, no separate metadata commit for this non-closing plan._

## RED evidence

**RUNTIME-01** — `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.FutureContinuationOutcomesTest"` before the fix, both new Unit tests FAILED with the predicted shape:

```
FutureContinuationOutcomesTest > synchronous Unit success resumes with Scala's unit singleton, not kotlin Unit() FAILED
    org.opentest4j.AssertionFailedError: expected: <()> but was: <kotlin.Unit>
        at ... FutureContinuationOutcomesTest.scala:82

FutureContinuationOutcomesTest > suspended Unit success resumed on another thread resumes with Scala's unit singleton() FAILED
    org.opentest4j.AssertionFailedError: expected: <()> but was: <kotlin.Unit>
        at ... FutureContinuationOutcomesTest.scala:95

8 tests completed, 2 failed
```

The third (equals-trap) test, `` `only the kotlin Unit singleton itself is converted, not a value that merely equals it` ``, PASSED before the fix, as expected (no `complete` logic exists yet to defeat).

**ERASURE-01** — `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` before the fix, both the `tally` and `edge` assertions FAILED:

```
tally pair (SuspendMappingTest.kt:302):
org.opentest4j.AssertionFailedError: the trailing Continuation must distinguish the suspend twin
    ==> expected: not equal but was: <tally(Ljava/util/List;)>

edge pair (SuspendMappingTest.kt:328):
org.opentest4j.AssertionFailedError: expected: <edge(Lkotlin/coroutines/Continuation;)> but was: <edge()>

17 tests completed, 2 failed
```

## GREEN evidence

**kettle-runtime**, default leg (`./gradlew :kettle-runtime:test`): 17 tests, 0 failures, 0 errors (8 `FutureContinuationOutcomesTest` + 4 `CoroutineSuspendedIdentityTest` + 5 `DoubleResumeWithTest`).

**kettle-mapper**, default leg (`./gradlew :kettle-mapper:test`): 271 tests, 0 failures, 0 errors — same count as the 55-GATE-EVIDENCE.md baseline (tests were edited in place, not added).

**Both legs together** (`./gradlew :kettle-runtime:test :kettle-mapper:test`): BUILD SUCCESSFUL.

**LTS Scala leg** (`./gradlew :kettle-runtime:test :kettle-mapper:test -PscalaTestVersion=3.3.8 --rerun-tasks`): BUILD SUCCESSFUL, XML sums confirm `kettle-runtime` 17/0/0 and `kettle-mapper` 271/0/0 again.

## Files Created/Modified
- `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` - `complete` now normalizes a `kotlin.Unit.INSTANCE`-identical resumed value to Scala's real `()`
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt` - added `syncUnit()` and `asyncUnit(gate, resumer)` compiled Kotlin fixtures
- `kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala` - added `rawValue` helper plus three new identity tests (sync Unit, async Unit, equals-trap)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` - `overloadKey` appends `listOfNotNull(def.trailingUsingParam)` before computing descriptors
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` - flipped the pinned `tally`-pair test to `assertNotEquals` with an exact-shape pin, and pinned the `edge`-pair post-fix key convergence

## Decisions Made
- Fixed `RUNTIME-01` inside `complete` (the single choke point both the fast `fromSuspend` path and the suspended `resumeWith` path funnel through), not inside `resumeWith` alone — matches the plan's and research's explicit reasoning.
- Used `eq` exclusively for the singleton check, never `isInstanceOf`/`==`/`equals`, mirroring the existing `CoroutineSuspended.unapply` idiom in the same module.
- `overloadKey`'s new segment uses `listOfNotNull(def.trailingUsingParam)` (matching the existing `listOfNotNull(def.receiverParam)` idiom already in the same function), so the appended segment is genuinely empty — not a placeholder — for every non-suspend `Scala3DefDef`, keeping every existing non-suspend call site byte-identical.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Cast the ambient `Continuation` to `Continuation[Any]` at both new Unit-fixture call sites**
- **Found during:** Task 1, RED step (writing the two new Unit tests)
- **Issue:** `Future.fromSuspend[Unit] { c ?=> SuspendFixtureKt.syncUnit(c) ... }` failed to compile: `c`'s static type is `dev.kettle.runtime.Continuation[Unit]` (Scala's `Unit`), but the compiled Kotlin fixture requires `kotlin.coroutines.Continuation[? >: kotlin.Unit]` — Scala's `Unit` and Kotlin's `Unit` are unrelated classes at the Scala type-checker level (unlike the existing `Int`/`Integer` fixtures, where both languages agree on `java.lang.Integer` in generic position). This is a genuinely different failure mode than the plan's own anticipated fallback (which addressed a possible *return-type* cast failure, not an *argument-passing* type mismatch).
- **Fix:** Cast the ambient continuation at the two Unit-fixture call sites: `SuspendFixtureKt.syncUnit(c.asInstanceOf[Continuation[Any]])` / `SuspendFixtureKt.asyncUnit(gate, resumer, c.asInstanceOf[Continuation[Any]])`. `Continuation[-T]` is contravariant (`@uncheckedVariance`), so `Continuation[Any]` satisfies Kotlin's `Continuation<? super Unit>` bound at the JVM boundary with no runtime behavior change — the same object flows through either way.
- **Files modified:** `kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala` (test-only; no production code affected)
- **Verification:** `./gradlew :kettle-runtime:compileTestScala` succeeded; the resulting RED run then showed the expected `expected: <()> but was: <kotlin.Unit>` failures, confirming the cast didn't mask the bug
- **Committed in:** `74c5c588` (Task 1 RED commit)

**2. [Rule 3 - Blocking] Added the plan's own step-3 `edge`-pair assertions in a follow-up edit before the RED-confirmation run**
- **Found during:** Task 2, RED step
- **Issue:** The first RED run (`./gradlew :kettle-mapper:test --tests SuspendMappingTest`) showed only the `tally` test failing; the `edge`-pair assertions specified in the plan's action step 3 had not yet been added at that point in execution, so the edge-pair pre-fix failure wasn't yet demonstrated.
- **Fix:** Added the two `assertEquals` lines to the `` `a non-suspend twin taking an ordinary Continuation param and a zero-arg suspend fun both survive mapping` `` test exactly as the plan specifies, then re-ran; both the `tally` and `edge` assertions failed pre-fix as expected.
- **Files modified:** `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt`
- **Verification:** Re-run confirmed 2 failures pre-fix (both pinned in `## RED evidence` above); 0 failures post-fix.
- **Committed in:** `77bd0015` (Task 2 RED commit) — the addition landed in the same RED commit, no separate commit needed since the fix commit hadn't happened yet.

---

**Total deviations:** 2 auto-fixed (both Rule 3 - blocking; both test-only, zero production-code impact beyond what the plan already specified).
**Impact on plan:** No scope creep. Deviation 1 is a genuinely new measured finding (Scala/Kotlin `Unit` type mismatch at the argument-passing site, distinct from the plan's anticipated return-type-cast fallback) worth flagging for any future Scala-side Unit-typed suspend-fixture test. Deviation 2 is pure execution-ordering (the plan's own step 3 was applied slightly out of order relative to the first verification run, then corrected before drawing any RED conclusion).

## New findings

- **Edge-pair key convergence (pinned, not a contradiction):** the `edge` pair (`edge(c: Continuation<Int>): String` vs zero-arg `suspend fun edge(): Int`) now SHARES an `overloadKey` (`edge(Lkotlin/coroutines/Continuation;)`) post-fix, since the plain fn's own `Continuation<Int>` param and the suspend fn's synthesized trailing `Continuation` both erase identically. This is harmless and pinned by the test's own added assertion: `resolveDefaultOverloadCollisions` only ever drops a `defaultForward`-carrying synthesized overload, never a real user-declared collision like this one, so both members are kept regardless of the shared key.
- **Scala `Unit` vs Kotlin `Unit` argument-passing mismatch (measured, see Deviation 1 above):** unlike every other existing fixture (`Int`/`Integer` align identically across both languages in generic position), a Scala-side test driving a `Unit`-returning compiled Kotlin suspend fun through the ambient `Continuation[T] ?=> ...` context function must cast the continuation itself (`c.asInstanceOf[Continuation[Any]]`) at the fixture call site — the plan's own anticipated fallback (a return-type cast) did not apply; the actual failure was at the argument-passing site instead. This is worth flagging for `COROUTINES-02..06`, which will likely need this same idiom for any Scala-side `Unit`-returning suspend test.
- No literal deviations were needed for the `descriptorOf`-produced `Continuation` literal — `Lkotlin/coroutines/Continuation;` matched exactly as the research predicted, for both the `tally` suspend key and the `edge` convergence.

## Issues Encountered
None beyond the two auto-fixed deviations documented above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Both v1.7 carryover tech-debt items (`RUNTIME-01`, `ERASURE-01`) are closed with real regression coverage on both CPS paths and both overload-collision shapes; `COROUTINES-02..06` (Phases 65-69) can now build on `FutureContinuation`/`overloadKey` without inheriting either gap.
- Requirements `RUNTIME-01`/`ERASURE-01` are deliberately left unticked in `.planning/REQUIREMENTS.md` — per this plan's explicit instruction, `56-02` (the phase's closing plan) makes that call on the full gate, not this plan.
- No blockers for `56-02`.

---
*Phase: 56-tech-debt-paydown-kettle-runtime-jvmerasure*
*Completed: 2026-09-28*

## Self-Check: PASSED

All 5 modified files and the SUMMARY.md itself confirmed present on disk; all 4 task commits (`74c5c588`, `40a3a838`, `77bd0015`, `f9f5e973`) confirmed present in git history.
