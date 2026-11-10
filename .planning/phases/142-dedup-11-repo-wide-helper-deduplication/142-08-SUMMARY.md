---
phase: 142-dedup-11-repo-wide-helper-deduplication
plan: 08
subsystem: kettle-gradle-plugin tests
tags: [dedup, test-helpers]
requirements: [DEDUP-11]
key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/ProjectFiles.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ToolFixtureSupport.kt
  modified: 13 test files under kettle-gradle-plugin/src/test (see commit)
metrics:
  completed: 2026-11-10
---

# Phase 142 Plan 08: gradle-plugin test helper dedup Summary

Seven private `write` copies, the test-class `compareStructure`/`compilerArgs`, and the sbt/mill spike helper twins now live once.

## Commit

- 89836ddf refactor(142-08): dedupe gradle-plugin test helpers (covers Tasks 1 and 2)

## Verdicts

| Group | Verdict | Target |
|---|---|---|
| compareStructure, compilerArgs | CONSOLIDATE (bodies identical, support copies already public) | `KmpGroundTruthSupport` (static imports in KettleKmpGroundTruthTest) |
| write (7) | CONSOLIDATE | `support/ProjectFiles.kt` `internal fun writeFile(Path, String)`; public 4-param `write` of the sample projects untouched |
| listCacheJars, deleteRecursively (2 each) | CONSOLIDATE | `spike/ToolFixtureSupport.kt` (`deleteRecursively` renamed `deleteTree`: `SbtMajorVersionSplitProbeTest` has a private same-signature `deleteRecursively` with a different body (`deleteIfExists`), kept) |
| findArtifactUnder (2) | CONSOLIDATE | `ToolFixtureSupport.kt` |
| buildDir, publishArrowGlue (2 each) | CONSOLIDATE (bodies do not mention the tool) | `kettleBuildDir()`, `publishArrowGlueFixture()`; `publishArrowGlue` stays as a one-line delegate on both fixtures because `SbtPluginArrowValidationTest`/`MillPluginArrowValidationTest` (outside files_modified) call `XFixture.publishArrowGlue` |
| devKettleListing (2) | CONSOLIDATE | `listDevKettle()`; `SbtPluginFixture.devKettleListing` stays as a delegate (called from `SbtPluginPurityTest`, outside files_modified); `MillPluginPurityTest` private copy removed |
| fail (5) | KEEP (R-EDGE) | local closures mutating test-local `verdictYes`/`failures`; cannot be hoisted without restructuring each test |
| run (2) | KEEP (R-DIVERGE) | `MillBspExportProbeTest` copy carries `@IgnorableReturnValue`, the other does not; both are closures over test-local projectDir/isolation/launcher/extraEnv |
| sbt (2) | KEEP (R-EDGE) | closures over locals (`projectDir`, `isolation`, `extraEnv`); one inside a top-level fun, one inside a test |
| write in kettle-consumer MultiReleaseJarSupportTest | KEEP (R-EDGE) | out of module reach |
| KMP fixture raw-string Kotlin | KEEP (R-FIXTURE) | untouched |

## Group-check after

`142-group-check.py --module kettle-gradle-plugin`: remaining groups are exactly the KEEPs (fail x5, run x2, sbt x2); all other names gone.

## Deviations

- Two new files (ProjectFiles.kt, ToolFixtureSupport.kt), as the research table prescribed; files_modified lists neither explicitly.
- One commit for Tasks 1 and 2 (edits interleave in the fixtures).
- Local main-tree index was stale for the owned paths after landing (shared index); re-staged only those paths with `git add -- <paths>`.

## Unverified

- No Gradle/compile run (plan forbids local runs); only the static group scan. CI run id and BEFORE/AFTER per-module JUnit totals not recorded: the push is done by the orchestrator. Unused imports were checked by script for File/Files/Path/KettleConsumerSampleProject.
- IDE duplicate-fragment cross-check UNMEASURED (idea MCP connection refused).
- Worktree used: scratchpad `wt-142-08` (detached at ff79af71).

## Self-Check: PASSED (commit 89836ddf exists; created files present)
