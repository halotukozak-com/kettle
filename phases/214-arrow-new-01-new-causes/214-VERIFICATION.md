---
phase: 214-arrow-new-01-new-causes
verified: 2026-12-08
status: gaps_found
verdict: PARTIAL
score: 0/2 PASS fully; classification delivered, no fix delivered by this phase
requirements: [ARROW-10]
---

# Phase 214 (ARROW-NEW-01) Verification

Placeholder phase. Its only executed plan is 214-02 (classification, planning files only; no repo change, no PR, no commit to cite). Verified against `origin/main` fc66ab69e.

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | Every NEW cause row from Phases 205 and 206 has an owner (a plan, or an entry on the intended-negatives list approved by the user); the owner list is committed | NOT PROVEN | `214-CLASSIFICATION.md` (status: proposal) and `214-02-CAUSES.md` assign owners and classes, committed on the planning branch (commits 4d9700e59, 8df67c637). Owners: Phase 210 (annotations), 213 (extension properties), 235 (generator bugs, harness fixes). No intended-negatives entry has user approval ("none approved" in the file). The classification covers 2026-11-16 and `91d5bf979` measurements, not the later 206 whole-surface rows individually. |
| 2 | Each fixed cause is test-first, proven by census count 0 and a real-JVM smoke call | FAIL for this phase | Phase 214 fixed nothing. Causes it classified were repaired under Phase 235 (not verified here): proof tests exist on main (`ArrowNestedCopyProofTest` 3 tests, `ArrowResourceClashProofTest` 1 test, `ArrowStarProjectionProofTest`, `ArrowTastyReadableProofTest`), and the local dashboard JSON (2026-11-26) shows no retrofit-classifier, arity-23 or missing-member causes and `scalac_failures` 0 on every measured lane. The remaining non-zero causes in that JSON are `annotation-class` (18, Phase 210) and `reified` (3, Phase 209/225), not 214 rows. No real-JVM smoke is tied to 214. |

## Notes

- `214-02-CAUSES.md` proposed owner ids 235-09 and 235-10; 235-09 exists (cause 3, PR #235 per its SUMMARY, not checked for merge here). Cause 5 (bare parameterised alias, 3.3.9 only) was a measurement bug; whether 235-10 exists was not found (`ls phases/235-*` shows no 235-10).
- Several "Unverified" items in the 214 documents (cause 1 not reproduced with a small fixture) are acknowledged by the authors.

## Requirements

- ARROW-10: NOT delivered by Phase 214; its substance is being closed by Phases 235, 210 and 209. Do not tick from this phase.
