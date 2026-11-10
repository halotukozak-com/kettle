---
phase: 124-model-mapper-core-duplication-cleanup
verified: 2026-11-05T00:00:00Z
status: passed
score: 4/4 must-haves verified
---

# Phase 124: Model & Mapper Core Duplication Cleanup Verification Report

**Phase Goal:** Consolidate the `jvmOwnerIsStatic` field declaration, `ModuleMapping.kt`'s 6 sites that
re-derive a facade's qualified name instead of reusing `facade.fullName`, and the package/simple-name
join-logic reimplemented 5-6 times across `kettle-model` and `kettle-tasty-emitter` — each into a single
shared definition, with zero behavior change.

**Verified:** 2026-11-05
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP Phase 124 Success Criteria, used directly per Option B)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `jvmOwnerIsStatic`'s contract is declared once (corrected: `grep -c 'jvmOwnerIsStatic: Boolean'` Scala3Tree.kt == 3 — 1 abstract on `Scala3JvmBackedMember` + 2 KDoc-less overrides), `FunctionMapping.kt:496` use site unaffected | ✓ VERIFIED | Live `git show HEAD:...Scala3Tree.kt \| grep -n 'jvmOwnerIsStatic: Boolean'` → lines 317 (abstract), 347, 473 (overrides) = 3 matches, exactly as claimed. `sealed interface Scala3JvmBackedMember` confirmed at line 314; `Scala3DefDef`/`Scala3ValDef` both `) : Scala3JvmBackedMember`. KDoc sentence ("singleton reached through") count = 1. ROADMAP.md text carries the dated correction (verified below). |
| 2 | All 6 `ModuleMapping.kt` sites call `facade.fullName`/`originFacade.fullName`; re-derivation pattern returns zero matches | ✓ VERIFIED | Live grep on HEAD: `\$pkg\.\$\{(facade\|originFacade)\.simpleName\}` = 0; `NES("\$\{(facade\|originFacade)\.fullName\}\.` = 6. Confirmed by direct read of the 6 call sites (lines 105, 133, 187, 336, 359, 383). |
| 3 | The package/simple-name join exists as one shared helper (`qualifiedName`), called from all 6 previously-independent sites across `Scala3Tree.kt` (3), `KotlinDecls.kt` (2), `MinimalClassDef.kt` (1) | ✓ VERIFIED | Live grep on HEAD: `fun qualifiedName` = 1 definition (`kettle-util/.../QualifiedName.kt`); old inline join pattern = 0 matches; `qualifiedName(packageName, ` call count = Scala3Tree.kt:3, KotlinDecls.kt:2, MinimalClassDef.kt:1 = 6 total. `QualifiedName.kt`/`QualifiedNameTest.kt` content read directly — real implementation, 4 real test cases, not stubs. |
| 4 | A real before/after test re-run for `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter` produces identical pass/fail/skip counts | ✓ VERIFIED | `124-GATE-EVIDENCE.md` documents a two-detached-worktree run (PHASE_BASE `d2a0b546`, PHASE_HEAD `ecae8e75`, both confirmed to exist via `git cat-file -t`). kettle-model and kettle-tasty-emitter byte-identical per-testcase (138/0/0/0 and 731/0/0/0 both sides); kettle-mapper +5 allowed new PASS-only additions (440→445); kettle-util +4 allowed new PASS-only additions (9→13). Re-ran the scope guard myself: `git diff --name-status d2a0b546 ecae8e75 -- . ':(exclude).planning'` returns exactly the same 8-file list the evidence claims, zero extras. |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-util/src/main/kotlin/dev/kettle/util/QualifiedName.kt` | single join helper | ✓ VERIFIED | Read directly: `fun qualifiedName(packageName: NonEmptyString?, simpleName: NonEmptyString)` — real, one-line KDoc, no phase-ID slop. |
| `kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt` | behavior pin | ✓ VERIFIED | 4 real `@Test` methods (null package, present package, `$`-suffixed facade name, non-nullable pass-through), all PASS per gate evidence and re-confirmed via `./gradlew :kettle-util:test` (BUILD SUCCESSFUL, up-to-date from the already-passing gate run). |
| `kettle-model/.../scala3/Scala3Tree.kt` (`Scala3JvmBackedMember`) | sealed interface declaring `jvmOwnerIsStatic` once | ✓ VERIFIED | Line 314 `sealed interface Scala3JvmBackedMember { val jvmOwnerIsStatic: Boolean }`; both implementers wired (line 414, 514). |
| `kettle-mapper/.../ModuleMapping.kt` | 6 diagnostics subjects via `facade.fullName` | ✓ VERIFIED | 6 live `NES("${facade\|originFacade.fullName}.` sites confirmed by direct read, lines 105/133/187/336/359/383. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| Scala3Tree.kt (3 `fullName`/`dottedName` getters) | `dev.kettle.util.qualifiedName` | call expression | ✓ WIRED | Confirmed by grep: 3 call sites in Scala3Tree.kt. |
| KotlinDecls.kt (`KTypeRef.dottedName`, `KClassDecl.fullName`) | `dev.kettle.util.qualifiedName` | call expression | ✓ WIRED | 2 call sites confirmed. |
| MinimalClassDef.kt (`fullName`) | `dev.kettle.util.qualifiedName` | call expression | ✓ WIRED | 1 call site confirmed. |
| ModuleMapping.kt (6 collision-diagnostic subjects) | `Scala3ObjectDef.fullName` → `qualifiedName` | string-template subject | ✓ WIRED | All 6 sites use `${facade.fullName}`/`${originFacade.fullName}`; `facade.fullName` itself resolves through Plan 01's `qualifiedName` helper (transitively verified via Scala3ObjectDef.fullName's 1 of the 3 Scala3Tree.kt call sites). |
| Scala3DefDef / Scala3ValDef | `Scala3JvmBackedMember` | `override val jvmOwnerIsStatic: Boolean = true` | ✓ WIRED | Both classes' constructors confirmed implementing the interface (lines 347/473 overrides, 414/514 supertype clauses). |

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|---|---|---|---|---|
| DEDUP-03 | 124-02, 124-03 | `jvmOwnerIsStatic` field declaration consolidated | ✓ SATISFIED | REQUIREMENTS.md `[x]` with correction note; live grep confirms `all=3 abstract=1 overrides=2`; ROADMAP criterion 1 carries the dated correction text. |
| DEDUP-07 | 124-02, 124-03 | `ModuleMapping.kt`'s 6 re-derivation sites → `facade.fullName` | ✓ SATISFIED | REQUIREMENTS.md `[x]`; live grep confirms 0 re-derivations, 6 `fullName` sites. |
| DEDUP-08 | 124-01, 124-03 | package/simple-name join consolidated into `qualifiedName` | ✓ SATISFIED | REQUIREMENTS.md `[x]`; live grep confirms 1 definition, 0 old-pattern matches, 6 call sites (3+2+1). |

No orphaned requirements: REQUIREMENTS.md traceability table maps only DEDUP-03/07/08 to Phase 124; DEDUP-01/02/04 map to Phase 123, DEDUP-05/06 map to Phase 128 (correctly untouched — confirmed `[ ]` still unchecked).

### Anti-Patterns Found

None in the phase's own 8 committed files. `QualifiedName.kt` and the `Scala3JvmBackedMember` interface are real, substantive implementations (not placeholders/stubs), and all call sites are genuinely wired (not orphaned — confirmed by direct grep of call expressions, not just imports).

### Human Verification Required

None. All claims in this phase are mechanically verifiable via grep/git-show/compile, and were independently re-run rather than taken from SUMMARY/GATE-EVIDENCE text alone.

### Gaps Summary

No gaps. All 3 plans' commits exist in git history with the claimed file footprints (spot-checked `9769bea9` → `Scala3Tree.kt` only, `638ed96e` → `ModuleMapping.kt` only). The two base/head SHAs cited in `124-GATE-EVIDENCE.md` exist as real commits. The scope guard (`git diff --name-status` between those SHAs) was independently re-run and matches the evidence file's 8-file list exactly, with zero foreign commits in range. The ROADMAP's criterion-1 premise correction is present as dated prose (not just referenced) and the `grep -c 'jvmOwnerIsStatic: Boolean'` == 3 claim is independently confirmed on live HEAD content. The working tree's 48 foreign-dirty files (from a separate, actively-running Claude Code session touching `Scala3Tree.kt`, `KotlinDecls.kt`, `NonEmptyString.kt`, and most of `kettle-tasty-emitter/emitter/{asm,classfile}/`) remain uncommitted and untouched by this phase — confirmed by `git status --short` still showing exactly those same files as ` M`, not staged or committed, and excluded from both gate worktrees (which were built from committed SHAs only). These are correctly out of Phase 124's scope and were not mistaken for phase regressions.

---

_Verified: 2026-11-05_
_Verifier: Claude (gsd-verifier)_
