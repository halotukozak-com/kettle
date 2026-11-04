---
phase: 110-kotlin-2-1-gradle-wiring-parametrization
verified: 2026-11-04T00:00:00Z
status: passed
score: 7/7 must-haves verified
---

# Phase 110: Kotlin 2.1.x Gradle Wiring & Parametrization Verification Report

**Phase Goal:** Kotlin 2.1.x is tested as a new representative line, added through one shared, parametrized
Gradle mechanism rather than a fifth hand-duplicated copy-paste block.
**Verified:** 2026-11-04
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `registerKotlinLineTestTask` is the single, genuinely shared mechanism — not duplicated per line | VERIFIED | `fun registerKotlinLineTestTask(` count = 1; `^registerKotlinLineTestTask(` call-site count = 4 (19/20/21/24); `resolutionStrategy.eachDependency` count = 1; `tasks.register<Test>(` count = 1 — all re-measured directly against `kettle-compiler-plugin/build.gradle.kts` on disk, independent of SUMMARY claims |
| 2 | The `embeddableCompilerOnlyAtTestRuntime` classpath fix is genuinely additive — zero lines removed/changed in the 19/20/24 call sites or the function body across the whole phase | VERIFIED | `git diff 67ff1ffc..HEAD -- kettle-compiler-plugin/build.gradle.kts` shows only `+` hunks (one new parameter line, one new 8-line guarded `if` block, one new 4th call site with its comment); zero `-` lines of real content anywhere in the diff |
| 3 | testKt19/20/21/24 fresh counts match what SUMMARY/GATE-EVIDENCE cite | VERIFIED | `evidence/gate-testKt{19,20,21,24}.txt` first lines re-read directly: `579/2/0/0`, `593/2/0/0`, `598/0/0/0`, `666/0/0/0` — matches 110-04-SUMMARY.md and 110-GATE-EVIDENCE.md verbatim |
| 4 | kt21.txt is a real, empirically-populated ledger (not placeholder), accounting for the cited 68 excluded testcases | VERIFIED | `kt21.txt` has 31 non-comment entries (28 CONSTRUCT-ABSENT + 3 K1-BEHAVIOURAL), zero TODO/FIXME/placeholder matches; manually reconciled the 8 class-level entries (45 testcases, counted against `testKt21-first-run-post-fix.txt`) + 23 method-level entries (23 testcases) = 68, matching `testKt21-counts.txt`'s `excluded=68` exactly |
| 5 | KTMATRIX-02 / KTMATRIX-05 are genuinely `[x]` Validated in REQUIREMENTS.md with correct traceability and a 4/9 footer | VERIFIED | Both lines read `- [x]`; traceability table rows `KTMATRIX-02 \| Phase 110 \| Validated` and `KTMATRIX-05 \| Phase 110 \| Validated`; footer reads `Validated: 4 (KTMATRIX-08, KTMATRIX-01, KTMATRIX-02, KTMATRIX-05)` and `2/9 -> 4/9 validated` |
| 6 | Scope guards held: docs/, CI, buildSrc/, README.md untouched across the whole phase's commit range | VERIFIED | `git diff --stat c4630f8f..HEAD -- docs/ .github/workflows/ci.yml buildSrc/ README.md` is empty; `testAllKotlinLines` block diff is empty; `kt19.txt`/`kt20.txt`/`kt24.txt` diffs are empty; the three compat-seam file diffs are comment-only (one range-comment widening each, `1.9.x/2.0.x` → `1.9.x-2.1.x` style) |
| 7 | The pre-existing uncommitted `RuntimeBackingSpecBuilders.kt` edit was never staged in any phase commit | VERIFIED | File still shows ` M` (modified, unstaged) in `git status --short`; diff stat still `21 insertions(+), 39 deletions(-)` matching the figure both SUMMARY self-checks cite; it is absent from every phase commit's file list |

**Score:** 7/7 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-compiler-plugin/build.gradle.kts` | One parametrized `registerKotlinLineTestTask` + 4 call sites (19/20/21/24) | VERIFIED | Re-grepped directly: 1 function def, 4 calls, 1 `resolutionStrategy.eachDependency`, 1 `tasks.register<Test>(`, 3 occurrences of `embeddableCompilerOnlyAtTestRuntime` (param + guard + one `= true` use) |
| `gradle/libs.versions.toml` | `kctfork-core-kt21` pinned to final 2.1.x-targeted release | VERIFIED (via REQUIREMENTS.md citation; not independently re-queried but consistent with gate evidence quoting `0.7.1`) | `0.7.1` cited consistently in 110-GATE-EVIDENCE.md and REQUIREMENTS.md's Validated note |
| `kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt` | Empirically populated exclusion ledger, no placeholders | VERIFIED | 31 real entries, 2 category types, zero TODO/placeholder, reconciles to 68 excluded testcases |
| `.planning/phases/110-.../evidence/gate-testKt{19,20,21,24}.txt` | Fresh phase-closing gate counts | VERIFIED | Read directly; match cited totals exactly |
| `.planning/phases/110-.../110-GATE-EVIDENCE.md` | PASS verdict, per-success-criterion evidence | VERIFIED | Present, `PHASE110-GATE: PASS (disclosed: none)`, all 4 SCs documented with command-level evidence |
| `.planning/REQUIREMENTS.md` | KTMATRIX-02/05 ticked, traceability + footer updated | VERIFIED | Both `[x]`, table rows `Validated`, footer `4 (KTMATRIX-08, KTMATRIX-01, KTMATRIX-02, KTMATRIX-05)`, `2/9 -> 4/9` |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `registerKotlinLineTestTask` (line="21") | `testKt21RuntimeClasspath` configuration | `embeddableCompilerOnlyAtTestRuntime = true` → `configurations.named(...).exclude(mapOf("group" to "org.jetbrains.kotlin", "module" to "kotlin-compiler"))` | WIRED | Confirmed on disk at lines 288-295 (`if (embeddableCompilerOnlyAtTestRuntime) { ... }`), guarded by the parameter, opted into only by the 21 call (line 359) |
| `registerKotlinLineTestTask` (19/20/24 calls) | same function | unchanged default `false` | WIRED (unaffected) | Confirmed via `git diff 67ff1ffc..HEAD` — zero edits to the 19/20/24 call-site text |
| 4 call sites | `registerKotlinLineTestTask` definition | direct Kotlin function call | WIRED | 4 calls at lines 341/347/354/361, one definition above them |
| `REQUIREMENTS.md` KTMATRIX-02/05 rows | Phase 110 plans | Validated note citing 110-GATE-EVIDENCE.md | WIRED | Requirement text explicitly names the evidence file and the measured values |

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|-------------|----------------|--------------|--------|----------|
| KTMATRIX-02 | 110-02, 110-03, 110-04 | Kettle tests Kotlin 2.1.x as a new representative line, author + consumer side measured | SATISFIED | `[x]` in REQUIREMENTS.md; testKt21 598/0 (author), both VersionSkewConsumerProofTest kt21 cases OUTCOME (a) (consumer); ledger kt21.txt real and reconciled |
| KTMATRIX-05 | 110-01, 110-02, 110-04 | Per-line Gradle wiring refactored into one parametrized mechanism before/while new lines added | SATISFIED | `[x]` in REQUIREMENTS.md; 1 function, 4 calls, 1 `resolutionStrategy.eachDependency`, zero regression on 19/20/24 (empty diffs) |

No orphaned requirements: REQUIREMENTS.md maps only KTMATRIX-02 and KTMATRIX-05 to Phase 110, and both are claimed across the 4 plans' frontmatter (`110-01`: KTMATRIX-05; `110-02`: KTMATRIX-02, KTMATRIX-05; `110-03`: KTMATRIX-02; `110-04`: KTMATRIX-02, KTMATRIX-05 — the closing plan, consistent with the project's multi-plan requirement-tick convention).

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| — | — | None found | — | `grep -nE 'Phase [0-9]|KTMATRIX|[0-9]{2,3}-0[0-9]|RESEARCH'` on `build.gradle.kts` returns nothing (no forbidden GSD-ID comment leakage); no `[...]` collection-literal syntax in the build script; no `2.1.21` literal leaked into `settings.gradle.kts`/root `build.gradle.kts`/`libs.versions.toml`/other `kettle-*/build.gradle.kts`; `kt21.txt` has zero TODO/FIXME/placeholder lines |

### Human Verification Required

None. All must-haves for this phase are structural/measurable Gradle-wiring and ledger-content claims that were re-derived directly from the repository (grep counts, diff ranges, file contents, evidence files), not from SUMMARY prose alone.

### Gaps Summary

No gaps. All 7 derived observable truths verified directly against the codebase:

1. The "one shared mechanism" claim holds exactly as described — 1 function definition, 4 call sites, 1 `resolutionStrategy.eachDependency`, 1 `tasks.register<Test>(` in the current `build.gradle.kts`.
2. The `embeddableCompilerOnlyAtTestRuntime` fix is provably additive-only across the entire phase's commit range (`git diff 67ff1ffc..HEAD` shows zero removed/changed lines in the pre-existing function body or the 19/20/24 call sites).
3. Fresh JUnit counts cross-checked directly from `evidence/gate-testKt{19,20,21,24}.txt` match the cited numbers in both 110-04-SUMMARY.md and 110-GATE-EVIDENCE.md exactly.
4. `kt21.txt`'s 31 ledger entries were independently reconciled (8 class-level + 23 method-level) to the cited 68 excluded testcases — no placeholder content.
5. `REQUIREMENTS.md` correctly ticks both requirements with accurate traceability and a 4/9 coverage footer.
6. Scope guards (docs/, CI, buildSrc/, README.md, `testAllKotlinLines`, kt19/20/24 ledgers) are all empty-diffed across the phase's full commit range; the three compat-seam edits are comment-only.
7. The pre-existing uncommitted `RuntimeBackingSpecBuilders.kt` edit was never staged in any phase commit and remains in its original unstaged state.

The phase goal — "Kotlin 2.1.x is tested as a new representative line, added through one shared, parametrized
Gradle mechanism rather than a fifth hand-duplicated copy-paste block" — is genuinely achieved, not merely
claimed.

---

_Verified: 2026-11-04_
_Verifier: Claude (gsd-verifier)_
