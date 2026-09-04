---
phase: 08-arrow-real-world-validation
plan: 01
subsystem: testing
tags: [arrow, kctfork, kotlin-multiplatform, ir-extraction, tasty-pickling, vendored-fixture]

# Dependency graph
requires:
  - phase: 07-method-body-ir-translation
    provides: real Kotlin method bodies execute correctly against Kettle TASTY; carried forward the Ext$package$/MODULE$ runtime gap as an explicit Phase 8 risk
provides:
  - A pinned, vendored, byte-identical subset of real arrow-core 2.2.3 Kotlin source (28 files) under kettle-compiler-plugin/src/test/resources/arrow/, with full provenance in ARROW-PIN.md
  - KettleCompilation.compileFiles / KettleEmittedClasspath.fromFiles — additive files-on-disk entry points every later Phase 8 plan reuses
  - ArrowSourceFixture — the single accessor for the vendored tree
  - Two narrow IrModuleExtractor extraction-time skips (ANNOTATION_CLASS/ENUM_ENTRY/value class; extension properties with their own type parameter) that let real-world Kotlin source survive the full Kettle pipeline instead of hard-crashing
affects: [08-02, 08-03, 08-04, 08-05, 08-06, 08-07, 08-08, 08-09, 08-10, 08-11]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "KettleCompilation.compileFiles detects vendored Kotlin-Multiplatform expect/actual pairs by content (any file with a top-level `actual` declaration is the kotlinc 'platform' fragment) and passes -Xmulti-platform/-Xcommon-sources automatically"
    - "IrModuleExtractor.extractClass returns KClassDecl? and skips (returns null) rather than throwing for constructs outside Kettle's current scope, so one unsupported declaration no longer aborts extraction of every other declaration in the same file"

key-files:
  created:
    - kettle-compiler-plugin/src/test/resources/arrow/ARROW-PIN.md
    - kettle-compiler-plugin/src/test/resources/arrow/arrow/**/*.kt (28 vendored files)
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/ArrowSourceFixture.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowSourceFixtureTest.kt
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt

key-decisions:
  - "Arrow 2.2.3 (commit 5b3db44c73ff1cda844e02828427b6b5b000fee4) pinned; its own libs.versions.toml pins kotlin=2.4.0, an exact match with this repo's pin — Open Question 1 resolved with zero drift risk"
  - "arrow.core.raise lives inside arrow-core and Either.kt imports it directly, so excluding Raise cannot be a source-selection decision — it must be TASTY-emission-level skipping via 08-04's registry — Open Question 2 resolved"
  - "kctfork 0.13.0's SourceFile.fromPath(java.io.File) exists and compiles files from their ORIGINAL on-disk path unmodified (kctfork does not copy them) — Open Question 3 resolved, and this fact is what makes -Xcommon-sources path-matching work"
  - "[DEVIATION] Two narrow production fixes to IrModuleExtractor.kt were required to satisfy this plan's own Task 3 acceptance criteria — see Deviations below. This plan's objective explicitly stated zero production code; that assumption did not survive contact with real-world source"

requirements-completed: [ARROW-02]

# Metrics
duration: ~150min
completed: 2026-08-27
---

# Phase 8 Plan 1: Arrow Source Vendoring & Harness Proof Summary

**28 real, byte-identical arrow-core 2.2.3 files (Either/Option/Ior plus the full Raise/NonEmptyList/NonEmptySet closure they force) now compile end-to-end through the real, unmodified-in-spirit Kettle pipeline, after two narrowly-scoped IrModuleExtractor fixes that turn two real crash-the-whole-file bugs into graceful per-declaration skips.**

## Performance

- **Duration:** ~150 min (includes an extensive empirical closure-loop investigation across two separate, previously-unknown Kettle pipeline crashes)
- **Completed:** 2026-08-27
- **Tasks:** 4 (all complete)
- **Files modified:** 34 (28 vendored `.kt` files + `ARROW-PIN.md` + 2 new test-support files + 3 modified test/production files)

## Accomplishments

- Vendored a pinned, byte-identical, JVM-only subset of real arrow-core 2.2.3 source (Either, Option, Ior,
  the raise package they import, NonEmptyList/NonEmptySet/Iterable/map (forced transitively), and the
  arrow-atomic/arrow-exception-utils support files their `expect`/`actual` pairs need) — 28 files total,
  with full per-file provenance, Kotlin-compatibility, and Raise-packaging findings recorded in
  `ARROW-PIN.md`
- `KettleCompilation.compileFiles`/`KettleEmittedClasspath.fromFiles`: additive files-on-disk entry points,
  reusing the exact same registrar/pipeline wiring `compile()` already used — the inline-string path is
  byte-for-byte unchanged
- `KettleCompilation.compileFiles` auto-detects which vendored files are Kotlin Multiplatform `expect`
  (common) vs `actual` (platform) fragments by content and passes `-Xmulti-platform`/`-Xcommon-sources`
  automatically, plus `-Xreturn-value-checker=check` for Either.kt's `@IgnorableReturnValue` usage
- `ArrowSourceFixture` + `ArrowSourceFixtureTest` (3 tests, both matrix legs): permanent proof the vendored
  subset compiles under a real kotlinc from disk AND that real Arrow declarations (Either, sealed) reach
  Kettle's own IR extractor — not just kotlinc
- Two real, previously-unexercised Kettle pipeline crashes found and narrowly fixed (see Deviations)

## Task Commits

1. **Task 1: Additive files-on-disk entry points** - `8ba651b` (feat)
2. **Task 2: Vendor pinned arrow-core subset + fix extraction crashes** - `c3bd08c` (feat)
3. **Task 3: ArrowSourceFixture + ArrowSourceFixtureTest** - `2b6ae64` (test)
4. **Task 4: Full regression gate** - no commit (verification-only; both matrix legs green)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/resources/arrow/ARROW-PIN.md` - provenance, compatibility findings, and the two Task-2 pipeline-crash findings
- `kettle-compiler-plugin/src/test/resources/arrow/arrow/**/*.kt` (28 files) - the vendored, byte-identical arrow-core 2.2.3 subset
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` - `compileFiles` entry point + expect/actual fragment auto-detection
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt` - `fromFiles` entry point
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/ArrowSourceFixture.kt` - the vendored-tree accessor
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowSourceFixtureTest.kt` - the 3-test permanent proof
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - two extraction-time skip guards (see Deviations)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` - one regression test updated to match the new skip behavior

## Decisions Made

See `key-decisions` in frontmatter for the three Open-Question resolutions. The one decision needing prose:
the vendored file set's final shape was NOT chosen up front — it was driven entirely by the compiler
(Task 2's closure loop), which forced in far more of arrow-core's `NonEmptyList`/`RaiseAccumulate`/
`NonEmptySet` machinery than the plan's seed list anticipated, because `Either.kt` and `Ior.kt` reference
`NonEmptyList` throughout their real (not simplified) `zipOrAccumulate`/typed-errors surface, and
`NonEmptyList.kt` itself directly imports `arrow.core.raise.RaiseAccumulate`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `IrModuleExtractor` hard-crashed the WHOLE module's extraction on `ANNOTATION_CLASS`/`ENUM_ENTRY`/`value class` declarations**
- **Found during:** Task 2's closure loop, compiling the vendored subset through the REAL Kettle registrar (not just kotlinc)
- **Issue:** `NonEmptyCollection.kt`'s `PotentiallyUnsafeNonEmptyOperation` annotation class (forced in by `NonEmptyList`/`Either`/`Ior`'s own real content) hit a pre-existing, DELIBERATE `throw UnsupportedOperationException(...)` in `IrModuleExtractor.toKDeclKind` — a regression test (`IrModuleExtractorTest.kt`) explicitly asserted this hard-throw as correct "Phase 4 scope" behavior. Fixing just that revealed a SECOND crash: `NonEmptyList`/`NonEmptySet`/`raise.Trace` are themselves `@JvmInline value class` declarations, which `IrModuleExtractor` had never encountered and which crashed `Scala3TreePickler` deep in `kettle-tasty-emitter` with an unrelated, harder-to-diagnose internal error once extraction let them through unguarded.
- **Fix:** `IrModuleExtractor.extractClass` now returns `KClassDecl?` and returns `null` (skip, not extract) for `ClassKind.ANNOTATION_CLASS`, `ClassKind.ENUM_ENTRY`, and `IrClass.isValue` classes — exactly the "skip with warning, not abort the module" principle ARCHITECTURE.md already states as this project's design intent. `IrModuleExtractorTest`'s one test asserting the old hard-throw was rewritten to assert the new skip-and-continue behavior (a sibling `class Kept` in the same file still extracts).
- **Files modified:** `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt`
- **Verification:** `ArrowSourceFixtureTest` (both matrix legs) + full `:kettle-compiler-plugin:test` suite (both matrix legs) green
- **Committed in:** `c3bd08c`

**2. [Rule 1 - Bug] A top-level Kotlin extension property with its own type parameter crashed TASTY emission entirely**
- **Found during:** Task 2's closure loop, after fix #1 above got extraction past the value-class wall
- **Issue:** `arrow.atomic.Atomic.kt`'s `public var <T> Atomic<T>.value: T` (a property-level, not class-level, generic type parameter) crashed `Scala3TreePickler.typeRef` with `IllegalArgumentException: type-parameter reference 'T' has no enclosing class to qualify it`, aborting the ENTIRE kotlinc compilation (not a graceful diagnostic — `IrGenerationExtension.generate` throwing propagates all the way up through Fir2Ir). `IrModuleExtractor` already documented Kotlin extension properties as a separate, unmeasured, out-of-scope construct (06-RESEARCH.md Pitfall 4) but did not previously guard against one reaching the mapper/emitter.
- **Fix:** Added `IrProperty.hasExtensionReceiver()` and filtered it out at both extraction call sites (top-level and class-member properties) — a property with an extension receiver is now silently absent from the extracted module rather than crashing it.
- **Files modified:** `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`
- **Verification:** `ArrowSourceFixtureTest` (both matrix legs) + full `:kettle-compiler-plugin:test` suite (both matrix legs) green
- **Committed in:** `c3bd08c`

---

**Total deviations:** 2 auto-fixed, both Rule 1 (Bug), both in the same file/commit.
**Impact on plan:** This plan's own objective stated "This plan writes NO production code." That statement
does not hold: real arrow-core source (not the plan's own seed-list assumptions) forced two genuine,
previously-undiscovered Kettle pipeline crashes that made Task 3's stated acceptance criteria
(`result.success == true`, `extractedModules` populated with a real `Either` `KClassDecl`) unreachable
without fixing them. Both fixes are narrow, additive-only extraction-time SKIPS — no new mapping or
emission behavior was added, and neither changes what Kettle emits for anything it already supported; they
only stop it from crashing on three constructs (annotation classes, value classes, extension properties)
it never previously encountered. A general, diagnosable unsupported-feature registry — what these two
constructs would ideally route through instead of a bare skip — remains 08-04's job, unstarted here.
**This is worth flagging explicitly to whoever plans 08-04**: it should account for `IrModuleExtractor`
already silently skipping these three cases as of this plan, rather than assuming they still hard-crash.

## Issues Encountered

**Local Gradle test-result cache corruption** (not a real test failure): after an earlier `./gradlew --stop`
interrupted a running `:kettle-compiler-plugin:test` task mid-flight, the next run failed immediately with
`java.io.EOFException` / `Buffer underflow` while Gradle tried to read its own serialized
`getPreviousFailedTestClasses` store. Deleting `kettle-compiler-plugin/build/test-results/` and re-running
resolved it cleanly on both matrix legs. No code or test changes were involved; noted here only so a future
session recognizes the same symptom immediately.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The vendored Arrow fixture (`ArrowSourceFixture`) and the files-on-disk harness entry points
  (`KettleCompilation.compileFiles`/`KettleEmittedClasspath.fromFiles`) are now available to every remaining
  Phase 8 plan (08-02 through 08-11) exactly as designed.
- **Carried-forward risk for 08-04 (unsupported-feature registry):** `IrModuleExtractor` now already skips
  `ANNOTATION_CLASS`/`ENUM_ENTRY`/`value class` declarations and extension properties silently, with NO
  diagnostic message — 08-04's registry should treat these as cases needing a diagnosable message added,
  not cases needing a skip mechanism built from scratch.
- **Carried-forward risk for 08-08+ (curated Either/Option/Ior call-site tests):** because `NonEmptyList`
  and `NonEmptySet` are silently SKIPPED (not extracted) by the fixes above, any curated test that expects
  Kettle to emit TASTY for a Kotlin declaration whose signature involves `NonEmptyList`/`NonEmptySet`
  (e.g., `Either.zipOrAccumulate`, `EitherNel`) will need to account for those types being unrepresented on
  the Scala 3 side — this is a real, now-documented gap, not a surprise for later plans to rediscover.
- **ARROW-02 deliberately stays `[ ]` Pending in REQUIREMENTS.md after this plan.** `ARROW-02` appears in
  this plan's `requirements` frontmatter (and in 08-03/08-04/08-06/08-07/08-08/08-09/08-11's), matching this
  project's established multi-plan-requirements pattern (e.g. DATA-01/DATA-02 across 04-01..04-13,
  SEALED-01..03 across 05-01..05-06) — per this project's own closing discipline, only the LAST plan that
  actually proves the requirement end-to-end (curated real-Arrow-call-site acceptance tests against real
  scalac, per 08-VALIDATION.md — likely 08-11, which lists all three ARROW IDs together) may tick it. This
  plan vendors the fixture and proves the harness compiles it; it does NOT prove Kettle "successfully
  processes" Arrow's surface in ARROW-02's full sense (no TASTY-emission correctness or runtime-execution
  assertions here). `requirements mark-complete` was deliberately NOT run for this plan.

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-27*
