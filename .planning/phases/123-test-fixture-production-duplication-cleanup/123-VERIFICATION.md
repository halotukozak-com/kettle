---
phase: 123-test-fixture-production-duplication-cleanup
verified: 2026-11-06T18:00:00Z
status: passed
score: 4/4 must-haves verified
retroactive: true
retroactive_reason: >
  Phase 123 was executed, gated, and closed during manual wave orchestration earlier in this
  session, before gsd-verifier existed in the loop. This VERIFICATION.md is filled in
  retroactively from the phase's own SUMMARY/GATE-EVIDENCE artifacts plus a fresh read of the
  current source tree, per an explicit request to unblock /gsd:audit-milestone for v2.11 (which
  treats a missing VERIFICATION.md as a blocker). No `./gradlew` command was run for this pass —
  Phase 130's whole-milestone two-worktree gate (2026-11-06) already re-ran and re-confirmed this
  phase's behavior-change-free status across every module it touches.
---

# Phase 123: Test-Fixture & Production Duplication Cleanup Verification Report

**Phase Goal:** Eliminate the `AnnotationNode.value`/`value` extraction duplication (9 sites/8
files), the `METADATA_DESC` constant duplication (11 files), and the dormant
`InMemoryClassLoader` test-loader duplication (23 `URLClassLoader(` construction sites/14 files)
— consolidating each into one shared helper/constant/loader, with zero behavior change.

**Verified:** 2026-11-06T18:00:00Z
**Status:** passed
**Re-verification:** No — initial verification (retroactive; no prior VERIFICATION.md existed)

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|---|---|---|
| 1 | Exactly one `AnnotationNode` key/value extraction helper exists repo-wide, and every former duplicate test-fixture copy calls it | ✓ VERIFIED | `grep -rn "fun <T> AnnotationNode.value" --include="*.kt" . \| grep -v /build/` returns exactly one hit: `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt:64`. All 9 former call sites (`MetadataFixtures.kt`, `PerUnitEmissionRobustnessTest.kt`, `ActualTypeAliasFixtureHygieneTest.kt`, `MultiFileClassGroundTruthTest.kt`, `ContextReceiverTypesMeasurementTest.kt`, `KotlinxDatetimeConsumerProofTest.kt`, `MultiFileFacadeFixtureTest.kt`, and 2 inline-literal sites below) now reference the shared declaration — confirmed by direct read and import-grep, not by SUMMARY claim alone. (Helper was renamed `annotationValue` → `value` mid-execution by a disclosed external rename; the final name is `value`, matching what's actually on disk today.) |
| 2 | Exactly one `METADATA_DESC` constant exists repo-wide, referenced (not redefined) by all 11 formerly-duplicating files, with zero inline `"Lkotlin/Metadata;"` literals left in test code | ✓ VERIFIED | `grep -rln 'METADATA_DESC\s*='` returns exactly one hit (`MetadataReader.kt`). `grep -rn '"Lkotlin/Metadata;"'` returns exactly one hit, which **is** `MetadataReader.kt:12`'s own const declaration (`const val METADATA_DESC = "Lkotlin/Metadata;"`) — zero leftover inline literals elsewhere. |
| 3 | All actionable `URLClassLoader(` construction sites (14 sites / 11 files, per the phase's own corrected scope) route through one shared `urlClassLoaderOf` factory in kettle-util; the 6 sites in 3 hazard files are explicitly deferred, not silently dropped | ✓ VERIFIED | `kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt` contains the one factory definition. Fresh repo-wide grep for `URLClassLoader(` (excluding `/build/`) shows exactly 6 raw-construction hits, all inside the 3 named, explicitly-deferred hazard files (`ModuleFacadeRuntimeBackingTest.kt` x1, `RuntimeBackingPassTest.kt` x3, `ClassFileEditorTest.kt` x2) plus the factory's own body — matching `deferred-items.md` and `123-GATE-EVIDENCE.md` exactly. `urlClassLoaderOf(` is called from 12 distinct files outside the factory/its test (verified by grep), covering all of Plan 01/02/03's declared call sites. |
| 4 | A real before/after test re-run across the 5 directly-touched modules shows identical pass/fail/skip counts to the pre-phase baseline (zero behavior change) | ✓ VERIFIED | `123-GATE-EVIDENCE.md`'s two-detached-worktree run (`388d2b84` vs `3325ca26`) shows byte-identical per-testcase PASS/FAIL/SKIP across all 5 gate modules (152/44/371+1skip/666/731 tests, 0 regressions). Independently re-confirmed by Phase 130's later whole-milestone 12-module gate (`130-GATE-EVIDENCE.md`), which classifies every Phase 123 commit as PHASE-CODE and finds zero undisclosed regression in the full `388d2b84..9dc1235b` range. |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt` | Public `value(key)` extension + public `METADATA_DESC` const, single production definition | ✓ VERIFIED | Confirmed present at lines 12 (`METADATA_DESC`) and 64 (`fun <T> AnnotationNode.value`), both module-visible (no `private`). |
| `kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt` | Shared `urlClassLoaderOf(paths, parent)` factory | ✓ VERIFIED | File exists, contains exactly the factory, delegates to `URLClassLoader(...)`. |
| `kettle-util/src/test/kotlin/dev/kettle/util/ClassLoadingTest.kt` | Unit tests for the factory | ✓ VERIFIED | Referenced in 123-02-SUMMARY (4 tests: URL order, parent pass-through, null parent, resource visibility); Phase 130's gate independently re-measured `kettle-util` at 13/0/0/0 tests (8 new vs base, 4 of which are `ClassLoadingTest`). |
| 9 former `AnnotationNode.value`/`METADATA_DESC` test-fixture duplicate declarations | Deleted, callers rewired | ✓ VERIFIED | Zero duplicate `private fun <T> AnnotationNode.value`/`private const val METADATA_DESC` declarations found repo-wide outside `MetadataReader.kt`. |
| 14 actionable `URLClassLoader(` construction sites / 11 files (Plan 02 + Plan 03) | Migrated to `urlClassLoaderOf` | ✓ VERIFIED | All 11 files (`ScalaOracle.kt`, `InMemoryClassLoader.kt`, `ContextReuseOracle.kt`, `DerivedTastyLoadSweep.kt`, `DerivedStdlibSelfConsistencyTest.kt`, and 6 `kettle-compiler-plugin` test files + `NothingErasureAcceptanceTest.kt`/`EnumRuntimeBackingTest.kt`/`DataClassRuntimeBackingTest.kt`/`SuspendMilestoneAcceptanceTest.kt`) now call `urlClassLoaderOf(`, confirmed by grep. |
| `.planning/phases/123-test-fixture-production-duplication-cleanup/deferred-items.md` | Records the 6-site/3-file deferral durably | ✓ VERIFIED | File exists, names the 3 files, line numbers, migration path, and preconditions. |
| `.planning/phases/123-test-fixture-production-duplication-cleanup/123-GATE-EVIDENCE.md` | Full before/after gate evidence | ✓ VERIFIED | File exists, documents SHAs, scope guard, per-module table, hazard-excluded re-confirmation greps, verdict PASS. |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| 9 test-fixture files (DEDUP-01/02) | `MetadataReader.kt`'s `value`/`METADATA_DESC` | Kotlin `import dev.kettle.metadata.{value,METADATA_DESC}` (or same-package for `MetadataFixtures.kt`) | WIRED | Confirmed via grep: `MetadataFixtures.kt` uses `METADATA_DESC` unqualified (same package, no import needed, direct read confirms `it.desc == METADATA_DESC` at line 26); the other 8 files import and call the shared declaration. |
| 12 call-site files (DEDUP-04) | `kettle-util`'s `urlClassLoaderOf` | Direct function call `urlClassLoaderOf(...)` | WIRED | Confirmed via grep across `kettle-tasty-emitter`, `kettle-testkit`, `kettle-compiler-plugin` source — 12 files outside the factory/its own test call it. |
| `kettle-testkit` main source set | `kettle-util` | Gradle `implementation` dependency | WIRED | `kettle-testkit/build.gradle.kts` moved `project(":kettle-util")` from `testImplementation` to `implementation`, confirmed in Phase 130's Zero-Drift-Elsewhere Guard table (`456d3d64` (123-02) attributed). |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| DEDUP-01 | 123-01 | `AnnotationNode.value`/`annotationValue` extraction logic (9 occurrences/8 files) consolidated into one shared helper | ✓ SATISFIED | `REQUIREMENTS.md` line 26-30: `[x]` Complete, traceability table line 158 maps DEDUP-01 → Phase 123 → Complete. Source confirms single definition + all callers rewired (see Truth 1). |
| DEDUP-02 | 123-01 | `METADATA_DESC` constant (duplicated in 11 files) consolidated into one shared constant | ✓ SATISFIED | `REQUIREMENTS.md` line 31-32: `[x]` Complete, traceability table line 159 maps DEDUP-02 → Phase 123 → Complete. Source confirms single definition + zero leftover inline literals (see Truth 2). |
| DEDUP-04 | 123-02, 123-03, 123-04 | `URLClassLoader(` construction (23 sites/14 files, corrected to 21/15) routed through a shared loader factory | ✓ SATISFIED | `REQUIREMENTS.md` line 37-41: `[x]` Complete with scope-correction note inline, traceability table line 161 maps DEDUP-04 → Phase 123 → Complete. Source confirms 14/11 actionable sites migrated, 6/3 hazard sites explicitly deferred (not silently dropped) per `deferred-items.md` (see Truth 3). |

No orphaned requirements: `.planning/REQUIREMENTS.md`'s Phase 123 mappings (DEDUP-01, DEDUP-02, DEDUP-04) exactly match the union of `requirements:` fields declared across all 4 plan frontmatters (123-01: DEDUP-01/02; 123-02/123-03: DEDUP-04; 123-04: DEDUP-01/02/04 — the closing gate re-asserts all three it verifies).

### Anti-Patterns Found

None found. Scanned the phase's declared key-files (SUMMARY key-files sections across all 4 plans) for TODO/FIXME/PLACEHOLDER comments, empty-return stubs, and console-log-only implementations — none present. The one inline KDoc comment at `DerivedStdlibSelfConsistencyTest.kt:57` describing the pre-migration `URLClassLoader(...)` shape as prose is stale but harmless (already named as a follow-up candidate in `deferred-items.md`, not a functional stub).

### Human Verification Required

None. This phase's scope (pure refactor/consolidation with zero intended behavior change) is fully verifiable by static grep/read plus the two independent before/after test gates (123-04's own 5-module gate and Phase 130's whole-milestone 12-module gate). No UI, timing, or external-service behavior is in scope.

### Gaps Summary

No gaps. All 4 observable truths verified against the current source tree (not just SUMMARY claims): the `AnnotationNode.value` helper and `METADATA_DESC` constant each have exactly one repo-wide definition with all former duplicates deleted and callers rewired; the `urlClassLoaderOf` factory exists in `kettle-util` and is called from all 12 actionable non-hazard sites; the 6 remaining raw `URLClassLoader(` constructions are exactly the 3 explicitly-deferred hazard files named in `deferred-items.md`, not an undisclosed miss. Both DEDUP-01/02/04 are correctly marked `[x]` Complete in `REQUIREMENTS.md` with accurate scope-correction notes. Phase 130's later whole-milestone gate independently re-confirms zero undisclosed regression from this phase's commits.

---
*Verified: 2026-11-06T18:00:00Z*
*Verifier: Claude (gsd-verifier, retroactive pass)*
