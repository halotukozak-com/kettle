---
phase: 82-arrow-package-facade-overload-matching-fix
plan: 02
subsystem: testing
tags: [kotlin, scala3, tasty, arrow-core, runtime-backing, default-arguments, junit5]

# Dependency graph
requires:
  - phase: 82-01
    provides: "the production fix to RuntimeBackingSpec.buildDefaultForwarder (runs in parallel; not yet merged when this plan executed)"
provides:
  - "A fresh, verbatim, classified (a)-(e) baseline of all 12 real-Arrow runtime-backing skips, identical on both Scala legs"
  - "Two RED real-Arrow tests in ArrowConsumerProofTest.kt proving MemoizedDeepRecursiveFunction is unbacked today, both at the skip-list level and at real JVM execution"
  - "The measured, working consumer call shape for a Kotlin suspend-extension FunctionN default-argument-dropped sibling from Scala 3 (MemoizedDeepRecursiveFunction[Int, Int]((scope, n, cont) => (n * 2).asInstanceOf[Object]))"
affects: ["82-03", "82-04"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "SAM-converting a Scala 3 lambda directly to a Kotlin kotlin.jvm.functions.FunctionN interface works for arbitrary arity (3-arg Function3 here), same as the existing 1-arg Function1 precedent in FunctionTypeAcceptanceTest, but the SAM's return type is the literal erased Object -- an Int-returning lambda body needs an explicit .asInstanceOf[Object] cast; Scala does not auto-box to satisfy a bare Object-typed abstract-method return."
    - "kotlin.DeepRecursiveKt.invoke(DeepRecursiveFunction, T): R compiles with NO Continuation parameter despite DeepRecursiveFunction.invoke being a suspend function in Kotlin source -- the deep-recursion trampoline is fully synchronous from the JVM ABI's perspective, so it is callable as a plain static method from Scala."

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt

key-decisions:
  - "Classified the baseline's two bare-Object-descriptor 'no such member' lines (ResultKt.flatMap(Function1)Object and RaiseKt.toResult()Object) as bucket (e) 'other' rather than folding them into bucket (c), since their own skip text never mentions Lkotlin/Result -- even though they are almost certainly a side effect of the same kotlin.Result-bridging mechanism as their bucket-(c) siblings."
  - "Reused ArrowConsumerProofTest's existing derived(tmp) helper (built for the Either/Option/Ior glue scenarios) for the end-to-end MemoizedDeepRecursiveFunction test instead of a narrower single-jar derivation, since MemoizedDeepRecursiveFunction needs the real arrow-core-jvm derived jar on the runtime classpath, which derived(tmp) already exposes via extraRuntimeJars."

patterns-established: []

requirements-completed: []  # ARROWFACADE-01 spans 82-01/82-02/82-03/82-04; only the closing plan (82-04) ticks it per kettle-gsd-plan-bookkeeping.

duration: 25min
completed: 2026-10-12
---

# Phase 82 Plan 02: Real-Arrow RED Proof for MemoizedDeepRecursiveFunction Summary

**Captured the fresh, classified 12-skip real-Arrow baseline (identical on both Scala legs) and added two RED tests proving `MemoizedDeepRecursiveFunction`'s reduced-arity default-argument sibling is unbacked today -- one at the skip-list level, one at real JVM execution with a measured, working Scala 3 consumer call shape.**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-10-12T18:57:20Z
- **Tasks:** 2
- **Files modified:** 1

## Accomplishments
- Baseline skip list captured fresh on both the default (3.9.0) and explicit `-PscalaTestVersion=3.3.8` legs: byte-identical 12-entry list on both legs, classified into buckets (a)-(e).
- Confirmed the in-scope line is live: `MemoizedDeepRecursiveFunction$default` is the sole bucket-(a) entry, matching the research's premise exactly -- no other entry falls in bucket (a).
- Added and drove RED two new `ArrowConsumerProofTest` tests against the unmodified tree, both failing for the correct in-scope reason on both legs, with the 8 pre-existing tests staying green.
- Measured and recorded the working Scala 3 consumer call shape for invoking a Kotlin suspend-extension FunctionN-parameter default-argument sibling and the real `kotlin.DeepRecursiveKt.invoke` helper -- needed verbatim by the GREEN plan (82-03) to confirm the fix without re-measuring.

## Task Commits

1. **Task 1: Fresh pre-fix baseline of the full real-Arrow skip list, both legs** - measurement only, no commit (recorded below and in this SUMMARY per the plan's own instruction).
2. **Task 2: RED real-Arrow tests -- MemoizedDeepRecursiveFunction is backed and executes** - `41ff6361` (test)

**Plan metadata:** (this commit, docs)

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` - added two tests: a skip-list RED check and an end-to-end real-JVM RED check for `MemoizedDeepRecursiveFunction`.

## Baseline skip list (pre-fix)

Command (3.9.0 leg, the implicit default since `kettleScalaLtsVersion`/`kettleScalaLatestVersion` are both pinned to `3.9.0` in `gradle.properties` today):
```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun --info
```
Command (3.3.8 leg, requested explicitly since it differs from the pinned default only via the override):
```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun --info -PscalaTestVersion=3.3.8
```

**Both legs: `BUILD SUCCESSFUL`, all 8 pre-existing tests PASSED (this baseline run predates adding the new RED tests).** The `ALL runtime-backing skips deriving real arrow-core-jvm (12): [...]` println line is **byte-identical** between the 3.9.0 and 3.3.8 logs (`diff` of the extracted lines: empty).

12 entries, classified by each entry's own "expected X, but that host declares Y" text:

| # | Member | Classification | Bucket |
|---|---|---|---|
| 1 | `Comparison$package$.sort` -- expected `sort(Comparable, [Object])List`, host declares (among others) `sort(Comparable, [Comparable])List` | vararg element bound erasure: `[Ljava/lang/Object;` vs `[Ljava/lang/Comparable;` | **(b)** |
| 2 | `MemoizedDeepRecursiveFunction$default` -- expected `(Function3, MemoizationCache, int, Object)`, host declares no such member | `$default` non-trailing descriptor order | **(a)** |
| 3 | `Result$package$.flatMap` -- expected `flatMap(Lkotlin/Result;, Function1)Lkotlin/Result;`, host declares `flatMap(Object, Function1)Object` | `kotlin.Result` direct-position | **(c)** |
| 4 | expected `ResultKt.flatMap(Function1)Object`, host declares no such member (bare-Object-descriptor) | other -- related to #3's Result-bridge family but this entry's own text shows no `Lkotlin/Result;` comparison | **(e)** |
| 5 | `RaiseKt$package$.result` -- expected `result(Function1)Lkotlin/Result;`, host declares `result(Function1)Object` | `kotlin.Result` direct-position | **(c)** |
| 6 | `RaiseKt$package$.toResult` (2-arg) -- expected `...Lkotlin/Result;`, host declares `...Object` | `kotlin.Result` direct-position | **(c)** |
| 7 | `RaiseKt$package$.toResult` (1-arg) -- expected `...Lkotlin/Result;`, host declares `...Object` | `kotlin.Result` direct-position | **(c)** |
| 8 | `RaiseKt$package$.getValue` -- expected `...Lscala/runtime/Nothing$;...`, host declares `...Ljava/lang/Void;...` | `kotlin.Nothing`/`Void` erasure | **(d)** |
| 9 | expected `RaiseKt.toResult()Object`, host declares no such member (bare-Object-descriptor) | other -- related to #6/#7's Result-bridge family but this entry's own text shows no `Lkotlin/Result;` comparison | **(e)** |
| 10 | `RaiseContextualKt$package$.result` -- expected `...Lkotlin/Result;`, host declares `...Object` | `kotlin.Result` direct-position | **(c)** |
| 11 | `RaiseContextualKt$package$.raise` -- expected `...Lscala/runtime/Nothing$;`, host declares `...Ljava/lang/Void;` | `kotlin.Nothing`/`Void` erasure | **(d)** |
| 12 | `RaiseContextualKt$package$.bind` -- expected `...Lkotlin/Result;...`, host declares (among others) no `Lkotlin/Result;`-typed overload | `kotlin.Result` direct-position | **(c)** |

**Bucket totals:** (a) = 1, (b) = 1, (c) = 6, (d) = 2, (e) = 2. Total = 12.

**Bucket (a) check (per the plan's own stop condition):** exactly one entry (`MemoizedDeepRecursiveFunction$default`) falls in bucket (a) on both legs -- the research premise holds on the current tree; no other entry needs to be added to the GREEN plan's in-scope clearance.

Verbatim bucket (a) entry (identical both legs):
```
kettle: expected arrow/core/MemoizedDeepRecursiveFunctionKt.MemoizedDeepRecursiveFunction$default(Lkotlin/jvm/functions/Function3;Larrow/core/MemoizationCache;ILjava/lang/Object;)Lkotlin/DeepRecursiveFunction;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
```

## Consumer shape measurement

Measured directly by compiling and running (no shape was assumed):

1. **Candidate A as drafted in the plan** (`(scope, n, cont) => Int.box(n * 2)`) was never tried verbatim -- `Int.box` is not a real Scala API. First real attempt used `(scope, n, cont) => n * 2` and failed to **compile**:
   ```
   -- [E007] Type Mismatch Error: .../MemoConsumer.scala:6:78
   6 |    val doubled = MemoizedDeepRecursiveFunction[Int, Int]((scope, n, cont) => n * 2)
     |                                                                              ^^^^^
     |Found:    Int
     |Required: Object
   ```
   The SAM target's abstract-method return type is the literal, un-erased-to-generic `Object` (not a type parameter Scala auto-boxes into); an `Int`-valued lambda body needs an explicit cast.

2. **Working shape** (final): `(scope, n, cont) => (n * 2).asInstanceOf[Object]`. This compiled successfully under `-Werror` and the test proceeded to real JVM execution, where it failed with:
   ```
   java.lang.NoSuchMethodError: 'kotlin.DeepRecursiveFunction arrow.core.MemoizedDeepRecursiveFunction$package$.MemoizedDeepRecursiveFunction(kotlin.jvm.functions.Function3)'
   ```
   This is the RED failure the plan requires: an execution-time error naming `MemoizedDeepRecursiveFunction` (not a compile-time typing error that would persist after the descriptor fix).

3. **`kotlin.DeepRecursiveKt.invoke(doubled, 21).toString`** needed no candidate iteration -- it compiled and was never reached at runtime (the facade call above throws first), but its compiled signature is worth recording for the GREEN plan: `javap` on the real `kotlin-stdlib-2.4.0.jar`'s `DeepRecursiveKt.class` shows `invoke(DeepRecursiveFunction, Object): Object` carries **no `Continuation` parameter** at all, despite `DeepRecursiveFunction.invoke` being declared `suspend` in Kotlin source -- the deep-recursion trampoline never genuinely suspends across the JVM ABI, so it is callable as an ordinary static method from Scala with no suspend-bridge machinery needed.

Final consumer source (as committed):
```scala
package kettle.consumer.arrow
import arrow.core.MemoizedDeepRecursiveFunction

object MemoConsumer {
  def run(): String = {
    val doubled = MemoizedDeepRecursiveFunction[Int, Int]((scope, n, cont) => (n * 2).asInstanceOf[Object])
    kotlin.DeepRecursiveKt.invoke(doubled, 21).toString
  }
}
```

## RED results

Command (per leg):
```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun -PscalaTestVersion=<leg>
```

### 3.9.0 leg (default)
- `BUILD FAILED`, 10 tests completed, 2 failed (the 2 new tests), 8 pre-existing tests PASSED.
- Verbatim failures (`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.ArrowConsumerProofTest.xml`):
  ```
  org.opentest4j.AssertionFailedError: expected MemoizedDeepRecursiveFunction's reduced-arity default overload to be runtime-backed; skipped: [kettle: expected arrow/core/MemoizedDeepRecursiveFunctionKt.MemoizedDeepRecursiveFunction$default(Lkotlin/jvm/functions/Function3;Larrow/core/MemoizationCache;ILjava/lang/Object;)Lkotlin/DeepRecursiveFunction;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped] ==> expected: <true> but was: <false>
  ```
  ```
  java.lang.NoSuchMethodError: 'kotlin.DeepRecursiveFunction arrow.core.MemoizedDeepRecursiveFunction$package$.MemoizedDeepRecursiveFunction(kotlin.jvm.functions.Function3)'
  ```

### 3.3.8 leg (explicit `-PscalaTestVersion=3.3.8`)
- `BUILD FAILED`, 10 tests completed, 2 failed (the 2 new tests), 8 pre-existing tests PASSED.
- Verbatim failures -- **byte-identical to the 3.9.0 leg's**:
  ```
  org.opentest4j.AssertionFailedError: expected MemoizedDeepRecursiveFunction's reduced-arity default overload to be runtime-backed; skipped: [kettle: expected arrow/core/MemoizedDeepRecursiveFunctionKt.MemoizedDeepRecursiveFunction$default(Lkotlin/jvm/functions/Function3;Larrow/core/MemoizationCache;ILjava/lang/Object;)Lkotlin/DeepRecursiveFunction;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped] ==> expected: <true> but was: <false>
  ```
  ```
  java.lang.NoSuchMethodError: 'kotlin.DeepRecursiveFunction arrow.core.MemoizedDeepRecursiveFunction$package$.MemoizedDeepRecursiveFunction(kotlin.jvm.functions.Function3)'
  ```

Note: the NoSuchMethodError is a raw JVM `Error`, not caught by `ConsumerJarOracle.assertRoundTripsAgainst`'s own `check(...)` guards (those only wrap compile failure and value-mismatch as `IllegalStateException`), so it propagates straight through the test's `try/catch IllegalStateException -> AssertionError` wrapper unmodified -- an acceptable RED shape per the plan: "an execution-time error ... naming MemoizedDeepRecursiveFunction", which this is.

**Commit:** `41ff6361` -- `test(82-02): RED real-Arrow MemoizedDeepRecursiveFunction backing and execution`

## Decisions Made
- Classified the two bare-Object-descriptor "no such member" skip lines as bucket (e) rather than folding them into bucket (c), per the plan's instruction to classify by each entry's own literal text (see Baseline table rows 4 and 9).
- Did not modify the try/catch wrapper pattern in Test 2 even though the real failure (`NoSuchMethodError`) bypasses it -- the wrapper still correctly handles the GREEN-path `IllegalStateException` cases (compile failure, value mismatch) once the fix lands, and today's RED failure is still accepted per the plan's acceptance criteria wording.

## Deviations from Plan

None requiring Rule 4. One in-flow correction during Task 2's measurement (explicitly anticipated and pre-authorized by the plan's own "MEASURE before settling the shape" instruction, not a deviation from the plan's intent):

**1. [Plan-anticipated measurement] `Int.box` is not a real Scala API; the SAM target needs an explicit `.asInstanceOf[Object]` cast**
- **Found during:** Task 2, step 2 (consumer shape measurement)
- **Issue:** The plan's own draft candidate A used `Int.box(n * 2)`, which does not exist in Scala. The first real compile attempt using a bare `n * 2` also failed: `Found: Int, Required: Object` -- Scala does not auto-box to satisfy a literal `Object`-typed SAM return.
- **Fix:** Changed the lambda body to `(n * 2).asInstanceOf[Object]`, which compiled successfully.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`
- **Verification:** Compile succeeded; the test proceeded to real JVM execution and failed with the expected `NoSuchMethodError`, confirmed on both Scala legs.
- **Committed in:** `41ff6361` (Task 2 commit; this was resolved before the task's single commit, not a separate fix-up commit)

---

**Total deviations:** 0 requiring Rule 1-4 escalation; 1 plan-anticipated measurement resolved inline per the plan's own explicit instructions.
**Impact on plan:** None -- the plan explicitly anticipated needing to measure and iterate on this exact shape.

## Issues Encountered
None beyond the anticipated shape measurement above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- The GREEN plan (82-03) has, verbatim: the full 12-entry classified baseline to diff against, the exact RED failure messages both legs must flip to GREEN, and the measured, working consumer call shape (`(scope, n, cont) => (n * 2).asInstanceOf[Object]`, `kotlin.DeepRecursiveKt.invoke` with no Continuation param) -- no re-measurement needed.
- No production code was touched by this plan (`git diff --stat HEAD~1 -- '*/src/main/*'` is empty); the fix itself is 82-01's/82-03's responsibility.
- Per `kettle-gsd-plan-bookkeeping`, `requirements-completed` is intentionally empty here -- ARROWFACADE-01 is only ticked by the closing plan (82-04).

## Self-Check: PASSED

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` -- FOUND
- `.planning/phases/82-arrow-package-facade-overload-matching-fix/82-02-SUMMARY.md` -- FOUND
- Commit `41ff6361` -- FOUND in `git log --oneline --all`
- `git diff --stat HEAD~1 -- '*/src/main/*'` -- empty (no production code touched)

---
*Phase: 82-arrow-package-facade-overload-matching-fix*
*Completed: 2026-10-12*
