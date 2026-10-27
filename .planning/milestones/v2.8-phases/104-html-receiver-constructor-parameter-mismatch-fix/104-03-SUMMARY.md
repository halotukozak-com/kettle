---
phase: 104-html-receiver-constructor-parameter-mismatch-fix
plan: 03
subsystem: testing
tags: [kotlinx-html, star-projection, consumer-fixtures, real-jar-proof]

# Dependency graph
requires:
  - phase: 104-01
    provides: "Two committed expect=compile-error consumer fixture tripwires (kotlinx-html-direct-html-receiver-body, core-star-projected-parameter) carrying the real measured scalac diagnostic fragments"
  - phase: 104-02
    provides: "KTypeRef.starProjectionSubstitute and its application on both the metadata and IR producer paths, so a star-projected type argument against a covariant-bounded-only-by-Any or contravariant parameter survives extraction instead of being dropped"
provides:
  - "Both plan-01 tripwires flipped in place to expect=success with real measured runtime values, Scala sources byte-identical to the RED versions -- end-to-end real-jar, real-JVM proof that the extraction-level fix (104-02) actually resolves the downstream HTML-receiver constructor-parameter mismatch through the pickler/emitter"
  - "Generality proof beyond kotlinx-html: a plain coreFixture class with declaration-site out-variance (Crate) and in-variance (Sink) both accept real values through their own star-projected parameters"
affects: [104-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Flip-in-place tripwire: the same Scala source stays byte-identical across the RED (plan 01) and GREEN (plan 03) commits, so the RED commit itself is the end-to-end regression check -- no revert-based RED re-check needed in the GREEN plan"

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/expected.check
    - kettle-testkit/src/test/resources/consumerFixtures/core-star-projected-parameter/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/core-star-projected-parameter/expected.check

key-decisions:
  - "Both measured actual values matched the plan's own unverified predictions exactly (true for the kotlinx-html fixture, 1|2 for the core fixture) -- no second, distinct gap was found on either fixture, so neither needed the 'measured residual' fallback the objective described for a partial failure"

requirements-completed: [HTMLDSL-06]

# Metrics
duration: 35min
completed: 2026-10-24
---

# Phase 104 Plan 03: Real-jar, real-JVM proof of the star-projection fix Summary

**Flipped both plan-01 compile-error tripwires (kotlinx-html-direct-html-receiver-body, core-star-projected-parameter) in place to expect=success with measured runtime values (`true`, `1|2`) against the real unmodified kotlinx-html-jvm:0.12.0 jar and the plain coreFixture, with the Scala sources byte-identical to the RED versions -- closing ROADMAP Success Criteria 2 and 3 with no residual gap found.**

## Performance

- **Duration:** 35 min
- **Started:** 2026-10-24T21:46:00Z (approx, right after 104-02's own commit)
- **Completed:** 2026-10-24T22:21:00Z
- **Tasks:** 2
- **Files modified:** 4 (2 setup.properties, 2 expected.check)

## Accomplishments
- Flipped `kotlinx-html-direct-html-receiver-body` from `expect=compile-error` to `expect=success`: a directly-constructed `kotlinx.html.HTML` built from a real `TagConsumer[String]` now compiles under `-Werror` (the constructor's star-projected `TagConsumer` parameter derives as an applied `TagConsumer[Any]`, which a covariant `TagConsumer[String]` satisfies) and executes on a real JVM, measuring `true` for `rendered.contains("<body>Hi</body>")`.
- Flipped `core-star-projected-parameter` from `expect=compile-error` to `expect=success`: a real `Crate[String]` and `Sink[String]` are both accepted by `StarProbe`'s star-projected `Crate<*>`/`Sink<*>` parameters (deriving as `Crate<Any>`/`Sink<Nothing>` under the classes' own declared variance), measuring `1|2` -- the covariant and contravariant halves both resolved with no residual gap, generalizing the fix beyond kotlinx-html.
- Confirmed, via a PLACEHOLDER-first measurement on each fixture (cache cleared before every run), that both measured `actual:` values matched the plan's own unverified predictions exactly -- no second, distinct gap (lifecycle/link problem per Pitfall 4, or a contravariant-only failure) was found on either fixture.
- Confirmed both `.scala` sources are byte-identical to their plan-01 RED versions (`git diff 201720ae HEAD` empty for both), so plan 01's pre-fix compile-error run stands as the valid end-to-end RED half with no revert-based re-check needed here.
- Ran a fresh, cache-cleared GREEN confirmation of the whole `ConsumerFixtureFactoryTest` suite (94 tests, 0 failures, 0 errors) plus `KotlinxHtmlRealLibraryConsumerProofTest` (2 tests, 0 failures, 0 errors) -- every pre-existing fixture (including all other `kotlinx-html-*`/`core-*` folders and other gaps' own compile-error tripwires) stayed green.

## Task Commits

Each task was committed atomically:

1. **Task 1: Flip the direct-HTML-receiver fixture to a measured success on the real jar** - `901b6a9a` (test)
2. **Task 2: Flip the core star-projection generality fixture and run the full fixture + kotlinx-html proof suites fresh** - `03530d03` (test)

**Plan metadata:** (this SUMMARY is committed separately, alone, per this plan's own explicit instruction -- STATE.md/ROADMAP.md/REQUIREMENTS.md are NOT touched by this interim plan)

## Files Created/Modified
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/setup.properties` - `expect=compile-error` -> `expect=success`; `description=` rewritten to state what the fixture now proves
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-direct-html-receiver-body/expected.check` - `Required: kotlinx.html.TagConsumer` -> `true` (measured, via `PLACEHOLDER` first)
- `kettle-testkit/src/test/resources/consumerFixtures/core-star-projected-parameter/setup.properties` - `expect=compile-error` -> `expect=success`; `description=` rewritten
- `kettle-testkit/src/test/resources/consumerFixtures/core-star-projected-parameter/expected.check` - `Required: kettle.core.Crate` -> `1|2` (measured, via `PLACEHOLDER` first)

## Decisions Made
- Neither fixture needed the objective's "second, distinct gap" fallback path: both measured values matched the plan's own stated (unverified) predictions on the first PLACEHOLDER run, so no `expect=runtime-error` tripwire or partial-success reporting was needed.
- Kept the `description=` lines free of any GSD phase/plan/requirement-ID or file:line references, per the plan's own restated standing rule, describing only what each fixture proves.

## Deviations from Plan

None - plan executed exactly as written. Both measured `actual:` values matched the plan's own stated predictions precisely:
- `kotlinx-html-direct-html-receiver-body`: predicted `true` (unverified) -> measured `true`.
- `core-star-projected-parameter`: predicted `1|2` (unverified) -> measured `1|2`, both `probe.crate(...)` and `probe.sink(...)` resolving together (no crate-only or sink-only partial failure).

**Total deviations:** 0.
**Impact on plan:** None -- the plan's own measured predictions held exactly; no residual/second gap to report.

## Issues Encountered

None. Both Gradle runs for this plan completed as expected (`BUILD FAILED` on each PLACEHOLDER-run pass, for exactly the single expected PLACEHOLDER-mismatch test each time; `BUILD SUCCESSFUL` on the final fresh GREEN run).

## Measured Evidence

### Task 1 PLACEHOLDER-run (cache cleared, `kotlinx-html-direct-html-receiver-body` only unflipped)

`rm -rf ~/.kettle/consumer-cache && :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun`: `BUILD FAILED` -- `94 tests completed, 2 failed`:
```
core-star-projected-parameter ... FAILED
    java.lang.IllegalStateException: expected compilation to fail (a plain -Werror diagnostic) but it succeeded
kotlinx-html-direct-html-receiver-body ... FAILED
    java.lang.IllegalStateException: actual output did not match expected.check.
    expected: PLACEHOLDER
    actual:   true
```
The `core-star-projected-parameter` failure here (still `expect=compile-error` at that point) is itself confirmatory evidence that the fix makes it compile -- addressed by Task 2.

`expected.check` set to `true` (measured, pasted verbatim).

### Task 2 PLACEHOLDER-run (cache cleared, both fixtures now `expect=success` except the core one still pending at measurement time)

`rm -rf ~/.kettle/consumer-cache && :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun`: `BUILD FAILED` -- `94 tests completed, 1 failed`:
```
core-star-projected-parameter ... FAILED
    java.lang.IllegalStateException: actual output did not match expected.check.
    expected: PLACEHOLDER
    actual:   1|2
```
`expected.check` set to `1|2` (measured, pasted verbatim) -- `probe.crate(new Crate[String]("x"))` returns `1`, `probe.sink(new Sink[String]())` returns `2`, joined by `"|"`; both the covariant and contravariant half resolved together.

### Fresh, cache-cleared GREEN confirmation (both fixtures flipped)

`rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun --console=plain`: `BUILD SUCCESSFUL in 2m 32s`.

- `TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`: `tests="94" skipped="0" failures="0" errors="0" timestamp="2026-10-24T19:58:07.062Z" time="143.521"` -- both new fixtures present as passing testcases: `core-star-projected-parameter -- a real Crate[String] and Sink[String] are accepted by star-projected Crate and Sink parameters, which derive as Crate[Any] and Sink[Nothing] under the classes' own declared variance` and `kotlinx-html-direct-html-receiver-body -- a directly-constructed HTML receiver built from a real TagConsumer[String] reaches body and renders its content, because the constructor's star-projected TagConsumer parameter derives as an applied TagConsumer[Any] that a covariant TagConsumer[String] satisfies`; every pre-existing fixture stayed green.
- `TEST-dev.kettle.testkit.consumer.KotlinxHtmlRealLibraryConsumerProofTest.xml`: `tests="2" skipped="0" failures="0" errors="0" timestamp="2026-10-24T20:00:30.653Z" time="3.273"` -- both methods (`the real jar derives and the tag-builder smoke call sites' gate matches the measured report exactly`, `the derived jar names package objects like kotlinc and emits each duplicated tag name from one package object`) PASSED.

**kotlinx-html skip/mapperUnsupported count (recorded for the closing plan's later diff):** from this same fresh run's captured stdout (`KOTLINX-HTML-SKIPPED: 7`, `KOTLINX-HTML-UNSUPPORTED: 85`) -- `d.skipped` has 7 entries, all 7 mentioning `kotlinx/html/` (all seven are the real, genuinely-nonexistent `unaryPlus()V` operator members on `DefaultUnsafe`/`HEAD`/`HTML`/`SCRIPT`/`STYLE`/`Tag`/`Unsafe`); `d.mapperUnsupported` has 85 entries total, of which 63 lines mention `kotlinx/html/` explicitly (the remaining 22 are the library's own `FIDELITY-01`-tracked default-argument-overload collisions reported by bare declaration name, e.g. `function Gen_tags_s.option: ...`/`function Stream.appendHTML: ...`, without a `kotlinx/html/` path segment in that particular rendered line). Combined: **70 lines mention `kotlinx/html/` across both sections** (7 skipped + 63 mapperUnsupported). None of these counts moved from their 104-01/104-02 baseline shape -- this plan touched no `src/main` code.

### Scope guard confirmation

```
$ git diff --stat ae121d61c3da724247fa6809d1c446e928c30343..HEAD -- '*/src/main/*'
 kettle-compiler-plugin/.../IrModuleExtractor.kt      | 41 +++++++++++++++++++---
 kettle-metadata-frontend/.../MetadataTypeMapper.kt   | 41 ++++++++++++++++++----
 kettle-model/.../KotlinDecls.kt                      | 14 ++++++++
 3 files changed, 84 insertions(+), 12 deletions(-)
```
(exactly the three files already changed by plan 02 -- this plan added none).

```
$ git diff --stat 201720ae..HEAD -- .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md docs/
(empty)
```

```
$ git diff 201720ae HEAD -- kettle-testkit/.../kotlinx-html-direct-html-receiver-body/DirectHtmlReceiverProbe.scala
(empty)
$ git diff 201720ae HEAD -- kettle-testkit/.../core-star-projected-parameter/StarProjectionConsumer.scala
(empty)
```
Both Scala consumer sources are byte-identical to their plan-01 RED versions.

```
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
No `*/src/main/*` file changed by this plan; no `.planning`/`docs` metadata file changed; the owner's pre-existing dirty files and untracked legacy phase directories are byte-identical to the state found at plan start (and at the start of 104-01/104-02) -- none were staged, reverted, or committed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

ROADMAP Success Criterion 2's GREEN half and Success Criterion 3 are now evidenced on disk: both plan-01 tripwires are flipped in place to measured `expect=success` values, proving the 104-02 extraction-level fix actually resolves the downstream HTML-receiver constructor-parameter mismatch end to end through the pickler/emitter, on a real jar and a real JVM, with no residual or second-gap finding on either fixture. Plan 104-04 (not yet started, closing plan) can proceed straight to recording HTMLDSL-06 as fully resolved (not PARTIAL) and diffing the kotlinx-html skip/mapperUnsupported counts recorded here (7 skipped / 85 mapperUnsupported, 70 lines mentioning `kotlinx/html/`) against the phase's own base. No blockers found.

## Self-Check: PASSED

Both modified fixture folders confirmed present and holding the measured values on disk (`setup.properties` `expect=success`, `expected.check` `true`/`1|2`, no `PLACEHOLDER` remaining); both task commits (`901b6a9a`, `03530d03`) confirmed present with `git log --oneline -3`.
