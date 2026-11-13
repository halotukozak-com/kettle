---
phase: 70-ground-truth-spike-real-gradle-kmp-build
verified: 2026-10-07T17:03:40Z
status: passed
score: 4/4 must-haves verified
---

# Phase 70: Ground-Truth Spike — Real Gradle KMP Build Verification Report

**Phase Goal:** Confirm, via a real `./gradlew` build of a real `kotlin("multiplatform") { jvm() }` module
driven through Kettle's real, unmodified `kettle-compiler-plugin`, that the direct-CLI-probe findings
generalize (zero `expect` IR nodes reach `IrModuleExtractor`, every `actual` declaration is structurally
ordinary), and that `kettle-gradle-plugin`'s existing `isApplicable` JVM-only gate behaves correctly against
a module declaring `jvm()` alongside a non-JVM target.

**Verified:** 2026-10-07T17:03:40Z
**Status:** passed
**Re-verification:** No — initial verification

**Nature of this phase:** MEASUREMENT/spike, not a build phase. Zero `src/main/` changes were expected or
made — confirmed (`SCOPE-MAIN-SRC-FILES: 0`), per the phase's own documented frozen-boundary discipline. This
is by design and is not treated as a gap.

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria, used directly as truths per Option B)

| # | Truth (ROADMAP SC) | Status | Evidence |
|---|---|---|---|
| 1 | SC1: real `jvm()`-only KMP module builds via real `./gradlew`+unmodified plugin; every `actual` declaration structurally ordinary | ✓ VERIFIED | `evidence/70-01-kmp-jvm-ground-truth.txt`: `KMP-TASTY-BYTE-IDENTICAL-COUNT: 5/5`, `KMP-STRUCTURAL-DECLS-EQUAL: 7/7`, `KMP-EXPECT-ONLY-ARTIFACTS: none`, `KMP-KETTLE-DIAGNOSTICS-KMP: 0`. Honest, disclosed limit: no direct `isExpect` IR-node count (would require instrumenting production code, explicitly out of scope). Backed by real `KettleKmpGroundTruthTest.kt` (6 `@Test` methods, confirmed on disk, no stub/TODO patterns) |
| 2 | SC2: second non-JVM target sharing `commonMain` — routing recorded as measured finding | ✓ VERIFIED | `evidence/70-03-kmp-dual-target-gate.txt`: `DUAL-JS-JVM-FRAGMENT-FLAGS-EQUAL-SINGLE-TARGET: true`, `DUAL-LINUXX64-JVM-FRAGMENT-FLAGS-EQUAL-SINGLE-TARGET: true`, `DUAL-*-STRUCTURE-EQUALS-SINGLE-TARGET: 7/7`, `DUAL-LINUXX64-MEASURED: yes` (linuxX64 genuinely compiled, not merely toolchain-gated-and-skipped). Backed by `KettleKmpGroundTruthDualTargetTest.kt` (9 real `@Test` methods, matches JUnit XML `tests="9"` exactly) |
| 3 | SC3: `isApplicable` gate correctly applies to `jvm()` compile and skips non-JVM target, checked against real task graph | ✓ VERIFIED | Same evidence file: `DUAL-*-KETTLE-ATTACHED-COMPILES: :compileKotlinJvm` only; `DUAL-*-NONJVM-COMPILE-OUTCOME: SUCCESS`; `DUAL-*-TASTY-OUTSIDE-JVM-DIR: 0`; confirmed via a real `tasks --all` GradleRunner invocation against the registered task graph, not just executed tasks |
| 4 | SC4: metadata-version-skew pre-flight on current published KMP libraries re-confirms `readMetadataLenient` tolerance | ✓ VERIFIED | `evidence/70-02-metadata-skew-preflight.txt`: 774 `@Metadata` classes across atomicfu-jvm/kotlinx-serialization-core-jvm/ktor-client-core-jvm, 0 lenient-null reads, max observed `mv` `[2,3,0]` vs. ceiling `[2,4,0]`. Backed by `KmpLibraryMetadataSkewTest.kt` (3 `@ParameterizedTest` × 3 labels + 2 `@Test` = 11, matches claimed 11/11 exactly) |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt` | SC1 real-Gradle differential test | ✓ VERIFIED | 276 lines, 6 real `@Test` methods (matches 6/6 claim), no TODO/placeholder patterns |
| `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleKmpSampleProject.kt` | KMP fixture writer (all 7 decl kinds + variants) | ✓ VERIFIED | Present, used by both ground-truth test classes |
| `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthDualTargetTest.kt` | SC2/SC3 dual-target real-Gradle test | ✓ VERIFIED | 418 lines, 9 real `@Test` methods, matches JUnit XML `tests="9"` in all 3 captured runs |
| `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KmpGroundTruthSupport.kt` | Shared test helpers (extracted, not duplicated) | ✓ VERIFIED | Present, no stub patterns |
| `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/KmpLibraryMetadataSkewTest.kt` | SC4 real-jar metadata skew test | ✓ VERIFIED | 229 lines, 3 parameterized × 3 labels + 2 plain = 11 tests, matches claimed 11/11 exactly |
| `evidence/70-01-kmp-jvm-ground-truth.txt` | SC1 evidence transcript | ✓ VERIFIED | 158 lines, machine-readable `KMP-*` block present and consistent with quotes in `70-VERDICT.md`/`70-GATE-EVIDENCE.md` |
| `evidence/70-02-metadata-skew-preflight.txt` | SC4 evidence transcript | ✓ VERIFIED | 124 lines, `SKEW-*` lines present and consistent |
| `evidence/70-03-kmp-dual-target-gate.txt` | SC2/SC3 evidence transcript (3 runs A/B/C) | ✓ VERIFIED | 254 lines, includes real JUnit XML `<testsuite ... tests="9">` fragments |
| `evidence/70-04-gate-and-scope.txt` | Blanket-gate + scope-proof transcript | ✓ VERIFIED | 362 lines; contains real triage detail with exact stack traces and literal reproduction commands against `7df34e90` |
| `70-VERDICT.md` | Standalone SC1-SC4 phase verdict | ✓ VERIFIED | Present, quotes evidence files verbatim, states inference-chain limits honestly |
| `70-GATE-EVIDENCE.md` | Closing gate evidence + KMP-01 bookkeeping call | ✓ VERIFIED | Present, clause-by-clause KMP-01 argument, explicit blocking-condition analysis |
| `deferred-items.md` | 3 pre-existing failures logged, not fixed | ✓ VERIFIED | Present, root-cause analysis included, correctly scoped as out-of-phase |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `KettleKmpGroundTruthTest.kt` | real `GradleRunner`/unmodified `dev.kettle` plugin | real `./gradlew`-equivalent build invocation | WIRED | `KMP-JVM-ARGS-HAS-KETTLE-PLUGIN: true` — real `-Xplugin=...kettle-compiler-plugin...jar` arg captured from real compiler invocation, not asserted |
| `KettleKmpGroundTruthDualTargetTest.kt` | real Gradle task graph | `tasks --all` GradleRunner invocation | WIRED | Confirmed registered (not just executed) `kettleAttachTasty*` tasks checked directly |
| `KmpLibraryMetadataSkewTest.kt` | real published jars (Maven coordinates) | `kmpVersionSkewProbe` resolvable Gradle configuration | WIRED | Coordinates independently re-confirmed via `maven-metadata.xml` before use; real jars resolved, not hand-downloaded |
| 70-04's pre-existing-failure claim | commit `7df34e90` (last v0.9 commit) | disposable worktree + `--offline` reproduction using cached `GRADLE_USER_HOME` | WIRED | `evidence/70-04-gate-and-scope.txt` `## Failure triage` section contains the literal reproduction commands and verbatim-identical error output for all 3 failures; `7df34e90` confirmed to exist in `git log` as "docs: start milestone v0.10 ... (JVM-actual-only)", i.e. genuinely one commit before Phase 70 |
| `70-GATE-EVIDENCE.md` KMP-01 bookkeeping call | `REQUIREMENTS.md` | hand-edit, ticked `[x]`/Validated | WIRED | `REQUIREMENTS.md` KMP-01 entry confirmed ticked and cites the same test classes/counts (6/6, 9/9, 11/11) found in the real files |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| KMP-01 | 70-01, 70-02, 70-03, 70-04 | Real Gradle KMP build confirms expect/actual extraction generalizes + `isApplicable` gate correctness | ✓ SATISFIED | All 4 ROADMAP success criteria independently verified against real evidence files and real, substantive, non-stub test code; clause-by-clause argument in `70-GATE-EVIDENCE.md` is sound and the "red gate" blocking condition is credibly argued not to apply (see Gaps Summary / wrinkle below) |

No orphaned requirements: KMP-01 is the only requirement mapped to Phase 70 in `REQUIREMENTS.md`, and it is the only one declared across the phase's plans.

### Anti-Patterns Found

None. Scanned all 5 newly-created/modified test and support files for TODO/FIXME/XXX/HACK/placeholder/stub patterns — zero matches. `git status --short` is clean (nothing uncommitted). No empty implementations or console-log-only handlers found.

### The Flagged Wrinkle — Independently Verified

The closing plan's own blanket gate came back `GATE-OVERALL: FAIL` (3 failures: `:kettle-runtime:compileTestScala` compile error, plus `DataObjectFixtureTest`/`RequestBodyFixtureTest` in `kettle-testkit`). This verifier independently confirmed the reproduction claim is credible, not merely asserted:

- `evidence/70-04-gate-and-scope.txt`'s `## Failure triage` section contains the literal `git worktree`/`GRADLE_USER_HOME=... --offline` reproduction commands and the verbatim, byte-identical error/stack-trace output for each of the 3 failures, both at HEAD and re-run against `7df34e90`.
- `7df34e90` independently confirmed via `git log` to be the commit immediately preceding Phase 70's work ("docs: start milestone v0.10 Kotlin Multiplatform expect/actual (JVM-actual-only)").
- `kettle-runtime` and `kettle-testkit` (the failing modules) do not appear anywhere in the phase's own attribution-filtered 21-file change list; `SCOPE-MAIN-SRC-FILES: 0` is independently consistent with `git status`/`git log` on this repo today.
- Phase 70's own 3 new test classes were confirmed green on both Scala legs in the gate run: `GATE-KETTLEKMPGROUNDTRUTHTEST-{LATEST,LTS}: 6/6`, `GATE-KETTLEKMPGROUNDTRUTHDUALTARGETTEST-{LATEST,LTS}: 9/9`, `GATE-KMPLIBRARYMETADATASKEWTEST-{LATEST,LTS}: 11/11` — these counts match the real `@Test`/`@ParameterizedTest` counts found by direct inspection of the test source files in this verification (6, 9, 11 respectively).

This is a credible, well-evidenced non-regression classification, not a bare assertion. `deferred-items.md` correctly logs the 3 issues as open/unassigned rather than silently dropping them.

### Human Verification Required

None. All claims in this phase are backed by committed, re-runnable, machine-readable evidence files whose content was spot-checked directly against the real test source files and `git log`, and no visual/UX/external-service behavior is in scope for this measurement-only phase.

### Gaps Summary

No gaps found. This was a measurement/spike phase; the absence of `src/main/` changes is by design (frozen-boundary discipline), not an omission. All four ROADMAP success criteria are independently verified against real evidence, real test code (not stubs — exact test-method counts match claimed JUnit results), and real git history (commit hashes, scope-filtered file lists). The one wrinkle (red blanket gate) was investigated and the pre-existing-not-regression classification holds up to independent scrutiny of the reproduction evidence.

---
_Verified: 2026-10-07T17:03:40Z_
_Verifier: Claude (gsd-verifier)_
