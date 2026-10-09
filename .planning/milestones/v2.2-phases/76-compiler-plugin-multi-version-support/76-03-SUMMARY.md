---
phase: 76-compiler-plugin-multi-version-support
plan: 03
subsystem: compiler-plugin
tags: [kotlin, compiler-plugin, multi-version, kctfork, gradle, source-sets, ir]

# Dependency graph
requires:
  - phase: 76-compiler-plugin-multi-version-support
    provides: "76-02's version-neutral kettle-compiler-plugin src/main plus the mainKt19/mainKt20
      source sets and compat seam (kettleRegularParameters/kettleMessageCollector/etc.) this plan's
      testKt19/testKt20 source sets associateWith and compile against"
provides:
  - "KPLUG-01 delivered: gradle/libs.versions.toml carries matrix-indexed kctfork aliases
    (kctfork-core-kt19=0.4.1, kctfork-core-kt20=0.6.0), frozen per the kettle-kctfork-version-pairing
    skill's proven pairings, with the current-line kctfork=0.14.0 pin unchanged"
  - "Per-line test mechanism for KOTVER-03(b)/05(b): testKt19/testKt20 Gradle source sets and Test
    tasks running the SHARED src/test/kotlin suite against their own resolved kctfork + kotlin-compiler
    coordinate, with the task NAME as the only selector -- never -PkotlinVersion, per Phase 75's own
    deferred-items.md warning"
  - "A configuration-cache-safe exclusion-ledger mechanism (kotlin-line-exclusions/kt19.txt, kt20.txt),
    seeded with 2 measured API-ABSENT entries, read by the build and applied as source-set excludes"
  - "4 of the 5 Phase-74-excluded IR-touching test files made portable across all three Kotlin lines
    (DataClassIrOriginTest, ValueClassIrProbeTest, VarargIrProbeTest, KettleTastyPipelineTest all compile
    and pass identically on default/testKt19/testKt20); the remaining 2
    (ContextParameterIrProbeTest/ExtensionReceiverIrProbeTest) are disclosed, reasoned ledger entries,
    not silent exclusions"
  - "The measured, recorded stdlib-metadata-ceiling RED on both per-line PluginRegistrarTest runs --
    the exact input 76-04 must turn GREEN"
affects: [76-04, 76-05, 76-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Per-line Gradle test source sets mirroring the main-source-set pattern: testKt19/testKt20 compile
      the IDENTICAL shared src/test/kotlin (minus only disclosed API-ABSENT ledger exclusions) against
      their own associateWith'd mainKt19/mainKt20, with a dedicated resolved kctfork+kotlin-compiler
      classpath per task -- distinct TASK NAMES (testKt19/testKt20), never a -P flag, satisfying Phase
      75's own explicit per-line-selector warning structurally"
    - "Configuration-cache-safe exclusion ledger: providers.fileContents(...).asText read into a typed
      LedgerEntry list at configuration time, split into source-set excludes (API-ABSENT) vs. a future
      Test-task filter (every other category, wired by 76-05) -- every entry carries a reason, malformed
      or unknown-category lines fail the build loudly instead of being silently ignored"
    - "Shared Test-task configuration function (fun Test.configureKettlePluginTest()): the Scala-
      dimension wiring (scalaOracle, 4 fixture source dirs, derived-stdlib classpath reordering) is
      written once and reused by test/testKt19/testKt20, so the existing -PscalaTestVersion matrix
      dimension is inherited for free by both new per-Kotlin-line tasks"

key-files:
  created:
    - kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt
    - kettle-compiler-plugin/kotlin-line-exclusions/kt20.txt
    - .planning/phases/76-compiler-plugin-multi-version-support/evidence/76-03-test-variants.txt
  modified:
    - gradle/libs.versions.toml
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassIrOriginTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/VarargIrProbeTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt

key-decisions:
  - "CompilerConfiguration.Internals opt-in branch: measured (not assumed) that the marker gates the
    no-arg CompilerConfiguration() constructor itself, not .put() as the plan's own text speculated --
    confirmed via the real kotlin-compiler-2.4.20-sources.jar. Since the marker class is entirely absent
    from the 1.9.25/2.0.21 compiler jars (confirmed via unzip -l), the file-level
    @file:OptIn(CompilerConfiguration.Internals::class) in KettleTastyPipelineTest.kt was removed
    entirely and replaced with a per-compilation optIn on the default `test` compilation ONLY in
    build.gradle.kts, leaving testKt19/testKt20 untouched -- the 'per-compilation' branch the plan's own
    objective anticipated, confirmed by direct measurement rather than guesswork."
  - "ExtensionReceiverIrProbeTest's ledger 'covering classes' filled in with ExtensionAcceptanceTest,
    ExtensionAmbiguityAcceptanceTest, and ExtensionRuntimeRoundTripTest -- found via the plan's own
    prescribed grep, confirmed by inspection that their fixtures declare real extension functions and
    assert on the extracted/emitted dot-call behaviour, not just a keyword match."
  - "requirements-completed left empty: KPLUG-01 is fully delivered by this plan on its own merits, but
    this project's own kettle-gsd-plan-bookkeeping convention is that only the closing plan (76-06) ticks
    a multi-plan phase's REQUIREMENTS.md entries, exactly as 76-02 (and every prior multi-plan v1.5/v2.x
    phase) already established. STATE.md/ROADMAP.md/REQUIREMENTS.md were deliberately left untouched per
    this plan's own explicit instruction."

patterns-established:
  - "Ledger-driven source-set exclusion with a loud failure mode: a malformed or unknown-category ledger
    line fails the Gradle build at configuration time with error(...), rather than being silently
    skipped -- makes every per-line exclusion an auditable, build-enforced fact instead of a comment that
    can drift out of sync with reality."

requirements-completed: []

# Metrics
duration: 50min
completed: 2026-10-09
---

# Phase 76 Plan 03: kctfork Matrix-Indexing and Per-Line Test Source Sets Summary

**Matrix-indexed kctfork per Kotlin line (KPLUG-01), stood up testKt19/testKt20 Gradle source sets and
Test tasks that run the shared compiler-plugin test suite against each line with zero `-PkotlinVersion`
selector, and made 4 of the 5 Phase-74-measured IR-touching test files portable -- ending with the exact,
disclosed stdlib-metadata-ceiling RED on both new per-line `PluginRegistrarTest` runs that 76-04 must now
fix.**

## Performance

- **Duration:** ~50 min
- **Started:** 2026-10-09T04:14:00+02:00 (approx)
- **Completed:** 2026-10-09T05:04:00+02:00 (approx)
- **Tasks:** 2
- **Files modified:** 2 new ledger files + 1 evidence file created; 1 catalog file + 1 build script + 4
  test files modified

## Accomplishments
- `gradle/libs.versions.toml` carries the two new frozen per-line kctfork aliases
  (`kctfork-core-kt19=0.4.1`, `kctfork-core-kt20=0.6.0`); `testKt19RuntimeClasspath`/
  `testKt20RuntimeClasspath`/`testRuntimeClasspath` each resolve their own matched
  kctfork+kotlin-compiler-embeddable pair, proven via `dependencies` output, not assumed
- `testKt19`/`testKt20` Gradle Test tasks exist, share the default `test` task's full configuration
  (scalaOracle, 4 fixture source dirs, derived-stdlib classpath reordering) through one function
  (`configureKettlePluginTest()`), and have zero `-P`-flag selector -- the task NAME is the only
  per-line choice, satisfying Phase 75's own `deferred-items.md` warning structurally
  (`grep -c "kotlinVersion"` confirms the per-line wiring never reads the default leg's `kotlinVersion`
  val)
- `kotlin-line-exclusions/kt19.txt`/`kt20.txt` exist, are parsed by the build at configuration time
  (configuration-cache-safe `providers.fileContents`), and each carry exactly the 2 measured
  `API-ABSENT` entries (`ContextParameterIrProbeTest`, `ExtensionReceiverIrProbeTest`) with a reason and
  (for the receiver test) named covering classes
- 4 of the 5 originally Phase-74-excluded test files (`DataClassIrOriginTest`, `ValueClassIrProbeTest`,
  `VarargIrProbeTest`, `KettleTastyPipelineTest`) now compile AND pass identically across all three
  Kotlin lines; `compileTestKotlin`/`compileTestKt19Kotlin`/`compileTestKt20Kotlin` are all green, and the
  default-leg full suite re-confirmed at exactly 601/601 tests (zero regressions, zero assertions
  touched -- `git diff` shows 0 added/removed `assert*` lines across every touched file)
- The expected RED for 76-04 is recorded, not papered over: `testKt19`/`testKt20`'s
  `PluginRegistrarTest` both hit Phase 74's exact measured stdlib-metadata-ceiling message
  (`binary version of its metadata is 2.4.0, expected version is 1.9.0`/`2.0.0` respectively) on the 2
  tests that actually drive a real compilation, while the other 5 SPI/configuration-only tests in that
  same class pass on both lines -- confirming the plugin's own registration/metadata is sound and
  isolating the ceiling to the real-compile path specifically

## Task Commits

1. **Task 1: kctfork catalog aliases + testKt19/testKt20 source sets, tasks and ledger mechanism (RED)** -
   `8bdec76a` (build)
2. **Task 2: Make the four portable IR-touching test files compile on every line (GREEN), and record the
   expected ceiling RED on PluginRegistrarTest** - `35bb90fe` (test)

**Plan metadata:** (this SUMMARY.md commit, to follow)

## Files Created/Modified
- `gradle/libs.versions.toml` - adds `kctfork-core-kt19`/`kctfork-core-kt20` aliases, frozen per-line
  pins, `kctfork=0.14.0` unchanged
- `kettle-compiler-plugin/build.gradle.kts` - ledger reader, `kettlePluginTestDeps()` shared dependency
  function, `testKt19`/`testKt20` source sets + associateWith + per-compilation opt-ins, extended
  resolution-force rule (now also covering `kotlin-annotation-processing` and `testKt19*`/`testKt20*`
  configurations), `configureKettlePluginTest()` extraction, `testKt19`/`testKt20` Test tasks, the
  `CompilerConfiguration.Internals` per-compilation opt-in on the default `test` compilation
- `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt`, `kt20.txt` - the API-ABSENT exclusion ledger,
  seeded with the 2 measured entries
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DataClassIrOriginTest.kt`,
  `ValueClassIrProbeTest.kt` - removed the now-line-specific `@OptIn(UnsafeDuringIrConstructionAPI::class)`
  markers (1 class-level + 3 method-level) and their imports
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/VarargIrProbeTest.kt` - removed the same
  `@OptIn` marker; routed all 5 `.parameters.single{}` call sites through the compat seam's
  `kettleRegularParameters()`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt` - swapped the raw
  `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY` put for the seam's `kettleMessageCollector` setter;
  removed the file-level `@file:OptIn(CompilerConfiguration.Internals::class, MessageCollectorAccess::class)`
  and the now-unused imports
- `.planning/phases/76-compiler-plugin-multi-version-support/evidence/76-03-test-variants.txt` - full
  RED/GREEN transcripts, dependency-resolution proofs, the anti-hardcode guard run, the default-leg
  regression proof (4-class subset + full 601-test re-run), both per-line ceiling RED transcripts, and
  the `KPLUG76-03-*` machine-readable block

## Decisions Made
- Measured (rather than guessed) which `CompilerConfiguration` member actually needs the `Internals`
  opt-in on the current line (the no-arg constructor, not `.put()`), then applied the plan's own
  prescribed "per-compilation" branch based on that real finding
- Filled in `ExtensionReceiverIrProbeTest`'s ledger "covering classes" field with 3 real, verified
  extension-function test classes rather than `NO-COVERING-TEST`
- Left `requirements-completed` empty and did not touch STATE.md/ROADMAP.md/REQUIREMENTS.md, per this
  plan's own explicit instruction and this project's standing multi-plan-phase bookkeeping convention
  (only 76-06, the closing plan, ticks KPLUG-01/02)

## Deviations from Plan

None - both tasks matched the plan's own prescribed file layout, ledger format, source-set wiring, and
per-file edit list exactly, including the explicit "measure, don't assume" branch the plan called out for
the `CompilerConfiguration.Internals` opt-in question.

## Issues Encountered
None blocking. The only risk worth naming: this plan's own build.gradle.kts edits touch the same file
76-02 already modified twice; verified via `git show --stat` after each commit that each commit's file
list matches its own task's `<files>` declaration, and the anti-hardcode guard was re-run after Task 2 to
confirm no stray version literal leaked into a new comment (a real mistake 76-02 itself made and caught
the same way).

## User Setup Required
None - no external service configuration required. `gradle.properties`' `kettleKotlinLine19Version`/
`kettleKotlinLine20Version` keys were already set by Phase 75.

## Next Phase Readiness
- `testKt19`/`testKt20` are real, independently-resolved Gradle tasks today -- 76-04 can attach the
  kctfork classpath-override fix (`inheritClassPath=false` + explicit `kotlinStdLibJar`/etc. overrides)
  directly to `KettleCompilation.kt` (or a per-line variant of it) and re-run exactly
  `./gradlew :kettle-compiler-plugin:testKt19 --tests "dev.kettle.plugin.PluginRegistrarTest"` to see
  whether the ceiling clears, without any further Gradle-wiring work
- The 2 ledger entries (`ContextParameterIrProbeTest`, `ExtensionReceiverIrProbeTest`) remain the only
  disclosed gaps in test-source portability; 76-05 inherits them with the "covering classes" already
  named in both ledger files and this plan's evidence file
- No blockers. STATE.md/ROADMAP.md/REQUIREMENTS.md were deliberately left untouched per this plan's own
  explicit instruction -- 76-06 owns that bookkeeping for KPLUG-01/02 once KPLUG-03's ceiling fix and the
  remaining ledger categories (76-04/76-05) land.

---
*Phase: 76-compiler-plugin-multi-version-support*
*Completed: 2026-10-09*
