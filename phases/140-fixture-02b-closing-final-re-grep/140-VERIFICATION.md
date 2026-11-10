---
phase: 140-fixture-02b-closing-final-re-grep
verified: 2026-11-10T00:00:00Z
status: passed
score: 2/2 roadmap success criteria verified
overrides_applied: 0
---

# Phase 140: FIXTURE-02b Closing & Final Re-grep Verification Report

**Phase Goal:** Any remaining migration batch is closed out, FIXTURE-02b is confirmed complete, and a final repo-wide re-grep confirms FIXTURE-03's zero-residual bar.
**Status:** passed. **Re-verification:** No.

Evidence base: CI run 42853684303 (head 9b216249) per 140-GATE-EVIDENCE.md, plus checkers re-run by the verifier in a clean detached worktree at HEAD c7466ebd (removed afterwards). No Gradle suites run locally.

## Success Criteria

| # | Criterion | Status | Evidence |
|---|-----------|--------|----------|
| 1 | Every Cluster 1/2/4 site of 137-TRIAGE has a folder fixture, none silently dropped (across 138-140) | VERIFIED | `manifest_check.py --final` re-run for 140-01..08 in a clean worktree: all OK (rows 26/21/12/35/21/21/32/29), also OK with the per-plan `--floor-rev` (waivers 2/0/0/1/0/2/1/9, all disclosed in the manifests). 140-09 emitter C4: 3 rows, 4 TastyDumpFixture cases, 2 originals removed. Parity: plugin removed 146 = 145 manifest-explained + 1 foreign; added 160 = 156 factory cases + 4 kept Kotlin; 732-146+160 = 746; FAIL->PASS 0. Emitter 746-2+4 = 748. Counts in CI artifacts (`140-AFTER-plugin.cases` 746 lines all PASS, `140-AFTER-emitter.cases` 748 lines all PASS) match. |
| 2 | Final re-grep of `ScalaOracle.compile(` shows zero matches outside the named exception lists (C3, C5, C6, plus disclosed additions) | VERIFIED | `fixture03_check.py` re-run in clean worktree at HEAD with 139-02..07 and 140-01..09 manifests: `live files=51 sites=139`, C2 25, C3 91, C4-reverdict-b 8, C5 4, C5-new 5, residue 6; `FIXTURE-03 CHECK OK`, rc 0. Independent `git grep -c -F 'ScalaOracle.compile(' HEAD -- '*.kt' ':!.planning'` = 139 sites / 51 files, equal to the checker. Each exception has file + reason in 140-EXCEPTIONS-EXTRA.tsv / 140-RECONCILIATION.md; the REQUIREMENTS FIXTURE-02b/03 wording was amended to the final list. |

Note on the checker invocation: `fixture03_check.py` needs the 139 manifests as well as the 140 ones (DataClassRuntimeRoundTripTest residue is backed by a 139 manifest row). With only the 140 manifests it reports FAILED, which is an invocation matter, not a defect; the plan 140-10 command passes both sets.

## CI Evidence (checked live)

- Run 42853684303: `gh run view` gives status completed, conclusion success, headSha 9b21624976b29384a897e01b1e15cdf8f6647591; all 12 jobs success (resolve matrix, test-default, lint, showcase, build, test-kt19..24, collect-reports).
- Case files committed in the phase: plugin 732 (139-AFTER) -> 746, emitter 746 (140-BEFORE) -> 748, all lines PASS, no FAIL/SKIP.
- Master's latest CI run: 42916704936 on c40d4d3f, completed / success. (Two older runs, 8810577e and 3b5a0829, failed, but they are superseded by green runs on 469409ef and c40d4d3f; HEAD c7466ebd is docs-only on top.)

## Waivers (checked against code)

- Four kept KReflect derive-only cases: all four test names are present in `KReflectRichSurfaceAcceptanceTest.kt` (2 matches) and `KReflectTypeAcceptanceTest.kt` (2 matches), and 140-06-SUMMARY line 42 lists them as "Kept as derive-only Kotlin" with reasons (KEPT-IN-KOTLIN preconditions; no runner key for emptiness assertions). Legitimate.
- Foreign removal `IrModuleExtractorTest#a hand-built declaration with a skipped parameter kind still forces isOutOfScope()`: commit d3324097 exists ("refactor: remove unsupported-construct categories Kettle never reports", not a `(140-` commit); no live reference to `skippedParameterKinds|isOutOfScope` remains in `kettle-*/src` and the test name is absent from the tree. Legitimate, not a Phase 140 regression.
- `src/main` of plugin/emitter differs between the 140 base (62133f95) and HEAD, but only through non-140 commits (d3324097, 3b5a0829, c7e303e4, 4962d8ad, etc.); none is a `(140-` commit. Phase 140 itself changed tests/fixtures only.

## Non-blocking notes (CLOSE-NOTES follow-ups)

- Kotlin-line ledger drift: 38 of 111 entries in `kettle-compiler-plugin/kotlin-line-exclusions/kt19..kt22.txt` reference migrated/renamed classes or methods (heuristic, report only, ledgers not edited). Stale exclusions are harmless but should be pruned in a follow-up after confirming.
- Residue files kept as compile sites: DataClassRuntimeRoundTripTest (determinism), NothingErasureAcceptanceTest, RuntimeContractGroundTruthTest, SuspendClassMemberRuntimeRoundTripTest, SuspendOverloadRuntimeRoundTripTest, ArrowShapeGroundTruthTest; runner-key gaps (consumer-output bytecode assertions, emitted-file layout) could be closed by future runner capabilities. All disclosed and counted in the 139 sites.
- Gate evidence is CI-based (user rule: no local full suites); the raw `parity_diff --full` exits 1 with unexplained=5 and PASS rests on the documented orchestrator waivers above, which I confirmed against code.
- Main-tree foreign dirty files were not touched.

## Findings

- BLOCKER: none.
- WARNING: none.

## Human verification

None required.

---
_Verified: 2026-11-10_
_Verifier: Claude (gsd-verifier)_
