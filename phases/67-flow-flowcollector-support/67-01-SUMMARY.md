---
phase: 67-flow-flowcollector-support
plan: 01
subsystem: coroutines-runtime
tags: [kotlinx-coroutines, flow, flowcollector, scala3, cps-bridge, suspend]

requires:
  - phase: 66-launch-async-reverse-bridge
    provides: suspendThen (generic multi-step suspend-chaining primitive), ReverseSuspendBlock convention,
      TestCoroutines.{freshScope, delay, awaitValue, awaitCompletion} test helpers
provides:
  - "ScalaFlowCollector[T]: a Scala class directly implementing the real, undereived
    kotlinx.coroutines.flow.FlowCollector[T] interface"
  - "Flow[T].collectFlow: a consumption extension that drives a real, undereived Flow.collect call with an
    explicit Continuation, exactly like TestCoroutines.delay's own call into DelayKt.delay"
  - "Flow[+T]/FlowCollector[-T] type aliases in dev.kettle.coroutines, following the Deferred[+T] convention"
  - "Real-JVM proof that a FlowCollector.emit body may itself suspend (composes with suspendThen unmodified)
    and that a failure inside a suspending emit body propagates as the same exception through
    Future.fromSuspend (Open Question 1, closed)"
affects: [67-02-flow-operator-support, 67-03-closing]

tech-stack:
  added: []
  patterns:
    - "Same-name collision avoidance: when a Kotlin interface declares a real member of a given name (measured
      via javap), a Scala extension of that SAME name is permanently unreachable by ordinary dot syntax --
      Scala resolves against the real member once one exists and never falls back to extension search, even
      when the call's argument list does not fit that member. Pick a distinct extension name instead
      (collectFlow, not collect)."

key-files:
  created:
    - kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/FlowCollector.scala
    - kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/Flow.scala
    - kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowCollectorTest.scala
  modified:
    - kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/types.scala

key-decisions:
  - "Named the consumption extension collectFlow, not collect, superseding the plan's own naming choice: the
    real, undereived kotlinx.coroutines.flow.Flow<T> interface declares an abstract collect(FlowCollector,
    Continuation) member (confirmed by 67-RESEARCH.md's own javap measurement). Scala 3's method-resolution
    order always tries a real member of the requested name FIRST and never falls back to extension search for
    that name on that receiver, even when the real member's arity does not match the call's argument list --
    contradicting the plan's stated assumption ('real members always win arity-based overload resolution over
    an extension of the same name, ... never collide'). Measured directly: even after Task 2's GREEN
    implementation existed, `flow.collect(v => ...)` still failed with 'Wrong number of parameters, expected:
    2' (the real member's arity), proving the identically-named extension was never reachable. Renaming to
    collectFlow (not a real member name) resolves correctly; callers now write flow.collectFlow(body)."
  - "ScalaFlowCollector[T]'s emit override follows ReverseSuspendBlock's own convention: body(value)(using
    continuation...).asInstanceOf[AnyRef] (a Scala Unit boxes to scala.runtime.BoxedUnit.UNIT, already proven
    harmless on a real JVM by every Phase 66 launch test whose block returns Unit)."
  - "Flow[+T]/FlowCollector[-T] use @uncheckedVariance: both are undereived raw classfile interop (no Kettle
    TASTY derivation at all), so scalac reads zero declaration-site variance from the plain .class bytecode,
    unlike Deferred[+T] which benefits from Kettle's own derived TASTY correctly encoding Kotlin's real out T."
  - "extends FlowCollector[T] (the alias) resolved cleanly as an inheritance target on both Scala legs -- the
    documented fully-qualified fallback was never needed."
  - "flow.collect(ScalaFlowCollector[T](body), continuation.asInstanceOf[kotlin.coroutines.Continuation[Any]])
    typechecked as written inside Flow.scala's own collectFlow body -- the documented wildcard-cast fallback
    was never needed."

patterns-established:
  - "Pattern: real-interface-member-name collision. Before naming a Scala extension identically to a Kotlin
    member, confirm via javap whether that name is a REAL abstract interface member (collision, pick a
    different name) versus a Kotlin-stdlib top-level/companion extension function like launch/async (no real
    member exists on the receiver type itself, so identical naming is safe)."

requirements-completed: [COROUTINES-04]

duration: 45min
completed: 2026-09-30
---

# Phase 67 Plan 1: FlowCollector/Flow.collectFlow Consumption Bridge Summary

**ScalaFlowCollector[T] directly implements the real kotlinx FlowCollector interface, and a renamed
`collectFlow` extension (not `collect` -- a real interface member collision, measured and fixed mid-plan)
drives Flow.collect end-to-end on a real JVM, including a suspending emit body and correct failure
propagation.**

## Performance

- **Duration:** 45 min
- **Started:** 2026-09-30T17:05:00Z (approx, first file read)
- **Completed:** 2026-09-30T17:50:00Z (approx)
- **Tasks:** 2
- **Files modified:** 4 (2 created production, 1 modified production, 1 created/then-revised test)

## Accomplishments
- `ScalaFlowCollector[T]` extends the real, undereived `kotlinx.coroutines.flow.FlowCollector[T]` directly --
  no `Function2`/erased-invoke bridge needed, confirming research's structural classification (ordinary
  suspend interface method, not a `launch`/`async`-shaped block parameter).
- `Flow[T].collectFlow` drives the real, undereived `Flow.collect(FlowCollector, Continuation)` call with an
  explicit `Continuation`, the same pattern as `TestCoroutines.delay`'s call into `DelayKt.delay`.
- Real-JVM proof, both Scala legs (3.3.8, 3.9.0): `flowOf(1,2,3)` collects in order; `emptyFlow()` completes
  with zero emissions; a suspending `emit` body (reusing Phase 66's `suspendThen`, unmodified) collects every
  value in order (Open Question 1 closed); a failure inside a suspending `emit` body propagates as the exact
  same exception through `Future.fromSuspend`.
- Zero `deriveCoroutinesSlice` changes, zero `build.gradle.kts` diff -- confirmed both by direct diff and by
  both legs' green test runs using the pre-existing derived slice.

## Task Commits

1. **Task 1: RED -- FlowCollectorTest.scala** - `7ea0362a` (test)
2. **Task 2: GREEN -- ScalaFlowCollector, Flow.collectFlow, type aliases** - `8cdc6a20` (feat)

_No separate REFACTOR commit: the GREEN implementation matched the plan's own illustrative code (modulo the
naming fix below), nothing further to clean up._

## Files Created/Modified
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/FlowCollector.scala` - `ScalaFlowCollector[T]`,
  a Scala class directly implementing `FlowCollector[T]`; `emit` composes with `suspendThen`
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/Flow.scala` - the `collectFlow` consumption
  extension wrapping the real `Flow.collect` call
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/types.scala` - added `Flow[+T]`/
  `FlowCollector[-T]` aliases with `@uncheckedVariance`
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowCollectorTest.scala` - 4 real-JVM tests
  (SC1 end-to-end collect, empty flow, suspending emit body, failure propagation)

## Decisions Made
See `key-decisions` in frontmatter. Most significant: the consumption extension is named `collectFlow`, not
`collect` as the plan specified, because `collect` collides with a REAL abstract member Kotlin's own
`Flow<T>` interface declares -- an identically-named Scala extension can never be reached by ordinary dot
syntax once a real member of that name exists on the receiver, regardless of argument-list fit. This
directly contradicts the plan's own stated assumption that "real members always win arity-based overload
resolution ... never collide" -- that claim does not hold for a genuine interface member (as opposed to
`launch`/`async`, which are themselves Kotlin-stdlib top-level extension functions with no real member on
`CoroutineScope` to collide with).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `collect` extension renamed to `collectFlow`: real-member/extension name collision**
- **Found during:** Task 2 (GREEN), confirmed by re-running the exact test suite after the initial
  `collect`-named implementation compiled cleanly on its own but the TEST's call sites
  (`flow.collect(v => ...)`) still failed with `Wrong number of parameters, expected: 2` -- the real 2-arg
  `Flow.collect(FlowCollector, Continuation)` member, not the new 1-arg-curried extension.
- **Issue:** The plan's own discretion-call text asserted arity-based overload resolution lets an
  identically-named extension coexist with a real member of differing arity. Scala 3's actual resolution
  order is name-based, not arity-based: once ANY member named `collect` exists on the receiver's static type,
  extension search for that name is never attempted, regardless of whether the real member's signature fits
  the call.
- **Fix:** Renamed the extension `def collect` to `def collectFlow` in `Flow.scala` (still internally calling
  the real, undereived `flow.collect(ScalaFlowCollector[T](body), continuation...)`, matching the plan's own
  `key_links` pattern verbatim). Updated `FlowCollectorTest.scala`'s four call sites from `flow.collect(...)`
  to `flow.collectFlow(...)`.
- **Files modified:** `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/Flow.scala`,
  `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowCollectorTest.scala`
- **Verification:** Both Scala legs green, 26/26 tests, zero failures/skips, including all 4 new
  `FlowCollectorTest` cases.
- **Committed in:** `8cdc6a20` (Task 2 commit; the rename was folded into GREEN before committing, since Task
  1's RED commit's test file needed the same follow-up edit to compile at all)

**2. [Rule 1 - Bug] `ListBuffer#+=` returns `this.type`, not `Unit` -- emit bodies need an explicit `()`**
- **Found during:** Task 2 (GREEN), first test run after the rename above: `Found: ListBuffer[Integer],
  Required: Unit | CoroutineSuspended` at the two non-suspending emit-body call sites and the one suspending
  one that records a value.
- **Issue:** `received += v` has static type `ListBuffer[Integer]` (the buffer itself, `this.type`), not
  `Unit`; the emit body's expected type is `Continuation[Unit] ?=> Unit | CoroutineSuspended`.
- **Fix:** Closed each such body with an explicit `; ()` (e.g. `v => { received += v; () }`).
- **Files modified:** `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowCollectorTest.scala`
- **Verification:** Both Scala legs green.
- **Committed in:** `8cdc6a20` (Task 2 commit)

**3. [Rule 1 - Bug] RED-phase test imports: added `scala.concurrent.Future`, kept the `Flow` type annotation
fully qualified**
- **Found during:** Task 1's own RED confirmation. The plan's listed import set omitted
  `scala.concurrent.Future` (needed for `Future.fromSuspend`), and a bare, unqualified `Flow[Integer]`
  annotation (referencing the not-yet-created `dev.kettle.coroutines.Flow` alias) produced `Not found: type
  Flow` with no further cascade, rather than any error mentioning `collect`.
- **Issue:** An import omission (test bug, unambiguous) plus a real, measured Scala 3 compiler behavior: an
  unresolved type annotation suppresses further errors on that expression (no secondary `collect`-related
  error appears), and even with a resolvable, fully-qualified `kotlinx.coroutines.flow.Flow[Integer]`
  annotation, the real error text is `Wrong number of parameters, expected: 2` (an arity mismatch against the
  real member), not `value collect is not a member of ...` as the plan's own RED-confirmation guidance
  anticipated.
- **Fix:** Added `scala.concurrent.Future` to the imports; annotated `flow` with the fully-qualified real type
  `kotlinx.coroutines.flow.Flow[Integer]` (valid and unchanged both before and after Task 2, since the
  alias is transparently equal to it).
- **Files modified:** `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowCollectorTest.scala`
- **Verification:** Manually confirmed the final RED compile fails with exactly 4 errors, all
  `Wrong number of parameters, expected: 2` at the four `.collect(...)` call sites -- zero errors referencing
  `FlowKt`, `flowOf`, `emptyFlow`, `suspendThen`, or `delay` (i.e., RED failed for the right, narrowly-scoped
  reason: the desired consumption mechanism does not exist yet). The plan's own automated grep check
  (`grep -qE "ScalaFlowCollector|collect is not a member"`) does NOT match this real error text; this is
  disclosed as a New Finding below rather than silently forced to pass.
- **Committed in:** `7ea0362a` (Task 1 commit)

---

**Total deviations:** 3 auto-fixed (all Rule 1 - Bug: a naming-collision fix that changes the plan's own
specified public API name, a Scala syntax/type fix, and two RED-phase test-file fixes disclosed together).
**Impact on plan:** The `collectFlow` rename is the only deviation with API-shape consequences -- `67-02` and
`67-03` (and any future caller) must use `flow.collectFlow(body)`, not `flow.collect(body)`, to consume a
`Flow` from Scala. All other deviations are internal test-file fixes with no API consequence.

## Issues Encountered

**New finding, not anticipated by `67-RESEARCH.md` or the plan:** the plan's discretion-call text ("real
members always win arity-based overload resolution over an extension of the same name ... never collide")
is incorrect for a genuine Kotlin interface member. Scala 3's extension-method resolution is strictly
name-based: if the receiver's static type has ANY member of the requested name, that member is used for
overload/type checking and extensions of the same name are never consulted, independent of whether the
actual argument list fits that member's arity or types. This is a general, reusable finding for any future
Kettle-facing Scala extension intended to mirror a REAL (not extension-shaped) Kotlin interface method by
name -- `launch`/`async` were safe precedents specifically because they are themselves Kotlin-stdlib
top-level extension functions (no member of that name exists on `CoroutineScope`'s own interface), not
because of any arity-based disambiguation. Carried forward for `67-02`: any further `Flow` operator wrapper
(e.g. `onEach`/`filter`) must be checked the same way before assuming its Scala-facing name can match the
real Kotlin name.

Separately (test-infrastructure-only, not a code defect): the RED-phase automated verify command specified
in `67-01-PLAN.md` (`grep -qE "ScalaFlowCollector|collect is not a member"`) does not match the real compiler
error text (`Wrong number of parameters, expected: 2`) for this plan's actual RED failure. RED was manually
confirmed correct (compilation fails, all 4 errors are at the 4 `.collect(...)` call sites, zero unrelated
symbol errors) before committing; disclosed here for the record since the literal automated check would not
have printed `RED-OK`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `ScalaFlowCollector[T]` and `Flow[T].collectFlow` are ready for `67-02`'s own `Flow` operator work
  (`onEach`/`filter`-style Pattern 2, per `67-01-PLAN.md`'s own scope note) -- callers collecting the
  operator's output should use `collectFlow`, not `collect`.
- `COROUTINES-04` intentionally NOT ticked in `REQUIREMENTS.md` -- only `67-03` (the closing plan) ticks it,
  after the gate, per this plan's own explicit instruction.
- No blockers. The real-member/extension-name-collision finding above should inform `67-02`'s own naming
  choices for whichever `Flow` operator it wraps.

---
*Phase: 67-flow-flowcollector-support*
*Completed: 2026-09-30*
