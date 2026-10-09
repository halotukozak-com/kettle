---
phase: 76-compiler-plugin-multi-version-support
plan: 04
subsystem: compiler-plugin
tags: [kotlin, compiler-plugin, kctfork, classpath, multi-version, gradle]

# Dependency graph
requires:
  - phase: 76-compiler-plugin-multi-version-support
    provides: "76-03's testKt19/testKt20 Gradle source sets and Test tasks, and the exact,
      disclosed stdlib-metadata-ceiling RED on both per-line PluginRegistrarTest runs that this
      plan's own fix had to turn GREEN"
provides:
  - "KPLUG-03's new classpath/stdlib-metadata-ceiling requirement: a real, working fix (not a
    workaround), proven on both older lines with a measured RED-to-GREEN transition, not merely
    attempted"
  - "A full, classified per-line suite census (588 tests each; 76 kt19 / 62 kt20 failures) that
    76-05 consumes directly as its own remediation input -- every failing class assigned exactly
    one real-JUnit-message-grounded category (CEILING/CONSTRUCT-ABSENT/K1-BEHAVIOURAL), with zero
    FIXTURE-CLASSPATH/UNCLEAN-API-FAILURE/OTHER on either line"
  - "Confirmation that 74-04's own measured K1/K2 stdlib-ceiling divergence on DataClassIrOriginTest
    is now resolved (both lines 7/7 pass), and that all four already-portable Phase-74-excluded
    test files pass 100% on both lines with the ceiling fix in place"
affects: [76-05, 76-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "kctfork classpath-override helper (KettleCompilation.kt's private
      applyStdlibClasspathOverride()): reads two system properties
      (kettle.kctfork.stdlibJar/reflectJar) set ONLY by testKt19/testKt20's own Gradle Test tasks;
      when present, overrides all FIVE of kctfork's stdlib-family properties
      (kotlinStdLibJar/kotlinStdLibCommonJar/kotlinStdLibJdkJar/kotlinReflectJar/
      kotlinScriptRuntimeJar) and sets inheritClassPath=false; when absent (the default `test`
      task), behaves byte-for-byte as before (inheritClassPath=true, no overrides)"
    - "kctforkFixtureKt19/kctforkFixtureKt20 detached, non-transitive Gradle configurations
      (mirrors kettle-testkit's own kotlin19Stdlib/kotlin20Stdlib pattern) resolving
      kotlin-stdlib/kotlin-reflect at each line's own pinned version, captured at configuration
      time and exposed to their Test task's own JVM via a CommandLineArgumentProvider -- never
      touching the default test task's own classpath or system properties"

key-files:
  created:
    - .planning/phases/76-compiler-plugin-multi-version-support/evidence/76-04-ceiling-fix.txt
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt

key-decisions:
  - "No escalation was needed: the research-derived fix (override all five kctfork stdlib-family
    properties, not just inheritClassPath) worked on the FIRST real attempt, exactly as
    76-RESEARCH.md's own source-grounded mechanism predicted. PluginRegistrarTest went from 5/7 to
    7/7 on both testKt19 and testKt20, with the default `test` task's own 7/7 confirmed byte-for-byte
    unchanged (KPLUG76-04-ESCALATED: no)."
  - "JvmStaticObjectMemberAcceptanceTest's own 2 remaining failures are classified CEILING, not
    folded into this plan's own fix: that test builds its own hand-rolled `KotlinCompilation()`
    directly, hardcoding `inheritClassPath = true`, bypassing `KettleCompilation.run` entirely --
    it was never in this plan's own `<files>` list, and fixing it is correctly routed to 76-05
    (which owns the remaining-failure remediation), not retrofitted here."
  - "AbstractMemberDefaultGroundTruthTest/SuspendClassMemberRuntimeRoundTripTest's identical
    failures on BOTH older lines are honestly classified K1-BEHAVIOURAL (the closest-fitting
    category given the plan's own four options) but explicitly flagged in the evidence file as a
    genuine cross-compiler-release divergence against the CURRENT 2.4.20 pin, not a K1-vs-K2
    front-end split specifically -- these two tests' own KDoc states they are ground-truth
    measurements pinned to the current compiler by design, so recurring identically on 1.9.25 AND
    2.0.21 is itself the correct, expected outcome for a test that explicitly measures
    current-compiler-only behavior."

patterns-established:
  - "Ground-truth-pinned measurement tests (tests whose own KDoc says they measure 'the real pinned
    kotlinc <current-version>') are expected to diverge on EVERY other Kotlin line by design -- this
    is not a remediation target, it is the test doing its job correctly on an unintended compiler."

requirements-completed: []

# Metrics
duration: 50min
completed: 2026-10-09
---

# Phase 76 Plan 04: Explicit Version-Matched kctfork Classpath -- Ceiling Fix Summary

**Fixed the Phase-74-measured kctfork classpath/stdlib-metadata ceiling for real (all five
`kotlinStdLibJar`/etc. properties overridden, not just `inheritClassPath`), crossing it on the
first attempt with a measured RED-to-GREEN PluginRegistrarTest proof on both older Kotlin lines,
then ran and classified the full per-line suites (588 tests each; only 76/62 real failures remain,
zero of which are classpath-ceiling, zero FIXTURE-CLASSPATH, zero UNCLEAN-API-FAILURE).**

## Performance

- **Duration:** ~50 min
- **Started:** 2026-10-09T05:05:00+02:00 (approx)
- **Completed:** 2026-10-09T05:26:00+02:00 (approx, plus census analysis time)
- **Tasks:** 2
- **Files modified:** 2 (build.gradle.kts, KettleCompilation.kt); 1 evidence file created

## Accomplishments

- Verified (not assumed) that all 7 kctfork override setters
  (`setInheritClassPath`/`setClasspaths`/`setKotlinStdLibJar`/`setKotlinStdLibCommonJar`/
  `setKotlinStdLibJdkJar`/`setKotlinReflectJar`/`setKotlinScriptRuntimeJar`) exist identically via
  `javap` on all three pinned kctfork releases (`0.4.1`, `0.6.0`, `0.14.0`) before writing any code
- `build.gradle.kts` gained two detached, non-transitive `kctforkFixtureKt19`/`kctforkFixtureKt20`
  configurations resolving `kotlin-stdlib`/`kotlin-reflect` at each older line's own pinned version,
  exposed to `testKt19`/`testKt20` ONLY via `-Dkettle.kctfork.stdlibJar`/`-Dkettle.kctfork.reflectJar`
  system properties set by a configuration-cache-safe `CommandLineArgumentProvider` -- the default
  `test` task gets neither property and is provably unaffected
- `KettleCompilation.kt`'s `run(...)` now calls a small private `applyStdlibClasspathOverride()`
  helper: when the two system properties are present, it sets `inheritClassPath = false` and
  overrides all five stdlib-family properties to the version-matched jars; when absent, it keeps
  `inheritClassPath = true` with no overrides, exactly as before
- **The Phase 74 ceiling is crossed for the first time, on the first real attempt:**
  `PluginRegistrarTest` on `testKt19`/`testKt20` went from 5/7 (76-03's measured RED) to 7/7 (GREEN)
  on both lines; the default `test` task's own `PluginRegistrarTest` stayed 7/7 throughout, confirmed
  via a fresh run, not assumed
  - `KPLUG76-04-ESCALATED: no` -- no new error class was ever observed; the only message family on
    either RED run was the exact Phase-74 ceiling signature, now fully absent from both GREEN runs
- Ran both full per-line suites to completion (588 tests each) and classified every one of the
  76 (kt19) / 62 (kt20) remaining real failures by its exact first JUnit message, not inferred:
  - `CEILING` (2 on each line): `JvmStaticObjectMemberAcceptanceTest`'s own hand-rolled
    `KotlinCompilation()` bypasses this plan's fix entirely (hardcodes `inheritClassPath = true`
    directly in the test file, never calling `KettleCompilation.run`) -- correctly out of this
    plan's own `<files>` scope, routed to 76-05
  - `CONSTRUCT-ABSENT` (57 on each line): real `context(...)` parameter syntax (stabilised 2.2+,
    a hard parser error pre-2.2) and Arrow's real `kotlin.contracts.ExperimentalExtendedContracts`
    annotation (absent from both older lines' own stdlib) -- both genuinely absent constructs, not
    classpath or Kettle-logic bugs
  - `K1-BEHAVIOURAL` (17 on kt19, 3 on kt20): the 14-class delta
    (`ActualDeclarationKindAcceptanceTest`/`ActualTypeAliasAcceptanceTest`/
    `ExpectActualDefaultAcceptanceTest`, kt19-only) is a genuine K1-vs-K2 `-Xmulti-platform`
    common/platform merge divergence; the 3 recurring on BOTH lines
    (`AbstractMemberDefaultGroundTruthTest`/`SuspendClassMemberRuntimeRoundTripTest`) are
    ground-truth tests explicitly pinned to the CURRENT 2.4.20 compiler by their own KDoc, so
    diverging on every other line is the correct, expected outcome, not a bug
  - Zero `FIXTURE-CLASSPATH`, zero `UNCLEAN-API-FAILURE`, zero `OTHER` on either line
- Confirmed all four already-portable Phase-74-excluded test files (`DataClassIrOriginTest`,
  `ValueClassIrProbeTest`, `VarargIrProbeTest`, `KettleTastyPipelineTest`) pass 100% on both older
  lines with the ceiling fix in place; `ContextParameterIrProbeTest`/`ExtensionReceiverIrProbeTest`
  re-confirmed API-ABSENT (no `TEST-*.xml` at all) on both lines, and
  `ExtensionReceiverIrProbeTest`'s three named covering classes
  (`ExtensionAcceptanceTest`/`ExtensionAmbiguityAcceptanceTest`/`ExtensionRuntimeRoundTripTest`) all
  pass 100% on both lines
- Confirmed 74-04's own measured `KSPIKE04-K1-K2-DIVERGENCE: observed` finding (1.9.25's narrower
  stdlib-ceiling crossed by bare `data class` synthesis alone) is now resolved:
  `DataClassIrOriginTest` is 7/7 on both lines, since neither line's compiler ever sees the repo's
  current-pin stdlib anymore (`KPLUG76-04-K1-K2-DIVERGENCE-AFTER-FIX: resolved`)

## Task Commits

1. **Task 1: Explicit version-matched kctfork classpath for the older lines; PluginRegistrarTest RED
   to GREEN on both** - `59dff527` (fix)
2. **Task 2: Full per-line suite census on 1.9 and 2.0, every failing class classified** -
   `ef264eae` (docs)

**Plan metadata:** (this SUMMARY.md commit, to follow)

## Files Created/Modified
- `kettle-compiler-plugin/build.gradle.kts` - two detached `kctforkFixtureKt19`/`kctforkFixtureKt20`
  configurations, their two dependency declarations, and a `CommandLineArgumentProvider` on each of
  `testKt19`/`testKt20` emitting the two `-Dkettle.kctfork.*` system properties (default `test` task
  untouched)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` - new
  private `applyStdlibClasspathOverride()` helper called from `run(...)`; updated the object KDoc's
  stale "kctfork 0.13.0" wording to reflect the per-line pin
- `.planning/phases/76-compiler-plugin-multi-version-support/evidence/76-04-ceiling-fix.txt` -
  javap override-surface proof, RED/GREEN transcripts, per-line XML counts, the full classified
  census table, the five-Phase-74-file/covering-class/K1-K2-divergence special-check subsections,
  and the `KPLUG76-04-*` machine-readable block

## Decisions Made
- No escalation needed -- the research-derived mechanism worked on the first real attempt
- `JvmStaticObjectMemberAcceptanceTest`'s bypass is disclosed as `CEILING` and left for 76-05, not
  silently folded into this plan's own fix (which was correctly scoped to `KettleCompilation.run`
  only, per this plan's own `<files>` list)
- `AbstractMemberDefaultGroundTruthTest`/`SuspendClassMemberRuntimeRoundTripTest` classified
  `K1-BEHAVIOURAL` (closest fit among the four given categories) with an explicit note that they
  recur on both lines by design (ground-truth tests pinned to the current compiler), not forced
  into a cleaner-sounding but less accurate category
- `requirements-completed` left empty; STATE.md/ROADMAP.md/REQUIREMENTS.md deliberately untouched,
  per this plan's own explicit instruction and the project's standing multi-plan-phase bookkeeping
  convention (76-06 is the closing plan)

## Deviations from Plan

None - both tasks matched the plan's own prescribed mechanism, file list, and verification commands
exactly. The fix worked without needing the escalation path the plan's own objective anticipated.

## Issues Encountered

None blocking. `JvmStaticObjectMemberAcceptanceTest`'s own hand-rolled `KotlinCompilation()` is a
pre-existing test-infrastructure duplication (not introduced by this plan) that happens to share the
exact same classpath-ceiling root cause this plan fixed elsewhere -- confirmed via `grep` that it is
the ONLY test file in the whole suite constructing a raw `KotlinCompilation()` outside
`KettleCompilation.kt` itself, so the fix's own scope (one helper function, one call site) remains
correct and complete for everything this plan was asked to touch.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 76-05 has a complete, classified remediation input: 76/62 failures across 17/14 classes, every one
  assigned exactly one category with its real JUnit message quoted, plus the one disclosed
  out-of-scope bypass (`JvmStaticObjectMemberAcceptanceTest`) it should route through the same
  `applyStdlibClasspathOverride()` mechanism this plan built
- The ceiling-fix mechanism itself (`kctforkFixtureKt19`/`kctforkFixtureKt20` +
  `applyStdlibClasspathOverride()`) is complete and needs no further Gradle-wiring work; 76-05 can
  build directly on top of it
- No blockers. STATE.md/ROADMAP.md/REQUIREMENTS.md were deliberately left untouched per this plan's
  own explicit instruction -- 76-06 owns that bookkeeping once 76-05's remediation lands.

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/build.gradle.kts
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt
- FOUND: .planning/phases/76-compiler-plugin-multi-version-support/evidence/76-04-ceiling-fix.txt
- FOUND: commit 59dff527 (fix(76-04): ...)
- FOUND: commit ef264eae (docs(76-04): ...)

---
*Phase: 76-compiler-plugin-multi-version-support*
*Completed: 2026-10-09*
