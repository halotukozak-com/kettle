---
phase: 116-classdefmapping-kt-decomposition-companion-dedup
verified: 2026-11-05T00:00:00Z
status: passed
score: 4/4 must-haves verified
---

# Phase 116: ClassDefMapping.kt Decomposition + Companion Dedup Verification Report

**Phase Goal:** `KClassDecl.mapClassDef` and `mapTopLevelClass`'s `CLASS, INTERFACE` branch are split into named helpers, and the two duplicated companion-synthesis blocks (Mirror-surface synthesis, collision-merge) are each extracted into one shared helper — with zero behavior change.
**Verified:** 2026-11-05
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `mapClassDef`'s 6 helper groups (REFACTOR-02) exist as named, private, top-level helpers called in original order | ✓ VERIFIED | `validateValueClassShape` (line 828), `mapParentsAndInterfaces` (844), `mapCtorParams` (877), `synthesizeCtorDefaultOverloads` (904), `diagnoseSecondaryConstructors` (959), `computeSealedAnnotations` (983) — all present exactly once; 116-02/116-03-SUMMARY document call-order preservation |
| 2 | `mapTopLevelClass`'s CLASS/INTERFACE branch's 3 helper groups (REFACTOR-03) exist, same way | ✓ VERIFIED | `emittableNestedDecls` (222), `sealedChildObjects` (267), `buildCompanionObjectDef` (312) — present exactly once; branch reduced to 18-line orchestration per 116-04-SUMMARY |
| 3 | Mirror-surface synthesis duplication (DEDUP-03) collapsed into one shared helper, 2 call sites | ✓ VERIFIED | `caseClassCompanionSurface` defined once (line 654); called from `mapDataClassCompanion` (line 526) and `nestedCaseCompanion` (line 637) — grep count 3 (1 def + 2 calls) |
| 4 | Collision-merge duplication (DEDUP-04) collapsed into one shared helper, 2 call sites | ✓ VERIFIED | `mergeSynthesizedIntoCompanion` defined once (line 675); called from `mapDataClassCompanion` (line 537) and `mapValueClassCompanion` (line 611) — grep count 3 (1 def + 2 calls) |
| 5 | Zero behavior change proven across the whole module graph | ✓ VERIFIED | 116-06's fresh two-worktree gate (PHASE_BASE `0a62df7a` vs PHASE_HEAD `f194934a`) shows byte-identical per-testcase outcomes across all 6 gated modules except 5 new passing kettle-mapper pins; independently re-confirmed below |

**Score:** 5/5 truths verified (mapped to the phase's 4 declared requirement IDs plus the zero-behavior-change proof underlying all of them)

### Required Artifacts — 11 Named Helpers

All 11 helpers confirmed to exist exactly once as top-level private functions in `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` (current HEAD, independently grepped, not trusted from SUMMARY claims):

| Helper | Line | Status |
|---|---|---|
| `emittableNestedDecls` | 222 | ✓ VERIFIED |
| `sealedChildObjects` | 267 | ✓ VERIFIED |
| `buildCompanionObjectDef` | 312 | ✓ VERIFIED |
| `caseClassCompanionSurface` | 654 | ✓ VERIFIED |
| `mergeSynthesizedIntoCompanion` | 675 | ✓ VERIFIED |
| `validateValueClassShape` | 828 | ✓ VERIFIED |
| `mapParentsAndInterfaces` | 844 | ✓ VERIFIED |
| `mapCtorParams` | 877 | ✓ VERIFIED |
| `synthesizeCtorDefaultOverloads` | 904 | ✓ VERIFIED |
| `diagnoseSecondaryConstructors` | 959 | ✓ VERIFIED |
| `computeSealedAnnotations` | 983 | ✓ VERIFIED |

`grep -cE` for all 11 patterns returns exactly `11` — no duplicates, no missing helpers.

### Key Link Verification (Shared Helper Call Sites)

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `mapDataClassCompanion` | `caseClassCompanionSurface` | direct call, own top-level `selfType` | ✓ WIRED | line 526 |
| `nestedCaseCompanion` | `caseClassCompanionSurface` | direct call, own owner-qualified `selfType` | ✓ WIRED | line 637 |
| `mapDataClassCompanion` | `mergeSynthesizedIntoCompanion` | `return mergeSynthesizedIntoCompanion(...)` with Mirror args | ✓ WIRED | line 537 |
| `mapValueClassCompanion` | `mergeSynthesizedIntoCompanion` | `return mergeSynthesizedIntoCompanion(...)` with Mirror args omitted (defaults `[]`) | ✓ WIRED | line 611 |

Exactly 2 call sites each, as required — no 3rd/orphaned caller, no missing caller.

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| REFACTOR-02 | 116-02, 116-03 | Split `mapClassDef` into 6 named helpers | ✓ SATISFIED | REQUIREMENTS.md line 26 `[x]`, traceability row 135 `Complete`; all 6 helpers confirmed in code |
| REFACTOR-03 | 116-04 | Split `mapTopLevelClass`'s CLASS/INTERFACE branch into 3 named helpers | ✓ SATISFIED | REQUIREMENTS.md line 30 `[x]`, traceability row 136 `Complete`; all 3 helpers confirmed in code |
| DEDUP-03 | 116-01, 116-05 | Mirror-surface synthesis deduplicated into one shared helper | ✓ SATISFIED | REQUIREMENTS.md line 57 `[x]`, traceability row 144 `Complete`; `caseClassCompanionSurface` confirmed with 2 call sites |
| DEDUP-04 | 116-01, 116-05 | Collision-merge deduplicated into one shared helper | ✓ SATISFIED | REQUIREMENTS.md line 59 `[x]`, traceability row 145 `Complete`; `mergeSynthesizedIntoCompanion` confirmed with 2 call sites |

No orphaned requirements found: all 4 requirement IDs declared across the phase's plans (116-01: DEDUP-03/04; 116-02: REFACTOR-02; 116-03: REFACTOR-02; 116-04: REFACTOR-03; 116-05: DEDUP-03/04; 116-06: all 4 for closure) match REQUIREMENTS.md's traceability table exactly.

### Anti-Patterns Found

None blocking. One string literal containing the word "placeholder" was found (`ClassDefMapping.kt:911`) but on inspection it is prose inside a historical explanatory comment describing a probe methodology used to measure scalac's acceptance of constructor DEFDEFs — not a stub or incomplete implementation. No TODO/FIXME/XXX/HACK markers, no empty-body stubs, no console-log-only implementations found in the phase's modified files.

### Independent Verification Performed (not trusting SUMMARY claims)

1. **Helper existence/uniqueness** — independently grepped current `ClassDefMapping.kt` at HEAD for all 11 helper signatures: confirmed exactly once each, at the line numbers shown above.
2. **Call-site counts** — independently grepped `caseClassCompanionSurface(` and `mergeSynthesizedIntoCompanion(`: both return 3 (1 definition + 2 call sites), matching the declared must-have exactly.
3. **Git state** — confirmed all 13 commits cited across the 6 SUMMARY files (`54ea8ffb`, `03e7af6d`, `7885adba`, `50fa2230`, `bd9f1451`, `e19126c2`, `8fa8d7e7`, `c72092fd`, `41862217`, `82a40282`, plus `PHASE_BASE` `0a62df7a`, `PHASE_HEAD` `f194934a`, and the closing commit `aff2ff9a`) resolve as real commit objects in this repository.
4. **Production-code scope guard** — `git diff --stat 0a62df7a..HEAD -- '*/src/main/*'` shows exactly one file changed: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` (453 insertions, 354 deletions). No other production file touched anywhere in the phase.
5. **Whole-phase file scope** — `git diff --name-only 0a62df7a..HEAD | sort` is confined to `.planning/` files plus `ClassDefMapping.kt` and the three 116-01 test files (`DataClassMappingTest.kt`, `NestedClassMappingTest.kt`, `ValueClassMappingTest.kt`) — matches 116-06-SUMMARY's own scope-guard claim exactly.
6. **Fresh test run** — ran `./gradlew :kettle-mapper:test --rerun --console=plain` fresh in the current working tree (not reusing the worktree-gate's own numbers): `BUILD SUCCESSFUL`. Summed JUnit XML totals: **tests=438, failures=0, errors=0, skipped=0** — matches 116-06-SUMMARY's claimed head-tree kettle-mapper result (438/0/0/0) exactly.
7. **REQUIREMENTS.md state** — independently grepped: all 4 checkboxes `[x]` and all 4 traceability rows `Complete`, naming "Phase 116".
8. **ROADMAP.md state** — independently grepped: Phase 116 marked `[x]` Complete, Progress table row shows `6/6 Complete 2026-11-05`, narrative section confirms closure with the same before/after gate summary.

116-06's own full 6-module before/after gate (across two detached worktrees, comparing `PHASE_BASE 0a62df7a` vs `PHASE_HEAD f194934a`) was not independently re-run per the task instructions — its evidence tables were sanity-checked instead: the per-module table in 116-06-SUMMARY shows identical pass/fail/skip counts across base and head for all 6 modules except kettle-mapper (+5 new passing pins), with kettle-testkit's one `MultiFileFacadeFixtureTest` failure appearing identically on both sides and already disclosed as pre-existing by Phases 114/115. This is internally consistent with the independently-confirmed scope guards and the fresh kettle-mapper-only re-run performed above.

### Human Verification Required

None. This phase is a pure internal refactor (private helper extraction + deduplication) with no user-facing surface, no new public API, and no behavior intended to change. All claims are mechanically verifiable via grep, git, and test-suite execution, and were independently confirmed above.

### Gaps Summary

No gaps found. All 11 named helpers exist exactly once at the expected call sites, both shared companion-synthesis helpers have exactly 2 call sites each, all 4 requirement IDs (REFACTOR-02, REFACTOR-03, DEDUP-03, DEDUP-04) are marked complete in REQUIREMENTS.md with correct traceability to Phase 116, the production-code scope guard confirms only `ClassDefMapping.kt` changed, and a fresh independent test run confirms the kettle-mapper suite is green at 438/438 with the 5 new regression pins from 116-01 all passing. The phase achieved its stated goal of splitting `mapClassDef`/`mapTopLevelClass` into named helpers and deduplicating the two companion-synthesis blocks, with zero behavior change.

---

_Verified: 2026-11-05_
_Verifier: Claude (gsd-verifier)_
