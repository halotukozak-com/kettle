---
phase: 111-kotlin-2-2-opt-in-flag-decision
verified: 2026-11-04T00:00:00Z
status: passed
score: 9/9 must-haves verified
---

# Phase 111: Kotlin 2.2.x Opt-in Flag Decision Verification Report

**Phase Goal:** Kotlin 2.2.x is tested as a new representative line, with one explicit, documented decision on
whether to thread the `-Xcontext-parameters` opt-in flag.
**Verified:** 2026-11-04
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `registerKotlinLineTestTask` is called exactly 5 times, with `contextParametersNeedFlag = true` appearing exactly once, only on the `line = "22"` call site | ✓ VERIFIED | `grep -c '^registerKotlinLineTestTask('` = 5, `grep -c 'fun registerKotlinLineTestTask('` = 1; `contextParametersNeedFlag = true` appears once at build.gradle.kts:386, inside the `line = "22"` block |
| 2 | The flag-threading mechanism is additive-only — the 19/20/21/24 call sites are untouched across the whole phase's commit range | ✓ VERIFIED | `git diff <first-111-01-commit>~1..HEAD -- build.gradle.kts` shows only `+` lines (new comment block, new parameter, new line-22 call-site arg); zero `-` lines |
| 3 | The decision is recorded durably in both the function-definition comment and kt22.txt's header | ✓ VERIFIED | `build.gradle.kts` lines 234-239 (comment directly above `fun registerKotlinLineTestTask(`) name Preview/Stable/2.4.0/`-Xcontext-parameters`; `kt22.txt` lines 6-9 carry the matching decision block |
| 4 | `ContextParameterIrProbeTest`'s no-flag test genuinely still uses `extraArgs = []` unconditionally, ledgered as the honest expected outcome | ✓ VERIFIED | `ContextParameterIrProbeTest.kt:113` calls `captureIrModule("Context.kt", CONTEXT_SOURCE, extraArgs = [])` (hardcoded, not gated); `kt22.txt` ledgers it under `CONSTRUCT-ABSENT` with a reason stating this is "the honest, correct outcome" |
| 5 | Cited JUnit counts in 111-GATE-EVIDENCE.md and 111-03-SUMMARY.md match on-disk evidence files | ✓ VERIFIED | `head -1` of all six `evidence/gate-*.txt` files matches cited counts (579/2, 593/2, 598/0, 629/0, 666/0, 666/0) exactly; `diff` against the respective Phase 110 baselines / `test-default-pre.txt` / `testKt22-final.txt` is empty for all six |
| 6 | KTMATRIX-03 is `[x]` Validated in REQUIREMENTS.md with correct traceability and a 5/9 coverage footer | ✓ VERIFIED | `.planning/REQUIREMENTS.md` line 37 shows `- [x] **KTMATRIX-03**`; traceability table row `KTMATRIX-03 \| Phase 111 \| Validated`; Coverage footer reads "Validated: 5 ... Pending: 4" and the dated note says "4/9 -> 5/9 validated" |
| 7 | Scope guards held — nothing changed in docs/, CI workflow, buildSrc/, README.md, or kt19/kt20/kt24.txt across the whole phase | ✓ VERIFIED | `git diff --stat <first-111-01-commit>~1..HEAD -- docs .github/workflows/ci.yml buildSrc README.md kt19.txt kt20.txt kt24.txt` is empty |
| 8 | The pre-existing uncommitted `RuntimeBackingSpecBuilders.kt` edit was never staged in any phase commit | ✓ VERIFIED | `git show --stat` on every 111-0x commit shows no touch of that file; `git status --short` still shows it as a live uncommitted modification (`M`), unrelated to this phase |
| 9 | The unrelated `-Xallow-holdsin-contract` Arrow finding is disclosed in deferred-items.md and NOT folded into the CTXFLAG/decision scope | ✓ VERIFIED | `deferred-items.md` item 1 documents it in full, handed to Phase 112; `kt22.txt` ledgers all 33 Arrow cases under `OTHER` (not `CONSTRUCT-ABSENT`/CTXFLAG); `testKt22-first-run.txt` classifies them `OTHER-HOLDSIN-CONTRACT-FLAG`, separate from `CTXFLAG=32` |

**Score:** 9/9 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-compiler-plugin/build.gradle.kts` | 5th `registerKotlinLineTestTask` call site + `contextParametersNeedFlag` parameter + decision comment | ✓ VERIFIED | All present and wired; see Truths 1-3 |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` | `contextParametersFlagArgs()` single reader | ✓ VERIFIED | `grep -rn 'kettle.kctfork.contextParametersFlag' src/test/kotlin` prints exactly one line, in this file |
| `kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt` | Empirically populated ledger with decision header | ✓ VERIFIED | Header block present, 12 entries (1 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL, 8 OTHER covering 33 testcases) |
| Six context-fixture helper files | Route through `contextParametersFlagArgs()` | ✓ VERIFIED | Confirmed in `ContextParameterAcceptanceTest.kt`, `ContextParameterIrProbeTest.kt`, `IrModuleExtractorTest.kt` (spot-checked) |
| `.planning/phases/111-.../111-GATE-EVIDENCE.md` | Per-success-criterion verdicts | ✓ VERIFIED | `PHASE111-GATE: PASS`, SC1/SC2/SC3 sections each PASS with cited evidence matching disk |
| `.planning/REQUIREMENTS.md` | KTMATRIX-03 ticked | ✓ VERIFIED | See Truth 6 |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `build.gradle.kts` `line = "22"` call | `gradle.properties`/`libs.versions.toml`/`kt22.txt` | `findTypedProperty`/`VersionCatalogsExtension`/ledger read | WIRED | Confirmed in 111-01 wiring-neutrality evidence (resolved versions 2.2.21 / 0.9.0) |
| `registerKotlinLineTestTask(contextParametersNeedFlag = true)` | `KettleCompilation.contextParametersFlagArgs()` | `systemProperty("kettle.kctfork.contextParametersFlag", "true")` read via `System.getProperty` | WIRED | Property set only when `contextParametersNeedFlag` true (line 22 only); reader confirmed single-sourced |
| Six context-fixture helpers | `KettleCompilation.compile`/`KettleEmittedClasspath.from` `extraArgs` | `extraArgs = contextParametersFlagArgs()` | WIRED | Confirmed via grep counts matching plan's acceptance criteria (2/1/6/1/1/1 occurrences across the six files) |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|--------------|--------|----------|
| KTMATRIX-03 | 111-01, 111-02, 111-03 | Test Kotlin 2.2.x as a new representative line with an explicit, documented opt-in-flag decision | ✓ SATISFIED | All three plans declare it; REQUIREMENTS.md ticked `[x]` Validated, traceability row present, coverage 5/9; no orphaned requirements found for Phase 111 |

No orphaned requirements: REQUIREMENTS.md maps only KTMATRIX-03 to Phase 111, and all three plans declare exactly that ID.

### Anti-Patterns Found

None. Scanned `build.gradle.kts`, `KettleCompilation.kt`, `ContextParameterAcceptanceTest.kt`, `IrModuleExtractorTest.kt` for TODO/FIXME/XXX/HACK/PLACEHOLDER — zero hits. No stub returns or empty handlers found in the modified files.

### Human Verification Required

None. All must-haves are structurally and empirically verifiable from Gradle/JUnit XML evidence already captured on disk, cross-checked directly against the repository state rather than trusted from SUMMARY prose.

### Gaps Summary

No gaps. All 9 specifically requested verification items were independently re-confirmed against the actual codebase (not SUMMARY claims):
1. Exactly 5 call sites, 1 definition, flag true only on line 22 — confirmed via grep.
2. Zero removed/changed lines on the 19/20/21/24 call sites across the whole phase's commit range — confirmed via `git diff` from the first 111-01 commit to HEAD.
3. Decision recorded in both the function comment and kt22.txt header — confirmed via grep of both locations.
4. `ContextParameterIrProbeTest`'s no-flag test hardcodes `extraArgs = []` and is ledgered as the honest outcome — confirmed by reading the test and the ledger entry.
5. All cited JUnit TOTAL lines (579/2, 593/2, 598/0, 629/0, 666/0, 666/0) match on-disk evidence files exactly, with empty diffs against baselines.
6. KTMATRIX-03 is `[x]` Validated with correct traceability and 5/9 coverage footer.
7. Scope guard diff (docs/, CI workflow, buildSrc/, README.md, kt19/kt20/kt24.txt) is empty across the whole phase.
8. `RuntimeBackingSpecBuilders.kt` was never touched by any Phase 111 commit; it remains the same pre-existing uncommitted modification.
9. The `-Xallow-holdsin-contract` Arrow finding is disclosed in deferred-items.md and correctly kept in `OTHER`/`OTHER-HOLDSIN-CONTRACT-FLAG` categories, never folded into `CTXFLAG` or the phase's decision scope.

Phase goal achieved: Kotlin 2.2.x is tested as the fifth representative line via the shared helper, and the project made and durably recorded one explicit decision (thread `-Xcontext-parameters`) rather than silently defaulting, with a full no-regression proof that the mechanism is a strict no-op on every other line.

---

*Verified: 2026-11-04*
*Verifier: Claude (gsd-verifier)*
