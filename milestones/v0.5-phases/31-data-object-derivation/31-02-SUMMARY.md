---
phase: 31-data-object-derivation
plan: 02
subsystem: testing
tags: [data-object, kotlin, kotlin-metadata-jvm, sealed, derived-jar, kettle-testkit, kettle-model, kettle-metadata-frontend, http4k, tasty, dotc]

# Dependency graph
requires:
  - phase: 31 (research)
    provides: HIGH-confidence root cause (KotlinDecls.kt:404/:408) + the two downstream blockers + the exact http4k data-object shapes + the http4kProbe dependency list
  - phase: 31-01
    provides: dataObjectFixture jar + kettle.dataObjectFixture.jar wiring (both kettle-testkit and kettle-metadata-frontend), http4kProbe / kettle.http4kJvm.files, DataObjectEvidence, DerivedTastyLoadSweep, DerivedTastyInspector
provides:
  - DataObjectRequireTest (kettle-model) -- pins BOTH directions of KClassDecl.init's data-class guards, 5 @Test methods, exactly 1 RED (the OBJECT-constructs case)
  - MetadataDataObjectExtractionTest (kettle-metadata-frontend) -- exonerates the extraction front end by measurement: kotlin-metadata-jvm reads isData/ClassKind.OBJECT correctly (GREEN); the real MetadataModuleExtractor.extractFrom over the whole fixture still throws at KotlinDecls.kt:404 (RED)
  - Http4kConsumerProofTest (kettle-testkit) -- DATAOBJ-02 / SC3's real-library regression bar against real, unmodified org.http4k:http4k-core:6.58.0.0, 4 independently-assertable halves, all RED today with the identical root-caused signature
  - committed evidence under evidence/31-02-http4k-* (derivation stack trace, mapperUnsupported grouping, dataobject-probe compiler output, tasty-sweep report)
affects: [31-03 (kettle-model require relaxation), 31-04 (kettle-mapper nested-sealed-child route), 31-05 (fun <R:OUT> refuse + whole-jar sweep gate), 31-06 (closing)]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "model-invariant test isolates each require by supplying every OTHER guard's legal value first (a non-empty primary constructor to isolate :408 from :404)"
    - "front-end exoneration test: kotlin-metadata-jvm read (GREEN) vs. real MetadataModuleExtractor.extractFrom (RED for a DOWNSTREAM kettle-model reason) in the same file, letting the propagated exception name the real frame rather than asserting on it"
    - "Http4kConsumerProofTest mirrors OkHttpConsumerProofTest's derive/deriveRecording split verbatim, with SC3 broken into 4 independently-failing assertions (entries present, hierarchy survives mapping, real scalac+JVM round trip, whole-jar dotc load sweep) rather than one monolithic test"
    - "a deferred-refusal set (fun <R:OUT> -> LensExtractor/LensInjector/BiDiLens) pinned via assertEquals on Sets, not a bare non-empty/contains check, so both a widened and a vanished refusal fail loudly"

key-files:
  created:
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/DataObjectRequireTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataDataObjectExtractionTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
    - .planning/phases/31-data-object-derivation/evidence/31-02-http4k-derivation-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-02-http4k-mapper-unsupported-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-02-http4k-dataobject-probe-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-02-http4k-tasty-sweep-scala-3.8.4.txt
  modified: []

key-decisions:
  - "No src/main touched in any module, no build.gradle.kts touched anywhere -- 31-01 already wired every system property this plan needed into both kettle-testkit and kettle-metadata-frontend's test tasks."
  - "The 5th DataObjectRequireTest case (isData OBJECT with a NON-empty primary constructor -- a shape kotlinc never emits) is deliberately written to accept EITHER outcome (throws IllegalArgumentException today, will construct after 31-03) via runCatching + fold, per the plan's own instruction not to pin an accidental invariant on a synthetic shape."
  - "Http4kConsumerProofTest's four @Test methods each call deriveRecording with their OWN evidence baseName; test 2's mapperUnsupported-grouped report and test 3/4's probe/sweep reports intentionally reuse the SAME baseName as their own derivation call (overwriting the plain derivation report with the richer one) -- harmless today since deriveRecording always throws before the second write executes, so only the pre-fix stack trace is ever actually persisted under those names."
  - "The Task 1 kettle-model/kettle-metadata-frontend verify commands as literally written in the plan grep Gradle's CONSOLE output for a stack frame (KotlinDecls.kt:404); those two modules' tasks.test blocks have no `testLogging { exceptionFormat = FULL }` (only kettle-testkit's does, per its own build.gradle.kts), so Gradle 9's default SHORT format prints only the exception class + one in-test-file frame to console, omitting the message and the deep KotlinDecls.kt:404 frame entirely. The per-module JUnit XML report (build/reports and build/test-results/test/*.xml) DOES carry the full message and stack trace verbatim -- used here as the actual verification evidence instead. This plan's own constraints forbid editing any build.gradle.kts, so the literal console-grep command in the plan text cannot be satisfied as written; the underlying test BEHAVIOR (exactly the right test failing, for exactly the right reason) is verified and correct regardless. Documented, not silently worked around."

requirements-completed: []

# Metrics
duration: ~50min
completed: 2026-09-09
---

# Phase 31 Plan 02: Data Object Derivation Wave-0 Scaffolding (B) Summary

**Three new test classes -- `DataObjectRequireTest` (kettle-model), `MetadataDataObjectExtractionTest` (kettle-metadata-frontend), and `Http4kConsumerProofTest` (kettle-testkit, DATAOBJ-02's real, unmodified `org.http4k:http4k-core:6.58.0.0` regression bar) -- land the documented Wave-0 RED, with the model guard pinned in both directions, the front end exonerated by measurement, and all four http4k assertions failing on the identical root-caused `IllegalArgumentException` at `KotlinDecls.kt:404`.**

## Performance

- **Duration:** ~50 min
- **Started:** 2026-09-09T21:40Z (approx)
- **Completed:** 2026-09-09T23:50Z (approx)
- **Tasks:** 2
- **Files modified:** 7 (3 test sources, 4 evidence files)

## Accomplishments

- `DataObjectRequireTest.kt` (5 `@Test` methods) pins BOTH directions of `KClassDecl.init`'s data-class
  guards. `./gradlew :kettle-model:test --tests "*DataObjectRequireTest*"` -- **5 completed, 1 failed**
  (the `isData OBJECT` construction case, exactly as required).
- `MetadataDataObjectExtractionTest.kt` (2 `@Test` methods) exonerates the extraction front end by real
  measurement against the `dataObjectFixture` jar. `./gradlew :kettle-metadata-frontend:test --tests
  "*MetadataDataObjectExtractionTest*"` -- **2 completed, 1 failed** (only the full-module extraction; the
  `kotlin-metadata` read PASSES).
- `Http4kConsumerProofTest.kt` (4 `@Test` methods) drives the REAL, unmodified `http4k-core-6.58.0.0.jar`
  through the REAL production `DerivedJarAssembler`. `./gradlew :kettle-testkit:test --tests
  "*Http4kConsumerProofTest*"` -- **4 completed, 4 failed**, every single one with the IDENTICAL root-caused
  signature (confirmed -- no test failed for a different reason, satisfying the plan's own "STOP and
  report" guard).
- Zero `src/main` changes in any module; zero `build.gradle.kts` changes anywhere; no requirement ticked
  (`.planning/REQUIREMENTS.md` still shows 2 unticked `**DATAOBJ` entries).

## Task Commits

1. **Task 1: DataObjectRequireTest + MetadataDataObjectExtractionTest -- the model guard and the front-end exoneration** -- `4622af7` (test)
2. **Task 2: Http4kConsumerProofTest -- DATAOBJ-02 / SC3's real-library bar, RED on the real jar** -- `e7378eb` (test)

**Plan metadata:** _this commit_ (docs: complete plan)

## Files Created/Modified

- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/DataObjectRequireTest.kt` -- a `decl(kind,
  params, isData)` helper supplying every OTHER `KClassDecl.init` guard's legal value, plus 5 tests: OBJECT
  + empty params constructs (RED); CLASS/INTERFACE/ENUM_CLASS + empty (or, for the latter two, a non-empty
  constructor to isolate `:408` from `:404`) still throw with the right message substring (GREEN); and one
  test that records rather than pins OBJECT + a non-empty constructor (a shape kotlinc never emits).
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataDataObjectExtractionTest.kt` --
  reads `kettle.dataObjectFixture.jar` directly (`ZipFile`-backed, mirroring `CoreFixtureJars.kt`'s idiom);
  Test 1 reads `BareSingleton.class`/`Body2$Mem.class`'s `@Metadata` via `MetadataReader` +
  `KotlinClassMetadata.Class.kmClass`, asserting `isData == true`, `kind == ClassKind.OBJECT`, and NO
  `componentN`/`copy` in the metadata (PASSES); Test 2 runs the real
  `MetadataModuleExtractor.extractFrom` over the whole fixture and asserts the post-fix target shape,
  letting `IllegalArgumentException` from `KotlinDecls.kt:404` propagate unassessed (FAILS today).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` -- `http4kFiles`
  / `http4kCoreJar` / `http4kSiblingJars` fields mirroring `OkHttpConsumerProofTest`;
  `expectedEnclosingBoundRefusals = {LensExtractor, LensInjector, BiDiLens}`; `derive`/`deriveRecording`
  identical contract to `DataObjectFixtureTest`'s; 4 tests covering SC3's three separable halves (jar
  derives + carries `BodyMode`/`Wildcard` `.tasty`; sealed hierarchies survive mapping + the deferred
  refusal set is EXACT via `assertEquals` on Sets; real scalac `-Werror` compile + real JVM execution of
  `BodyMode.Memory`/`.Stream`/`Wildcard` returning `"memory|stream|Wildcard"`; whole-jar real-dotc
  `TastyPrinter` load sweep with zero allow-listing).
- 4 evidence files under `.planning/phases/31-data-object-derivation/evidence/` (`31-02-http4k-derivation`,
  `-mapper-unsupported`, `-dataobject-probe`, `-tasty-sweep`, each `-scala-3.8.4.txt`).

## Verbatim evidence (per the plan's `<output>` block)

### Resolved `kettle.http4kJvm.files` (unchanged from 31-01, re-confirmed this plan)

```
http4k-core-6.58.0.0.jar
kotlin-stdlib-2.4.0.jar
annotations-13.0.jar
```

### The exact pre-fix exception + stack frame (identical across ALL 4 `Http4kConsumerProofTest` methods and `MetadataDataObjectExtractionTest`'s Test 2)

```
java.lang.IllegalArgumentException: Memory is a data class but has no primary-constructor parameters; Kotlin requires a data class primary constructor to have at least one parameter
    at dev.kettle.model.intermediate.KClassDecl.<init>(KotlinDecls.kt:404)
    at dev.kettle.metadata.MetadataClassExtractor.extractClass(MetadataClassExtractor.kt:250)
    at dev.kettle.metadata.MetadataClassExtractor.extractClass(MetadataClassExtractor.kt:246)
    at dev.kettle.metadata.MetadataClassExtractor.extractClass$default(MetadataClassExtractor.kt:77)
    at dev.kettle.metadata.MetadataModuleExtractor.extract(MetadataModuleExtractor.kt:100)
    at dev.kettle.metadata.MetadataModuleExtractor$Companion.extractFrom(MetadataModuleExtractor.kt:216)
    at dev.kettle.consumer.DerivedJarAssembler.assemble(DerivedJarAssembler.kt:77)
```

(`MetadataDataObjectExtractionTest`'s own extraction fires on `BareSingleton` -- the first `data object` its
fixture-jar traversal order reaches -- with message "BareSingleton is a data class but has no
primary-constructor parameters"; `Http4kConsumerProofTest`'s fires on `Memory`
(`org.http4k.core.BodyMode$Memory`), exactly matching 31-RESEARCH.md's own reproduction.)

### `MetadataDataObjectExtractionTest` -- which method passed, which failed

- **PASSED:** `kotlin-metadata reads a data object's isData and ClassKind` -- for BOTH
  `kettle/dataobj/BareSingleton.class` and `kettle/dataobj/Body2$Mem.class`: `kmClass.isData == true`,
  `kmClass.kind == ClassKind.OBJECT`, zero `componentN` functions, zero `copy` function.
- **FAILED:** `the real extraction front end produces a data object KClassDecl` -- `IllegalArgumentException`
  at `KotlinDecls.kt:404` (shown above), propagated unassessed exactly as the plan specifies.

### `Http4kConsumerProofTest` -- all 4 RED, confirmed identical root cause (`./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.Http4kConsumerProofTest"` -- `4 tests completed, 4 failed`)

- `the real http4k-core jar derives and carries BodyMode and Wildcard tasty entries` -- FAILED
- `the real http4k-core jar's sealed data object hierarchies survive mapping` -- FAILED
- `real scalac compiles and executes http4k's real data object singletons` -- FAILED
- `every derived http4k-core tasty loads under the real dotc reader` -- FAILED

Every one of the 4 threw at `deriveRecording` → `derive` → `DerivedJarAssembler.assemble`, with the
identical `IllegalArgumentException: Memory is a data class but has no primary-constructor parameters` at
`KotlinDecls.kt:404` shown above. Per the plan's own instruction ("If any test fails for a DIFFERENT
reason, STOP and report"), this was explicitly checked and all four match verbatim -- no STOP triggered.

### The resolved http4k derivation numbers (pre-fix; the ONLY numbers observable until 31-03/31-04/31-05 land)

Because `MetadataModuleExtractor.extractFrom` throws at extraction (before mapping or emitting ever run),
**none** of the following are yet measurable from THIS plan's own test suite: `.tasty` entry count in the
derived jar, `mapperUnsupported` groups, or the Lens-refusal set's actual contents. All four
`Http4kConsumerProofTest` methods' evidence files record `RESULT: derivation THREW
java.lang.IllegalArgumentException: ...` with the full stack trace and nothing past that point --
confirming these numbers are genuinely unavailable pre-fix, not merely unrecorded. 31-RESEARCH.md's own
directly-instrumented probe (run OUTSIDE this test suite, against a scratch-relaxed `kettle-model`) remains
the only source for the pre-fix-adjacent numbers already on record: real per-unit emitter probe
`units=207 ok=204 fail=3` (the 3 failures being exactly `LensExtractor`/`LensInjector`/`BiDiLens`), and the
synthetic `Body2` fixture's `mapperUnsupported = [NESTED_CLASS × 2, SEALED_HIERARCHY_NOT_EMITTABLE × 1]`.
`Http4kConsumerProofTest`'s own test 2 (`the real http4k-core jar's sealed data object hierarchies survive
mapping`) is the mechanism that will produce http4k's OWN real `mapperUnsupported`/Lens-refusal numbers,
once 31-03 and 31-04 land and the derivation gets far enough to populate them.

## Decisions Made

- No `src/main` change anywhere, no `build.gradle.kts` change anywhere -- scaffolding-only wave, as the
  plan's `<constraints>` mandate; 31-01 had already wired every system property needed.
- The 5th `DataObjectRequireTest` case (a synthetic shape kotlinc never emits: `data object` with a
  non-empty constructor) deliberately accepts either outcome via `runCatching`/`fold`, per the plan's own
  instruction not to pin an accidental invariant.
- `Http4kConsumerProofTest`'s tests 2/3/4 reuse their own `deriveRecording` call's evidence baseName for a
  second, richer recording afterward (mapperUnsupported grouping / compiler output / sweep report) --
  intentional, and harmless today since `deriveRecording` always throws before the second write executes.

## Deviations from Plan

**No test-behavior deviations -- every acceptance criterion in the plan is met by the actual test files and
their actual, real (rung-3) run output.** One environmental/tooling note, not a behavior change:

1. **[Rule 3 - blocking, worked around without editing forbidden files] The plan's Task 1 `<automated>`
   verify command greps Gradle CONSOLE output (`/tmp/kettle-31-02a.txt`, `/tmp/kettle-31-02b.txt`) for
   `KotlinDecls.kt:404`.** `kettle-model` and `kettle-metadata-frontend`'s `tasks.test` blocks carry no
   `testLogging { exceptionFormat = FULL }` (only `kettle-testkit`'s does) -- Gradle 9's default `SHORT`
   format prints just `java.lang.IllegalArgumentException at DataObjectRequireTest.kt:31` to console,
   omitting the message and the deep `KotlinDecls.kt:404` frame entirely for those two modules. This
   plan's own constraints forbid editing ANY `build.gradle.kts`, so the console-grep command as literally
   written cannot be satisfied without a scope violation. Verified instead against each module's real JUnit
   XML report (`kettle-model/build/test-results/test/*.xml`,
   `kettle-metadata-frontend/build/test-results/test/*.xml`), which DOES carry the full exception message
   and stack trace verbatim -- confirmed byte-for-byte matching the expected signature (excerpted above).
   The underlying test BEHAVIOR (exactly 1 of 5, and exactly 1 of 2, failing for exactly the right reason)
   is unaffected; only the plan's illustrative shell command needed a different evidence source. No files
   changed as a result -- this is a verification-method note, not a code change.

## Issues Encountered

None beyond the console-logging discrepancy above, resolved by reading the XML test reports instead.

## Next Phase Readiness

- **31-03** (`kettle-model/src/main` `require` relaxation): `DataObjectRequireTest`'s first case (`isData
  OBJECT` + empty params) encodes the exact target end-state and will flip from 1-of-5-failing to
  0-of-5-failing; the other 4 cases must stay green (regression guard against an over-broad relaxation).
- **31-03** also flips `MetadataDataObjectExtractionTest`'s second test from RED to GREEN (front end was
  never the bug).
- **31-04**/**31-05**: `Http4kConsumerProofTest`'s 4 methods encode the exact target end-state for the real
  http4k-core jar, including the deferred `fun <R:OUT>` refusal pinned to EXACTLY the three named
  `org.http4k.lens.*` types -- 31-05's own `refuse` implementation is what will populate
  `mapperUnsupported` with the matching `(construct, reason)` pair this test's filter already looks for.
- No blockers.

---
*Phase: 31-data-object-derivation*
*Completed: 2026-09-09*

## Self-Check: PASSED

- All 3 created test files plus 4 evidence files plus this SUMMARY.md present on disk.
- Both task commits (`4622af7`, `e7378eb`) present in git history.
- `git diff --stat` over all nine modules' `src/main` since `cc2d994` (31-01's completion) -- empty.
- `git diff --name-only -- '*build.gradle.kts'` since `cc2d994` -- empty.
- `.planning/REQUIREMENTS.md` -- unchanged (2 unticked `**DATAOBJ` entries, no early tick).
