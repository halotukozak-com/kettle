---
phase: 94-shared-test-infra-resolution-derived-stdlib-self-consistency
plan: 01
subsystem: testing
tags: [kotlin-stdlib, classpath-resolution, junit5, gradle, kettle-testkit]

# Dependency graph
requires: []
provides:
  - "ConsumerJarOracle.kotlinStdlibJar resolves the real published kotlin-stdlib jar by filename shape from java.class.path, independent of classpath order"
  - "A sha256-identity regression test (ConsumerJarOracleKotlinStdlibJarTest) pinning that contract"
  - "18 kettle-testkit consumer proof tests routed through the fixed helper instead of their own private Unit::class.java.protectionDomain lookup"
affects: [94-02, 94-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Select a real published jar from java.class.path by filename regex, never by which jar a classloader happened to load a given class from"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleKotlinStdlibJarTest.kt
  modified:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/A1FixtureProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataEnumSealedProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarSubstitutionTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExtensionContextParamProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExtensionOperatorAliasProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/FidelityReachProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MirrorFormalValidationTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiReleaseJarAssemblerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/NestedPlainAccessorConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SignedJarAssemblerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TooNewMetadataVersionAssemblyTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/YcheckProbeTest.kt

key-decisions:
  - "java.class.path carries the real kotlin-stdlib-2.4.20.jar alongside kettle-runtime's kotlin-stdlib-derived.jar inside kettle-testkit's own test JVM, confirmed by measurement, so the filename-regex mechanism over java.class.path was used as specified (the getResources fallback was not needed)"
  - "All 18 private lookups had the identical one-shape declaration (private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())), so every one routed cleanly to a single-line ConsumerJarOracle.kotlinStdlibJar delegation with no explicit-filename-deviation needed"

requirements-completed: []

# Metrics
duration: 35min
completed: 2026-10-20
---

# Phase 94 Plan 01: Shared Test Infra Resolution (Derived-Stdlib Self-Consistency) Summary

**ConsumerJarOracle.kotlinStdlibJar now resolves the real kotlin-stdlib jar by filename shape from `java.class.path`, pinned with a sha256-identity regression test, and all 18 duplicate private lookups across kettle-testkit's consumer proof tests now delegate to it.**

## Performance

- **Duration:** ~35 min
- **Tasks:** 3 completed
- **Files modified:** 19 (1 new test, 1 main-source fix, 17 test-file migrations + 1 import addition counted within the 18 modified test files)

## Accomplishments

- Measured and confirmed the exact hazard: `java.class.path` inside `kettle-testkit`'s own test JVM lists `kotlin-stdlib-derived.jar` (from `kettle-runtime`'s `project` dependency) ahead of the real `kotlin-stdlib-2.4.20.jar`, and `Unit::class.java.protectionDomain.codeSource.location` resolves to the derived jar -- exactly as `94-RESEARCH.md` predicted.
- Wrote a RED regression test (`ConsumerJarOracleKotlinStdlibJarTest`) proving the old helper returned the wrong jar, then made it GREEN by rewriting `ConsumerJarOracle.kotlinStdlibJar` to select the real jar from `java.class.path` by filename regex (`^kotlin-stdlib-[0-9]+\.[0-9]+\.[0-9]+\.jar$`), never by classloader/code-source introspection.
- Migrated all 18 kettle-testkit consumer proof tests that carried their own private copy of the broken `Unit::class.java.protectionDomain` pattern to delegate to the fixed `ConsumerJarOracle.kotlinStdlibJar` instead, deleting each file's now-false "borrow a real class's own jar" comment.
- Ran the full `:kettle-testkit:test --rerun --continue` suite fresh: 339 tests across 73 test classes, 0 failures, 0 errors (1 pre-existing unrelated skip), `BUILD SUCCESSFUL in 4m 33s`.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- sha256-identity regression test for ConsumerJarOracle.kotlinStdlibJar** - `ab9eaa37` (test)
2. **Task 2: GREEN -- resolve the real stdlib jar by filename shape from the JVM classpath** - `5a8743f5` (fix)
3. **Task 3: Route the 18 private stdlib lookups through the fixed helper and run the full kettle-testkit suite** - `cfc79a88` (test)

_No separate plan-metadata commit was made: per this plan's own standing-rule override, REQUIREMENTS.md/ROADMAP.md/STATE.md are left untouched by this interim plan, and this SUMMARY.md is committed by itself (see below)._

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleKotlinStdlibJarTest.kt` - new sha256-identity regression test, 2 `@Test` methods, pins the real-vs-derived distinction
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` - `kotlinStdlibJar` now selects by filename regex from `java.class.path` instead of `Unit::class.java.protectionDomain`
- 18 files under `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` - each `private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())` declaration replaced with `private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar` (one file, `MultiFileClassGroundTruthTest.kt`, additionally needed a new `import dev.kettle.testkit.ConsumerJarOracle` line; the other 17 already imported it)

## Decisions Made

- Used the `java.class.path` + filename-regex mechanism exactly as the plan's primary path specified; the Task 1 Step-0 measurement confirmed the real stdlib jar is present on `java.class.path`, so the `getResources("kotlin/Unit.class")` fallback named as a contingency in the plan was not needed.
- No file among the 18 needed the "explicit-filename deviation" escape hatch (for a test that might genuinely require `kotlin-stdlib-derived.jar`): every migrated file's full-suite run passed cleanly through the real-stdlib-resolving helper with zero behavior change.

## Measurements (Task 1 Step 0)

Throwaway probe test run via `./gradlew :kettle-testkit:test --tests "*ThrowawayClasspathProbeTest*" --rerun --console=plain` (deleted before any commit; `git status --short` confirmed clean afterward):

- `java.class.path` kotlin-stdlib entries (in order): `kettle-runtime/build/kettle-derived/kotlin-stdlib-derived.jar`, then `~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.4.20/.../kotlin-stdlib-2.4.20.jar` -- confirms the derived jar is listed, and listed first.
- `Unit::class.java.protectionDomain.codeSource.location` = `kettle-runtime/build/kettle-derived/kotlin-stdlib-derived.jar` -- confirms the old helper's wrong return value.
- `kettle.koinCoreJvm.files` kotlin-stdlib entry = the same `kotlin-stdlib-2.4.20.jar` path -- confirms the reference probe property names a stdlib build matching the one on `java.class.path`, so no probe-property substitution was needed.

## Deviations from Plan

None - plan executed exactly as written. The Task 1 Step 0 measurement matched the plan's stated expectation byte-for-byte (derived jar listed and listed first on `java.class.path`; code source is the derived jar; koin's probe property holds the matching real version), so no fallback mechanism and no explicit-filename-deviation files were needed.

## Issues Encountered

None.

## Full-Suite Verification (Task 3)

`./gradlew :kettle-testkit:test --rerun --continue --console=plain` -- log line `BUILD SUCCESSFUL in 4m 33s`. Aggregated every `TEST-*.xml` under `kettle-testkit/build/test-results/test/` (73 files): **339 tests, 1 skipped, 0 failures, 0 errors**. No test failed anywhere in the module; the pre-existing single skip is unrelated to this plan's scope.

- `grep -rln "Unit::class.java.protectionDomain" kettle-testkit/src` -- returns nothing (confirmed with both the sandbox's `ugrep -G` wrapper and a literal-string re-check).
- `grep -rlF "ConsumerJarOracle.kotlinStdlibJar" kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer | wc -l` -- 18 (all 18 migrated files, zero explicit-filename-deviation exceptions).
- No disposable `git worktree` was needed, since zero failures occurred -- `git worktree list` shows only the primary working tree.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `ConsumerJarOracle.kotlinStdlibJar` is now a clean, single, correct, classpath-order-independent source of truth for the real stdlib jar, ready for 94-02/94-03 to build on.
- `KoinCoreRealLibraryConsumerProofTest.kt` and `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` still carry their own local workarounds for the same bug, as scoped out of this plan; 94-03 owns removing them now that the shared fix exists underneath.
- `TESTINFRA-01` in `.planning/REQUIREMENTS.md` remains `Pending` as required -- confirmed untouched (`git diff --stat` on REQUIREMENTS.md/ROADMAP.md/STATE.md is empty for this plan's commits).

## Self-Check: PASSED

- Commit `ab9eaa37` found in `git log --oneline --all`
- Commit `5a8743f5` found in `git log --oneline --all`
- Commit `cfc79a88` found in `git log --oneline --all`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleKotlinStdlibJarTest.kt` exists
- Full-suite XML aggregation (339 tests, 1 skipped, 0 failures, 0 errors) re-confirmed from `kettle-testkit/build/test-results/test/TEST-*.xml` at commit time

---
*Phase: 94-shared-test-infra-resolution-derived-stdlib-self-consistency*
*Plan: 01*
*Completed: 2026-10-20*
