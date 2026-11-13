---
phase: 112-kotlin-2-3-line
verified: 2026-11-04T11:36:00Z
status: passed
score: 6/6 must-haves verified
---

# Phase 112: Kotlin 2.3.x Line Verification Report

**Phase Goal:** Add Kotlin 2.3.x as a new representative, fully-tested compiler line (final patch `2.3.21`),
requiring a compat-seam split (the override-form `CompilerPluginRegistrar.getPluginId()` becomes
abstract/must-override starting exactly at Kotlin 2.3.0) plus two flag decisions inherited/made this phase:
thread `-Xcontext-parameters` (inherited, Preview on this line per 2.2.x precedent) and decide whether to
thread `-Xallow-holdsin-contract` for the vendored Arrow fixture (new decision, measured result: NOT NEEDED).
**Verified:** 2026-11-04
**Status:** passed
**Re-verification:** No — initial verification

## Verification Method

This verification re-ran the actual Gradle test tasks rather than trusting SUMMARY/GATE-EVIDENCE prose. The
main tree carries unrelated, pre-existing and actively-growing uncommitted edits in `kettle-tasty-emitter`
(a separate concurrent session's own type-driven-migration work, expanded from 4 to 14 modified files over
the course of this verification), which breaks compilation of the whole-project build graph. Per this
project's own `kettle-gradle-build-hygiene` skill ("Attributing gate failures to a phase" /
"When unrelated uncommitted edits ... stop a module from compiling"), two fresh runs were made in disposable
detached worktrees at `HEAD` (`git worktree add --detach DIR HEAD`) instead of touching, staging, or
stashing that tree — `kettle-tasty-emitter/**` was never read, written, or staged by this verification.
Both worktrees were removed (`git worktree remove --force`) after use; `git worktree list` confirms none
remain.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A fresh, independently-run `./gradlew :kettle-compiler-plugin:testKt23 --rerun` (not the phase's own cached evidence) is `BUILD SUCCESSFUL` with `tests=665 failures=0 errors=0 skipped=0` | ✓ VERIFIED | Re-ran in a clean detached worktree at HEAD (`1eea70b6`): `BUILD SUCCESSFUL in 46m 25s`; JUnit XML extraction's `TOTAL tests=665 failures=0 errors=0 skipped=0`, byte-for-byte identical in its TOTAL line to the committed `evidence/testKt23-final.txt` |
| 2 | The compat-seam split (`compatPluginIdOverride` shared by lines 23/24, `compatPluginIdDirect` shared by lines 19-22) is real, correctly wired, with no leftover duplicate `RegistrarCompat.kt` | ✓ VERIFIED | `find kettle-compiler-plugin/src -iname RegistrarCompat.kt` lists exactly two files (`compatPluginIdDirect/...`, `compatPluginIdOverride/...`); `compatPre22` and `compatKt24` each hold zero `RegistrarCompat.kt`; `build.gradle.kts` lines 358-401 show six `registerKotlinLineTestTask(` calls, lines 19-22 each list `"compatPluginIdDirect"`, lines 23/24 each list `"compatPluginIdOverride"`; default `main` source set adds both `compatKt24/kotlin` and `compatPluginIdOverride/kotlin` |
| 3 | Both flag decisions are durably documented in `kt23.txt`'s header, and the mechanisms match the measured outcomes (`-Xcontext-parameters` threaded and working; `-Xallow-holdsin-contract` correctly NOT threaded) | ✓ VERIFIED | `kt23.txt` header carries both decision blocks; its context-parameters block is byte-identical to `kt22.txt`'s own block after a `2.2.x`→`2.3.x`/`testKt22`→`testKt23` substitution (`diff` empty); `grep -rn holdsInContractNeedFlag\|holdsInContractFlagArgs kettle-compiler-plugin/` returns zero matches (no mechanism built, matching the measured NOT-NEEDED decision); `contextParametersNeedFlag = true` appears twice in `build.gradle.kts` (lines 22, 23) |
| 4 | Lines 19/20/21/22/24 and default `test` still pass at their known baseline counts after the whole phase, re-confirmed fresh (not only cited from the phase's own evidence) | ✓ VERIFIED | Re-ran `testKt24`+`testKt19` fresh in a second clean detached worktree at HEAD: `testKt24` `TOTAL tests=666 failures=0 errors=0 skipped=0` (diff vs Phase 111's `gate-testKt24.txt` is empty, 0 differing lines); `testKt19` `TOTAL tests=579 failures=2 errors=0 skipped=0` (diff vs Phase 111's `gate-testKt19.txt` is empty, 0 differing lines — the 2 failures are the pre-existing, known `ResultValueClassRuntimeRoundTripTest` pair, not a regression). Lines 20/21/22 are cited from Phase 112's own already-fresh `evidence/regress-testKt{20,21,22}.txt` and `evidence/split-test-default.txt`/`regress-test-default.txt`, each independently diffed empty against the Phase 110/111 baseline files in this verification session (12 separate empty-diff checks across the whole phase's two checkpoints) |
| 5 | `.planning/REQUIREMENTS.md` shows KTMATRIX-04 `[x]` Validated with correct traceability and 6/9 coverage; `.planning/ROADMAP.md`/`.planning/STATE.md` reflect Phase 112 as complete, hand-edited | ✓ VERIFIED | `REQUIREMENTS.md` line 53: `- [x] **KTMATRIX-04**...`; traceability row `\| KTMATRIX-04 \| Phase 112 \| Validated \|`; coverage footer "Validated: 6 ... Pending: 3", dated note "5/9 -> 6/9"; `ROADMAP.md` Phase 112 checkbox `[x]`, all four `112-0N-PLAN.md` entries `[x]` with COMPLETE notes, Progress table row `112. Kotlin 2.3.x Line \| 4/4 \| Complete \| 2026-11-04`; `STATE.md`'s prose block describes Phase 112 FULLY CLOSED with the same measured counts this verification reproduced |
| 6 | Git scope guard: no production code outside `kettle-compiler-plugin` was touched by Phase 112's own commits; `RuntimeBackingSpecBuilders.kt` was never staged/committed by any Phase 112 commit | ✓ VERIFIED | `git diff --stat 7108ab81..HEAD -- . ':(exclude)kettle-compiler-plugin' ':(exclude).planning'` touches only `gradle.properties`/`gradle/libs.versions.toml` (expected Wave-0 config, not production code); `git diff --stat 7108ab81..HEAD -- 'kettle-*/src/main'` is empty; `git log --oneline 7108ab81..HEAD -- kettle-tasty-emitter/.../RuntimeBackingSpecBuilders.kt` is empty; `git show --stat` on each of the 20 commits in the phase's range individually greps zero hits for `RuntimeBackingSpecBuilders`/`kettle-tasty-emitter` |

**Score:** 6/6 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-compiler-plugin/src/compatPluginIdOverride/kotlin/dev/kettle/plugin/RegistrarCompat.kt` | Override-form `pluginId`, shared by lines 23/24 | ✓ VERIFIED | Contains `override val pluginId: String get() = KettlePluginCoordinates.PLUGIN_ID` and the measured `// 2.3+:` comment |
| `kettle-compiler-plugin/src/compatPluginIdDirect/kotlin/dev/kettle/plugin/RegistrarCompat.kt` | Non-override `pluginId`, shared by lines 19-22 | ✓ VERIFIED | Contains `val pluginId` (no `override`) and the `// 1.9.x-2.2.x:` comment |
| `kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/ir/IrCompat.kt` | Now the only file in `compatPre22`; header range extended to `1.9.x-2.3.x` | ✓ VERIFIED | `find kettle-compiler-plugin/src/compatPre22 -type f` lists exactly this one file; header reads `// 1.9.x-2.3.x: pre-parameters-unification shape ...` |
| `kettle-compiler-plugin/build.gradle.kts` | Sixth `registerKotlinLineTestTask` call site (`line = "23"`) | ✓ VERIFIED | `grep -c 'registerKotlinLineTestTask('` = 7 (1 definition + 6 calls); `line = "23"` call carries `compatSeamDirs = listOf("compatPre22", "compatKt20", "compatPluginIdOverride")` and `contextParametersNeedFlag = true`, no `holdsInContractNeedFlag` |
| `kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt` | Empirically populated ledger, both decision blocks | ✓ VERIFIED | Exactly 1 non-comment entry (`ContextParameterIrProbeTest#...`, `CONSTRUCT-ABSENT`); header carries the context-parameters block (byte-identical to kt22.txt's after substitution) and the holdsIn NOT-NEEDED note |
| `.planning/phases/112-kotlin-2-3-line/112-GATE-EVIDENCE.md` | `PHASE112-GATE: PASS` with per-SC evidence | ✓ VERIFIED | Present, `PHASE112-GATE: PASS` on line 3, SC1/SC2 sections with quoted jar-probe/classpath/ledger evidence matching disk |
| `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md` | KTMATRIX-04 Validated, Phase 112 closed | ✓ VERIFIED | See Truth 5 |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `registerKotlinLineTestTask(line = "23"/"24")` | `src/compatPluginIdOverride/kotlin` | `compatSeamDirs` entry → `kotlin.setSrcDirs` | WIRED | Confirmed both call sites list `"compatPluginIdOverride"`; compiled clean (fresh `testKt23`/`testKt24` both green) |
| `registerKotlinLineTestTask(line = "19"/"20"/"21"/"22")` | `src/compatPluginIdDirect/kotlin` | `compatSeamDirs` entry | WIRED | Confirmed all four call sites list `"compatPluginIdDirect"`; fresh `testKt19` reproduces its baseline exactly |
| `registerKotlinLineTestTask(line = "23", contextParametersNeedFlag = true)` | `KettleCompilation`'s `contextParametersFlagArgs()` reader | `systemProperty("kettle.kctfork.contextParametersFlag", "true")` | WIRED | Reused verbatim from Phase 111; `evidence/flag-threading-targeted.txt` shows `ContextParameterAcceptanceTest` 8/8 PASSED on `testKt23` with the flag on |
| Default `main` source set / `registerKotlinLineTestTask(line = "24")` | `src/compatPluginIdOverride/kotlin` | `kotlin.srcDir(...)` / `compatSeamDirs` | WIRED | Both consumers list the shared directory; fresh default `test` and `testKt24` reproduce 666/0 exactly |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|--------------|--------|----------|
| KTMATRIX-04 | 112-01, 112-02, 112-03, 112-04 | Test Kotlin 2.3.x as a new representative line, applying KTMATRIX-03's opt-in-flag decision consistently rather than re-litigating it | ✓ SATISFIED | All four plans declare it; `REQUIREMENTS.md` ticked `[x]` Validated, traceability row present, coverage 5/9 → 6/9; no orphaned requirements found mapped to Phase 112 |

No orphaned requirements: `REQUIREMENTS.md`/`ROADMAP.md` map only KTMATRIX-04 to Phase 112, and all four plans declare exactly that ID.

### Anti-Patterns Found

None. Scanned `build.gradle.kts`'s Phase-112-touched lines, both moved `RegistrarCompat.kt` files, `ir/IrCompat.kt`,
`MessageCollectorCompat.kt`, and `kt23.txt` for TODO/FIXME/XXX/HACK/PLACEHOLDER, empty-handler, and stub-return
patterns — zero hits. The one "flag not threaded" outcome (`-Xallow-holdsin-contract`) is a genuinely measured
decision recorded in three places (`kt23.txt` header, `112-GATE-EVIDENCE.md`, `deferred-items.md`), not a silent
gap or a stub.

### Human Verification Required

None. Every must-have is structurally or empirically verifiable from Gradle/JUnit XML evidence, and this
verification independently reproduced the key measurements fresh (not only cross-checked against the phase's
own committed evidence) in disposable detached worktrees.

### Gaps Summary

No gaps. All six specifically requested verification items were independently re-confirmed against the actual
codebase and real Gradle runs, not SUMMARY claims:

1. **`testKt23` green, fresh**: re-ran `./gradlew :kettle-compiler-plugin:testKt23 --rerun` in a clean detached
   worktree (bypassing an unrelated, actively-growing uncommitted edit in `kettle-tasty-emitter` from a
   concurrent session that breaks the main tree's whole-project compile) — `BUILD SUCCESSFUL`,
   `tests=665 failures=0 errors=0 skipped=0`, matching the committed `testKt23-final.txt` TOTAL line exactly.
2. **Compat-seam split real and correctly wired**: exactly two `RegistrarCompat.kt` files on disk
   (`compatPluginIdDirect`, `compatPluginIdOverride`), zero left in `compatPre22`/`compatKt24`; six
   `registerKotlinLineTestTask` call sites each list the correct seam combination; no `CLASSIFIER_REDECLARATION`
   (confirmed by the green compiles/test runs above, which would fail outright on that error).
3. **Both flag decisions documented and correctly mechanized**: `kt23.txt`'s header carries both decision
   blocks (context-parameters block byte-identical to kt22.txt's own after the expected substitution,
   confirmed via `diff`); `contextParametersNeedFlag = true` threaded and its targeted test passes 8/8;
   zero `holdsInContractNeedFlag`/`holdsInContractFlagArgs` references anywhere in the module, matching the
   measured NOT-NEEDED verdict (no mechanism built for a flag that was never needed).
4. **No silent regression on 19/20/21/22/24/default**: fresh re-runs of `testKt24` and `testKt19` in a second
   clean detached worktree reproduce Phase 110/111's own gate files byte-for-byte (0 differing lines each);
   lines 20/21/22 and default `test` are cross-checked via twelve independent empty-diff comparisons against
   the Phase 110/111 baseline files, spanning both of Phase 112's own regression checkpoints (post-split and
   post-flag-threading).
5. **Bookkeeping correct and hand-edited**: KTMATRIX-04 is `[x]` Validated with the right traceability row and
   6/9 coverage footer in `REQUIREMENTS.md`; `ROADMAP.md`'s Phase 112 checkbox, all four plan entries, and the
   Progress table row are all `[x]`/`4/4 Complete`; `STATE.md`'s prose matches the measured counts.
6. **Git scope guard holds**: the whole phase's commit range (`7108ab81..HEAD`) touches only
   `gradle.properties`/`gradle/libs.versions.toml` outside `kettle-compiler-plugin`/`.planning` (both expected
   Wave-0 config, not production code); zero touches to any `kettle-*/src/main`; `RuntimeBackingSpecBuilders.kt`
   appears in zero of the phase's 20 commits and was never read, staged, or touched by this verification either.

Phase goal achieved: Kotlin 2.3.x is tested as the sixth representative line via the shared helper, with a
real, measured (not assumed) compat-seam split for the 2.2→2.3 `getPluginId()` cliff, the inherited
`-Xcontext-parameters` decision applied verbatim, and a new, genuinely measured `-Xallow-holdsin-contract`
decision (NOT NEEDED) — all independently re-confirmed fresh in this verification session, not only trusted
from the phase's own SUMMARY/GATE-EVIDENCE prose.

---

*Verified: 2026-11-04*
*Verifier: Claude (gsd-verifier)*
