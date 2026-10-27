---
phase: 94-shared-test-infra-resolution-derived-stdlib-self-consistency
plan: 03
subsystem: testing
tags: [kotlin-stdlib, classpath-resolution, junit5, gradle, kettle-testkit, phase-closure]

# Dependency graph
requires:
  - phase: 94-01
    provides: "ConsumerJarOracle.kotlinStdlibJar resolving the real published kotlin-stdlib jar by filename shape from java.class.path, independent of classpath order"
  - phase: 94-02
    provides: "PlainAccessorRuntimeBacking never writes an accessor/setter that re-declares an ancestor's real final Java-interop bridge"
provides:
  - "Both real-library proof tests (koin-core, kotlinx-serialization-json) route through the shared ConsumerJarOracle.run helper with zero local stdlib-ordering workaround"
  - "Fresh, cache-cleared re-confirmation across all six touched modules (1859 tests) plus :kettle-runtime:compileTestScala's normalised error set, with every failure attributed against the pre-phase base"
  - "docs/FEATURE_PARITY.md disclosure closed out, 94-VALIDATION.md finalized, TESTINFRA-01/STDLIB-01 ticked"
affects: [95, 96, 97, 98, 99, 100, 101, 102]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Real-library proof tests consume the shared ConsumerJarOracle.run(DerivedJarResult(...), ...) helper directly instead of carrying a local, file-private stdlib-ordering workaround"

key-files:
  created:
    - .planning/phases/94-shared-test-infra-resolution-derived-stdlib-self-consistency/94-GATE-EVIDENCE.md
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt
    - docs/FEATURE_PARITY.md
    - .planning/phases/94-shared-test-infra-resolution-derived-stdlib-self-consistency/94-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Both workaround removals were a mechanical swap (runReal/runProbe -> ConsumerJarOracle.run(DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)), ...)) with zero behavior change measured: every one of the 10 real-library proof test methods across both classes produced an identical PASSED outcome before and after, confirmed from JUnit XML, not console output"
  - "No new Known-gap was added to docs/FEATURE_PARITY.md: 94-02's generality sweep (3 derived real-library jars: kotlinx-collections-immutable, koin-core, kotlinx-serialization-json) measured zero inherited-final-accessor collisions beyond the one fixed stdlib case, so per the plan's own conditional instruction nothing further was disclosed"
  - "The kettle-gradle-plugin module's first test invocation stalled on a genuine environment-level network issue (an HTTPS connection to a CDN host stopped making forward progress, confirmed via nettop byte-count checks across a 10-minute recheck window) -- the stuck process tree was terminated and the module was re-run from scratch rather than waiting indefinitely or declaring a false regression; the retry completed cleanly with the expected, pre-existing 3-failure/3-skip shape"

requirements-completed: [TESTINFRA-01, STDLIB-01]

# Metrics
duration: ~1h10m active work (interrupted by one ~2h environment-level network stall in the kettle-gradle-plugin module run, diagnosed via nettop, resolved by terminating and re-running)
completed: 2026-10-21
---

# Phase 94 Plan 03: Closing -- Workaround Removal, Fresh Gate, Disclosure & Bookkeeping Summary

**Removed both real-library proof tests' local stdlib-ordering workarounds (zero outcome change across 10 test methods), ran a fresh cache-cleared re-confirmation across six modules (1859 tests) plus `:kettle-runtime:compileTestScala`'s normalised error set with every failure attributed byte-for-byte against the pre-phase base via disposable worktrees, then closed the phase: `docs/FEATURE_PARITY.md` disclosure updated, `94-VALIDATION.md` finalized, and `TESTINFRA-01`/`STDLIB-01` ticked complete.**

## Performance

- **Duration:** ~1h10m of active work; the kettle-gradle-plugin module run additionally lost roughly 2 hours
  to a genuine environment-level network stall (diagnosed, not a code defect) before a clean retry
- **Tasks:** 3 completed
- **Files modified:** 7 (2 test files, 1 new gate-evidence file, 4 bookkeeping docs)

## Accomplishments

- Removed `KoinCoreRealLibraryConsumerProofTest.kt`'s `runReal` helper and `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`'s `runProbe` helper (plus their now-false workaround KDoc), routing all 6 former call sites through `ConsumerJarOracle.run(DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)), ...)`. Every one of the 10 affected test methods produced an identical PASSED outcome before and after the removal, confirmed from JUnit XML (full tables in `94-GATE-EVIDENCE.md`).
- Ran a fresh, cache-cleared re-confirmation: `rm -rf ~/.kettle/consumer-cache`, `:kettle-runtime:deriveStdlibJar --rerun-tasks` (task executed, not `UP-TO-DATE`; derived jar sha256 `d99b7db2...` byte-identical to 94-02's post-fix value), then all six touched modules one at a time (`kettle-testkit`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-coroutines-runtime`): 1859 tests total, zero `IncompatibleClassChangeError`/`overrides final method` anywhere, zero remaining `Unit::class.java.protectionDomain` lookup in `kettle-testkit/src`.
- Compared `:kettle-runtime:compileTestScala`'s normalised `[Error] ` line set (path-and-timing-normalised) between HEAD and a disposable worktree at the pre-phase base `820ddc50`: both have exactly 3 lines (the known Continuation SPI mismatch), diff empty -- unchanged by STDLIB-01's fix.
- Attributed every failing test: the 3 `kettle-gradle-plugin` failures (`KettleKmpGroundTruthDualTargetTest`, `MillPluginArrowValidationTest`, `SbtPluginArrowValidationTest`) all reproduced byte-for-byte identical on the pre-phase base worktree -- confirmed pre-existing, same standing cluster `93-GATE-EVIDENCE.md` already named.
- Diagnosed and recovered from a genuine environment-level network stall: the first `kettle-gradle-plugin:test` invocation stopped producing test output after `ConsumerToolClasspathResolverTest`; `nettop -p <pid>` showed its HTTPS connections' byte counts frozen across a 10-minute recheck window with CPU time likewise static, confirming a real network hang rather than slow progress. Terminated the stuck process tree (`kill -TERM` on the gradlew wrapper and worker, leaving the shared Gradle daemon alone) and re-ran the module from scratch; the retry completed cleanly in 48m53s with the expected pre-existing 3-failure/3-skip shape.
- Wrote `94-GATE-EVIDENCE.md` with the five required sections (Cache clearing, Success criteria re-confirmation, Module runs, Failure attribution, verdict) ending `PHASE94-GATE: PASS`.
- Disclosed the fix in `docs/FEATURE_PARITY.md`: removed the old "resolves the wrong kotlin-stdlib jar" Known-gap bullet, added a new row to the "Engine fidelity and interop fixes" table naming the ancestor-final-aware accessor-backing mechanism. No new Known-gap bullet added -- 94-02's generality sweep measured zero adjacent collisions.
- Finalized `94-VALIDATION.md` (`status: complete`, `nyquist_compliant: true`, every Per-Task row flipped to green, a `## Scope Decision` section recording the 4 named residuals) and hand-ticked `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Remove both local stdlib workarounds and prove each class's outcomes are unchanged (SC3)** - `b18cb422` (test)
2. **Task 2: Fresh cache-cleared re-confirmation across every touched module, with failure attribution (SC4)** - `3f380464` (docs)
3. **Task 3: Disclose in FEATURE_PARITY.md, finalize VALIDATION.md, hand-tick REQUIREMENTS/ROADMAP/STATE** - `ece4d7e6` (docs)

**Plan metadata:** this SUMMARY.md is committed separately (see below), per this project's standing override of the generic workflow's bookkeeping step.

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt` - `runReal` helper and its workaround KDoc deleted; 4 call sites now call `ConsumerJarOracle.run` directly
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` - `runProbe` helper and its workaround KDoc deleted; 2 call sites now call `ConsumerJarOracle.run` directly
- `.planning/phases/94-shared-test-infra-resolution-derived-stdlib-self-consistency/94-GATE-EVIDENCE.md` (new) - fresh cache-cleared gate evidence, PHASE94-GATE: PASS
- `docs/FEATURE_PARITY.md` - old Known-gap bullet removed, new Engine-fidelity-fixes table row added
- `.planning/phases/94-shared-test-infra-resolution-derived-stdlib-self-consistency/94-VALIDATION.md` - finalized (status complete, all rows green, Scope Decision section)
- `.planning/REQUIREMENTS.md` - TESTINFRA-01/STDLIB-01 ticked, traceability rows set to Complete
- `.planning/ROADMAP.md` - Phase 94 checkbox, 3 plan checkboxes, Progress row ticked complete
- `.planning/STATE.md` - PHASE 94 COMPLETE paragraph prepended per the file's existing Previously: rotation convention

## Decisions Made

- Both workaround removals were purely mechanical (no production code touched, per the plan's scope guard): the `runReal`/`runProbe` helpers were replaced 1:1 with `ConsumerJarOracle.run(DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)), outDir, fqn, method)`, keeping every assertion, tripwire, and Scala source untouched.
- No new Known-gap bullet was added to `docs/FEATURE_PARITY.md`: 94-02's own Task 3 generality measurement recorded zero inherited-final-accessor collisions across the 3 swept derived real-library jars, so per the plan's own conditional instruction ("If it recorded zero failures, add nothing") nothing further was disclosed.
- The kettle-gradle-plugin network stall was diagnosed before acting: `nettop -p <pid>` across two checks 10 minutes apart showed an unchanging `bytes_in` total on the stuck worker's HTTPS connections, confirming a genuine stall rather than a slow-but-progressing transfer, before the process tree was terminated and the module re-run.

## Deviations from Plan

None beyond the plan's own anticipated long-running-Gradle caveat. The kettle-gradle-plugin network stall was an environment condition, not a code or scope deviation: no production code, test assertion, or plan scope was touched to work around it -- the module was simply re-run after confirming (via `nettop`) that the first attempt had genuinely stalled, not merely run long.

## Issues Encountered

- The first `./gradlew :kettle-gradle-plugin:test --rerun --continue` invocation stalled after `ConsumerToolClasspathResolverTest` for over an hour with zero further test output. Diagnosis: `ps` showed static CPU time (7:10 unchanged across a 10+ minute window) while `nettop -p <pid>` showed several open HTTPS connections to a CDN host with frozen byte counts across a 10-minute recheck -- a genuine network-level hang, not a slow real download (an earlier large byte count was from an initial burst that had already completed). Resolution: `kill -TERM` on the stuck `gradlew` wrapper and worker process (the shared Gradle daemon was left running, confirmed alive afterward), then a clean re-run of the same module from scratch, which completed in 48m53s with the expected pre-existing 3-failure/3-skip shape -- confirming the stall was transient and environment-level, not a regression this phase introduced.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 94 is fully closed: `TESTINFRA-01` and `STDLIB-01` are both ticked `[x]` in `REQUIREMENTS.md` with traceability rows `Complete`; `ROADMAP.md`'s Phase 94 checkbox, all 3 plan checkboxes, and the Progress row (`3/3 | Complete | 2026-10-21`) are ticked; `94-VALIDATION.md` reads `status: complete`, `nyquist_compliant: true`.
- `ConsumerJarOracle.kotlinStdlibJar` and the ancestor-final-aware accessor backing are now both proven clean across every module a later phase's own real-library proof test could touch (the exact cross-cutting risk this phase was ordered first to close) -- 1859 tests across 6 modules, zero linkage error, zero remaining shadowing lookup.
- `docs/FEATURE_PARITY.md` no longer lists the old mis-resolution/`ArrayDeque` gap as open; the fix is recorded in the Engine fidelity and interop fixes table.
- NEXT STEP: `/gsd:plan-phase 95` (kotlinx-serialization-json -- `Json.Default` Name-Collision Fix), per `STATE.md`'s own recorded next step. Research for Phases 95/96 is already in progress on this branch (commits `feba0980`/`e24c6948`/`d8581779`/`b068fcde` landed concurrently during this plan's own long module runs, per this project's established "research runs no Gradle, so it does not contend with the gate's build/ state" autonomy convention).

## Self-Check: PASSED

- Commit `b18cb422` found in `git log --oneline --all`
- Commit `3f380464` found in `git log --oneline --all`
- Commit `ece4d7e6` found in `git log --oneline --all`
- `.planning/phases/94-shared-test-infra-resolution-derived-stdlib-self-consistency/94-GATE-EVIDENCE.md` exists and contains `PHASE94-GATE: PASS`
- `git show HEAD:.planning/REQUIREMENTS.md | grep -cF "[x] **TESTINFRA-01**"` = 1 and `grep -cF "[x] **STDLIB-01**"` = 1, re-confirmed at commit time
- `git show HEAD:.planning/ROADMAP.md | grep -cE "^- \[x\] 94-0[123]-PLAN.md"` = 3, re-confirmed at commit time
- `git show HEAD:.planning/phases/94-shared-test-infra-resolution-derived-stdlib-self-consistency/94-VALIDATION.md` contains `status: complete`, `nyquist_compliant: true`, `## Scope Decision`, re-confirmed at commit time
- `git show HEAD:docs/FEATURE_PARITY.md | grep -F "resolves the wrong \`kotlin-stdlib\` jar"` returns nothing; `grep -F "DerivedStdlibSelfConsistencyTest"` matches, re-confirmed at commit time
- `git show HEAD:.planning/STATE.md | head -40 | grep -F "PHASE 94 COMPLETE"` matches, re-confirmed at commit time

---
*Phase: 94-shared-test-infra-resolution-derived-stdlib-self-consistency*
*Plan: 03*
*Completed: 2026-10-21*
