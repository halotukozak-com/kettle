---
phase: 27-sbt-delivery
plan: 04
subsystem: infra
tags: [sbt, arrow, tasty, derived-jar, fork-java, maven-central, rung-3]

# Dependency graph
requires:
  - phase: 27-sbt-delivery
    plan: 03
    provides: "KettleClasspathOverride wired for BOTH Compile and Runtime via managedClasspath; SbtPluginFixture.writeDataEnumConsumer; SbtPluginCacheNoOpTest/SbtPluginHostileNeighborTest conventions"
provides:
  - "SBT-04: real published io.arrow-kt:arrow-core-jvm:2.2.3 from Maven Central, zero Kettle involvement in Arrow's own build, resolved and derived through only kettle-sbt-plugin's one addSbtPlugin line"
  - "KettleConsumerSampleProject.ARROW_CONSUMER_SOURCE + ARROW_CORE_JVM_COORDINATE -- publicized/added constants shared between the v1.2 Gradle ArrowTransformAcceptanceTest and this plan's sbt test, one definition never duplicated"
  - "SbtPluginFixture.writeArrowConsumer(...) / publishArrowGlue(...) -- the Arrow sbt scratch-consumer writer and glue-fixture publisher"
  - "SbtPluginArrowValidationTest -- SBT-04's real-sbt-subprocess acceptance test"
  - "Committed evidence: 27-04-sbt04-arrow.txt -- ROADMAP SC4 gate evidence for 27-05"
affects: [27-05, sbt-delivery-gate]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Content-based sibling-jar identification for a content-hash-named derived classpath entry -- unlike Gradle's <originalName>-kettle-derived.jar naming, the sbt-side derived filename (<sha256>-<kettleVersion>-<scalaVersion>.jar) carries no trace of the original artifact name, so identifying which Arrow sibling artifact a derived entry came from required a distinguishing class-content marker (arrow/atomic/AtomicKt.class, arrow/optics/OpticsTarget.class, arrow/core/NonFatalKt.class) rather than a filename prefix check"
    - "Coordinate-resolution fallback recorded in evidence: writeArrowConsumer defaults to ARROW_CORE_JVM_COORDINATE (the JVM artifact Gradle itself variant-selects to) but accepts an override; the test retries with the plain arrow-core coordinate only if the primary export step fails to resolve, recording the failing output first -- never silently swapping coordinates"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginArrowValidationTest.kt
    - .planning/phases/27-sbt-delivery/evidence/27-04-sbt04-arrow.txt
  modified:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginFixture.kt

key-decisions:
  - "arrowTransformConsumerSource publicized as ARROW_CONSUMER_SOURCE (visibility-only change, text byte-identical) with a private val alias kept for the one internal usage in writeArrow(...) -- minimizes the diff and guarantees zero possibility of the Scala source text drifting between the Gradle and sbt acceptance tests. Verified via a literal-string grep (the expected-output string appears in exactly one file) and by re-running the unmodified Gradle ArrowTransformAcceptanceTest, which still PASSED."
  - "Sibling derive-vs-passthrough recording uses class-content markers, not filename prefixes, because the sbt-side derived jar's own filename is content-hash-based and carries no artifact-name trace -- the Gradle-side <originalName>-kettle-derived.jar convention does not apply here."
  - "The primary Arrow coordinate (io.arrow-kt:arrow-core-jvm:2.2.3) resolved on the first real attempt; the plain io.arrow-kt:arrow-core:2.2.3 fallback path exists in the test but was never exercised in this measured run -- recorded as such in the evidence header (arrowCoordinate=io.arrow-kt:arrow-core-jvm:2.2.3)."

patterns-established:
  - "SbtPluginArrowValidationTest is the sbt-delivery analogue of dev.kettle.gradle.ArrowTransformAcceptanceTest -- future sbt-delivery Arrow-surface regressions have a direct real-subprocess acceptance test to extend, mirroring the Gradle precedent's own assertion shapes (TASTY-attribute check, sibling recording, kotlin-stdlib pass-through) rather than re-deriving them."

requirements-completed: []

# Metrics
duration: 34min
completed: 2026-09-07
---

# Phase 27 Plan 04: SBT-04 Arrow Validation Summary

**Real published `io.arrow-kt:arrow-core-jvm:2.2.3` resolved from Maven Central by sbt itself, with zero Kettle involvement in Arrow's own build, gets a Kettle-derived TASTY-carrying jar substituted on BOTH `Compile` and `Runtime` fullClasspath through only `kettle-sbt-plugin`'s one `addSbtPlugin` line, compiles Arrow's `Either`/`Option`/`Ior` exhaustive matching + variance + `swap()`, and executes on a real forked JVM printing the exact v1.2 Gradle precedent's expected string byte-for-byte.**

## Performance

- **Duration:** ~34 min
- **Started:** 2026-09-07T15:39:47+02:00 (right after 27-03's commit)
- **Completed:** 2026-09-07T16:13:08+02:00
- **Tasks:** 2
- **Files created:** 2 (1 test class, 1 evidence file) · **Files modified:** 2

## Accomplishments

- **Shared the v1.2 Arrow consumer source, zero duplication (Task 1)**: `KettleConsumerSampleProject.arrowTransformConsumerSource` (a `private val`) was made public as `ARROW_CONSUMER_SOURCE` -- a visibility-only change, the Scala source text itself byte-unchanged -- with the original private name kept as an alias for its one internal caller. Added `ARROW_CORE_JVM_COORDINATE` (`io.arrow-kt:arrow-core-jvm:2.2.3`, the JVM artifact Gradle itself variant-selects to for the plain `ARROW_CORE_COORDINATE`). Re-ran the UNMODIFIED `dev.kettle.gradle.ArrowTransformAcceptanceTest` (v1.2's Gradle precedent) -- **PASSED**, confirming zero regression from the visibility refactor.
- **New sbt Arrow scratch-consumer writer (Task 1)**: `SbtPluginFixture.writeArrowConsumer(...)` writes a from-scratch sbt project with `libraryDependencies` on the real Arrow JVM coordinate + the local `arrow-glue-fixture` glue library + `kotlin-stdlib`, `Compile / run / fork := true`, and two Scala sources: `ArrowTransformConsumer.scala` (the shared `ARROW_CONSUMER_SOURCE` verbatim) and `ArrowSbtMain.scala` (prints `KETTLE-SBT-ARROW=` + `ArrowTransformConsumer.run()`). `SbtPluginFixture.publishArrowGlue(...)` publishes the plain-kotlinc glue jar into a local Maven-format repo, mirroring `publishFixture`.
- **SBT-04 measured PASS on the first real run (Task 2)**: `SbtPluginArrowValidationTest` ran FOUR sequential real sbt subprocess invocations (`export Compile / fullClasspath`, `export Runtime / fullClasspath`, `compile`, `run`) against one isolation root. Both scoped classpaths were parsed and the substituted Arrow entry was identified **by content** (the unique entry whose zip contains `arrow/core/Either.class` -- the derived filename itself is content-hash-based and carries no artifact-name trace). That entry's `arrow/core/Either.class` carried the `TASTY` attribute on both scopes; the ORIGINAL `arrow-core-jvm-2.2.3.jar` was absent from both; `kotlin-stdlib` was present and SHA-256-identical to the probe jar on both; zero `TOOL_LEAK_DENYLIST` hits on either scope. `compile` succeeded (Arrow's `Either`/`Option`/`Ior` exhaustive matching, declaration-site variance, and `Either.swap()` typechecked only from derived TASTY) and `run` printed `KETTLE-SBT-ARROW=Right(42),Left(negative: -7);Some(Hello from Kettle!),None;Left(no scores provided),Right(5),Both(both scores provided, summing,7);1;99` -- byte-identical to the shared `ARROW_EXPECTED_RUN_OUTPUT` constant, never re-typed.
- **Full spike + delivery suite: 20/20 green** (`./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"`, `BUILD SUCCESSFUL in 20m 19s`) -- every Phase 26 probe and every Phase 27 delivery test still passes. Re-running the full suite regenerated 18 OTHER phases' evidence files with fresh temp-path/timestamp content (no substantive diff); these were reverted via `git checkout --` before committing, leaving only this plan's own new evidence file.

## Task Commits

1. **Task 1: Share the Arrow consumer source and write the Arrow sbt scratch-project writer** - `8076624` (feat)
2. **Task 2: SBT-04 acceptance -- real Central Arrow, derived on both scopes, executed on a real JVM** - `e0ec273` (test)

## Files Created/Modified

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt` - `arrowTransformConsumerSource` publicized as `ARROW_CONSUMER_SOURCE`; added `ARROW_CORE_JVM_COORDINATE`
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginFixture.kt` - added `writeArrowConsumer(...)` and `publishArrowGlue(...)`
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginArrowValidationTest.kt` - SBT-04's real-sbt-subprocess acceptance test
- `.planning/phases/27-sbt-delivery/evidence/27-04-sbt04-arrow.txt` - committed SBT-04 evidence (build.sbt/plugins.sbt, both classpath dumps, TASTY check, sibling map, kotlin-stdlib check, skip lines, full run output, both PASS lines)

## Decisions Made

See `key-decisions` in frontmatter: (1) visibility-only publicization of the Arrow consumer source with an alias preserving the one internal caller; (2) sibling derive-vs-passthrough recording by class-content marker rather than filename, because sbt's derived-jar filenames are content-hash-based; (3) the primary `arrow-core-jvm` coordinate resolved on the first attempt, so the plain-`arrow-core` fallback path exists but was not exercised.

## Deviations from Plan

None -- plan executed exactly as written. `KettlePlugin.scala`/`KettleClasspathOverride.scala` (the "PLUGIN") were not touched; no measurement refuted the implementation, and no architectural fork surfaced.

## Issues Encountered

**`Kettle: skipped ` lines observed for several Arrow package-facade members (non-fatal, recorded, no action needed).** Across the four sbt invocations, ConsumerMain's own log emitted multiple `Kettle: skipped kettle: ...` lines for Arrow package-object members whose JVM-level overload signatures didn't cleanly map (`arrow/core/Comparison$package$.sort` variants, `arrow/core/Either$package$.NicheAPI`/`RedundantAPI`, `MemoizedDeepRecursiveFunction$default`, `arrow/core/Option$package$.toOption`, `arrow/core/Option$.catch`, `arrow/core/Utils$package$.DeprecatedUnsafeAccess`/`DeprecatedAmbiguity`, `arrow/core/raise/Effect$package$.merge`). This is the SAME category of frozen-engine package-facade limitation `ArrowTransformAcceptanceTest`'s own KDoc documents for the `X.right()`/`X.left()` surface (different specific symbols, same root cause: Kotlin package-object facade methods whose JVM overload set doesn't match 1:1 against the mapper's expectations) -- traceable to the FROZEN engine, not the sbt delivery layer (the classpath-roots gap the plan called out did NOT occur: no skip line referenced a class actually missing from ConsumerMain's roots, and every construct this test's shared source exercises -- `Either`/`Option`/`Ior`/variance/`swap()` -- derived and executed correctly). No narrowing beyond what v1.2's Gradle precedent already established was needed, since the shared `ARROW_CONSUMER_SOURCE` never touches the affected package-facade members. All skip lines are recorded verbatim in the committed evidence file for 27-05's gate document, per the plan's explicit instruction.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

MEASURED for 27-05's gate evidence:
- **Arrow coordinate that actually resolved:** `io.arrow-kt:arrow-core-jvm:2.2.3` (the primary/preferred coordinate -- the JVM artifact Gradle itself variant-selects to for the plain `io.arrow-kt:arrow-core:2.2.3`). The plain-coordinate fallback path exists in the test but was not exercised; no `ResolveException` occurred on the first attempt.
- **Arrow sibling derive-vs-passthrough map (RECORDED, not asserted, per 24-RESEARCH Open Question 4):** on BOTH `Compile` and `Runtime`: `arrow-atomic-jvm=derived`, `arrow-annotations-jvm=derived`, `arrow-exception-utils-jvm=derived`.
- **`Kettle: skipped ` lines:** present (see "Issues Encountered" above for the full list and root-cause analysis) -- traced to the frozen engine's Arrow package-facade overload-matching limitation (same category as the already-documented `X.right()`/`X.left()` case), NOT the sbt delivery layer; no classpath-roots gap found; no plugin fix needed.
- **Executed surface narrowing:** NOT required -- the shared `ARROW_CONSUMER_SOURCE` (unchanged from v1.2) already exercises exactly the surface the Gradle precedent proved (`Either`/`Option`/`Ior` exhaustive matching, declaration-site variance, `Either.swap()`), deliberately excluding the `X.right()`/`X.left()` package-facade surface, exactly as before.
- **Both verbatim SBT-04 PASS lines:**
  `SBT-04 real published Arrow via only addSbtPlugin: PASS`
  `SBT-04 executed output matches the v1.2 Gradle precedent byte-for-byte: PASS`
- **Wall-clock:** `SbtPluginArrowValidationTest` standalone ~2m 11s (`BUILD SUCCESSFUL in 2m 11s`); full spike+delivery suite (20 tests) 20m 19s.
- Frozen seven-path boundary confirmed byte-unchanged after every task (`git status --porcelain` empty for all seven `src/main` paths, both mid-plan and at the end); `.planning/REQUIREMENTS.md` untouched (this plan carries no requirement IDs); `kettle-sbt-plugin` confirmed absent from `settings.gradle.kts`'s `include(...)` list (`grep -c` prints `0`).
- This is the last SBT-0x requirement plan before 27-05's closing/gate plan -- SBT-01/02/03/04 are all now measured PASS across 27-02/27-03/27-04.

---
*Phase: 27-sbt-delivery*
*Completed: 2026-09-07*

## Self-Check: PASSED

All 5 claimed files found on disk; both claimed commits (`8076624`, `e0ec273`) found in `git log`.
