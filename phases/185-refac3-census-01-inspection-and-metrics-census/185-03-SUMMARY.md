---
phase: 185-refac3-census-01-inspection-and-metrics-census
plan: 03
requirements: [REFAC3-01]
completed: 2026-11-15
---

# Plan 185-03 summary: slice and conflict map

## Outcome
- `SLICE-MAP.md` was rewritten (the committed version was stale: it was built at e9af640e2 and assumed PRs #40, #42, #48, #52 and #55 open). It now covers all 45 census files (13 above 500 lines, the files holding the 70 functions above 40 lines), each with owning slice, open PR and Phase 151 plan overlap, and a status.
- Basis: origin/main bea0ddf0b; sizes re-measured with `.planning/tools/code_metrics.py` on a clean detached worktree. Only changes versus METRICS.md: Scala3TreePickler.kt 1774 to 1779, buildSrc +KettleScalafmt.kt; still 13 files and 70 functions.
- Open PRs now: #72, #64, #58 (none touch a census file) and #42 (draft, 94 files, 10 census files). #40, #48, #52, #55, #59, #61 are merged, so the `blockers:` of plans 186-188 are stale; only #42 is open. #66 is closed.
- Plans 151-60..64 are not executed and are gated on #42; they list 9 census files (FunctionMapping, RuntimeBackingSpec/Builders/Codec, ValueClassMember/ErasureBridge, Scala3Tree, Scala3TreePickler, CompanionSynthesis, RuntimeBackingPass). Both waits are marked per file.
- Result: 30 files startable now, 13 wait (5 only on #42, the rest also on 151-60..63), 1 startable for one function (CompanionSynthesis.mapEnumDecls, disjoint from 151-63's lines), 1 deferred (RuntimeBackingPass.kt, classfile/asm blocker).
- Scope changes for plans 186-188 are recorded in SLICE-MAP.md only; no plan was edited. Main ones: update stale blockers; split 188-03 into startable and waiting parts; 188-06 order ModuleFacadeRuntimeBacking first (only #42), the other three after the 151-60/61/62 chain; 186-02 keeps only the URLClassLoader helper and the Gradle probe boilerplate.

## 185-02
Not done and not needed: no row of SLICE-MAP.md is joined with an inspection TSV.

## Verification and limits
- PR file lists via `gh pr view --json files`; #42 cross-checked with `git diff --name-only origin/main...origin/feat/151-36-reified-class-variant`.
- Not verified: the state of the classfile/asm blocker for 188-04 (ROADMAP names no issue); whether 151-63's directory-wide test entries touch tests that 186 edits.
- No source file, branch or GitHub comment was touched. The detached measuring worktree under the scratchpad is left in place.
