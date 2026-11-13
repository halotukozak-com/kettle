---
phase: 118
slug: classdefmapping-kt-file-split
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 118 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| **Config file** | each module's own `build.gradle.kts`; no shared root test config |
| **Quick run command** | `./gradlew :kettle-mapper:test --rerun` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-testkit:test :kettle-metadata-frontend:test --rerun --continue` |
| **Estimated runtime** | ~15-20 minutes for the full suite command |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` (compile-only gate — a pure file split with zero visibility widening needed, per research's call-graph verification, so a compile error at any point means a move went wrong)
- **After every plan wave:** full `:kettle-mapper:test --rerun`
- **Phase gate:** two-detached-worktree before/after diff across `:kettle-mapper:test`, `:kettle-compiler-plugin:test`, `:kettle-tasty-emitter:test`, `:kettle-consumer:test`, `:kettle-testkit:test`, `:kettle-metadata-frontend:test` (control) — byte-identical pass/fail/skip, with NO new tests expected this time (pure relocation, no new behavior and no coverage gaps to pin)
- **Max feedback latency:** ~300 seconds (compile-only gate)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 118-01-* | 01 | 1 | REFACTOR-08 | compile+integration | `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun`, then `:kettle-mapper:test --rerun` and `:kettle-testkit:test --tests 'dev.kettle.testkit.consumer.MirrorFormalValidationTest' --rerun` (split118.py `companion` stage moves PHASE_BASE lines 134-174, 382-486, 488-703 into `CompanionSynthesis.kt`; `conserved.py` + 3 `moved.py` ranges; Mirror baseline +CompanionSynthesis.kt) | ✅ | ✅ green |
| 118-02-* | 02 | 2 | REFACTOR-08 | compile+integration | same three commands (split118.py `nested` stage moves lines 46-132, 176-380, 1056-1126 into `NestedClassRouting.kt`, keeps 705-1054 in `ClassDefMapping.kt` with 29 imports; `conserved.py` + 4 `moved.py` ranges; Mirror baseline ClassDefMapping.kt -> NestedClassRouting.kt) | ✅ | ✅ green |
| 118-03-* | 03 (closing) | 3 | REFACTOR-08 | acceptance | Two-detached-worktree before/after gate: `:kettle-mapper:test`, `:kettle-compiler-plugin:test`, `:kettle-tasty-emitter:test`, `:kettle-consumer:test`, `:kettle-testkit:test`, `:kettle-metadata-frontend:test` (control), all `--rerun --continue`, expected case-list diff EMPTY; scope guard confined to the 3 mapper files (`ClassDefMapping.kt`, `CompanionSynthesis.kt`, `NestedClassRouting.kt`) plus the `MirrorFormalValidationTest.kt` baseline update -- no other scope guard applies; conservation/move/visibility proof on committed content; real line counts recorded; REFACTOR-08 ticked | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure (`kettle-mapper`'s full fixture suite, plus `kettle-compiler-plugin`'s and `kettle-tasty-emitter`'s real-pipeline suites) already exercises every declaration in `ClassDefMapping.kt` through its real call sites. This phase is a pure file relocation with zero behavior change and zero visibility widening (research's call-graph trace confirmed every `private` declaration's caller stays in the same target file), so no new test infrastructure or regression pins are required. One existing test changes data, not logic: `kettle-testkit`'s `MirrorFormalValidationTest` pins the set of `src/main` files containing the token `Mirror`, so 118-01 adds `CompanionSynthesis.kt` and 118-02 swaps `ClassDefMapping.kt` for `NestedClassRouting.kt` in that baseline.

**Scope decision carried from research (Open Question 1):** the ROADMAP's "~350 lines each" target cannot be hit exactly without either a 4th file (a literal-wording deviation from REFACTOR-08's 3-file split) or further decomposition beyond what Phase 116 already created (out of this phase's "pure file relocation" scope). Research's measured partition lands all three files in the 339-357 line range of declaration content; a planning dry run of the actual split measured 384 / 391 / 386 total lines (ClassDefMapping / CompanionSynthesis / NestedClassRouting) once each file's header and import block is counted. Treat "~350" as the soft target it already reads as, record the real measured counts explicitly in the closing plan's success-criteria evidence, and do not force an artificial 4th file or additional helper extraction to hit an exact number.

---

## Scope Decision Outcome

The measured real line counts of the three files at PHASE_HEAD are **ClassDefMapping.kt 384, CompanionSynthesis.kt 391, NestedClassRouting.kt 386** (1161 lines total, against 1126 at PHASE_BASE; the 35-line growth is the two new files' own `package` and `import` header blocks, which a pure declaration-line count does not carry). The earlier "339-357 line range" figure recorded in Wave 0 Requirements counted declaration-body lines only, without each file's header and import block; it was never a prediction of `wc -l` on the finished file, so it is not contradicted by the real totals above.

ROADMAP Phase 118 SC1's "under ~350 lines" wording is a soft target, not a hard acceptance bar: hitting it exactly would have required either a fourth file (a literal-wording deviation from REFACTOR-08's 3-file split) or further decomposition beyond what Phase 116 already created, which is out of this phase's "pure file relocation" scope per Wave 0 Requirements' own recorded Open-Question-1 decision. No fourth file and no further helper extraction was done.

Zero `private`/`internal` visibility widening was needed across the whole phase: 118-01 and 118-02 each confirmed this independently (both SUMMARYs record "Zero visibility widening was needed -- planning's dry run predicted this and it held exactly"), and this plan's own visibility diff (`decl-base.txt` vs `decl-head.txt` over all three files) is empty, with the 29 PHASE_BASE top-level declarations preserved exactly.

The one test-file change in the whole phase is `MirrorFormalValidationTest.kt`'s Mirror-surface file-set baseline. It pins the literal set of `kettle-mapper/src/main` files containing the token `Mirror` (excluding `Mirror(s)`) as a regression guard against a hand-rolled `Mirror` instance appearing outside the generator's known synthesis sites. Moving the Mirror/companion-synthesis declarations out of `ClassDefMapping.kt` into `CompanionSynthesis.kt` (118-01) and the nested-class-routing declarations into `NestedClassRouting.kt` (118-02) changes which filenames carry that token, so the baseline's file list had to move in lockstep with the split (`+CompanionSynthesis.kt` in 118-01, then `ClassDefMapping.kt` -> `NestedClassRouting.kt` in 118-02) or the test would have gone red for a reason unrelated to its own regression contract. This is a baseline-data update, not a logic change: the test's own assertion and KDoc are untouched.

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (none — zero new test infrastructure needed, disclosed above)
- [x] No watch-mode flags
- [x] Feedback latency < 300s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
