---
phase: 91-sweep-wave-2-collections-logging-html-reified
plan: 04
subsystem: testing
tags: [koin-core, koin, reified-generics, derived-jar-assembler, consumer-proof, scope-override]

# Dependency graph
requires:
  - phase: 89-foundation-candidate-lock-harness
    provides: "koinCoreProbe Configuration (coordinate pin io.insert-koin:koin-core-jvm:4.2.2, resolved sibling classpath including the three Touchlab stately-*-jvm:2.1.0 jars) and the arrowGlueFixture precedent pattern this plan's koinModuleFixture mirrors exactly"
provides:
  - "koinModuleFixture Gradle source set + jar + Elements configuration + 3-spot tasks.test wiring (-Dkettle.koinModuleFixture.jar), the one new piece of infrastructure koin-core needed since its registration DSL has no non-reified public twin"
  - "KoinGlue.kt: a real Module built via koin-core's own real, reified single<T>{} DSL inside a plain-kotlinc compilation, never derived"
  - "KoinCoreRealLibraryConsumerProofTest.kt: derives the real koin-core-jvm-4.2.2.jar, confirms the non-reified GlobalContext/KoinApplication surface is unskipped, confirms all seven reified call sites refused by exact name, isolates and pins a newly discovered KoinJavaComponent static-dispatch gap, and value-asserts 4 real retrievals through the fixture-built Module"
  - "91-EVIDENCE-koin-core.md: measured call shapes, verbatim derivation report, the seven-refusal table, two newly-discovered gaps (KoinJavaComponent's static-only object members; a pre-existing kettle-testkit stdlib-jar substitution bug), the 4-row smoke table, and verdict PARTIAL"
affects: [91-05-closing-evidence]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "When a Kotlin object's own members compile static-only (no instance-dispatchable form, confirmed via `javap -p | grep -v static`), Kettle's object-member runtime backing cannot wire a working forwarder at any arity -- isolate and pin the exact NoSuchMethodError (wrapped in InvocationTargetException by Java reflection) rather than assume the template-locked entry point works without measuring it first"
    - "ConsumerJarOracle.kotlinStdlibJar's own documented assumption can be module-specific-false: when a test module has its own project dependency chain that shadows the real stdlib jar for a borrowed class's own code source, bypass it (in the test file only, never editing the shared helper) by selecting the real stdlib jar already resolved onto the probe's own classpath and calling ScalaOracle.invokeObjectMethod directly with it ordered first"
    - "When a report's declaration-name format cannot distinguish two overloads sharing the same owner.member name (one reified and refused, one KClass-taking and working), do not assert the working overload's name absent from mapperUnsupported -- that is a false precision; let the real -Werror compile + JVM execution be the authoritative confirmation instead"

key-files:
  created:
    - kettle-testkit/src/koinModuleFixture/kotlin/kettle/koinglue/KoinGlue.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt
    - .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-koin-core.md
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "Replaced the template-locked smoke-test entry point (KoinJavaComponent.get(Class)) with GlobalContext.startKoin/.get/.stopKoin plus Koin.get(KClass,...) after measuring that KoinJavaComponent's own object members compile static-only with zero instance-dispatchable form, making every one of its members genuinely unreachable from Scala at real runtime -- pinned as its own newly discovered gap rather than fixed, and documented as a deliberate, measured departure from 89-ACCEPTANCE-TEMPLATE.md section 7's locked decision."
  - "Discovered and worked around (in this test file only) a pre-existing kettle-testkit infrastructure gap: ConsumerJarOracle.kotlinStdlibJar resolves to kettle-runtime's own DERIVED kotlin-stdlib-derived.jar inside kettle-testkit's test JVM specifically, not the real published stdlib jar, because kettle-testkit:test's own project dependency on kettle-runtime shadows kotlin.Unit's code source. That derived jar's own ArrayDeque/AbstractMutableList pair is internally inconsistent, and koin-core's Scope class is the first real-library call path in this whole sweep to touch it at runtime. Not fixed (out of this plan's file scope, and could affect every other already-passing sweep test silently relying on it) -- disclosed in evidence, worked around locally by selecting the real stdlib jar from koinCoreProbe's own resolved siblings."
  - "Verdict PARTIAL, matching ROADMAP Phase 91 success criterion 4's own expected outcome: all seven already-known reified refusals confirmed by exact declaration name (KoinComponent.get/.inject, Scope.get/.getOrNull/.inject, Module.single/.factory), and the real non-reified companion/object-facade surface is fully usable and value-asserted (4/4 floor assertions) through a real derived jar and a real fixture-built Module registered via the real, reified single<T>{} DSL."

patterns-established: []

requirements-completed: [COMMUNITY-10]

# Metrics
duration: ~2h active work (included a fast-forward merge to recover plan files lost from a prior worktree attempt, an exploratory Scala-probe investigation into two genuinely unexpected gaps, and a plain-Java/jshell-level root-cause confirmation of each)
completed: 2026-10-20
---

# Phase 91 Plan 04: koin-core reified-generics boundary sweep Summary

**Measured koin-core-jvm:4.2.2 end-to-end through the real production DerivedJarAssembler and a plain-kotlinc
glue fixture building a real Module via koin-core's own reified `single<T>{}` DSL -- confirmed the seven
already-known reified refusals by exact name, value-asserted the real non-reified `GlobalContext`/`Koin.get`
retrieval path, and discovered two genuinely new gaps along the way (a Kotlin `object` with zero
instance-dispatchable members, and a pre-existing `kettle-testkit` stdlib-jar substitution bug) -- landing
the expected, correct PARTIAL verdict.**

## Performance

- **Duration:** ~2h active work
- **Completed:** 2026-10-20
- **Tasks:** 3/3 completed (Tasks 2 and 3 converged into one commit -- see Deviations)
- **Files modified:** 4 (3 created, 1 modified)

## Accomplishments
- Recovered this plan's own planning files (lost from a prior attempt's destroyed worktree) with a clean
  fast-forward merge from `master` before any other work began.
- Added the `koinModuleFixture` Gradle source set, `Jar` task, `Elements` configuration, and 3-spot
  `tasks.test` wiring, mirroring the `arrowGlueFixture` precedent exactly; confirmed the configuration cache
  stays clean and the jar holds `kettle/koinglue/Greeter.class` + `kettle/koinglue/KoinGlueKt.class`.
- Wrote `KoinGlue.kt`: a real `Module` built via koin-core's own real, reified `single<T>{}` DSL (a default
  `Greeter` binding plus a `named("alt")`-qualified sibling), confirming the exact import paths
  (`org.koin.dsl.module`, `org.koin.core.qualifier.named`) via `javap -p` against the real cached jar before
  writing any Kotlin source -- no correction was needed.
- Measured, via `javap -p` against the real `koin-core-jvm-4.2.2.jar`, the exact declaration-name format
  the derivation report renders for each of the seven already-known reified refusals, discovering the
  format is NOT uniform: extension functions on an external interface (`KoinComponent.get`/`.inject`) render
  with just the receiver's simple name, while real member functions on classes defined in the same jar
  (`Scope`/`Module`) render fully package-qualified (`org.koin.core.scope.Scope.get`) -- confirmed all seven
  present with `assertEquals(7, ...)`.
- Derived the real jar and measured its full report: 16 `skipped` entries, 190 `mapperUnsupported` entries
  (184 reified -- confirming koin-core's own billing as the highest reified-generics-density candidate in
  this sweep -- plus 3 default-argument-collision and 3 type-alias entries), 10 `frontEndDiagnostics`, all
  three Touchlab `stately-*-jvm` siblings resolved and named.
- Discovered, via a real `-Werror` compile + JVM execution against the derived jar (not assumption), that
  `org.koin.java.KoinJavaComponent` -- the template's own locked smoke-test entry point -- has every one of
  its public members compiled STATIC-ONLY (confirmed `javap -p | grep -v static` returns only the private
  constructor), so Kettle's object-member runtime backing cannot wire a working forwarder at any arity.
  Isolated this into its own test, confirmed the exact measured failure
  (`java.lang.NoSuchMethodError: 'java.lang.Object org.koin.java.KoinJavaComponent$.get(java.lang.Class)'`,
  wrapped in `InvocationTargetException`), and pinned it as a newly discovered gap rather than fixing it.
- Discovered, while debugging an unrelated `IncompatibleClassChangeError` on `kotlin.collections.ArrayDeque`/
  `AbstractMutableList`, that `ConsumerJarOracle.kotlinStdlibJar` resolves to `kettle-runtime`'s own derived
  `kotlin-stdlib-derived.jar` inside `kettle-testkit`'s test JVM specifically (not the real published
  stdlib), confirmed this independently with a plain-Java reproduction outside Gradle/Scala entirely, and
  worked around it in this test file only (never editing the shared `ConsumerJarOracle.kt`) by selecting the
  real stdlib jar already resolved onto `koinCoreProbe`'s own classpath and calling
  `ScalaOracle.invokeObjectMethod` directly, ordered first.
- Adapted the smoke test's companion/module-facade entry point from the now-measured-broken
  `KoinJavaComponent` to `GlobalContext` (confirmed via `javap -p` to have genuinely instance-dispatched
  members, the normal compiled shape for a Kotlin `object`), then value-asserted 4 real retrievals
  (default binding, qualifier-scoped binding, and both halves of an omit-default-arity comparison) through
  `Koin.get`'s `KClass`-taking overload against the fixture-built `Module` -- all 4 passed with real,
  correct values on a real JVM.
- Wrote `91-EVIDENCE-koin-core.md` with all required sections plus the two newly-discovered gaps, and
  recorded the honest, expected `KOIN-CORE-VERDICT: PARTIAL`.

## Task Commits

Task 1 committed separately; Tasks 2 and 3 converged into one commit (see Deviations below).

1. **Task 1: add the koinModuleFixture source set, glue Kotlin source, and 3-spot wiring** - `63cb83db` (test)
2. **Tasks 2+3 combined: derive real koin-core, confirm its non-reified surface and the seven reified
   refusals, value-assert the real retrieval path, and record the PARTIAL verdict** - `981a26fb` (test)

No separate plan-metadata commit was made beyond this SUMMARY, per the standing project override: this plan
touches no STATE.md/ROADMAP.md/REQUIREMENTS.md and makes no `gsd-tools` state-mutating call.

## Files Created/Modified
- `kettle-testkit/build.gradle.kts` - Added the `koinModuleFixture` source set, `Jar` task, `Elements`
  configuration, dependency pin, and 3-spot `tasks.test` wiring (`-Dkettle.koinModuleFixture.jar=`).
- `kettle-testkit/src/koinModuleFixture/kotlin/kettle/koinglue/KoinGlue.kt` - A real `Module` built via
  koin-core's own reified `single<T>{}` DSL; never derived, never Kettle.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt` - Flat
  consumer-proof class; selects `koin-core-jvm-4.2.2.jar` by exact filename; 5 `@Test` methods (the gate,
  the isolated `KoinJavaComponent` gap pin, and 3 value-asserted retrieval probes).
- `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-koin-core.md` - Measured
  call shapes, verbatim derivation report, the seven-refusal table, both newly-discovered gaps, the 4-row
  smoke table, evidence row, `KOIN-CORE-VERDICT: PARTIAL`.

## Decisions Made
- Used `GlobalContext`/`Koin.get(KClass,...)` instead of the template-locked `KoinJavaComponent.get(Class)`
  as the real, working, value-asserted non-reified path, after measuring the latter is genuinely broken at
  runtime (static-only object members) -- a deliberate, recorded departure from
  `89-ACCEPTANCE-TEMPLATE.md` section 7, with the original entry point isolated and pinned as its own gap
  rather than silently swapped without disclosure.
- Did not fix either newly discovered gap (`KoinJavaComponent`'s static-only dispatch; the
  `ConsumerJarOracle.kotlinStdlibJar` substitution bug), per the milestone's binding scope override: real
  Kettle engine/infrastructure gaps found while sweeping Phases 90-92 are disclosed, not fixed inline.
- Classified `KoinJavaComponent`'s gap as a genuinely new, unexpected finding -- NOT one of the seven
  already-known reified refusals -- since its own root cause (static-only compiled object members) is
  entirely unrelated to reification; it affects the library's REAL non-reified surface instead.
- Rendered the verdict PARTIAL, matching ROADMAP Phase 91 success criterion 4's own stated expectation
  exactly: the reified registration/retrieval family is refused by design (no non-reified public twin for
  registration), while the real non-reified companion/object-facade surface is fully usable and
  value-asserted.

## Deviations from Plan

### Auto-fixed Issues

None in the Rule 1/2/3 sense -- both real findings below are genuinely new Kettle engine/infrastructure
gaps, explicitly NOT in scope to fix under this milestone's binding scope override (quoted in full in this
plan's own objective). Both are disclosed, isolated, and pinned instead, per the plan's own gap-pinning
policy.

**1. [Gap-pinning, not Rule 1/2/3] `KoinJavaComponent`'s own object members compile static-only**
- **Found during:** Task 2/3 (writing the gate check's own `requiredWorking` list, before any smoke probe
  was finalized)
- **Issue:** `org.koin.java.KoinJavaComponent` -- the template's own locked smoke-test entry point -- has
  zero instance-dispatchable members (confirmed `javap -p`); Kettle's object-member runtime backing always
  expects instance dispatch, so every one of its members is unbacked at every arity
- **Fix:** Not fixed. Isolated into its own `@Test`, confirmed the exact measured
  `NoSuchMethodError`/`InvocationTargetException`, and disclosed in `91-EVIDENCE-koin-core.md`'s own
  `## Gaps found` section. The smoke test's companion/object-facade entry point was moved to `GlobalContext`
  instead (confirmed genuinely instance-dispatched).
- **Files modified:** `KoinCoreRealLibraryConsumerProofTest.kt`, `91-EVIDENCE-koin-core.md`
- **Commit:** `981a26fb`

**2. [Gap-pinning, not Rule 1/2/3] `ConsumerJarOracle.kotlinStdlibJar` resolves to the wrong stdlib jar
inside `kettle-testkit`'s own test JVM**
- **Found during:** Task 3 (debugging an `IncompatibleClassChangeError` on `kotlin.collections.ArrayDeque`)
- **Issue:** `kettle-testkit:test`'s own project dependency on `kettle-runtime` shadows the real published
  `kotlin-stdlib` jar for `kotlin.Unit::class.java`'s own code source, so `ConsumerJarOracle.run`'s hard-coded
  stdlib selection silently substitutes `kettle-runtime`'s own DERIVED, internally-inconsistent
  `kotlin-stdlib-derived.jar` -- a pre-existing gap unrelated to koin-core, first surfaced here because
  koin-core's `Scope` class is the first real-library call path in this sweep to touch the inconsistent
  `ArrayDeque`/`AbstractMutableList` pair at runtime
- **Fix:** Not fixed (`ConsumerJarOracle.kt` is out of this plan's file scope, and fixing a shared helper used
  by every other already-passing sweep test carries real, unbounded risk). Worked around in this test file
  only: a private `runReal` helper selects the real stdlib jar already resolved onto `koinCoreProbe`'s own
  classpath and calls `ScalaOracle.invokeObjectMethod` directly, ordered ahead of every other jar. Confirmed
  independently with a plain-Java reproduction outside Gradle/Scala entirely.
- **Files modified:** `KoinCoreRealLibraryConsumerProofTest.kt`, `91-EVIDENCE-koin-core.md`
- **Commit:** `981a26fb`

---

**Total deviations:** 2 disclosed-not-fixed gaps (both genuinely new findings, neither Rule 1/2/3)
**Impact on plan:** Both findings required real investigation (javap measurements, a plain-Java
reproduction, and an exploratory Scala probe) before the plan's own Task 3 probes could be written
correctly; both are fully disclosed in evidence rather than worked around silently. No scope creep -- no
engine or shared-infrastructure file was edited.

## Issues Encountered

- This plan's own planning files (91-04-PLAN.md, 91-RESEARCH.md, etc.) did not exist in this worktree at
  dispatch time -- a prior attempt's worktree was lost before any commit happened, per this dispatch's own
  note, but the orchestrator's dispatching worktree itself was ALSO behind `master` (which already carried
  the Phase 91 planning docs). Resolved with a clean fast-forward merge (`git merge master --ff-only`),
  confirmed safe because this worktree's branch HEAD was an exact ancestor of `master` with zero divergent
  commits.
- `KoinJavaComponent.get`'s own full-arity (3-parameter) member and its `@JvmOverloads`-generated
  `$default` bridges are both flagged in `d.skipped`, but the SHORTER real, separately-compiled overloads
  (`get(Class)`, `get(Class, Qualifier)`) are NOT separately flagged -- yet ALL of them are equally broken
  at real runtime (confirmed by direct measurement), because the root cause (zero instance-dispatchable form
  anywhere on the class) applies uniformly regardless of which specific skip entries the report happens to
  name. Resolved by measuring the real runtime behavior directly rather than inferring correctness from the
  report's own skip list alone.
- `koin.get(kClass, null, null)`'s own return type `T` needed an explicit Scala target-type ascription
  (`val g: Greeter = koin.get(...)`) to avoid a `ClassCastException` to `scala.runtime.Nothing$` from
  unconstrained type inference -- resolved by measuring this directly via an exploratory probe before
  finalizing the real smoke-test probes.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `91-05` (closing evidence) can cite `91-EVIDENCE-koin-core.md`'s `KOIN-CORE-VERDICT: PARTIAL` and its two
  newly-discovered `## Gaps found` entries directly when writing the `docs/FEATURE_PARITY.md` Known-gap rows
  for this wave -- the exact verbatim exception messages and mechanisms are already recorded, no
  re-derivation needed.
- No blockers for the sibling wave-1 plans (91-01 kotlinx-collections-immutable, 91-02 kotlin-logging, 91-03
  kotlinx-html): this plan touched only its own four `files_modified` paths, confirmed by `git status
  --short` showing exactly those paths before each commit, and by `git diff --stat` against
  `*/src/main/*`/`docs/` and (after Task 1) `*.gradle.kts` being empty.
- Both newly-discovered gaps are worth flagging to whichever future milestone picks up reified-generics
  boundary work or `kettle-testkit` infrastructure hardening: `KoinJavaComponent`'s static-only-object
  pattern may recur in other libraries using the same multiplatform `expect`/`actual` idiom, and
  `ConsumerJarOracle.kotlinStdlibJar`'s module-specific mis-resolution silently affects every OTHER sweep
  test in `kettle-testkit` too -- they simply have not yet exercised a stdlib class where the derived jar's
  own internal consistency happens to break.

---
*Phase: 91-sweep-wave-2-collections-logging-html-reified*
*Completed: 2026-10-20*

## Self-Check: PASSED

- FOUND: kettle-testkit/build.gradle.kts
- FOUND: kettle-testkit/src/koinModuleFixture/kotlin/kettle/koinglue/KoinGlue.kt
- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt
- FOUND: .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-koin-core.md
- FOUND: .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-04-SUMMARY.md
- FOUND commit: 63cb83db
- FOUND commit: 981a26fb
