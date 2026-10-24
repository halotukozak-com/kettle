---
phase: 104-html-receiver-constructor-parameter-mismatch-fix
plan: 01
subsystem: testing
tags: [kotlin-metadata, ir-extraction, star-projection, kotlinx-html, consumer-fixtures]

# Dependency graph
requires: []
provides:
  - "StarProbe coreFixture class (Crate/Sink/Shelf/Labelled/List star-projected use sites) shared by both extraction-path test suites and DifferentialEquivalenceTest"
  - "Measured RED pin, on the unmodified tree, of the star-projection drop in MetadataTypeMapper.classifierRef and IrModuleExtractor.toKotlin"
  - "Two committed expect=compile-error consumer fixtures (kotlinx-html-direct-html-receiver-body, core-star-projected-parameter) carrying the real measured scalac diagnostic fragments, ready to flip to expect=success once plan 104-02 lands the fix"
  - "Plain-JVM measurement answering Open Question 2 from 104-RESEARCH.md: a directly-constructed HTML + body renders identically to createHTML().html{} for this shape"
affects: [104-02, 104-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "RED-first extraction-level pin: assert the dropped typeArguments directly against a shared coreFixture/StarProbe class, on both the metadata and IR producer paths, before any production change"
    - "expect=compile-error consumer fixture carrying a measured (never hand-written) scalac diagnostic fragment as a flip-in-place tripwire for the next plan's fix"

key-files:
  created:
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/DirectHtmlReceiverProbe.scala
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/core-star-projected-parameter/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/core-star-projected-parameter/StarProjectionConsumer.scala
    - kettle-testkit/src/test/resources/consumerFixtures/core-star-projected-parameter/expected.check
  modified:
    - kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt

key-decisions:
  - "Base SHA for this phase is ae121d61c3da724247fa6809d1c446e928c30343 (HEAD before this plan's first commit) -- later plans in this phase use it as the pre-phase base for src/main regression attribution"
  - "The plain-JVM probe showed the HTML constructor's third argument (empty string vs null) makes no measured difference to rendered output, so DirectHtmlReceiverProbe.scala uses the empty-string form and asserts the literal fragment the probe actually produced, <body>Hi</body>"
  - "Both expected.check fragments are the shortest measured substring naming the bare required type: Required: kotlinx.html.TagConsumer and Required: kettle.core.Crate -- pasted verbatim from the real scalac output, never hand-written"

requirements-completed: [HTMLDSL-06]

# Metrics
duration: 55min
completed: 2026-10-24
---

# Phase 104 Plan 01: RED-first star-projection measurement Summary

**Pinned the exact star-projection drop in both `MetadataTypeMapper.classifierRef` and `IrModuleExtractor.toKotlin` with four new RED unit tests and two real-scalac compile-error consumer fixtures, with zero production-code changes.**

## Performance

- **Duration:** 55 min
- **Started:** 2026-10-24T18:50:00Z (approx, base commit `ae121d61`)
- **Completed:** 2026-10-24T19:45:00Z
- **Tasks:** 2
- **Files modified:** 9 (3 modified, 6 created)

## Accomplishments
- Added a shared `StarProbe` class to the coreFixture (`Variance.kt`) carrying one star-projected use site per declaration-site variance shape: unbounded covariant (`Crate<*>`), contravariant (`Sink<*>`), invariant (`Shelf<*>`), explicitly-bounded covariant (`Labelled<*>`), and a kotlin-stdlib target (`List<*>`).
- Measured, on the real unmodified tree, that both producer paths drop a star projection against a covariant/contravariant parameter to an empty `typeArguments` list instead of substituting the parameter's own bound -- pinned by two new `MetadataTypeMappingTest` methods (metadata path) and two new `IrModuleExtractorTest` methods (IR path), with three controls per file (invariant, explicitly-bounded covariant, kotlin-stdlib) confirmed to stay green on both sides before any fix.
- Confirmed `DifferentialEquivalenceTest` (the IR-vs-metadata parity harness) stays fully green with the new `StarProbe` use sites added -- both paths drop all five stars identically today, so no asymmetric divergence exists yet.
- Answered 104-RESEARCH.md's Open Question 2 with a plain-JVM probe (no Kettle code): a directly-constructed `kotlinx.html.HTML` followed by `body(...)` and `finalize()` renders `<body>Hi</body>` on a real JVM, identically whether the constructor's third argument is `""` or `null` -- no lifecycle gap beyond the type-level one.
- Committed two new `expect=compile-error` consumer fixtures (`kotlinx-html-direct-html-receiver-body`, `core-star-projected-parameter`) carrying the real, measured scalac diagnostic fragments as flip-in-place tripwires for the fix plan.

## Task Commits

Each task was committed atomically:

1. **Task 1: Star-projected coreFixture use sites and RED-first extraction tests on both producer paths** - `7d2c8f1d` (test)
2. **Task 2: Plain-JVM lifecycle probe, then RED real-jar and core consumer fixtures committed as compile-error tripwires** - `201720ae` (test)

**Plan metadata:** (this SUMMARY is committed separately, alone, per this plan's own explicit instruction -- STATE.md/ROADMAP.md/REQUIREMENTS.md are NOT touched by this interim plan)

_Base SHA (HEAD before this plan's first commit): `ae121d61c3da724247fa6809d1c446e928c30343`._

## Files Created/Modified
- `kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt` - added `Shelf<T>`, `Labelled<out T : CharSequence>`, and `StarProbe` (five star-projected member functions)
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataTypeMappingTest.kt` - added `starProbeParamType` helper plus M1..M5
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` - added `STAR_SOURCE` fixture source and I1..I5
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/{setup.properties,DirectHtmlReceiverProbe.scala,expected.check}` - new compile-error tripwire against the real `kotlinx-html-jvm:0.12.0` jar
- `kettle-testkit/src/test/resources/consumerFixtures/core-star-projected-parameter/{setup.properties,StarProjectionConsumer.scala,expected.check}` - new compile-error tripwire against the coreFixture jar

## Decisions Made
- Used a member-function-carrying `StarProbe` class rather than top-level functions in `Variance.kt`, per the plan's own planning-time correction, to avoid breaking `MetadataModuleExtractionTest`'s "no top-level functions in Variance.kt" assertion.
- Kept the invariant (`Shelf<*>`), explicitly-bounded-covariant (`Labelled<*>`), and kotlin-stdlib (`List<*>`) cases as pinned-green controls rather than RED assertions, matching the research's measured scope (no sound single-type substitute for invariant; explicit non-`Any` bounds and kotlin/kotlin.* targets are excluded on both paths per the research's planning-time corrections).
- Chose the empty-string variant for `DirectHtmlReceiverProbe.scala`'s third constructor argument (equivalent to `null` per the plain-JVM probe) and asserted the literal measured fragment `<body>Hi</body>` rather than a guessed shape.

## Deviations from Plan

None - plan executed exactly as written. All measured values matched the plan's own predictions:
- M1/M2 and I1/I2 failed for exactly the predicted reason (empty `typeArguments` where `[kotlin.Any]`/`[kotlin.Nothing]` was expected).
- M3-M5/I3-I5 and all of `DifferentialEquivalenceTest` stayed green.
- Both consumer fixtures failed to compile on the unmodified tree for the star-projection reason, naming `TagConsumer`/`Crate` respectively, not some other blocker.
- The plain-JVM probe produced real rendered output with no lifecycle gap, so no second finding needed naming.

**Total deviations:** 0.
**Impact on plan:** None -- the plan's own measured predictions held exactly.

## Issues Encountered

One self-inflicted tooling issue, not a plan deviation: two Gradle test invocations were briefly run concurrently against the same `tee`-redirected scratchpad log file, corrupting that one log's interleaved text (garbled/truncated lines, a spurious `compileTestKotlin` "Unresolved reference" block that was never a real compile failure). Resolved by re-reading the actual background-task output file (not the shared log) and re-confirming every number against the real JUnit XML under each module's own `build/test-results/test/`. No test, fixture, or production file was affected; all RED/GREEN verdicts below are taken from the JUnit XML, not the corrupted log.

## Measured Evidence

### RED extraction tests (unmodified tree)

`:kettle-metadata-frontend:test --tests "*MetadataTypeMappingTest*"` (via the full-module run, `--rerun --continue`): **146 tests completed, 2 failed** -- `TEST-dev.kettle.metadata.MetadataTypeMappingTest.xml`:
```
testcase name="a star projection against an unbounded covariant parameter keeps its slot as kotlin Any()"
  failure message="org.opentest4j.AssertionFailedError: expected: <[kotlin.Any]> but was: <[]>"
testcase name="a star projection against a contravariant parameter keeps its slot as kotlin Nothing()"
  failure message="org.opentest4j.AssertionFailedError: expected: <[kotlin.Nothing]> but was: <[]>"
```

`:kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --tests "*DifferentialEquivalenceTest*"`:
`TEST-dev.kettle.plugin.IrModuleExtractorTest.xml` -- `tests="54" failures="2" errors="0"`:
```
testcase name="a star projection against an unbounded covariant parameter keeps its slot as kotlin Any on the IR path()"
  failure message="org.opentest4j.AssertionFailedError: expected: <[kotlin.Any]> but was: <[]>"
testcase name="a star projection against a contravariant parameter keeps its slot as kotlin Nothing on the IR path()"
  failure message="org.opentest4j.AssertionFailedError: expected: <[kotlin.Nothing]> but was: <[]>"
```
`TEST-dev.kettle.plugin.DifferentialEquivalenceTest.xml` -- `tests="5" failures="0" errors="0"` (the metadata-vs-IR whole-module equality test, per-construct attribution, zero-diagnostics check, falsifiability control, and the already-known routed-to-v1.5 multifile divergence all stay green with `StarProbe` added).

`:kettle-testkit:test --tests "*CoreFixtureHygieneTest*"`: all 5 tests PASSED, BUILD SUCCESSFUL (the new coreFixture classes broke no hygiene assertion).

### Plain-JVM lifecycle probe (no Kettle code)

`javac`/`java` against the real `kotlinx-html-jvm-0.12.0.jar` and `kotlin-stdlib-2.4.20.jar` (this repo's pinned `kettleKotlinVersion`), constructing `HTML` directly and calling the real `Gen_tags_hKt.body` + `TagConsumer.finalize()`:

- Third constructor argument `""`: printed `[<body>Hi</body>\n]`
- Third constructor argument `null`: printed `[<body>Hi</body>\n]`

Identical in both variants -- the literal substring `<body>Hi</body>` is present either way, confirming a directly-constructed `HTML` + `body` renders correctly with no extra lifecycle call needed, for this shape.

### PLACEHOLDER-run compile errors (unmodified tree, cache cleared)

`kotlinx-html-direct-html-receiver-body`:
```
-- [E007] Type Mismatch Error: .../DirectHtmlReceiverProbe.scala:8:64
8 |    val html = new HTML(Collections.emptyMap[String, String](), tc, "")
  |                                                                ^^
  |                         Found:    (tc : kotlinx.html.TagConsumer[String])
  |                         Required: kotlinx.html.TagConsumer
  |
  | longer explanation available when compiling with `-explain`
1 error found
```
Fragment chosen for `expected.check`: `Required: kotlinx.html.TagConsumer`

`core-star-projected-parameter`:
```
-- [E007] Type Mismatch Error: .../StarProjectionConsumer.scala:6:16
6 |    probe.crate(new Crate[String]("x")).toString + "|" + probe.sink(new Sink[String]()).toString
  |                ^^^^^^^^^^^^^^^^^^^^^^
  |                Found:    kettle.core.Crate[String]
  |                Required: kettle.core.Crate
  |
  | longer explanation available when compiling with `-explain`
1 error found
```
Fragment chosen for `expected.check`: `Required: kettle.core.Crate`

Only the `Crate` mismatch surfaced for the core fixture (scalac stopped after the first error on that line, before reaching the `Sink` call) -- not a second blocker, just scalac's own single-error-per-statement reporting for this shape.

### Fresh (cache-cleared) GREEN confirmation

`rm -rf ~/.kettle/consumer-cache && :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun`: `TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml` -- `tests="94" failures="0" errors="0"` at `2026-10-24T19:04:24.044Z`, both new fixtures (`kotlinx-html-direct-html-receiver-body`, `core-star-projected-parameter`) present and passing as compile-error tripwires; every pre-existing fixture still green.

### Scope guard confirmation

```
$ git diff --stat ae121d61c3da724247fa6809d1c446e928c30343..HEAD -- '*/src/main/*'
(empty)
$ git status --short
 M docs/FEATURE_PARITY.md
 M gradle.properties
 M kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutineTypesTest.scala
 M kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowReifiedNegativeControlTest.scala
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassLevelFBoundShapeAcceptanceTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasGroundTruthTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt
 M kettle-tasty-emitter/src/test/resources/runtimeBackingSpecFixtures/README.md
?? .planning/phases/38-companion-surface-backing/
?? .planning/phases/39-default-parameter-bridge-exposure/
?? .planning/phases/40-generic-array-vararg-support/
?? .planning/phases/40.1-query-facade-supertype-fix/
```
No `*/src/main/*` file changed; the owner's pre-existing dirty files and untracked legacy phase directories are byte-identical to the state found at plan start -- none were staged, reverted, or committed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

The RED half of ROADMAP Success Criterion 2 and all of Success Criterion 1 (root cause measured at extraction level, on both producer paths, with the downstream symptom reproduced by a real scalac compile) are now evidenced on disk. Plan 104-02 (not yet started) can proceed straight to the fix: reorder `MetadataTypeMapper.classifierRef` to resolve the target classifier before computing `typeArguments`, then substitute a star projection against a covariant/contravariant parameter with that parameter's own bound/`kotlin.Nothing` on both `MetadataTypeMapper.classifierRef` and `IrModuleExtractor.toKotlin`; flip the four new unit tests GREEN with no test-code edits; then (likely in plan 03, per the fixture's own `description=` line) flip both new consumer fixtures from `expect=compile-error` to `expect=success` with the measured post-fix rendered/returned value. No blockers found.

## Self-Check: PASSED

All nine created/modified files under test confirmed present on disk with `[ -f ]`; both task commits (`7d2c8f1d`, `201720ae`) confirmed present with `git log --oneline --all | grep`.
