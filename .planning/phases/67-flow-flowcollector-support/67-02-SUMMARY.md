---
phase: 67-flow-flowcollector-support
plan: 02
subsystem: coroutines-runtime
tags: [kotlinx-coroutines, flow, onEach, reified, scala3, cps-bridge, scalaOracle]

requires:
  - phase: 67-flow-flowcollector-support
    provides: "ScalaFlowCollector[T], Flow[T].collectFlow, Flow[+T]/FlowCollector[-T] type aliases (67-01);
      the collectFlow naming-collision finding this plan's own onEach naming choice was checked against"
provides:
  - "FlowOperatorBlock[T, R]: a new value-threading Function2 bridge for onEach/filter/map-shaped Flow
    operators -- threads the emitted value to the block, unlike ReverseSuspendBlock which discards its
    first invoke argument"
  - "Flow[T].onEach: a real, non-reified Flow operator exercised end-to-end on a real JVM, both Scala legs"
  - "FlowKt.filterIsInstance's reified overload confirmed unreachable from Scala TWO independent ways:
    compile-time (a real, isolated Scala 3 compiler invocation via kettle-testkit's ScalaOracle) and
    runtime (a reflection-forced UnsupportedOperationException naming 'reified')"
  - "kettle-coroutines-runtime's own scalaOracle Gradle configuration + kettle.scalaOracle.classpath/version/
    kettle.coroutines.testClasspath system properties, reusing kettle-testkit's ScalaOracle directly"
affects: [67-03-closing]

tech-stack:
  added: []
  patterns:
    - "Kotlin object member access from Scala: a Kotlin `object`'s ordinary (non-@JvmStatic) members are
      INSTANCE methods on the synthesized singleton class, not static forwarders. Kotlin source calls them
      as bare `Object.member(...)` because the Kotlin compiler inserts the `.INSTANCE` access implicitly;
      Scala does not, and must write `Object.INSTANCE.member(...)` explicitly. Likewise, a Kotlin data
      class's properties are only reachable from Scala via their JVM getter names (getSuccess/getOutput/...),
      never as bare Scala-style field access, unless the class has gone through Kettle's own derivation."
    - "Scoping a probe/oracle classpath: when reusing a shared test-compiler oracle (ScalaOracle) from a new
      module, feed it that module's MAIN source set runtime classpath, not its TEST runtime classpath, if
      the module's own test dependencies (here, kettle-testkit -> tasty-query) carry a DIFFERENT compiler/
      library version than the oracle's own isolated jars -- mixing two different scala3-library versions on
      one classpath produces a real dotc 'package and object with same name' crash."

key-files:
  created:
    - kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/FlowOperatorBlock.scala
    - kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/FlowOperators.scala
    - kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowOperatorTest.scala
    - kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowReifiedNegativeControlTest.scala
  modified:
    - kettle-coroutines-runtime/build.gradle.kts

key-decisions:
  - "FlowKt.onEach(flow, FlowOperatorBlock[T, Unit](block)) does NOT typecheck as written for an extension's
    own abstract type parameter T (unlike the research spike's concrete Integer leg) -- the Function2
    argument needs an explicit cast to the exact wildcard-matching type
    kotlin.jvm.functions.Function2[? >: T, ? >: kotlin.coroutines.Continuation[? >: kotlin.Unit], ?].
    A bare AnyRef cast and a Function2[?, ?, ?] cast both failed; only the precise wildcard-bounded type
    satisfied FlowKt.onEach's own Java wildcard-heavy generic signature. The cast lives inside the wrapper,
    never at call sites."
  - "ScalaOracle.INSTANCE.compile(...), not ScalaOracle.compile(...): ScalaOracle is a Kotlin object whose
    compile member is an ordinary instance method (no @JvmStatic), so Kotlin's own compiler-inserted
    INSTANCE access does not carry over to Scala source -- confirmed via javap (INSTANCE field + instance
    method, no static compile forwarder)."
  - "ScalaCompileResult.getSuccess/getOutput, not .success/.output: a plain (non-derived) Kotlin data class's
    properties are only visible to Scala as their real JVM getter methods -- confirmed via javap."
  - "kettle.coroutines.testClasspath is wired from sourceSets.main.get().runtimeClasspath, not
    sourceSets.test.get().runtimeClasspath: the test runtime classpath transitively carries kettle-testkit's
    own tasty-query dependency, which pulls in scala3-library 3.8.3 (per ScalaOracle.kt's own doc comment);
    combined with ScalaOracle's own isolated scala3-library jar for the active leg (3.3.8 on the LTS leg),
    dotc throws 'package scala contains object and package with same name: caps' -- measured directly,
    reproduced then fixed by narrowing the classpath to the main source set (derived coroutines jar +
    kotlinx-coroutines-core-jvm + kotlin-stdlib only, which is everything Probe.scala's
    kotlinx.coroutines.flow.Flow/FlowKt references need)."

patterns-established:
  - "Pattern: Kotlin object member access from Scala requires explicit .INSTANCE (see tech-stack.patterns)."
  - "Pattern: scope a reused test oracle's extra classpath to the narrowest source set that actually has
    what the probed snippet needs, not the consuming module's own full test classpath, to avoid transitively
    dragging in a DIFFERENT version of the oracle's own compiler/library jars."

requirements-completed: [COROUTINES-04]

duration: 50min
completed: 2026-09-30
---

# Phase 67 Plan 2: FlowOperatorBlock/onEach and the ScalaOracle Reified Negative Control Summary

**A new value-threading `Function2` bridge (`FlowOperatorBlock`) backs a real `Flow[T].onEach` proven
end-to-end on a real JVM, while `FlowKt.filterIsInstance`'s `reified` overload is confirmed unreachable from
Scala two independent ways -- compile-time via `kettle-testkit`'s reused `ScalaOracle`, runtime via a
reflection-forced `UnsupportedOperationException`.**

## Performance

- **Duration:** 50 min
- **Started:** 2026-09-30T18:05:00Z (approx, first file read)
- **Completed:** 2026-09-30T18:55:00Z (approx)
- **Tasks:** 2
- **Files modified:** 5 (2 created production, 2 created test, 1 modified build script)

## Accomplishments
- `FlowOperatorBlock[T, R]` -- a new `Function2` sibling to `ReverseSuspendBlock` that THREADS its first
  `invoke` argument (the emitted value) to the block, rather than discarding it -- backs `onEach`/`filter`/
  `map`-shaped operators alike (only `onEach`, `R = Unit`, is wired by this plan).
- `Flow[T].onEach` calls the real, undereived `FlowKt.onEach` end-to-end: a real JVM run observes every
  emitted value through the new bridge BEFORE the value reaches the downstream `collectFlow` consumer, in
  order, both Scala legs.
- `FlowKt.filterIsInstance`'s `reified` overload confirmed unreachable from Scala TWO independent ways: a
  real, isolated Scala 3 compiler invocation (via `kettle-testkit`'s `ScalaOracle`, reused directly, zero
  duplication) fails to compile a minimal source-level call with the exact measured "not enough arguments"
  text; a reflection-forced direct invocation of the real 0-arg synthetic overload throws
  `UnsupportedOperationException` naming "reified".
- Zero Reactive-Streams-shaped vocabulary (`Subscription`/`Subscriber`/`Publisher`/`request(`) anywhere in
  this phase's facade files, confirmed structurally.
- `kettle-coroutines-runtime`'s own `scalaOracle` Gradle configuration + test dependency on `kettle-testkit`,
  mirroring `kettle-testkit`'s own wiring exactly, scoped down to the two system properties this module
  needs.

## Task Commits

1. **Task 1: RED -- FlowOperatorTest.scala, FlowReifiedNegativeControlTest.scala** - `5f8e050f` (test)
2. **Task 2: GREEN -- FlowOperatorBlock, FlowOperators (onEach), scalaOracle wiring** - `7dce74af` (feat)

_No separate REFACTOR commit: the GREEN implementation's own real-finding fixes (cast shape, `.INSTANCE`,
getter names, classpath scoping) were all folded into the single GREEN commit before it went green, nothing
further to clean up._

## Files Created/Modified
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/FlowOperatorBlock.scala` -
  `FlowOperatorBlock[T, R]`, the value-threading `Function2` bridge
- `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/FlowOperators.scala` - the `onEach`
  extension wrapping the real `FlowKt.onEach`
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowOperatorTest.scala` - 2 real-JVM tests
  (`onEach` end-to-end, reflection-forced reified throw)
- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowReifiedNegativeControlTest.scala` - 1
  real-compiler test (compile-time reified unreachability)
- `kettle-coroutines-runtime/build.gradle.kts` - new `scalaOracle` configuration, `testImplementation` on
  `:kettle-testkit`, a second `jvmArgumentProviders` entry for `kettle.scalaOracle.classpath`/`.version`/
  `kettle.coroutines.testClasspath`

## Decisions Made
See `key-decisions` in frontmatter. Most significant: two genuinely new Kotlin-interop findings (Kotlin
`object` member access needs explicit `.INSTANCE`; a plain Kotlin data class's properties need explicit
getter calls from Scala) plus one classpath-scoping finding (feed the oracle the MAIN, not TEST, source
set's runtime classpath to avoid a real `scala3-library` version collision) -- all found and fixed within
Task 2's GREEN phase, all Rule 1 (Bug) per the deviation rules.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `FlowKt.onEach`'s second argument needs an explicit wildcard-matching cast, not a
return-side `.asInstanceOf[Flow[T]]`**
- **Found during:** Task 2 (GREEN), first `compileScala` attempt after creating `FlowOperatorBlock.scala`/
  `FlowOperators.scala`.
- **Issue:** The plan anticipated a possible cast on the RETURN value (`.asInstanceOf[Flow[T]]`, matching
  `Builders.scala`'s `async[T]` precedent) if `FlowKt.onEach(flow, FlowOperatorBlock[T, Unit](block))` didn't
  typecheck. The actual failure was on the ARGUMENT: `Found: FlowOperatorBlock[T, Unit], Required:
  Function2[? >: T, ? >: Continuation[? >: Unit], ?]` -- an extension method's own abstract type parameter
  `T` does not unify against `FlowKt.onEach`'s Java wildcard-heavy generic signature the way the research
  spike's CONCRETE `Integer` leg did.
- **Fix:** Cast the `FlowOperatorBlock` argument itself to the exact required wildcard type:
  `.asInstanceOf[kotlin.jvm.functions.Function2[? >: T, ? >: kotlin.coroutines.Continuation[? >: kotlin.Unit], ?]]`.
  A bare `.asInstanceOf[AnyRef]` and `.asInstanceOf[Function2[?, ?, ?]]` were both tried first and both
  failed to satisfy the call-site bound; only the precise wildcard-bounded type worked.
- **Files modified:** `kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/FlowOperators.scala`
- **Verification:** `compileScala` succeeds; both legs' `FlowOperatorTest` green.
- **Committed in:** `7dce74af` (Task 2 commit)

**2. [Rule 1 - Bug] `ScalaOracle.compile(...)` is not callable from Scala; needs `ScalaOracle.INSTANCE.compile(...)`**
- **Found during:** Task 2 (GREEN), first `compileTestScala` attempt after wiring the `scalaOracle` test
  dependency.
- **Issue:** `dev.kettle.testkit.ScalaOracle` is a Kotlin `object`; its `compile` member is an ORDINARY
  instance method (no `@JvmStatic`), confirmed via `javap`: a public static `INSTANCE` field plus an
  instance method `compile(...)`, no static `compile` forwarder (only a static `compile$default` bridge for
  Kotlin's own default-parameter dispatch). Kotlin source calls `ScalaOracle.compile(...)` because the
  Kotlin compiler implicitly inserts the `.INSTANCE` access; Scala does not do this.
- **Fix:** Changed the call site to `ScalaOracle.INSTANCE.compile(...)`.
- **Files modified:**
  `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowReifiedNegativeControlTest.scala`
- **Verification:** `compileTestScala` succeeds past this point (surfaced the next issue below).
- **Committed in:** `7dce74af` (Task 2 commit; folded in before GREEN, per Task 1's own note that the test
  file may need a follow-up edit once the real dependency exists)

**3. [Rule 1 - Bug] `ScalaCompileResult.success`/`.output` are not Scala-visible fields; need `.getSuccess`/`.getOutput`**
- **Found during:** Task 2 (GREEN), immediately after fixing deviation 2 above, next `compileTestScala` run.
- **Issue:** `dev.kettle.testkit.ScalaCompileResult` is a plain (non-Kettle-derived) Kotlin `data class`;
  confirmed via `javap` that its fields are private with public JVM getters (`getSuccess`/`getErrorCount`/
  `getOutput`/`getOutDir`), not Scala-visible bare-name field access. Bare-name property syntax only works
  from Kotlin source (or from Scala consuming a class that has gone through Kettle's own TASTY derivation,
  which `kettle-testkit` deliberately has not).
- **Fix:** Changed `result.success`/`result.output` to `result.getSuccess`/`result.getOutput`.
- **Files modified:**
  `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowReifiedNegativeControlTest.scala`
- **Verification:** `compileTestScala` succeeds; test runs (surfaced the next issue below, on the 3.3.8 leg
  only).
- **Committed in:** `7dce74af` (Task 2 commit)

**4. [Rule 1 - Bug] `kettle.coroutines.testClasspath` sourced from the TEST runtime classpath collides with
`ScalaOracle`'s own isolated `scala3-library` jar on the 3.3.8 leg**
- **Found during:** Task 2 (GREEN), first full both-legs `test` run. The 3.9.0 leg passed outright; the
  3.3.8 leg's `FlowReifiedNegativeControlTest` failed with a real dotc crash:
  `dotty.tools.dotc.core.TypeError$$anon$1: package scala contains object and package with same name: caps`.
- **Issue:** The plan's own wiring set `kettle.coroutines.testClasspath` from
  `sourceSets.test.get().runtimeClasspath`. That classpath transitively includes `kettle-testkit` (this
  module's new test dependency), and `kettle-testkit` itself depends on `tasty-query`, which (per
  `ScalaOracle.kt`'s own doc comment) drags `scala3-library 3.8.3` onto whatever classpath it rides on.
  Passed as `extraClasspath` to `ScalaOracle.compile`, that 3.8.3 jar collided with `ScalaOracle`'s OWN
  isolated `scala3-library_3:3.3.8` jar (this leg's `runtimeScalaVersion`) inside the SAME classloader,
  producing the `caps` package/object collision (`caps` is a newer Scala 3 package introduced after 3.3.8).
- **Fix:** Sourced `kettle.coroutines.testClasspath` from `sourceSets.main.get().runtimeClasspath` instead --
  the MAIN source set never depends on `kettle-testkit` (only the TEST source set does), so it carries only
  the derived coroutines jar + `kotlinx-coroutines-core-jvm` + `kotlin-stdlib`, exactly what the probed
  `Probe.scala` snippet's `kotlinx.coroutines.flow.Flow`/`FlowKt` references need, with no `scala3-library`
  version collision.
- **Files modified:** `kettle-coroutines-runtime/build.gradle.kts`
- **Verification:** Both legs green after the fix -- re-ran `:kettle-coroutines-runtime:test` for both
  `-PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.9.0`: 29/29 tests, zero failures/skips, on each leg
  (re-confirmed the 3.9.0 leg stayed green after this build-script change too).
- **Committed in:** `7dce74af` (Task 2 commit)

---

**Total deviations:** 4 auto-fixed (all Rule 1 - Bug: a generics-cast placement correction, two genuine
Kotlin-interop-from-Scala findings, and one classpath-scoping fix for the oracle reuse).
**Impact on plan:** All four fixes are internal (test-file and build-script) with no public API-shape
consequence -- `Flow[T].onEach`'s signature is exactly as the plan specified. Two of the four
(`.INSTANCE`, getter-only property access) are general, reusable findings for any FUTURE Scala test file
calling into a plain (non-Kettle-derived) Kotlin `object`/data class anywhere in this project, not specific
to `ScalaOracle`.

## Issues Encountered

**New findings, not anticipated by `67-RESEARCH.md` or the plan (see key-decisions/patterns-established):**
1. A Kotlin `object`'s ordinary (non-`@JvmStatic`) members require explicit `.INSTANCE` access from Scala.
2. A plain (non-Kettle-derived) Kotlin data class's properties are only reachable from Scala via their real
   JVM getter names.
3. Reusing a shared test-compiler oracle's own isolated classpath alongside a NEW consuming module's own
   test classpath can silently combine two different versions of the oracle's own compiler/library jars if
   the consuming module's test dependencies (here: `kettle-testkit` -> `tasty-query`) carry a different
   version transitively -- scope the extra classpath to the narrowest source set that actually has what's
   needed instead.

None of these were exotic Kotlin/Flow-specific gaps -- they are general Scala/Kotlin/Gradle interop findings
surfaced by being the FIRST Scala test file in this project to call into a plain Kotlin `object`/data class
pair and reuse another module's own test-oracle wiring pattern.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `Flow[T].onEach` and the `filterIsInstance` reified negative control (both mechanisms) are proven; SC2 is
  fully closed for this phase.
- SC3 (zero Reactive-Streams vocabulary) confirmed structurally across all of this phase's facade files
  (`FlowCollector.scala`, `Flow.scala`, `FlowOperatorBlock.scala`, `FlowOperators.scala`, `types.scala`).
- `COROUTINES-04` intentionally NOT ticked in `REQUIREMENTS.md` -- only `67-03` (the closing plan) ticks it,
  after the gate, per this plan's own explicit instruction.
- The three new interop/classpath findings above should inform `67-03`'s own closing work if it adds any
  further Scala test file calling into a plain Kotlin object/data class, or reuses `ScalaOracle` again.
- No blockers.

---
*Phase: 67-flow-flowcollector-support*
*Completed: 2026-09-30*
