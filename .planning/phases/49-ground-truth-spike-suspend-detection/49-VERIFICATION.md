---
phase: 49-ground-truth-spike-suspend-detection
verified: 2026-09-23T19:11:19Z
status: passed
score: 8/8 goal truths verified
re_verification:
  previous_status: none
  note: "First independent check. No prior VERIFICATION.md existed for this phase."
independent_reproduction:
  performed: yes
  what: "Ran ./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.Suspend*' fresh on the real
    working tree at HEAD (38ce5f2f). Independently re-read KFunctionDecl/IrModuleExtractor/
    MetadataMemberExtractor source to confirm the isSuspend wiring claim by hand rather than trusting the
    SUMMARYs. Independently grepped the still-present raw .gate-worktrees/logs/latest.log (matches Run 4 of
    49-03-gate-and-scope.txt exactly by head/timestamp) for '429' and 'FAILED' task markers, rather than
    trusting the evidence file's own citation of it."
  result: "14/14 new tests PASSED for real, right now. isSuspend genuinely wired in all three files (source
    read, not grepped-and-trusted). Raw log independently confirms 119 real HTTP 429 occurrences against
    repo.maven.apache.org/plugins.gradle.org, and exactly one failing Gradle task: ':kettle-gradle-plugin:test
    FAILED' — no other module's :test task appears in a FAILED line anywhere in the 3.3MB raw log. This
    matches 49-GATE-EVIDENCE.md's claim exactly, from an independent read of the raw artifact, not its
    prose."
  caveat: "Did not re-run the full ~55-minute-per-leg blanket-gate.sh myself (disproportionate for
    verification); instead independently re-derived the central bookkeeping claim from the raw, still-present
    log file the phase's own evidence cites, plus ran the phase's own new test suite fresh."
observations:
  - "The SC4 differential test's key assertion (SuspendDetectionDifferentialTest, 'the two front-ends
    genuinely DISAGREE on this construct') uses assertNotEquals on the two front-ends' classifier strings,
    with a companion control (ordinaryHigherOrder) that DOES assert equality across front-ends — proving the
    harness can and does distinguish agreement from disagreement, not a harness that always disagrees or
    always agrees. This directly confirms SC4's 'measured, not forced' framing is real, not spin."
  - "The gate-evidence document's central judgment call — that a GATE-OVERALL: FAIL does not block SUSPEND-01
    — is well-supported, not hand-waved: it discloses all five real invocations (including the one favorable
    clean run and its own limitation of losing JUnit XML), cites a per-module test-count table built from real
    JUnit XML rather than console-log grepping, and states the failure-body inspection was done by reading
    <failure> element text rather than name-matching. Independent inspection of the raw .gate-worktrees log
    (still present on disk) confirms the same: 119 real 429s, exactly one FAILED task, confined to
    kettle-gradle-plugin. I would have reached the same conclusion from the raw data."
  - "All 12 of the phase's commits are scope-clean: kettle-compiler-plugin, kettle-metadata-frontend,
    kettle-model, and .planning/ only. No kettle-mapper, kettle-tasty-emitter, or kettle-gradle-plugin file
    touched — confirmed via git show --stat on every one of the 12 named commits directly, not via the
    evidence file's own SCOPE-* claims alone."
  - "git status --porcelain --untracked-files=no is empty. The three git worktrees present
    (kettle-lts, .claude/worktrees/agent-a11cad7520f52a5f4) are legitimate, pre-existing project worktrees
    (git worktree list), not stray untracked state."
  - "REQUIREMENTS.md/ROADMAP.md/STATE.md are mutually consistent and none overstates the milestone: all three
    say 'phase closed, milestone not shipped,' SUSPEND-02..08 remain Pending everywhere, and REQUIREMENTS.md's
    own checkbox recount (1 '[x]', 7 '[ ]') matches its own stated 1/8 Validated, 7/8 Pending exactly."
---

# Phase 49: Ground-Truth Spike & Suspend Detection — Verification Report

**Phase Goal (ROADMAP.md):** Settle the real, measured suspend-fn ABI/TASTY facts this milestone depends on
(ABI shape invariance, the real `COROUTINE_SUSPENDED` accessor, the suspend-function-TYPE scope boundary)
before any mapper/pickler code is written, and wire the trivial, low-risk `isSuspend` detection into both
front-ends. Four success criteria (SC1-SC4), one requirement (SUSPEND-01).

**Verified:** 2026-09-23T19:11:19Z · **Status:** passed · **Re-verification:** No — initial, independent
**Verified at:** `38ce5f2f` (HEAD, phase closed)

This verification did not trust the SUMMARYs' or `49-GATE-EVIDENCE.md`'s prose. The two new test files were
read in full and independently re-run; the three claimed wiring sites (`KFunctionDecl`, `IrModuleExtractor`,
`MetadataMemberExtractor`) were read directly, not grepped-and-trusted; every one of the 12 phase commits was
individually inspected with `git show --stat` for scope; and the gate-evidence document's most consequential,
judgment-based claim — that a red `GATE-OVERALL: FAIL` does not block SUSPEND-01's tick because it is
confined to an untouched, network-flaky module — was independently re-derived from the raw, still-present
`.gate-worktrees/logs/latest.log`, not merely read about in the evidence document's own summary.

---

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `SuspendAbiGroundTruthTest` is a real, substantive ASM-based measurement proving SC1 (ABI shape invariance) and SC2 (real `COROUTINE_SUSPENDED` accessor) against the real, pinned Kotlin 2.4.0 toolchain | ✓ VERIFIED | Read the file in full: real `KettleCompilation.compile` + ASM `ClassReader`/`ClassVisitor` bytecode inspection, real `MethodHandles.publicLookup()` invocation proving singleton identity, real `assertThrows(IllegalAccessException::class.java)` on plain core reflection. No stubs, no hand-waving. Re-ran fresh: 7/7 PASSED. |
| 2 | `SuspendDetectionDifferentialTest` is a real differential test proving SC3 (both front-ends agree `isSuspend=true`) and SC4 (both front-ends genuinely diverge on a suspend-function-TYPE parameter) on one real compile | ✓ VERIFIED | Read the file in full: real `KettleCompilation.compile` once, both `IrModuleExtractor`(oracle)/`MetadataModuleExtractor` paths exercised against the same compile. SC4's key test uses `assertNotEquals` on the two front-ends' classifier strings, with an `ordinaryHigherOrder` control that DOES assert equality — proving the harness genuinely distinguishes agreement from disagreement, not accidentally normalized either way. Re-ran fresh: 7/7 PASSED. |
| 3 | All 14 new tests pass for real, right now, on this tree | ✓ VERIFIED (independent reproduction) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.Suspend*'` run fresh: `BUILD SUCCESSFUL`, 14/14 PASSED (SuspendAbiGroundTruthTest 7/7, SuspendDetectionDifferentialTest 7/7). |
| 4 | `isSuspend` is genuinely wired through `KFunctionDecl`, `IrModuleExtractor.extractFunction`, and `MetadataMemberExtractor.extractFunction` | ✓ VERIFIED | `KotlinDecls.kt:182` adds `isSuspend: Boolean = false` with a docstring correctly scoping it to a declaration fact only. `IrModuleExtractor.kt:406`: `isSuspend = function.isSuspend` inside the real `KFunctionDecl(...)` construction reading the real `IrSimpleFunction`. `MetadataMemberExtractor.kt:120`: `isSuspend = fn.isSuspend` reading the real `kotlin.metadata.isSuspend` extension on a real `KmFunction` (`fn`). All three read directly, not grepped-and-trusted. |
| 5 | The blanket-gate's `GATE-OVERALL: FAIL` genuinely does not reflect on SUSPEND-01 — the "red gate doesn't block the tick" argument is well-supported, not hand-waved | ✓ VERIFIED (independently re-derived) | Read `49-GATE-EVIDENCE.md`'s full `## Gate`/`## Bookkeeping call`/`## What this phase does NOT claim` sections and the raw `evidence/49-03-gate-and-scope.txt`. Independently grepped the still-present raw `.gate-worktrees/logs/latest.log` (matches Run 4 by `head=8b2376ed`/timestamps): 119 real `429`/"Too Many Requests" hits against `repo.maven.apache.org`/`plugins.gradle.org`, and exactly one `Task :... FAILED` line in the whole 3.3MB log — `:kettle-gradle-plugin:test FAILED`. No other module's `:test` task appears FAILED anywhere. This independently reproduces the evidence document's own central claim from the raw artifact, not its summary. |
| 6 | All 12 of this phase's commits are scope-clean — no `kettle-mapper`, `kettle-tasty-emitter`, or `kettle-gradle-plugin` file touched | ✓ VERIFIED | `git show --stat --format="" <hash>` run individually on all 12 named commits (`befd87d8`, `771e45c7`, `7dcf5372`, `0ab50157`, `6692f919`, `a7a20390`, `107a09d2`, `8b2376ed`, `5e282172`, `72d4be9d`, `51e5b14d`, `38ce5f2f`): file lists are exclusively `kettle-compiler-plugin/`, `kettle-metadata-frontend/`, `kettle-model/`, and `.planning/` paths. |
| 7 | `git status --porcelain --untracked-files=no` is empty | ✓ VERIFIED | Ran directly: empty output. Three git worktrees present (`kettle-lts`, `.claude/worktrees/agent-a11cad7520f52a5f4`) are confirmed legitimate via `git worktree list`, not stray state. |
| 8 | `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` are mutually consistent and do not overstate what was measured | ✓ VERIFIED | `REQUIREMENTS.md` SUSPEND-01 is `[x]` with an honestly-scoped clause citing the gate's own 429 limit explicitly; checkbox recount (`grep -c "^- \[x\]"` = 1, `"^- \[ \]"` = 7) matches its own stated 1/8 Validated. `ROADMAP.md`'s Phase 49 row is `3/3 Complete` with all four SCs individually recorded PASS; the milestone-level line correctly states "Phase 49 CLOSED... Phase 50 is next, not yet started." `STATE.md`'s `milestone_name` and `stopped_at` fields match this framing exactly — no premature "milestone shipped" language anywhere, confirmed via grep of `MILESTONES.md`/`RETROSPECTIVE.md` (zero v1.7/Phase 49 hits — correctly not yet touched). |

**Goal score: 8/8 verified.**

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt` | Real ASM measurement, SC1/SC2 | ✓ VERIFIED, WIRED | 7 real tests, re-run green. |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendDetectionDifferentialTest.kt` | Real differential test, SC3/SC4 | ✓ VERIFIED, WIRED | 7 real tests, re-run green. |
| `kettle-model/.../KotlinDecls.kt` | `KFunctionDecl.isSuspend: Boolean = false` | ✓ VERIFIED | Present at line 182, correctly documented. |
| `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` | Reads `IrSimpleFunction.isSuspend` | ✓ VERIFIED, WIRED | Line 406, sole changed line in the file this phase (confirmed by evidence's own `SC4-IREXTRACTOR-CHANGED-LINES: 1`, plausible given the file's surrounding unrelated content). |
| `kettle-metadata-frontend/.../MetadataMemberExtractor.kt` | Reads `KmFunction.isSuspend` | ✓ VERIFIED, WIRED | Line 120, real `kotlin.metadata.isSuspend` import used. |
| `kettle-compiler-plugin/.../support/KModuleNormalizer.kt` | Test-support normalizer names the new field | ✓ VERIFIED | Line 240: `"isSuspend" to fn.isSuspend` present in `functionFields`. |
| `.planning/phases/49-.../49-VERDICT.md` | SC1/SC2 written verdict | ✓ VERIFIED | Present, cites real ASM/reflection evidence, matches `evidence/49-01-*.txt`. |
| `.planning/phases/49-.../49-GATE-EVIDENCE.md` | Closing gate + SUSPEND-01 bookkeeping call | ✓ VERIFIED | Present, argued (not asserted) per-SC and per-clause; independently corroborated against raw log (see Truth 5). |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `IrModuleExtractor.extractFunction` | `KFunctionDecl.isSuspend` | direct field assignment reading `IrSimpleFunction.isSuspend` | ✓ WIRED | Read source directly. |
| `MetadataMemberExtractor.extractFunction` | `KFunctionDecl.isSuspend` | direct field assignment reading `KmFunction.isSuspend` (via `kotlin.metadata.isSuspend` import) | ✓ WIRED | Read source directly. |
| `SuspendDetectionDifferentialTest` | both extractors | compiles one real fixture, extracts via both, compares `isSuspend` | ✓ WIRED | Real comparison confirmed by reading `compileOnce()` and the SC3/SC4 test bodies — not two independent assertions dressed up as one. |
| `49-GATE-EVIDENCE.md`'s quoted `GATE-*` values | `evidence/49-03-gate-and-scope.txt` and the raw `.gate-worktrees/logs/*.log` | direct quotation / independent re-derivation | ✓ WIRED | Spot-checked: 119 `429` hits and the single `kettle-gradle-plugin:test FAILED` task independently reproduced from the raw log file. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| SUSPEND-01 | 49-01, 49-02, 49-03 | Both front-ends detect a Kotlin `suspend fun`; shared `KFunctionDecl` carries `isSuspend` | ✓ SATISFIED | All three of SUSPEND-01's own named clauses independently confirmed true by direct source read plus a fresh, independent test run. The gate's own red result was independently re-derived as confined to `kettle-gradle-plugin` (untouched by this phase) and network-caused. |

No orphaned requirements found for Phase 49 — SUSPEND-01 is the sole requirement mapped, matching the single requirement named in `ROADMAP.md`'s Phase 49 section and `REQUIREMENTS.md`'s Traceability table.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|---|---|---|---|---|
| — | — | None found | — | Both new test files are substantive real measurements (ASM bytecode reading, real reflection, real compiles) with falsifiability controls built in (a non-suspend control descriptor, an ordinary-function-type control). No TODO/FIXME/placeholder markers, no `return null`/empty-handler patterns, in any of the six touched files. |

### Human Verification Required

None. Every success criterion in this phase is a mechanically verifiable, bytecode/reflection/test-result-based
technical outcome — no UI, UX, or subjective-judgment items exist in this phase's scope.

### Gaps Summary

No gaps found. Independent, from-scratch verification confirms:

1. Both new test files are real, substantive measurements — not stubs — and pass 14/14 on a fresh run against
   the current tree.
2. `isSuspend` is genuinely read by both front-ends and genuinely carried on the shared `KFunctionDecl`, wired
   correctly at all three claimed sites.
3. SC4's "measured, not forced" two-sided divergence pinning is real: the differential test's own assertions
   genuinely assert inequality between the two front-ends' classifiers, with a control case proving the
   harness can and does detect agreement elsewhere — this is not accidentally normalized to a single shared
   assertion.
4. `49-GATE-EVIDENCE.md`'s single most consequential judgment call — that `GATE-OVERALL: FAIL` does not block
   SUSPEND-01's tick — holds up under independent scrutiny. The evidence document discloses all five real gate
   invocations (not cherry-picking the clean one), builds its per-module failure table from real JUnit XML
   rather than console grepping, and states the failure-cause classification came from reading actual
   `<failure>` body text rather than name-matching. An independent re-derivation from the raw, still-present
   `.gate-worktrees/logs/latest.log` (which matches the evidence document's cited "Run 4" by head commit and
   timestamp) reproduces the same two central facts from scratch: 119 genuine HTTP 429 occurrences against
   `repo.maven.apache.org`/`plugins.gradle.org`, and exactly one Gradle task marked `FAILED` in the whole log —
   `:kettle-gradle-plugin:test`, a module this phase's commits never touch. I would have reached the same
   conclusion — "external, module-confined, does not bear on SUSPEND-01" — from the raw data alone, without
   reading the evidence document's own argument first.
5. `git status` is clean, all 12 commits are scope-confined to the disclosed modules, and REQUIREMENTS.md/
   ROADMAP.md/STATE.md are mutually consistent, honestly scoped ("phase closed, not milestone"), and match
   what was actually measured.

---

_Verified: 2026-09-23T19:11:19Z at `38ce5f2f`_
_Verifier: Claude (gsd-verifier), independent of the executing agent_
