---
phase: 114-early-low-risk-deduplication
verified: 2026-11-04T00:00:00Z
status: passed
score: 5/5 must-haves verified
---

# Phase 114: Early Low-Risk Deduplication Verification Report

**Phase Goal:** Eliminate the three smallest, most isolated duplication findings from the v0.19 cleanup audit —
`outerParamName`/`OUTER_BASE_NAME` duplicated across `kettle-compiler-plugin` and `kettle-metadata-frontend`,
`splitClassName` duplicated within `kettle-metadata-frontend`, and the `deriveRecording` test-harness pattern
independently redefined across 6 `kettle-testkit` test files — with zero behavior change anywhere.

**Verified:** 2026-11-04
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|---|---|---|
| 1 | `OUTER_BASE_NAME`/`freshName` exist exactly once, in `kettle-util`, both extractors call it | ✓ VERIFIED | `kettle-util/src/main/kotlin/dev/kettle/util/FreshNames.kt:7,10` is the sole definition site; `IrModuleExtractor.kt:27,244` and `MetadataClassExtractor.kt:20,227` both `import dev.kettle.util.OUTER_BASE_NAME`/`freshName` and call `freshName(OUTER_BASE_NAME, ...)`; zero `fun outerParamName` hits anywhere in `*.kt` |
| 2 | `splitClassName` exists exactly once in `kettle-metadata-frontend`, called from both extractor and type-mapper, with distinct pre-existing outputs preserved | ✓ VERIFIED | Sole definition in `ClassNames.kt:15` (`internal fun splitClassName`); `MetadataTypeMapperImpl.kt:321,400` call it directly (dot-qualified shape kept); `MetadataClassExtractor.kt:114-115` calls it then applies `.substringAfterLast('.')` (bare shape). `SplitClassNameTest.kt` has a real JUnit test for both shapes (`Outer.Companion` dot-qualified test at line 12-16, bare-name test at line 40-46) plus a blank-rejection test |
| 3 | A single shared `deriveWithEvidence` helper replaces the 6 `deriveRecording` sites; unrelated `derive(tmp)` one-liners untouched | ✓ VERIFIED | `DeriveWithEvidence.kt:11` is the sole `fun deriveWithEvidence` definition; all 6 target files (`CompanionFixtureTest`, `VarargFixtureTest`, `DataObjectFixtureTest`, `DefaultBridgeFixtureTest`, `A1FixtureProofTest`, `Http4kConsumerProofTest`) keep a thin `deriveRecording` wrapper that delegates to `deriveWithEvidence(...)`; `grep -rln "private fun derive(tmp"` still returns 30, and spot-checked `kettle-tasty-emitter`/`kettle-consumer` one-liners are untouched plain functions |
| 4 | Zero touches under `kettle-tasty-emitter/.../emitter/{classfile,asm}/` across the whole phase | ✓ VERIFIED | `git diff --name-only $PHASE_BASE..HEAD -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm` printed nothing; whole-phase `git diff --name-only $PHASE_BASE..HEAD` is exactly the expected file set (5 main-source files + 1 new test file + 8 testkit test files + `.planning/` bookkeeping) |
| 5 | REQUIREMENTS.md correctly reflects DEDUP-01/02/05 as complete, matching actual code state; no orphaned/mis-scoped requirement IDs | ✓ VERIFIED | `.planning/REQUIREMENTS.md:51,54,61` show `- [x]` for all three; traceability table rows 142-146 say `Complete`; DEDUP-03/DEDUP-04 correctly remain `Pending`/Phase 116, not touched by this phase |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-util/src/main/kotlin/dev/kettle/util/FreshNames.kt` | `OUTER_BASE_NAME` + `freshName` | ✓ VERIFIED | Exists, substantive (10 lines, real logic), wired into both extractors |
| `kettle-util/src/test/kotlin/dev/kettle/util/FreshNamesTest.kt` | Direct unit test | ✓ VERIFIED | 5 `@Test` cases; independently re-ran `./gradlew :kettle-util:test --tests "*FreshNamesTest*" --rerun` in a fresh detached worktree at current HEAD — `BUILD SUCCESSFUL`, XML shows `tests="5" failures="0" errors="0" skipped="0"` |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClassNames.kt` | `splitClassName` + `SplitClassName` | ✓ VERIFIED | Sole definition, used by both call sites |
| `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/SplitClassNameTest.kt` | Pins both shapes | ✓ VERIFIED | 6 test methods covering dot-qualified, bare, default-package, and blank-rejection cases |
| `kettle-testkit/.../DeriveWithEvidence.kt` | Shared evidence helper | ✓ VERIFIED | Sole `deriveWithEvidence` definition; imports `dev.kettle.consumer.DerivedJarAssembler` explicitly (avoiding the same-package legacy class trap) |
| `.planning/phases/.../114-04-SUMMARY.md` | Before/after gate evidence | ✓ VERIFIED | Documents per-module base/head test counts (kettle-util, kettle-metadata-frontend, kettle-compiler-plugin, kettle-testkit, kettle-consumer, kettle-tasty-emitter all byte-identical except new passing tests), evidence-directory diff (one disclosed, investigated, confirmed-nondeterministic TASTY UUID difference in an untouched test), and scope guards |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `IrModuleExtractor.kt` | `dev.kettle.util.freshName` | import + call | ✓ WIRED | `freshName(OUTER_BASE_NAME, declaredCtorParams.map { it.name.toString() })` at line 244 |
| `MetadataClassExtractor.kt` | `dev.kettle.util.freshName` | import + call | ✓ WIRED | Identical pattern at line 227 |
| `MetadataClassExtractor.kt` | `splitClassName` in `ClassNames.kt` | call + `.substringAfterLast('.')` | ✓ WIRED | Lines 114-115 |
| `MetadataTypeMapperImpl.kt` | `splitClassName` in `ClassNames.kt` | direct call, 2 sites | ✓ WIRED | Lines 321, 400 |
| 6 `deriveRecording` test files | `deriveWithEvidence` | delegation | ✓ WIRED | All 6 confirmed via `grep -rln "deriveWithEvidence("` (7 files total: helper + 6 callers) |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| DEDUP-01 | 114-01 | Unify `outerParamName`/`OUTER_BASE_NAME` | ✓ SATISFIED | Truth 1 above |
| DEDUP-02 | 114-02 | Unify `splitClassName` | ✓ SATISFIED | Truth 2 above |
| DEDUP-05 | 114-03 | Unify `deriveRecording` test harness | ✓ SATISFIED | Truth 3 above |

No orphaned requirements: DEDUP-03/DEDUP-04 are correctly scoped to Phase 116 in REQUIREMENTS.md and were never claimed by any Phase 114 plan.

### Anti-Patterns Found

None. Scanned all touched main-source files (`FreshNames.kt`, `ClassNames.kt`, `DeriveWithEvidence.kt`, `IrModuleExtractor.kt`, `MetadataClassExtractor.kt`, `MetadataTypeMapperImpl.kt`) for TODO/FIXME/XXX/HACK/placeholder/stub patterns — the only "placeholder" hits are pre-existing, unrelated domain terminology (referring to a KClassDecl's `Any` placeholder type), not incomplete code.

### Human Verification Required

None. All claims were independently verifiable via grep, git diff, and a live Gradle re-run.

### Gaps Summary

No gaps found. Independent verification (not trusting the SUMMARYs) confirmed:
- Exactly one definition each of `OUTER_BASE_NAME`/`freshName`, `splitClassName`, and `deriveWithEvidence`, each correctly wired to all intended call sites.
- The DEDUP-02 "behavior-identical" audit correction is real and preserved: `SplitClassNameTest.kt` has an actual test proving the dot-qualified vs. bare-name distinction, not just an assertion in prose.
- The 30 unrelated `derive(tmp)` one-liners (including spot-checked ones in `kettle-tasty-emitter` and `kettle-consumer`) are untouched plain functions, consistent with DEDUP-05's declared 6-site scope.
- Zero touches under `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{classfile,asm}/` — confirmed via `git diff` across the full phase commit range, respecting the instruction not to disturb the concurrent peer session's in-progress migration there.
- `.planning/REQUIREMENTS.md` ticks match real code state; DEDUP-03/DEDUP-04 remain correctly Pending for Phase 116.
- Independently re-ran `./gradlew :kettle-util:test --tests "*FreshNamesTest*" --rerun` in a fresh detached worktree (not reusing the SUMMARY's claimed log): `BUILD SUCCESSFUL`, 5/5 tests passing — matches the 114-04-SUMMARY.md table.

---

_Verified: 2026-11-04_
_Verifier: Claude (gsd-verifier)_
